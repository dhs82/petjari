package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatMapper {

  List<Long> findSellerUserId(@Param("propertyId") long propertyId);

  List<Long> findRoomId(
      @Param("propertyId") long propertyId,
      @Param("buyerUserId") long buyerUserId,
      @Param("sellerUserId") long sellerUserId);

  int openRoom(Map<String, Object> params);

  List<Map<String, Object>> findRoomParticipants(@Param("roomId") long roomId);

  List<Map<String, Object>> myRooms(@Param("userId") long userId);

  List<Map<String, Object>> roomHeader(@Param("roomId") long roomId, @Param("userId") long userId);

  List<Map<String, Object>> findMessage(@Param("messageId") long messageId);

  List<Map<String, Object>> messages(@Param("roomId") long roomId, @Param("sinceId") long sinceId);

  int insertMessage(Map<String, Object> params);

  int touchRoomLastMessageAt(@Param("roomId") long roomId);

  int markRead(@Param("roomId") long roomId, @Param("readerUserId") long readerUserId);

  int adjustTemperature(@Param("userId") long userId, @Param("delta") double delta);

  List<String> findUserName(@Param("userId") long userId);

  int markCompleted(@Param("roomId") long roomId);

  int countCompleted(@Param("roomId") long roomId);

  int markReviewed(@Param("roomId") long roomId, @Param("buyer") boolean buyer);
}
