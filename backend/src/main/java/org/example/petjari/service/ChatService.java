package org.example.petjari.service;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.repository.ChatRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 당근마켓식 채팅 + 매너온도. 권한(당사자 여부)은 여기서 검증한다. 전송 후 STOMP로 실시간 broadcast. */
@Service
@RequiredArgsConstructor
public class ChatService {

  /** 거래 후기 답변별 매너온도 가감폭. */
  private static final double REVIEW_GREAT = 0.5;

  private static final double REVIEW_GOOD = 0.2;
  private static final double REVIEW_BAD = -0.5;

  private final ChatRepository chatRepository;
  private final SimpMessagingTemplate messagingTemplate;
  private final NotificationService notificationService;

  /** 매물 등록자와의 채팅방을 열고(없으면 생성) id 반환. 본인 매물에는 채팅 불가. */
  @Transactional
  public long openRoom(long buyerUserId, long propertyId) {
    long sellerUserId =
        chatRepository
            .findSellerUserId(propertyId)
            .orElseThrow(() -> new IllegalArgumentException("매물을 찾을 수 없습니다."));
    if (sellerUserId == buyerUserId) {
      throw new IllegalArgumentException("본인이 올린 매물에는 채팅할 수 없습니다.");
    }
    return chatRepository.openRoom(propertyId, buyerUserId, sellerUserId);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> myRooms(long userId) {
    return chatRepository.myRooms(userId);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> roomHeader(long userId, long roomId) {
    return chatRepository
        .roomHeader(roomId, userId)
        .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
  }

  /** sinceId 이후 메시지 조회 + 상대 메시지 읽음 처리. 당사자만. */
  @Transactional
  public List<Map<String, Object>> messages(long userId, long roomId, long sinceId) {
    requireParticipant(roomId, userId);
    chatRepository.markRead(roomId, userId);
    return chatRepository.messages(roomId, sinceId);
  }

  /** 메시지 전송. 당사자만. 저장 후 STOMP /topic/chat.{roomId}로 broadcast하고, 수신자에게 알림을 push한 뒤 저장된 메시지를 반환. */
  @Transactional
  public Map<String, Object> send(long userId, long roomId, String content) {
    long[] participants = requireParticipant(roomId, userId);
    String text = content == null ? "" : content.trim();
    if (text.isEmpty()) {
      throw new IllegalArgumentException("메시지를 입력해주세요.");
    }
    if (text.length() > 2000) {
      text = text.substring(0, 2000);
    }
    long messageId = chatRepository.insertMessage(roomId, userId, text);
    Map<String, Object> message =
        chatRepository
            .findMessage(messageId)
            .orElseThrow(() -> new IllegalStateException("메시지 저장에 실패했습니다."));
    messagingTemplate.convertAndSend("/topic/chat." + roomId, message);
    long recipientUserId = participants[0] == userId ? participants[1] : participants[0];
    // 알림 제목은 보낸 사람 닉네임, 본문은 메시지 미리보기.
    String senderName = chatRepository.findUserName(userId);
    notificationService.notify(
        recipientUserId, "CHAT_MESSAGE", senderName, snippet(text), "/chats/" + roomId);
    return message;
  }

  /** 알림 본문용 짧은 미리보기(컬럼 길이 한도 내). */
  private static String snippet(String text) {
    return text.length() > 120 ? text.substring(0, 120) + "…" : text;
  }

  /** 거래 완료 표시. 당사자 누구나 1회. 상대에게 후기 요청 알림. */
  @Transactional
  public void completeDeal(long userId, long roomId) {
    long[] participants = requireParticipant(roomId, userId);
    if (!chatRepository.markCompleted(roomId)) {
      return;
    }
    long otherUserId = participants[0] == userId ? participants[1] : participants[0];
    notificationService.notify(
        otherUserId,
        "DEAL_COMPLETED",
        "거래 완료",
        "거래가 완료됐어요. 채팅에서 거래 후기를 남겨주세요.",
        "/chats/" + roomId);
  }

  /** 거래 후기 — 거래 완료 후, 당사자별 1회. 답변(GREAT/GOOD/BAD)에 따라 상대 매너온도 가감. */
  @Transactional
  public void reviewDeal(long userId, long roomId, String rating) {
    long[] participants = requireParticipant(roomId, userId);
    if (!chatRepository.isCompleted(roomId)) {
      throw new IllegalArgumentException("거래 완료 후에 후기를 남길 수 있어요.");
    }
    boolean buyer = participants[0] == userId;
    double delta =
        switch (rating == null ? "" : rating) {
          case "GREAT" -> REVIEW_GREAT;
          case "GOOD" -> REVIEW_GOOD;
          case "BAD" -> REVIEW_BAD;
          default -> throw new IllegalArgumentException("거래 후기를 선택해주세요.");
        };
    if (!chatRepository.markReviewed(roomId, buyer)) {
      throw new IllegalArgumentException("이미 거래 후기를 남겼어요.");
    }
    long otherUserId = buyer ? participants[1] : participants[0];
    chatRepository.adjustTemperature(otherUserId, delta);
  }

  /** 당사자 검증 후 [buyer, seller] 반환. */
  private long[] requireParticipant(long roomId, long userId) {
    Map<String, Object> participants =
        chatRepository
            .findRoomParticipants(roomId)
            .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
    long buyer = ((Number) participants.get("buyer_user_id")).longValue();
    long seller = ((Number) participants.get("seller_user_id")).longValue();
    if (userId != buyer && userId != seller) {
      throw new IllegalArgumentException("참여 중인 채팅방이 아닙니다.");
    }
    return new long[] {buyer, seller};
  }
}
