-- =========================================================
-- V14. 당근마켓식 채팅 + 매너온도
--  - 매물 올린 사람(seller=properties.agent_user_id) ↔ 관심 사용자(buyer) 1:1 채팅
--  - 매너온도(manner_temperature): 모든 사용자 평판(당근 36.5°C 시작). 매너 칭찬으로 상승.
--  - 실시간 인프라(WebSocket) 미도입 → 프론트는 폴링(GET messages?sinceId=)으로 갱신.
-- =========================================================

SET NAMES utf8mb4;

-- 매너온도 — 모든 사용자(일반/중개사) 공통. agent_profiles.rating(중개사 한정)과 별개.
ALTER TABLE users
    ADD COLUMN manner_temperature DECIMAL(3,1) NOT NULL DEFAULT 36.5 AFTER status;

-- 채팅방 — 매물 + 두 당사자(buyer, seller) 조합당 1개.
CREATE TABLE chat_rooms (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    property_id     BIGINT UNSIGNED NOT NULL,
    buyer_user_id   BIGINT UNSIGNED NOT NULL,   -- 문의한 사용자
    seller_user_id  BIGINT UNSIGNED NOT NULL,   -- 매물 올린 사람(판매자/중개사)
    last_message_at DATETIME(6)     NULL,
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_rooms (property_id, buyer_user_id, seller_user_id),
    KEY idx_chat_rooms_buyer (buyer_user_id),
    KEY idx_chat_rooms_seller (seller_user_id),
    CONSTRAINT fk_chat_rooms_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_rooms_buyer FOREIGN KEY (buyer_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_rooms_seller FOREIGN KEY (seller_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_chat_rooms_distinct CHECK (buyer_user_id <> seller_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 채팅 메시지.
CREATE TABLE chat_messages (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    chat_room_id   BIGINT UNSIGNED NOT NULL,
    sender_user_id BIGINT UNSIGNED NOT NULL,
    content        TEXT            NOT NULL,
    read_at        DATETIME(6)     NULL,
    created_at     DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_chat_messages_room (chat_room_id, id),
    CONSTRAINT fk_chat_messages_room FOREIGN KEY (chat_room_id) REFERENCES chat_rooms(id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
