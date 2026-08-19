package org.example.petjari.security.oauth;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.example.petjari.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OAuthCallbackRedirectBuilder {

  private final String frontendBaseUrl;

  public OAuthCallbackRedirectBuilder(
      @Value("${petjari.auth.oauth.frontend-base-url:${FRONTEND_BASE_URL:http://localhost:5173}}")
          String frontendBaseUrl) {
    this.frontendBaseUrl = trimTrailingSlash(frontendBaseUrl);
  }

  public String success(JwtTokenProvider.IssuedToken token, String redirectPath) {
    return frontendBaseUrl
        + "/oauth/callback#accessToken="
        + encode(token.accessToken())
        + "&tokenType="
        + encode(token.tokenType())
        + "&expiresIn="
        + token.expiresIn()
        + "&redirect="
        + encode(safeRedirectPath(redirectPath));
  }

  public String failure(String message) {
    return frontendBaseUrl + "/oauth/callback#error=" + encode(message);
  }

  private String safeRedirectPath(String redirectPath) {
    if (redirectPath == null || redirectPath.isBlank()) {
      return "/";
    }
    String trimmed = redirectPath.trim();
    return trimmed.startsWith("/") && !trimmed.startsWith("//") ? trimmed : "/";
  }

  private String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private String trimTrailingSlash(String value) {
    String trimmed = value == null || value.isBlank() ? "http://localhost:5173" : value.trim();
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
  }
}
