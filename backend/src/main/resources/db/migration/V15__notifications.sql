-- =========================================================
-- V15. 실시간 알림(notification)
--  - 사용자별 알림 영속화. 이벤트 발생 시 저장 후 STOMP /topic/notify.{user_id}로 push.
--  - 영속화 이유: WebSocket은 휘발성 → 미접속/재접속 시 GET /api/notifications 로 동기화.
--  - 1차 트리거: 채팅 새 메시지(CHAT_MESSAGE). 이후 OFFER_RECEIVED 등 type 추가로 확장.
-- =========================================================

SET NAMES utf8mb4;

CREATE TABLE notifications (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id    BIGINT UNSIGNED NOT NULL,            -- 수신자
    type       VARCHAR(40)     NOT NULL,            -- CHAT_MESSAGE, OFFER_RECEIVED, ...
    title      VARCHAR(200)    NOT NULL,
    body       VARCHAR(500)    NULL,
    link       VARCHAR(300)    NULL,                -- 클릭 시 이동할 프론트 경로(예: /chats/12)
    read_at    DATETIME(6)     NULL,
    created_at DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_notifications_user (user_id, id),
    KEY idx_notifications_unread (user_id, read_at),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
