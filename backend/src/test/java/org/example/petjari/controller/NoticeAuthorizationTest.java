package org.example.petjari.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class NoticeAuthorizationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private NoticeApiController noticeApiController;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;

  @Test
  @DisplayName("SecurityConfig는 일반 회원의 공지 등록을 막고 관리자만 허용한다")
  void securityAllowsOnlyAdminToCreateNotice() throws Exception {
    User member = saveUser("notice-member@example.com", "USER");
    User admin = saveUser("notice-admin@example.com", "ADMIN");
    String body = "{\"title\":\"펫자리 안내\",\"content\":\"운영 공지\",\"category\":\"공지\"}";

    mockMvc
        .perform(
            post("/api/notices")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            post("/api/notices")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("보안 필터를 우회한 직접 호출도 컨트롤러에서 일반 회원을 거부한다")
  void controllerAlsoDefendsNoticeWrites() {
    User member = saveUser("notice-direct-member@example.com", "USER");
    MockHttpServletRequest request = new MockHttpServletRequest();
    request
        .getSession()
        .setAttribute(
            WebSupport.LOGIN_USER_KEY,
            new UserSession(member.getId(), member.getName(), List.of("USER")));
    SecurityContextHolder.clearContext();

    var response =
        noticeApiController.create(
            request, new NoticeApiController.NoticeRequest("권한 없는 공지", "등록 시도", "공지"));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  private User saveUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("공지 권한 테스트");
    user.setPhone("010-7777-8888");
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
