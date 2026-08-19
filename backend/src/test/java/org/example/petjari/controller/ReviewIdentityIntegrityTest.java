package org.example.petjari.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.web.WebSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;

@SpringBootTest
class ReviewIdentityIntegrityTest {

  @Autowired private ReviewApiController reviewApiController;
  @Autowired private UserRepository userRepository;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @DisplayName("정본 memberId가 없는 과거 세션은 후기를 쓰거나 합성 사용자를 만들 수 없다")
  void missingPersistedMemberIdCannotCreateSyntheticUser() {
    String forgedEmail = "synthetic-review@example.com";
    MockHttpServletRequest request = new MockHttpServletRequest();
    request
        .getSession()
        .setAttribute(
            WebSupport.LOGIN_USER_KEY, new UserSession(forgedEmail, "합성 사용자 시도", List.of("USER")));
    SecurityContextHolder.clearContext();

    var response =
        reviewApiController.create(
            request, 1L, new ReviewApiController.ReviewRequest(5, 5, "memberId 없는 후기 작성 시도"));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(userRepository.existsById(forgedEmail)).isFalse();
  }
}
