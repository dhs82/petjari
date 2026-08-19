package org.example.petjari.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.security.JwtTokenProvider;
import org.example.petjari.web.WebSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ReportAuthorizationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ReportApiController reportApiController;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;

  @Test
  @DisplayName("신고 목록은 비회원과 일반 회원에게 노출하지 않고 관리자만 조회한다")
  void reportListIsAdminOnly() throws Exception {
    User member = saveUser("report-list-member@example.com", "USER");
    User admin = saveUser("report-list-admin@example.com", "ADMIN");

    mockMvc.perform(get("/api/reports")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(member)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(admin)))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("보안 필터를 우회한 직접 호출도 일반 회원의 신고 목록 조회를 거부한다")
  void controllerAlsoDefendsReportList() {
    User member = saveUser("report-list-direct-member@example.com", "USER");
    MockHttpServletRequest request = new MockHttpServletRequest();
    request
        .getSession()
        .setAttribute(
            WebSupport.LOGIN_USER_KEY,
            new UserSession(member.getId(), member.getName(), List.of("USER")));
    SecurityContextHolder.clearContext();

    assertThat(reportApiController.list(request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  private User saveUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("신고 권한 테스트");
    user.setPhone("010-9999-8888");
    user.setRole(role);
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
