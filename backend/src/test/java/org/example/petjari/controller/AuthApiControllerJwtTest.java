package org.example.petjari.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.AccountDeletionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiControllerJwtTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private UserRepository userRepository;
  @Autowired private AccountDeletionService accountDeletionService;

  @Test
  @DisplayName("로그인 성공 시 JWT를 반환하고 Bearer 토큰으로 내 정보를 조회한다")
  void loginIssuesJwtAndMeReadsBearerToken() throws Exception {
    saveUser("jwt-user@example.com", "pass1234", "JWT 회원", "USER");

    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "email": "jwt-user@example.com",
                          "password": "pass1234"
                        }
                        """))
            .andExpect(status().isOk())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
            .andExpect(jsonPath("$.accessToken").isString())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").isNumber())
            .andExpect(jsonPath("$.user.id").value("jwt-user@example.com"))
            .andReturn();

    String accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
    assertThat(accessToken.split("\\.")).hasSize(3);

    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.authenticated").value(true))
        .andExpect(jsonPath("$.user.id").value("jwt-user@example.com"));
  }

  @Test
  @DisplayName("보호 API는 Bearer 토큰이 없으면 401을 반환한다")
  void protectedApiRejectsMissingBearerToken() throws Exception {
    mockMvc
        .perform(get("/api/me/recent-properties"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
  }

  @Test
  @DisplayName("회원가입 시 비밀번호가 약하면 Bean Validation이 400과 안내 메시지를 반환한다")
  void signupRejectsWeakPasswordWithValidationError() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "email": "weak-pass@example.com",
                      "password": "abc1234",
                      "name": "약한 비번",
                      "phone": "010-1234-5678",
                      "role": "USER"
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.message").value("비밀번호는 영문과 숫자를 조합해 8자 이상이어야 합니다."));
  }

  @Test
  @DisplayName("로그인 실패가 임계값에 도달하면 식별자 원문 노출 없이 일시 잠근다")
  void repeatedLoginFailuresAreTemporarilyThrottled() throws Exception {
    String request =
        """
        {"email":"throttle-unknown@example.com","password":"wrong1234"}
        """;

    for (int attempt = 0; attempt < 4; attempt++) {
      mockMvc
          .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(request))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 일치하지 않습니다."));
    }
    mockMvc
        .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(request))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, "300"))
        .andExpect(jsonPath("$.message").value("로그인 시도가 너무 많습니다. 잠시 후 다시 시도해주세요."));
    mockMvc
        .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(request))
        .andExpect(status().isTooManyRequests());
  }

  @Test
  @DisplayName("로그인 성공 시 누적 실패 횟수를 초기화한다")
  void successfulLoginResetsFailureCounter() throws Exception {
    saveUser("throttle-reset@example.com", "pass1234", "제한 초기화", "USER");
    String wrongRequest =
        """
        {"email":"throttle-reset@example.com","password":"wrong1234"}
        """;

    mockMvc
        .perform(
            post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrongRequest))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"throttle-reset@example.com","password":"pass1234"}
                    """))
        .andExpect(status().isOk());

    for (int attempt = 0; attempt < 4; attempt++) {
      mockMvc
          .perform(
              post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrongRequest))
          .andExpect(status().isUnauthorized());
    }
    mockMvc
        .perform(
            post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrongRequest))
        .andExpect(status().isTooManyRequests());
  }

  @Test
  @DisplayName("회원가입 시 휴대폰 번호 형식이 틀리면 Bean Validation이 400과 안내 메시지를 반환한다")
  void signupRejectsInvalidPhoneWithValidationError() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "email": "bad-phone@example.com",
                      "password": "pass1234",
                      "name": "잘못된 전화",
                      "phone": "12345",
                      "role": "USER"
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.message").value("올바른 휴대폰 번호를 입력해주세요. (예: 010-1234-5678)"));
  }

  @Test
  @DisplayName("공개 회원가입 요청으로 ADMIN 권한을 발급할 수 없다")
  void signupRejectsAdminRoleEscalation() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "email": "public-admin-attempt@example.com",
                      "password": "pass1234",
                      "name": "권한 상승 시도",
                      "phone": "010-9876-5432",
                      "role": "ADMIN"
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("공개 회원가입은 일반 회원(USER)만 가능합니다."));

    assertThat(userRepository.existsById("public-admin-attempt@example.com")).isFalse();
  }

  @Test
  @DisplayName("공개 회원가입으로 AGENT 권한을 발급할 수 없다")
  void signupRejectsAgentRoleEscalation() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "email": "public-agent-attempt@example.com",
                      "password": "pass1234",
                      "name": "중개사 권한 시도",
                      "phone": "010-8765-4321",
                      "role": "AGENT"
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("공개 회원가입은 일반 회원(USER)만 가능합니다."));

    assertThat(userRepository.existsById("public-agent-attempt@example.com")).isFalse();
  }

  @Test
  @DisplayName("정지된 계정은 비밀번호 로그인과 기존 JWT 사용을 모두 거부한다")
  void suspendedAccountCannotLoginOrReuseJwt() throws Exception {
    User user = saveUser("suspended-jwt@example.com", "pass1234", "정지 회원", "USER");
    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"email":"suspended-jwt@example.com","password":"pass1234"}
                        """))
            .andExpect(status().isOk())
            .andReturn();
    String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");

    user.setStatus("SUSPENDED");
    userRepository.update(user, false);

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"suspended-jwt@example.com","password":"pass1234"}
                    """))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            get("/api/me/recent-properties").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("검증된 전달 채널 없이 비밀번호를 조회·변경·응답하지 않는다")
  void passwordRecoveryIsHonestlyDisabledWithoutMutationOrSecret() throws Exception {
    User user = saveUser("recovery-disabled@example.com", "pass1234", "복구 회원", "USER");
    String passwordHash = user.getPasswordHash();

    mockMvc
        .perform(
            post("/api/auth/find-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "email":"recovery-disabled@example.com",
                      "name":"복구 회원",
                      "phone":"010-1111-2222"
                    }
                    """))
        .andExpect(status().isNotImplemented())
        .andExpect(jsonPath("$.message").value("안전한 비밀번호 복구 채널이 아직 제공되지 않습니다."))
        .andExpect(jsonPath("$.tempPassword").doesNotExist());
    mockMvc
        .perform(
            post("/api/auth/find-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"unknown@example.com\"}"))
        .andExpect(status().isNotImplemented())
        .andExpect(jsonPath("$.message").value("안전한 비밀번호 복구 채널이 아직 제공되지 않습니다."))
        .andExpect(jsonPath("$.tempPassword").doesNotExist());

    assertThat(userRepository.findById(user.getId()).orElseThrow().getPasswordHash())
        .isEqualTo(passwordHash);
  }

  @Test
  @DisplayName("탈퇴한 계정의 이메일은 UNIQUE 충돌 대신 명시적인 중복 409를 반환한다")
  void signupRejectsSoftDeletedEmailAsConflict() throws Exception {
    User withdrawn = saveUser("withdrawn-signup@example.com", "pass1234", "탈퇴 회원", "USER");
    accountDeletionService.withdraw(withdrawn.getMemberId());

    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "email":"withdrawn-signup@example.com",
                      "password":"pass5678",
                      "name":"재가입 시도",
                      "phone":"010-3333-4444",
                      "role":"USER"
                    }
                    """))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 사용 중인 이메일입니다."));
  }

  private User saveUser(String email, String password, String name, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(password));
    user.setName(name);
    user.setPhone("010-1111-2222");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }
}
