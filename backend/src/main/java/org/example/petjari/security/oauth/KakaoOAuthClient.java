package org.example.petjari.security.oauth;

import java.net.URI;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class KakaoOAuthClient {

  private final RestClient restClient;
  private final String clientId;
  private final String clientSecret;
  private final String redirectUri;
  private final String authorizationUri;
  private final String tokenUri;
  private final String userInfoUri;
  private static final ParameterizedTypeReference<Map<String, Object>> ATTRIBUTES_TYPE =
      new ParameterizedTypeReference<>() {};

  public KakaoOAuthClient(
      @Value("${petjari.auth.oauth.kakao.client-id:${KAKAO_CLIENT_ID:}}") String clientId,
      @Value("${petjari.auth.oauth.kakao.client-secret:${KAKAO_CLIENT_SECRET:}}")
          String clientSecret,
      @Value(
              "${petjari.auth.oauth.kakao.redirect-uri:${KAKAO_REDIRECT_URI:http://localhost:8080/petjari/api/auth/oauth/kakao/callback}}")
          String redirectUri,
      @Value(
              "${petjari.auth.oauth.kakao.authorization-uri:https://kauth.kakao.com/oauth/authorize}")
          String authorizationUri,
      @Value("${petjari.auth.oauth.kakao.token-uri:https://kauth.kakao.com/oauth/token}")
          String tokenUri,
      @Value("${petjari.auth.oauth.kakao.user-info-uri:https://kapi.kakao.com/v2/user/me}")
          String userInfoUri) {
    this.restClient = RestClient.builder().build();
    this.clientId = trim(clientId);
    this.clientSecret = trim(clientSecret);
    this.redirectUri = trim(redirectUri);
    this.authorizationUri = trim(authorizationUri);
    this.tokenUri = trim(tokenUri);
    this.userInfoUri = trim(userInfoUri);
  }

  public URI authorizationUri(String state) {
    validateConfigured();
    return UriComponentsBuilder.fromUriString(authorizationUri)
        .queryParam("response_type", "code")
        .queryParam("client_id", clientId)
        .queryParam("redirect_uri", redirectUri)
        .queryParam("scope", "profile_nickname")
        .queryParam("state", state)
        .build()
        .encode()
        .toUri();
  }

  public KakaoOAuthUserProfile fetchUserProfile(String code) {
    validateConfigured();
    KakaoTokenResponse token =
        restClient
            .post()
            .uri(tokenUri)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(tokenRequestBody(code))
            .retrieve()
            .body(KakaoTokenResponse.class);
    if (token == null || !StringUtils.hasText(token.accessToken())) {
      throw new IllegalStateException("카카오 access token을 발급받지 못했습니다.");
    }

    Map<String, Object> attributes =
        restClient
            .get()
            .uri(userInfoUri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token.accessToken())
            .retrieve()
            .body(ATTRIBUTES_TYPE);
    if (attributes == null) {
      throw new IllegalStateException("카카오 사용자 정보를 조회하지 못했습니다.");
    }
    return KakaoOAuthUserProfile.fromAttributes(attributes);
  }

  private MultiValueMap<String, String> tokenRequestBody(String code) {
    MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
    body.add("grant_type", "authorization_code");
    body.add("client_id", clientId);
    body.add("redirect_uri", redirectUri);
    body.add("code", code);
    if (StringUtils.hasText(clientSecret)) {
      body.add("client_secret", clientSecret);
    }
    return body;
  }

  private void validateConfigured() {
    if (!StringUtils.hasText(clientId)) {
      throw new IllegalStateException("KAKAO_CLIENT_ID가 설정되지 않았습니다.");
    }
    if (!StringUtils.hasText(redirectUri)) {
      throw new IllegalStateException("KAKAO_REDIRECT_URI가 설정되지 않았습니다.");
    }
  }

  private String trim(String value) {
    return value == null ? "" : value.trim();
  }

  private record KakaoTokenResponse(
      @com.fasterxml.jackson.annotation.JsonProperty("access_token") String accessToken) {}
}
