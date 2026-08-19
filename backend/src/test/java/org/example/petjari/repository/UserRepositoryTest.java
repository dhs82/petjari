package org.example.petjari.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.example.petjari.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
class UserRepositoryTest {

  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  @Test
  @DisplayName("회원가입용 사용자를 users 테이블에 저장하고 상태를 유지한다")
  void savesUserInUsersTable() {
    String email = "signup-user@example.com";

    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("회원가입 테스트");
    user.setPhone("010-0000-0000");
    user.setRole("AGENT");
    user.setStatus("ACTIVE");

    userRepository.save(user);

    Optional<User> savedUser = userRepository.findById(email);
    assertThat(savedUser).isPresent();
    assertThat(savedUser.get().getId()).isEqualTo(email);
    assertThat(savedUser.get().getName()).isEqualTo("회원가입 테스트");
    assertThat(savedUser.get().getPhone()).isEqualTo("010-0000-0000");
    assertThat(savedUser.get().getRole()).isEqualTo("AGENT");
    assertThat(savedUser.get().getStatus()).isEqualTo("ACTIVE");
  }
}
