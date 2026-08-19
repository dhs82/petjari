package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.ChatService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 당근마켓식 채팅 API(폴링). 매물 등록자 ↔ 문의 사용자 1:1. 로그인 필수, 당사자만 접근. */
@RestController
@RequestMapping("/api/chats")
@RequiredArgsConstructor
public class ChatApiController {

  private final ChatService chatService;
  private final UserRepository userRepository;

  /** 매물에 대해 등록자와의 채팅방 열기(없으면 생성). */
  @PostMapping
  public ResponseEntity<?> open(HttpServletRequest req, @RequestBody OpenRequest body) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    if (body == null || body.propertyId() == null) {
      return ResponseEntity.badRequest().body(Map.of("message", "매물을 선택해주세요."));
    }
    try {
      long roomId = chatService.openRoom(user.get().getMemberId(), body.propertyId());
      return ResponseEntity.ok(Map.of("roomId", roomId));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  /** 내 채팅방 목록. */
  @GetMapping
  public ResponseEntity<?> myRooms(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(chatService.myRooms(user.get().getMemberId()));
  }

  /** 채팅방 헤더(상대·매물·매너온도). */
  @GetMapping("/{roomId}")
  public ResponseEntity<?> header(HttpServletRequest req, @PathVariable long roomId) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    try {
      Map<String, Object> header = chatService.roomHeader(user.get().getMemberId(), roomId);
      return ResponseEntity.ok(merge(header, user.get().getMemberId()));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
    }
  }

  /** 메시지 조회(폴링). sinceId 이후만. me=내 user id(프론트가 내/상대 구분). */
  @GetMapping("/{roomId}/messages")
  public ResponseEntity<?> messages(
      HttpServletRequest req,
      @PathVariable long roomId,
      @RequestParam(required = false, defaultValue = "0") long sinceId) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    try {
      long me = user.get().getMemberId();
      List<Map<String, Object>> messages = chatService.messages(me, roomId, sinceId);
      return ResponseEntity.ok(Map.of("me", me, "messages", messages));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
    }
  }

  /** 메시지 전송. */
  @PostMapping("/{roomId}/messages")
  public ResponseEntity<?> send(
      HttpServletRequest req, @PathVariable long roomId, @RequestBody MessageRequest body) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    try {
      Map<String, Object> message =
          chatService.send(user.get().getMemberId(), roomId, body == null ? null : body.content());
      return ResponseEntity.ok(message);
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  /** 거래 완료 표시 — 당사자 누구나. */
  @PostMapping("/{roomId}/complete")
  public ResponseEntity<?> complete(HttpServletRequest req, @PathVariable long roomId) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    try {
      chatService.completeDeal(user.get().getMemberId(), roomId);
      return ResponseEntity.ok(Map.of("message", "거래 완료로 표시했어요. 거래 후기를 남겨주세요."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  /** 거래 후기 — 완료 후 답변에 따라 상대 매너온도 가감. */
  @PostMapping("/{roomId}/review")
  public ResponseEntity<?> review(
      HttpServletRequest req, @PathVariable long roomId, @RequestBody ReviewRequest body) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    try {
      chatService.reviewDeal(user.get().getMemberId(), roomId, body == null ? null : body.rating());
      return ResponseEntity.ok(Map.of("message", "거래 후기를 남겼어요. 매너온도에 반영됐습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  private Map<String, Object> merge(Map<String, Object> header, long me) {
    java.util.Map<String, Object> result = new java.util.LinkedHashMap<>(header);
    result.put("me", me);
    return result;
  }

  private Optional<User> currentUser(HttpServletRequest req) {
    UserSession session = WebSupport.currentUser(req);
    if (session == null) {
      return Optional.empty();
    }
    Optional<User> user = userRepository.findById(session.getId());
    if (user.isEmpty()) {
      WebSupport.logout(req);
    }
    return user;
  }

  private ResponseEntity<?> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "로그인이 필요합니다."));
  }

  /** 채팅방 열기 요청. */
  public record OpenRequest(Long propertyId) {}

  /** 메시지 전송 요청. */
  public record MessageRequest(String content) {}

  /** 거래 후기 요청(GREAT/GOOD/BAD). */
  public record ReviewRequest(String rating) {}
}
