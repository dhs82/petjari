package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 채팅(개설·전송·조회·권한) + 매너온도(칭찬) 통합 검증. */
@SpringBootTest
class ChatServiceTest {

  @Autowired private ChatService chatService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private NotificationService notificationService;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("매물 문의자가 등록자와 채팅방을 열고(멱등) 메시지를 주고받는다")
  void openSendReceive() {
    User seller = createUser("chat-seller@example.com", "AGENT");
    User buyer = createUser("chat-buyer@example.com", "USER");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("채팅 매물"), "BY_AGENT", null);

    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);
    // 멱등 — 다시 열어도 같은 방
    assertThat(chatService.openRoom(buyer.getMemberId(), propertyId)).isEqualTo(roomId);

    chatService.send(buyer.getMemberId(), roomId, "안녕하세요, 방문 가능할까요?");
    chatService.send(seller.getMemberId(), roomId, "네 가능합니다.");

    List<Map<String, Object>> messages = chatService.messages(seller.getMemberId(), roomId, 0);
    assertThat(messages).hasSize(2);
    assertThat(messages.get(0).get("content")).isEqualTo("안녕하세요, 방문 가능할까요?");

    // 내 채팅방 목록 — 상대(seller) 정보 노출
    List<Map<String, Object>> rooms = chatService.myRooms(buyer.getMemberId());
    assertThat(rooms).hasSize(1);
    assertThat(rooms.get(0).get("other_name")).isEqualTo(seller.getName());
    assertThat(rooms.get(0).get("last_message")).isEqualTo("네 가능합니다.");
  }

  @Test
  @DisplayName("본인이 올린 매물에는 채팅방을 열 수 없다")
  void cannotChatOwnProperty() {
    User seller = createUser("chat-self@example.com", "AGENT");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("내 매물"), "BY_AGENT", null);

    assertThatThrownBy(() -> chatService.openRoom(seller.getMemberId(), propertyId))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("당사자가 아니면 메시지를 보낼 수 없다")
  void nonParticipantCannotSend() {
    User seller = createUser("chat-seller2@example.com", "AGENT");
    User buyer = createUser("chat-buyer2@example.com", "USER");
    User stranger = createUser("chat-stranger@example.com", "USER");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("매물2"), "BY_AGENT", null);
    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);

    assertThatThrownBy(() -> chatService.send(stranger.getMemberId(), roomId, "끼어들기"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("거래 완료 후 '좋았어요' 후기를 남기면 상대 매너온도가 36.5 → 36.7로 오른다")
  void reviewRaisesTemperature() {
    User seller = createUser("chat-seller3@example.com", "AGENT");
    User buyer = createUser("chat-buyer3@example.com", "USER");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("매물3"), "BY_AGENT", null);
    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);

    chatService.completeDeal(buyer.getMemberId(), roomId);
    chatService.reviewDeal(buyer.getMemberId(), roomId, "GOOD");

    assertThatThrownBy(() -> chatService.reviewDeal(buyer.getMemberId(), roomId, "GREAT"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("이미 거래 후기를 남겼어요.");

    Map<String, Object> room = chatService.myRooms(buyer.getMemberId()).get(0);
    assertThat(((Number) room.get("other_temperature")).doubleValue()).isEqualTo(36.7);
  }

  @Test
  @DisplayName("거래 완료 재요청은 상대에게 완료 알림을 중복 생성하지 않는다")
  void repeatedCompletionDoesNotDuplicateNotification() {
    User seller = createUser("chat-complete-seller@example.com", "AGENT");
    User buyer = createUser("chat-complete-buyer@example.com", "USER");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("완료 멱등 매물"), "BY_AGENT", null);
    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);

    chatService.completeDeal(buyer.getMemberId(), roomId);
    chatService.completeDeal(buyer.getMemberId(), roomId);

    assertThat(notificationService.recent(seller.getMemberId()))
        .filteredOn(notification -> "DEAL_COMPLETED".equals(notification.get("type")))
        .hasSize(1);
  }

  @Test
  @DisplayName("거래 완료 전에는 후기를 남길 수 없다")
  void cannotReviewBeforeComplete() {
    User seller = createUser("chat-seller4@example.com", "AGENT");
    User buyer = createUser("chat-buyer4@example.com", "USER");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("매물4"), "BY_AGENT", null);
    long roomId = chatService.openRoom(buyer.getMemberId(), propertyId);

    assertThatThrownBy(() -> chatService.reviewDeal(buyer.getMemberId(), roomId, "GREAT"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("공개 상태가 아닌 매물에는 새 채팅방을 열 수 없다")
  void cannotOpenRoomForUnpublishedProperty() {
    User seller = createUser("chat-hidden-seller@example.com", "AGENT");
    User buyer = createUser("chat-hidden-buyer@example.com", "USER");
    long propertyId =
        propertyService.create(seller.getMemberId(), listing("비공개 매물"), "BY_AGENT", null);
    propertyService.updateAdminStatus(
        propertyId, new AdminProperty.StatusUpdateRequest("REJECTED", "정책 증빙 부족"));

    assertThatThrownBy(() -> chatService.openRoom(buyer.getMemberId(), propertyId))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("매물을 찾을 수 없습니다.");
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("채팅 " + role);
    user.setPhone("010-0000-0000");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request listing(String title) {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection(
            "11", "Seoul", "11110", "Jongno-gu", "11110101", "Cheongun-dong"),
        title,
        "채팅 테스트 매물.",
        "OFFICETEL",
        "MONTHLY_RENT",
        false,
        "10 Chat Test Road",
        "Unit 101",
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
        List.of(new PropertyForm.ImageInput("https://example.com/chat-property.jpg", "GENERAL", 0)),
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
            "Ramp"));
  }
}
