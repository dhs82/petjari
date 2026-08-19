package org.example.petjari.security.oauth;

import java.util.Map;

public record KakaoOAuthUserProfile(
    String provider, String providerUserId, String email, String nickname) {

  private static final String PROVIDER = "KAKAO";

  public static KakaoOAuthUserProfile fromAttributes(Map<String, Object> attributes) {
    Object id = attributes.get("id");
    if (id == null || id.toString().isBlank()) {
      throw new IllegalArgumentException("카카오 사용자 식별자를 찾을 수 없습니다.");
    }

    Map<String, Object> kakaoAccount = mapValue(attributes.get("kakao_account"));
    Map<String, Object> profile = mapValue(kakaoAccount.get("profile"));
    return new KakaoOAuthUserProfile(
        PROVIDER,
        id.toString(),
        trustedEmail(kakaoAccount),
        firstNonBlank(stringValue(profile.get("nickname")), "카카오 사용자"));
  }

  /** 카카오가 유효성과 소유 확인을 모두 명시한 이메일만 계정 식별 후보로 사용한다. */
  private static String trustedEmail(Map<String, Object> kakaoAccount) {
    if (!Boolean.TRUE.equals(kakaoAccount.get("is_email_valid"))
        || !Boolean.TRUE.equals(kakaoAccount.get("is_email_verified"))) {
      return null;
    }
    String email = stringValue(kakaoAccount.get("email"));
    return email.isBlank() ? null : email;
  }

  private static Map<String, Object> mapValue(Object value) {
    if (value instanceof Map<?, ?> map) {
      return map.entrySet().stream()
          .filter(entry -> entry.getKey() != null)
          .collect(
              java.util.stream.Collectors.toMap(
                  entry -> entry.getKey().toString(), Map.Entry::getValue));
    }
    return Map.of();
  }

  private static String stringValue(Object value) {
    return value == null ? "" : value.toString().trim();
  }

  private static String firstNonBlank(String first, String fallback) {
    return first == null || first.isBlank() ? fallback : first;
  }
}
