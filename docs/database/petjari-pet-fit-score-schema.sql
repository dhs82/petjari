-- 펫자리 사용자별 펫 적합도 가중치.
-- property_pet_fit_scores의 일곱 객관 카테고리는 V1 기준선에 정의한다.

SET NAMES utf8mb4;

CREATE TABLE user_pet_fit_weights (
    user_id                       BIGINT UNSIGNED NOT NULL,
    access_weight                 TINYINT UNSIGNED NOT NULL DEFAULT 15,
    pet_mobility_safety_weight    TINYINT UNSIGNED NOT NULL DEFAULT 20,
    veterinary_weight             TINYINT UNSIGNED NOT NULL DEFAULT 20,
    walking_parks_weight          TINYINT UNSIGNED NOT NULL DEFAULT 15,
    daily_convenience_weight      TINYINT UNSIGNED NOT NULL DEFAULT 10,
    pet_services_weight           TINYINT UNSIGNED NOT NULL DEFAULT 10,
    transit_weight                TINYINT UNSIGNED NOT NULL DEFAULT 10,
    updated_at                    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_pet_fit_weights_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
