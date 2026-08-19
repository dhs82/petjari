package org.example.petjari.security.oauth;

import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OAuthLoginService {

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenProvider jwtTokenProvider;

  public OAuthLoginResult login(KakaoOAuthUserProfile profile) {
    User user =
        userRepository
            .findBySocialAccount(profile.provider(), profile.providerUserId())
            .orElse(null);
    if (user == null
        && userRepository.socialAccountExists(profile.provider(), profile.providerUserId())) {
      // soft-delete된 사용자에 연결된 소셜 식별자는 이메일 제공 여부가 바뀌어도 새 계정으로 재연결하지 않는다.
      throw new IllegalStateException("이용할 수 없는 계정입니다.");
    }
    if (user == null) {
      user = findOrCreateUser(profile);
    }
    if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
      throw new IllegalStateException("이용할 수 없는 계정입니다.");
    }
    userRepository.linkSocialAccount(user.getMemberId(), profile);
    userRepository.touchLastLogin(user.getId());

    UserSession session = toSession(user);
    return new OAuthLoginResult(session, jwtTokenProvider.issue(session));
  }

  private User findOrCreateUser(KakaoOAuthUserProfile profile) {
    String email = resolveEmail(profile);
    if (userRepository.existsById(email)) {
      // 이메일 일치만으로 기존 로컬 계정에 provider identity를 자동 연결하면 계정 탈취가 가능하다.
      // 명시적 계정 연결 흐름을 제공하기 전까지 active/soft-delete 여부와 무관하게 generic 거부한다.
      throw new IllegalStateException("이용할 수 없는 계정입니다.");
    }

    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
    user.setName(profile.nickname());
    user.setPhone(null);
    user.setRole("USER");
    user.setStatus("ACTIVE");
    user.setRoles(Set.of("USER"));
    userRepository.save(user);
    return userRepository
        .findById(email)
        .orElseThrow(() -> new IllegalStateException("소셜 로그인 사용자를 생성하지 못했습니다."));
  }

  private String resolveEmail(KakaoOAuthUserProfile profile) {
    if (profile.email() != null && !profile.email().isBlank()) {
      return profile.email().trim();
    }
    return "kakao_" + profile.providerUserId() + "@oauth.petjari.local";
  }

  private UserSession toSession(User user) {
    UserSession session =
        new UserSession(user.getId(), user.getName(), user.getRoles().stream().toList());
    session.setMemberId(user.getMemberId());
    return session;
  }

  public record OAuthLoginResult(UserSession user, JwtTokenProvider.IssuedToken token) {}
}
