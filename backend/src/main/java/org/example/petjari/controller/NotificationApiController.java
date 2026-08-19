package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.NotificationService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 내 알림 조회·읽음 처리. 로그인 필수. 실시간 수신은 STOMP /topic/notify.{userId} 구독으로. */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationApiController {

  private final NotificationService notificationService;
  private final UserRepository userRepository;

  /** 내 최근 알림 + 안읽음 수. */
  @GetMapping
  public ResponseEntity<?> list(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    long me = user.get().getMemberId();
    return ResponseEntity.ok(
        Map.of(
            "me", me,
            "unreadCount", notificationService.unreadCount(me),
            "notifications", notificationService.recent(me)));
  }

  /** 안읽음 개수만(헤더 배지 폴백·초기 로드용). */
  @GetMapping("/unread-count")
  public ResponseEntity<?> unreadCount(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(
        Map.of("unreadCount", notificationService.unreadCount(user.get().getMemberId())));
  }

  /** 알림 1건 읽음 처리. */
  @PostMapping("/{id}/read")
  public ResponseEntity<?> markRead(HttpServletRequest req, @PathVariable long id) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    notificationService.markRead(user.get().getMemberId(), id);
    return ResponseEntity.ok(Map.of("message", "읽음 처리했습니다."));
  }

  /** 안읽음 알림 전체 읽음 처리. */
  @PostMapping("/read-all")
  public ResponseEntity<?> markAllRead(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    notificationService.markAllRead(user.get().getMemberId());
    return ResponseEntity.ok(Map.of("message", "모두 읽음 처리했습니다."));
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
}
