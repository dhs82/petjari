package org.example.petjari.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.example.petjari.model.UserSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-06-22T00:00:00Z"), ZoneOffset.UTC);

  @Test
  @DisplayName("JWT access token contains user id, name, roles, and expiry")
  void createsAndParsesToken() {
    JwtTokenProvider provider =
        new JwtTokenProvider("test-secret-value-that-is-long-enough", "petjari-test", 30, CLOCK);

    JwtTokenProvider.IssuedToken token =
        provider.issue(new UserSession("user@example.com", "홍길동", List.of("USER")));
    JwtTokenProvider.JwtUser parsed = provider.parse(token.accessToken());

    assertThat(token.tokenType()).isEqualTo("Bearer");
    assertThat(token.expiresIn()).isEqualTo(1800);
    assertThat(parsed.id()).isEqualTo("user@example.com");
    assertThat(parsed.name()).isEqualTo("홍길동");
    assertThat(parsed.roles()).containsExactly("USER");
  }

  @Test
  @DisplayName("JWT signature tampering is rejected")
  void rejectsTamperedToken() {
    JwtTokenProvider provider =
        new JwtTokenProvider("test-secret-value-that-is-long-enough", "petjari-test", 30, CLOCK);
    String token =
        provider.issue(new UserSession("user@example.com", "홍길동", List.of("USER"))).accessToken();
    String tampered = token.substring(0, token.length() - 2) + "xx";

    assertThatThrownBy(() -> provider.parse(tampered)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("JWT secret cannot fall back to an empty or short repository default")
  void rejectsMissingOrShortSecret() {
    assertThatThrownBy(() -> new JwtTokenProvider("", "petjari-test", 30, CLOCK))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least 24");
    assertThatThrownBy(() -> new JwtTokenProvider("short-secret", "petjari-test", 30, CLOCK))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least 24");
  }
}
