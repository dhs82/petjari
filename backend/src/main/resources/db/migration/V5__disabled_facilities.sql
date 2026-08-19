-- =========================================================
-- V5 — 기존 공공 생활정보: 장애인편의시설 (한국사회보장정보원 getDisConvFaclList)
-- 배치: 공공 API → disabled_facilities UPSERT (ETL 직적재, 병원과 동일 패턴)
-- 펫 적합도 점수에는 사용하지 않고 일반 생활정보 문맥으로만 보존한다.
-- =========================================================

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE disabled_facilities (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    wfclt_id        VARCHAR(60)     NOT NULL COMMENT '복지로 시설 ID (외부 자연키)',
    name            VARCHAR(200)    NOT NULL,
    facility_type   VARCHAR(150)    NULL COMMENT '시설유형 (faclTyCd 텍스트)',
    region_id       BIGINT UNSIGNED NULL,
    address         VARCHAR(500)    NULL,
    is_operating    BOOLEAN         NOT NULL DEFAULT TRUE COMMENT 'salStaDivCd=Y',
    latitude        DECIMAL(10,7)   NULL,
    longitude       DECIMAL(10,7)   NULL,
    source          VARCHAR(40)     NOT NULL DEFAULT 'WELFARE',
    content_hash    CHAR(64)        NULL,
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_disabled_facilities_wfclt (wfclt_id),
    KEY idx_disabled_facilities_region (region_id),
    KEY idx_disabled_facilities_type (facility_type),
    KEY idx_disabled_facilities_location (latitude, longitude),
    CONSTRAINT fk_disabled_facilities_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
