package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.Review;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class ReviewAuthorizationIntegrationTest {

  @Autowired private ReviewService reviewService;
  @Autowired private ChatService chatService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("매물 후기는 완료된 채팅의 구매자만 매물별 한 번 작성한다")
  void completedBuyerCanReviewOnlyOnce() {
    User seller = createUser("review-auth-seller@example.com", "AGENT");
    User buyer = createUser("review-auth-buyer@example.com", "USER");
    User stranger = createUser("review-auth-stranger@example.com", "USER");
    long propertyId = propertyService.create(seller.getMemberId(), listing(), "BY_AGENT", null);
    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);

    assertThatThrownBy(() -> reviewService.create(propertyId, buyer.getMemberId(), 5, 5, "완료 전 후기"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("거래가 완료된 채팅의 구매자만 매물 후기를 작성할 수 있습니다.");
    assertThatThrownBy(
            () -> reviewService.create(propertyId, stranger.getMemberId(), 5, 5, "당사자 아닌 후기"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("거래가 완료된 채팅의 구매자만 매물 후기를 작성할 수 있습니다.");

    chatService.completeDeal(buyer.getMemberId(), roomId);
    Review created = reviewService.create(propertyId, buyer.getMemberId(), 5, 4, "반려생활에 만족했어요.");

    assertThat(created.propertyId()).isEqualTo(propertyId);
    assertThat(created.authorName()).isNotEqualTo(buyer.getName());
    assertThatThrownBy(() -> reviewService.create(propertyId, buyer.getMemberId(), 4, 4, "두 번째 후기"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("이미 이 매물의 후기를 작성했습니다.");
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("후기 권한 " + role);
    user.setPhone("010-0000-0000");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request listing() {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection(
            "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
        "후기 권한 테스트 매물",
        "완료된 채팅의 구매자만 후기를 작성합니다.",
        "OFFICETEL",
        "MONTHLY_RENT",
        false,
        "11 Review Test Road",
        "Unit 201",
        37.5842,
        126.9681,
        10000000L,
        650000L,
        null,
        70000L,
        28.5,
        3,
        5,
        1,
        1,
        "2026-07-01",
        List.of(
            new PropertyForm.ImageInput(
                "https://example.com/review-authorization.jpg", "GENERAL", 0)),
        new PropertyForm.PetPolicyInput(
            true,
            List.of("DOG", "CAT"),
            "ANY",
            2,
            0L,
            true,
            true,
            true,
            true,
            false,
            true,
            "후기 권한 테스트"));
  }
}
