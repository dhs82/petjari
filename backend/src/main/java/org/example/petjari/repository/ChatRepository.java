package org.example.petjari.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.mapper.ChatMapper;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class ChatRepository {

  private final ChatMapper mapper;

  public ChatRepository(ChatMapper mapper) {
    this.mapper = mapper;
  }

  public Optional<Long> findSellerUserId(long propertyId) {
    return mapper.findSellerUserId(propertyId).stream().findFirst();
  }

  public long openRoom(long propertyId, long buyerUserId, long sellerUserId) {
    Optional<Long> existing =
        mapper.findRoomId(propertyId, buyerUserId, sellerUserId).stream().findFirst();
    if (existing.isPresent()) {
      return existing.get();
    }

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("propertyId", propertyId);
    params.put("buyerUserId", buyerUserId);
    params.put("sellerUserId", sellerUserId);
    mapper.openRoom(params);
    return generatedId(params);
  }

  public Optional<Map<String, Object>> findRoomParticipants(long roomId) {
    return mapper.findRoomParticipants(roomId).stream().map(RowMap::lowercaseKeys).findFirst();
  }

  public List<Map<String, Object>> myRooms(long userId) {
    return mapper.myRooms(userId).stream().map(RowMap::lowercaseKeys).toList();
  }

  public Optional<Map<String, Object>> roomHeader(long roomId, long userId) {
    return mapper.roomHeader(roomId, userId).stream().map(RowMap::lowercaseKeys).findFirst();
  }

  /** 사용자 표시 이름(알림 제목용). 없으면 '상대방'. */
  public String findUserName(long userId) {
    return mapper.findUserName(userId).stream().findFirst().orElse("상대방");
  }

  public Optional<Map<String, Object>> findMessage(long messageId) {
    return mapper.findMessage(messageId).stream().map(RowMap::lowercaseKeys).findFirst();
  }

  public List<Map<String, Object>> messages(long roomId, long sinceId) {
    return mapper.messages(roomId, sinceId).stream().map(RowMap::lowercaseKeys).toList();
  }

  public long insertMessage(long roomId, long senderUserId, String content) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("roomId", roomId);
    params.put("senderUserId", senderUserId);
    params.put("content", content);
    mapper.insertMessage(params);
    mapper.touchRoomLastMessageAt(roomId);
    return generatedId(params);
  }

  public void markRead(long roomId, long readerUserId) {
    mapper.markRead(roomId, readerUserId);
  }

  /** 거래 완료 표시(최초 1회만 — 이미 완료면 유지). */
  public boolean markCompleted(long roomId) {
    return mapper.markCompleted(roomId) > 0;
  }

  /** 거래가 완료 표시되었는지. */
  public boolean isCompleted(long roomId) {
    return mapper.countCompleted(roomId) > 0;
  }

  /** 이 당사자(buyer 여부)의 후기 작성권을 원자적으로 선점한다. 이미 작성했다면 false. */
  public boolean markReviewed(long roomId, boolean buyer) {
    return mapper.markReviewed(roomId, buyer) > 0;
  }

  public void adjustTemperature(long userId, double delta) {
    mapper.adjustTemperature(userId, delta);
  }

  private long generatedId(Map<String, Object> params) {
    Object id = params.get("id");
    if (id instanceof Number number) {
      return number.longValue();
    }
    throw new IllegalStateException("Generated id was not returned by MyBatis");
  }
}
