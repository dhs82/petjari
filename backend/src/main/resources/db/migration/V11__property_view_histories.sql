-- =========================================================
-- V9. Recently viewed properties per user
-- =========================================================

SET NAMES utf8mb4;

CREATE TABLE property_view_histories (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id     BIGINT UNSIGNED NOT NULL,
    property_id BIGINT UNSIGNED NOT NULL,
    viewed_at   DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_property_view_histories_user_property (user_id, property_id),
    KEY idx_property_view_histories_user_viewed_at (user_id, viewed_at DESC, id DESC),
    KEY idx_property_view_histories_property (property_id),
    CONSTRAINT fk_property_view_histories_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_property_view_histories_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
