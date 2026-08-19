-- =========================================================
-- V16. 거래 완료 + 거래 후기(매너온도)
--  - 기존: 채팅에서 아무 때나 '매너 칭찬' 가능 → 거래 완료 후에만 후기로 온도 조정하도록 변경.
--  - 거래 완료(completed_at)는 두 당사자 중 누구나 표시. 이후 각자 1회 후기(buyer/seller_reviewed_at).
--  - 후기 답변(GREAT/GOOD/BAD)에 따라 상대 manner_temperature 가감.
-- =========================================================

SET NAMES utf8mb4;

ALTER TABLE chat_rooms
    ADD COLUMN completed_at       DATETIME(6) NULL AFTER last_message_at,
    ADD COLUMN buyer_reviewed_at  DATETIME(6) NULL AFTER completed_at,
    ADD COLUMN seller_reviewed_at DATETIME(6) NULL AFTER buyer_reviewed_at;
