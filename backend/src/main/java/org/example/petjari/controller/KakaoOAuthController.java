package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.example.petjari.security.oauth.KakaoOAuthClient;
import org.example.petjari.security.oauth.KakaoOAuthUserProfile;
import org.example.petjari.security.oauth.OAuthCallbackRedirectBuilder;
import org.example.petjari.security.oauth.OAuthLoginService;
import org.example.petjari.security.oauth.OAuthLoginService.OAuthLoginResult;
import org.example.petjari.security.oauth.OAuthStateCodec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/oauth/kakao")
@RequiredArgsConstructor
public class KakaoOAuthController {

  private static final String STATE_COOKIE = "PETJARI_KAKAO_OAUTH_STATE";

  private final KakaoOAuthClient kakaoOAuthClient;
  private final OAuthLoginService oauthLoginService;
  private final OAuthCallbackRedirectBuilder redirectBuilder;

  @GetMapping("/authorize")
  public ResponseEntity<Void> authorize(
      HttpServletRequest request, @RequestParam(required = false) String redirect) {
    String state = OAuthStateCodec.issue(redirect);
    ResponseCookie cookie = stateCookie(request, state, Duration.ofMinutes(5));
    URI authorizationUri = kakaoOAuthClient.authorizationUri(state);
    return ResponseEntity.status(HttpStatus.FOUND)
        .header(HttpHeaders.LOCATION, authorizationUri.toString())
        .header(HttpHeaders.SET_COOKIE, cookie.toString())
        .build();
  }

  @GetMapping("/callback")
  public ResponseEntity<Void> callback(
      HttpServletRequest request,
      @RequestParam(required = false) String code,
      @RequestParam(required = false) String state,
      @RequestParam(required = false) String error,
      @RequestParam(required = false, name = "error_description") String errorDescription) {
    String redirectPath = OAuthStateCodec.redirectPath(state);
    String frontendRedirect;
    try {
      if (StringUtils.hasText(error)) {
        throw new IllegalArgumentException(
            StringUtils.hasText(errorDescription) ? errorDescription : error);
      }
      if (!StringUtils.hasText(code) || !isValidState(request, state)) {
        throw new IllegalArgumentException("카카오 로그인 요청 검증에 실패했습니다.");
      }

      KakaoOAuthUserProfile profile = kakaoOAuthClient.fetchUserProfile(code);
      OAuthLoginResult loginResult = oauthLoginService.login(profile);
      frontendRedirect = redirectBuilder.success(loginResult.token(), redirectPath);
    } catch (RuntimeException e) {
      frontendRedirect = redirectBuilder.failure(e.getMessage());
    }

    return ResponseEntity.status(HttpStatus.FOUND)
        .header(HttpHeaders.LOCATION, frontendRedirect)
        .header(HttpHeaders.SET_COOKIE, stateCookie(request, "", Duration.ZERO).toString())
        .build();
  }

  private boolean isValidState(HttpServletRequest request, String state) {
    if (!StringUtils.hasText(state) || request.getCookies() == null) {
      return false;
    }
    for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
      if (STATE_COOKIE.equals(cookie.getName())) {
        return state.equals(cookie.getValue());
      }
    }
    return false;
  }

  private ResponseCookie stateCookie(HttpServletRequest request, String value, Duration maxAge) {
    return ResponseCookie.from(STATE_COOKIE, value)
        .httpOnly(true)
        .secure(request.isSecure())
        .sameSite("Lax")
        .path(request.getContextPath() + "/api/auth/oauth/kakao")
        .maxAge(maxAge)
        .build();
  }
}
