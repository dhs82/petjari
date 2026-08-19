package org.example.petjari.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.example.petjari.model.NearbyFacilityChat;
import org.example.petjari.model.UserSession;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;

@Service
public class NearbyFacilityChatService {

  private static final int MAX_USER_MESSAGE_LENGTH = 1200;
  private static final int MAX_HISTORY_MESSAGES = 8;

  private final String apiKey;
  private final String baseUrl;
  private final String completionsPath;
  private final String model;
  private final Integer maxCompletionTokens;
  private final String safetyIdentifierSecret;
  private final PetNeighborhoodAnalysisService petNeighborhoodAnalysisService;

  @Autowired
  public NearbyFacilityChatService(
      PetNeighborhoodAnalysisService petNeighborhoodAnalysisService,
      @Value("${petjari.ai.openai.api-key:}") String apiKey,
      @Value("${petjari.ai.openai.base-url:https://api.openai.com}") String baseUrl,
      @Value("${petjari.ai.openai.completions-path:/v1/chat/completions}") String completionsPath,
      @Value("${petjari.ai.openai.model:gpt-5.4-mini}") String model,
      @Value("${petjari.ai.openai.max-completion-tokens:1200}") Integer maxCompletionTokens,
      @Value("${petjari.ai.openai.safety-identifier-secret:}") String safetyIdentifierSecret) {
    this.petNeighborhoodAnalysisService = petNeighborhoodAnalysisService;
    this.apiKey = apiKey;
    this.baseUrl = baseUrl;
    this.completionsPath = completionsPath;
    this.model = model;
    this.maxCompletionTokens = maxCompletionTokens;
    this.safetyIdentifierSecret = safetyIdentifierSecret;
  }

  NearbyFacilityChatService(
      String apiKey,
      String baseUrl,
      String completionsPath,
      String model,
      Integer maxCompletionTokens) {
    this(null, apiKey, baseUrl, completionsPath, model, maxCompletionTokens, "");
  }

  public NearbyFacilityChat.Response chat(NearbyFacilityChat.Request request, UserSession user) {
    String message = normalizeUserMessage(request == null ? null : request.message());
    List<Message> messages = new ArrayList<>();
    messages.add(new SystemMessage(systemPrompt()));
    Optional<NearbyFacilityChat.PetNeighborhoodAnalysis> analysis = neighborhoodAnalysis(request);
    analysis.ifPresent(
        value ->
            messages.add(new SystemMessage(petNeighborhoodAnalysisService.toPromptContext(value))));
    messages.addAll(toSafeHistory(request == null ? null : request.history()));
    messages.add(new UserMessage(message));

    OpenAiChatModel chatModel = buildChatModel(user);
    try {
      ChatResponse response = chatModel.call(new Prompt(messages));
      String answer = response.getResult().getOutput().getText();
      if (!StringUtils.hasText(answer)) {
        throw new IllegalStateException("AI 응답이 비어 있습니다.");
      }
      return new NearbyFacilityChat.Response(answer.trim(), model, analysis.orElse(null));
    } catch (RestClientException e) {
      throw new IllegalStateException("AI 서버와 통신하지 못했습니다. 잠시 후 다시 시도해주세요.", e);
    }
  }

  private Optional<NearbyFacilityChat.PetNeighborhoodAnalysis> neighborhoodAnalysis(
      NearbyFacilityChat.Request request) {
    if (petNeighborhoodAnalysisService == null) {
      return Optional.empty();
    }
    return petNeighborhoodAnalysisService.analyze(request);
  }

  private OpenAiChatModel buildChatModel(UserSession user) {
    if (!StringUtils.hasText(apiKey)) {
      throw new IllegalStateException("OPENAI_API_KEY 값이 .env에 설정되어 있지 않습니다.");
    }

    OpenAiApi api =
        OpenAiApi.builder()
            .baseUrl(baseUrl)
            .completionsPath(completionsPath)
            .apiKey(apiKey)
            .build();
    OpenAiChatOptions options =
        OpenAiChatOptions.builder()
            .model(model)
            .maxCompletionTokens(maxCompletionTokens)
            .safetyIdentifier(safetyIdentifier(user))
            .build();
    return OpenAiChatModel.builder().openAiApi(api).defaultOptions(options).build();
  }

  private String normalizeUserMessage(String message) {
    if (!StringUtils.hasText(message)) {
      throw new IllegalArgumentException("질문을 입력해주세요.");
    }
    String normalized = message.trim();
    if (normalized.length() > MAX_USER_MESSAGE_LENGTH) {
      throw new IllegalArgumentException("질문은 " + MAX_USER_MESSAGE_LENGTH + "자 이하로 입력해주세요.");
    }
    return normalized;
  }

  private List<Message> toSafeHistory(List<NearbyFacilityChat.Message> history) {
    if (history == null || history.isEmpty()) {
      return List.of();
    }

    return history.stream()
        .filter(item -> item != null && StringUtils.hasText(item.content()))
        .skip(Math.max(0, history.size() - MAX_HISTORY_MESSAGES))
        .map(this::toSpringMessage)
        .toList();
  }

  private Message toSpringMessage(NearbyFacilityChat.Message message) {
    String content = trimToLimit(message.content(), MAX_USER_MESSAGE_LENGTH);
    if ("assistant".equalsIgnoreCase(message.role())) {
      return new AssistantMessage(content);
    }
    return new UserMessage(content);
  }

  private String trimToLimit(String value, int limit) {
    String trimmed = value == null ? "" : value.trim();
    return trimmed.length() <= limit ? trimmed : trimmed.substring(0, limit);
  }

  private String safetyIdentifier(UserSession user) {
    if (user == null) {
      return "anonymous";
    }
    if (!StringUtils.hasText(safetyIdentifierSecret)) {
      return "authenticated";
    }
    String internalId =
        user.getMemberId() == null ? "login:" + user.getId() : "member:" + user.getMemberId();
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(safetyIdentifierSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      String digest =
          HexFormat.of().formatHex(mac.doFinal(internalId.getBytes(StandardCharsets.UTF_8)));
      return "petjari-user-" + digest.substring(0, 32);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("AI 안전 식별자를 생성하지 못했습니다.", e);
    }
  }

  private String systemPrompt() {
    return """
You are PETJARI's pet-friendly housing and neighborhood assistant for Korean users.
Answer in Korean. Be concise, practical, and evidence-aware.
Help users compare pet policies, animal clinics, walking spaces, pet services, noise,
home safety, daily convenience, and transit around homes.
When neighborhood metrics are provided, explain the recommendation with evidence and caveats.
If exact local data is needed but not provided in the conversation, ask for the address,
station, district, or property context instead of inventing facts.
Do not claim that a property allows pets or that a clinic treats a specific animal unless the
user or retrieved data explicitly says so. Never relabel a general hospital as a veterinary clinic.
Do not ask for secrets, tokens, resident registration numbers, passwords, or full private data.
""";
  }
}
