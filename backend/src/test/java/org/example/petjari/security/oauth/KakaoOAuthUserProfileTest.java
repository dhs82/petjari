package org.example.petjari.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class KakaoOAuthUserProfileTest {

  @Test
  void parseKakaoUserInfoAttributes() {
    Map<String, Object> attributes =
        Map.of(
            "id",
            12345L,
            "kakao_account",
            Map.of(
                "email",
                "user@example.com",
                "is_email_valid",
                true,
                "is_email_verified",
                true,
                "profile",
                Map.of("nickname", "카카오회원")));

    KakaoOAuthUserProfile profile = KakaoOAuthUserProfile.fromAttributes(attributes);

    assertThat(profile.provider()).isEqualTo("KAKAO");
    assertThat(profile.providerUserId()).isEqualTo("12345");
    assertThat(profile.email()).isEqualTo("user@example.com");
    assertThat(profile.nickname()).isEqualTo("카카오회원");
  }

  @Test
  void ignoresEmailUnlessKakaoMarksItValidAndVerified() {
    Map<String, Object> invalidAttributes =
        Map.of(
            "id",
            12345L,
            "kakao_account",
            Map.of(
                "email",
                "untrusted@example.com",
                "is_email_valid",
                true,
                "is_email_verified",
                false));
    Map<String, Object> missingFlagsAttributes =
        Map.of("id", 67890L, "kakao_account", Map.of("email", "untrusted@example.com"));

    assertThat(KakaoOAuthUserProfile.fromAttributes(invalidAttributes).email()).isNull();
    assertThat(KakaoOAuthUserProfile.fromAttributes(missingFlagsAttributes).email()).isNull();
  }
}
