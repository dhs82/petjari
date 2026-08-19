package org.example.petjari.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

public final class GoogleNewsArticleUrlResolver {

  public static final String BATCH_EXECUTE_URL =
      "https://news.google.com/_/DotsSplashUi/data/batchexecute?rpcids=Fbv4je";

  private static final Pattern REDIRECT_ATTRIBUTE =
      Pattern.compile(
          "data-n-a-(id|ts|sg)\\s*=\\s*([\"'])(.*?)\\2", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
  private static final Pattern RESOLVED_ARTICLE_URL =
      Pattern.compile("\\\\\"garturlres\\\\\",\\\\\"(https?://[^\\\\\"]+)\\\\\"");

  private GoogleNewsArticleUrlResolver() {}

  public static Optional<RedirectToken> extractRedirectToken(String html) {
    if (html == null || html.isBlank()) {
      return Optional.empty();
    }

    Map<String, String> values = new HashMap<>();
    Matcher matcher = REDIRECT_ATTRIBUTE.matcher(html);
    while (matcher.find()) {
      values.put(matcher.group(1).toLowerCase(), HtmlUtils.htmlUnescape(matcher.group(3)));
    }

    String id = values.get("id");
    String timestamp = values.get("ts");
    String signature = values.get("sg");
    if (isBlank(id) || isBlank(timestamp) || isBlank(signature)) {
      return Optional.empty();
    }
    return Optional.of(new RedirectToken(id, timestamp, signature));
  }

  public static String buildBatchRequestBody(RedirectToken token) {
    String requestPayload =
        "[\"garturlreq\",[[\"ko-KR\",\"KR\",[\"FINANCE_TOP_INDICES\",\"WEB_TEST_1_0_0\"],null,null,1,1,\"KR:ko\",null,180,null,null,null,null,null,0,null,null,[1608992183,723341000]],\"ko-KR\",\"KR\",1,[2,3,4,8],1,0,\"655000234\",0,0,null,0],"
            + quoteJson(token.id())
            + ","
            + token.timestamp()
            + ","
            + quoteJson(token.signature())
            + "]";
    String outerPayload = "[[[\"Fbv4je\"," + quoteJson(requestPayload) + ",null,\"generic\"]]]";
    return "f.req=" + URLEncoder.encode(outerPayload, StandardCharsets.UTF_8);
  }

  public static Optional<String> extractResolvedArticleUrl(String response) {
    if (response == null || response.isBlank()) {
      return Optional.empty();
    }

    Matcher matcher = RESOLVED_ARTICLE_URL.matcher(response);
    if (!matcher.find()) {
      return Optional.empty();
    }
    return Optional.of(unescapeUrl(matcher.group(1)));
  }

  private static String unescapeUrl(String value) {
    return value.replace("\\/", "/");
  }

  private static String quoteJson(String value) {
    StringBuilder builder = new StringBuilder(value.length() + 2);
    builder.append('"');
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      switch (ch) {
        case '"' -> builder.append("\\\"");
        case '\\' -> builder.append("\\\\");
        case '\b' -> builder.append("\\b");
        case '\f' -> builder.append("\\f");
        case '\n' -> builder.append("\\n");
        case '\r' -> builder.append("\\r");
        case '\t' -> builder.append("\\t");
        default -> {
          if (ch < 0x20) {
            builder.append("\\u").append(String.format("%04x", (int) ch));
          } else {
            builder.append(ch);
          }
        }
      }
    }
    builder.append('"');
    return builder.toString();
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  public record RedirectToken(String id, String timestamp, String signature) {}
}
