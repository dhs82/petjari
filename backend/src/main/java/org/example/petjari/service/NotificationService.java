package org.example.petjari.service;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.repository.NotificationRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실시간 알림. 이벤트 발생 시 {@link #notify}로 저장 후 STOMP {@code /topic/notify.{userId}}로 push한다.
 *
 * <p>저장(영속화)은 미접속/재접속 동기화를 위해 항상 한다. push는 그 위에 얹는 실시간 전달.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

  /** 한 번에 내려주는 최근 알림 개수. */
  private static final int RECENT_LIMIT = 50;

  private final NotificationRepository notificationRepository;
  private final SimpMessagingTemplate messagingTemplate;

  /** 알림 1건 생성 + 실시간 push. 저장된 알림 페이로드를 반환. */
  @Transactional
  public Map<String, Object> notify(
      long userId, String type, String title, String body, String link) {
    long id = notificationRepository.insert(userId, type, title, body, link);
    Map<String, Object> payload =
        notificationRepository
            .findById(id)
            .orElseThrow(() -> new IllegalStateException("알림 저장에 실패했습니다."));
    messagingTemplate.convertAndSend("/topic/notify." + userId, payload);
    return payload;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> recent(long userId) {
    return notificationRepository.recent(userId, RECENT_LIMIT);
  }

  @Transactional(readOnly = true)
  public long unreadCount(long userId) {
    return notificationRepository.unreadCount(userId);
  }

  @Transactional
  public void markRead(long userId, long id) {
    notificationRepository.markRead(userId, id);
  }

  @Transactional
  public void markAllRead(long userId) {
    notificationRepository.markAllRead(userId);
  }
}
