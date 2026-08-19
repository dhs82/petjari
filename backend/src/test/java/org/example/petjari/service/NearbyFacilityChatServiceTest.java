package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.example.petjari.model.NearbyFacilityChat;
import org.example.petjari.model.UserSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NearbyFacilityChatServiceTest {

  private HttpServer server;

  @AfterEach
  void tearDown() {
    if (server != null) {
      server.stop(0);
    }
  }

  @Test
  @DisplayName("질문이 비어 있으면 AI 호출 전에 거부한다")
  void chat_rejectsBlankMessage() {
    NearbyFacilityChatService service =
        new NearbyFacilityChatService(
            "", "https://example.com", "/v1/chat/completions", "gpt-5.4-mini", 1200);

    assertThatThrownBy(
            () ->
                service.chat(
                    new NearbyFacilityChat.Request("   ", null),
                    new UserSession("user@example.com", "사용자")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("질문을 입력해주세요.");
  }

  @Test
  @DisplayName("GPT 토큰 값이 없으면 명확한 설정 오류를 반환한다")
  void chat_rejectsMissingToken() {
    NearbyFacilityChatService service =
        new NearbyFacilityChatService(
            "", "https://example.com", "/v1/chat/completions", "gpt-5.4-mini", 1200);

    assertThatThrownBy(
            () ->
                service.chat(
                    new NearbyFacilityChat.Request("주변 동물병원과 산책 공간을 알려줘", null),
                    new UserSession("user@example.com", "사용자")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("OPENAI_API_KEY 값이 .env에 설정되어 있지 않습니다.");
  }

  @Test
  @DisplayName("Spring AI OpenAI 클라이언트가 OpenAI chat completions 형식으로 요청한다")
  void chat_usesOpenAiChatCompletionsRequest() throws Exception {
    AtomicReference<String> authorization = new AtomicReference<>();
    AtomicReference<String> path = new AtomicReference<>();
    AtomicReference<String> body = new AtomicReference<>();
    server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext(
        "/v1/chat/completions",
        exchange -> {
          authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
          path.set(exchange.getRequestURI().getPath());
          body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          byte[] response =
              """
              {
                "id": "chatcmpl-test",
                "object": "chat.completion",
                "created": 0,
                "model": "gpt-5.4-mini",
                "choices": [
                  {
                    "index": 0,
                    "message": {
                      "role": "assistant",
                      "content": "등록된 동물병원과 산책 공간을 함께 확인해보세요."
                    },
                    "finish_reason": "stop"
                  }
                ],
                "usage": {
                  "prompt_tokens": 10,
                  "completion_tokens": 8,
                  "total_tokens": 18
                }
              }
              """
                  .getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, response.length);
          exchange.getResponseBody().write(response);
          exchange.close();
        });
    server.start();

    NearbyFacilityChatService service =
        new NearbyFacilityChatService(
            "test-token",
            "http://localhost:" + server.getAddress().getPort(),
            "/v1/chat/completions",
            "gpt-5.4-mini",
            1200);

    NearbyFacilityChat.Response response =
        service.chat(
            new NearbyFacilityChat.Request("강남역 근처 반려견 생활 인프라를 알려줘", null),
            new UserSession("private-user@example.com", "홍길동-민감이름"));

    assertThat(response.answer()).isEqualTo("등록된 동물병원과 산책 공간을 함께 확인해보세요.");
    assertThat(response.model()).isEqualTo("gpt-5.4-mini");
    assertThat(path.get()).isEqualTo("/v1/chat/completions");
    assertThat(authorization.get()).isEqualTo("Bearer test-token");
    assertThat(body.get()).contains("\"model\":\"gpt-5.4-mini\"");
    assertThat(body.get()).contains("강남역 근처 반려견 생활 인프라를 알려줘");
    assertThat(body.get()).contains("Never relabel a general hospital as a veterinary clinic");
    assertThat(body.get()).contains("\"safety_identifier\":\"authenticated\"");
    assertThat(body.get()).doesNotContain("홍길동-민감이름", "private-user@example.com");
  }
}
