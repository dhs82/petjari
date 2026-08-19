-- =========================================================
-- V12. 매물 옵션(가전/가구) — 등록 사진 YOLO 자동 인식 + 사용자 수동 체크
-- 냉장고/전자레인지/TV/침대/세탁기/에어컨. 반려동물 정책(property_pet_policies)과 별개 도메인.
-- 정본: docs/architecture/erd-mysql.md (옵션 도메인 추가)
-- =========================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 매물 옵션
--   한 매물에 옵션 종류당 1건(UNIQUE). source 로 AI 자동 인식/사용자 수동 구분.
--   confidence 는 AI 인식 신뢰도(0~1), 수동 입력이면 NULL.
-- ---------------------------------------------------------
CREATE TABLE property_options (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    property_id BIGINT UNSIGNED NOT NULL,
    option_type ENUM('REFRIGERATOR','MICROWAVE','TV','BED','WASHER','AIR_CONDITIONER') NOT NULL,
    source      ENUM('AI_DETECTED','USER_MANUAL') NOT NULL DEFAULT 'USER_MANUAL',
    confidence  DECIMAL(4,3) NULL,                                  -- AI 인식 신뢰도 0~1 (수동이면 NULL)
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_property_options (property_id, option_type),
    KEY idx_property_options_property (property_id),
    CONSTRAINT fk_property_options_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE,
    CONSTRAINT chk_property_options_confidence CHECK (confidence IS NULL OR (confidence >= 0 AND confidence <= 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
