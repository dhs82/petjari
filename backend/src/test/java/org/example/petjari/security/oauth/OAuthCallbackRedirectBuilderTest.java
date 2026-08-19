package org.example.petjari.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.petjari.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;

class OAuthCallbackRedirectBuilderTest {

  @Test
  void buildFrontendSuccessRedirectWithJwtPayload() {
    OAuthCallbackRedirectBuilder builder =
        new OAuthCallbackRedirectBuilder("http://localhost:5173");
    JwtTokenProvider.IssuedToken token =
        new JwtTokenProvider.IssuedToken("jwt.token", "Bearer", 3600, null);

    String redirect = builder.success(token, "/properties/new");

    assertThat(redirect)
        .isEqualTo(
            "http://localhost:5173/oauth/callback#accessToken=jwt.token&tokenType=Bearer&expiresIn=3600&redirect=%2Fproperties%2Fnew")
        .doesNotContain("?accessToken=");
  }

  @Test
  void buildFrontendFailureRedirectWithoutQueryString() {
    OAuthCallbackRedirectBuilder builder =
        new OAuthCallbackRedirectBuilder("http://localhost:5173/");

    assertThat(builder.failure("로그인 요청 검증 실패"))
        .isEqualTo(
            "http://localhost:5173/oauth/callback#error=%EB%A1%9C%EA%B7%B8%EC%9D%B8+%EC%9A%94%EC%B2%AD+%EA%B2%80%EC%A6%9D+%EC%8B%A4%ED%8C%A8")
        .doesNotContain("?error=");
  }
}
