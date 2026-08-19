package org.example.petjari.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class MemberApiControllerTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;

  @Test
  @DisplayName("회원정보 수정 응답의 인증 사용자에도 memberId를 유지한다")
  void profileUpdatePreservesMemberIdInUserPayload() throws Exception {
    User user = saveUser("member-update@example.com");

    mockMvc
        .perform(
            put("/api/member")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "currentPassword":"",
                      "newPassword":"",
                      "name":"수정된 회원",
                      "phone":"010-1212-3434"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.memberId").value(user.getMemberId()))
        .andExpect(jsonPath("$.user.id").value(user.getId()))
        .andExpect(jsonPath("$.user.name").value("수정된 회원"));
  }

  @Test
  @DisplayName("회원정보 수정도 영문과 숫자를 포함한 8자 미만 비밀번호를 거부한다")
  void profileUpdateRejectsPasswordShorterThanEightCharacters() throws Exception {
    User user = saveUser("member-weak-password@example.com");

    mockMvc
        .perform(
            put("/api/member")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "currentPassword":"pass1234",
                      "newPassword":"abc1234",
                      "name":"회원 수정 테스트",
                      "phone":"010-1212-3434"
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("새 비밀번호는 영문과 숫자를 조합해 8자 이상이어야 합니다."));
  }

  private User saveUser(String email) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("회원 수정 테스트");
    user.setPhone("010-1111-2222");
    user.setRole("USER");
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private String token(User user) {
    UserSession session = new UserSession(user.getId(), user.getName(), List.of(user.getRole()));
    session.setMemberId(user.getMemberId());
    return jwtTokenProvider.issue(session).accessToken();
  }
}
