package org.example.petjari.security.oauth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class OAuthLoginServiceTest {

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private JwtTokenProvider jwtTokenProvider;
  @InjectMocks private OAuthLoginService oauthLoginService;

  @Test
  void suspendedSocialAccountCannotLoginOrIssueToken() {
    KakaoOAuthUserProfile profile =
        new KakaoOAuthUserProfile("KAKAO", "123", "suspended@example.com", "정지 회원");
    User user = new User();
    user.setMemberId(42L);
    user.setEmail("suspended@example.com");
    user.setName("정지 회원");
    user.setRole("USER");
    user.setStatus("SUSPENDED");
    when(userRepository.findBySocialAccount("KAKAO", "123")).thenReturn(Optional.of(user));

    assertThatThrownBy(() -> oauthLoginService.login(profile))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("이용할 수 없는 계정입니다.");

    verify(userRepository, never()).linkSocialAccount(anyLong(), any());
    verify(userRepository, never()).touchLastLogin(any());
    verify(jwtTokenProvider, never()).issue(any());
  }

  @Test
  void softDeletedEmailCannotBeRecreatedByOAuth() {
    KakaoOAuthUserProfile profile =
        new KakaoOAuthUserProfile("KAKAO", "withdrawn-123", "withdrawn@example.com", "탈퇴 회원");
    when(userRepository.findBySocialAccount("KAKAO", "withdrawn-123")).thenReturn(Optional.empty());
    when(userRepository.existsById("withdrawn@example.com")).thenReturn(true);

    assertThatThrownBy(() -> oauthLoginService.login(profile))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("이용할 수 없는 계정입니다.");

    verify(userRepository, never()).save(any());
    verify(jwtTokenProvider, never()).issue(any());
  }

  @Test
  void verifiedEmailCollisionDoesNotAutoLinkAnExistingLocalAccount() {
    KakaoOAuthUserProfile profile =
        new KakaoOAuthUserProfile("KAKAO", "attacker-provider-id", "local@example.com", "카카오 회원");
    when(userRepository.findBySocialAccount("KAKAO", "attacker-provider-id"))
        .thenReturn(Optional.empty());
    when(userRepository.existsById("local@example.com")).thenReturn(true);

    assertThatThrownBy(() -> oauthLoginService.login(profile))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("이용할 수 없는 계정입니다.");

    verify(userRepository, never()).findById(any());
    verify(userRepository, never()).save(any());
    verify(userRepository, never()).linkSocialAccount(anyLong(), any());
    verify(jwtTokenProvider, never()).issue(any());
  }

  @Test
  void withdrawnSocialIdentityCannotBeRecreatedWhenProviderStopsReturningEmail() {
    KakaoOAuthUserProfile profile =
        new KakaoOAuthUserProfile("KAKAO", "withdrawn-identity", null, "탈퇴 회원");
    when(userRepository.findBySocialAccount("KAKAO", "withdrawn-identity"))
        .thenReturn(Optional.empty());
    when(userRepository.socialAccountExists("KAKAO", "withdrawn-identity")).thenReturn(true);

    assertThatThrownBy(() -> oauthLoginService.login(profile))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("이용할 수 없는 계정입니다.");

    verify(userRepository, never()).findById(any());
    verify(userRepository, never()).save(any());
    verify(userRepository, never()).linkSocialAccount(anyLong(), any());
    verify(jwtTokenProvider, never()).issue(any());
  }
}
