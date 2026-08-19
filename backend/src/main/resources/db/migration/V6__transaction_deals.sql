-- =========================================================
-- V6 — 국토부 실거래가(공공데이터) 적재 + 펫 적합도 검색 통합
-- 배치: RTMS API(LAWD_CD × DEAL_YMD) → transaction_deals UPSERT.
-- 좌표: 법정동 중심 근사(지오코딩 1회/동). 주변시설 점수는 그 좌표로 계산해 인라인 저장.
-- 매물 정책·안전 설비는 실거래가에 없어 점수 비움(주변시설 점수만).
-- =========================================================

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE transaction_deals (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    deal_type           VARCHAR(20)     NOT NULL COMMENT 'APT_TRADE | APT_RENT | RH_TRADE | RH_RENT',
    apt_name            VARCHAR(200)    NOT NULL,
    sigungu_cd          VARCHAR(5)      NULL,
    umd_cd              VARCHAR(5)      NULL,
    umd_name            VARCHAR(80)     NULL COMMENT '법정동명',
    jibun               VARCHAR(20)     NULL,
    exclusive_area_m2   DECIMAL(8,2)    NULL COMMENT '전용면적',
    floor               INT             NULL,
    build_year          INT             NULL,
    deal_amount         BIGINT          NULL COMMENT '거래/보증금 (원)',
    monthly_rent        BIGINT          NULL COMMENT '월세 (원, 전월세만)',
    deal_date           DATE            NULL,
    region_id           BIGINT UNSIGNED NULL,
    latitude            DECIMAL(10,7)   NULL COMMENT '법정동 중심 근사',
    longitude           DECIMAL(10,7)   NULL,
    -- 펫 생활 주변시설 점수(좌표 기반). 매물 정책 항목은 데이터 없음 → NULL.
    veterinary_score        DECIMAL(5,2) NULL,
    walking_parks_score     DECIMAL(5,2) NULL,
    daily_convenience_score DECIMAL(5,2) NULL,
    pet_services_score      DECIMAL(5,2) NULL,
    transit_score           DECIMAL(5,2) NULL,
    total_score             DECIMAL(5,2) NULL COMMENT '기본 가중치 주변시설 종합(목록 정렬용)',
    grade                   VARCHAR(5)   NULL,
    source              VARCHAR(40)     NOT NULL DEFAULT 'MOLIT_RTMS',
    source_hash         CHAR(64)        NOT NULL COMMENT '멱등 키 SHA-256(거래 식별 필드)',
    synced_at           DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_transaction_deals_hash (source_hash),
    KEY idx_transaction_deals_region (sigungu_cd, umd_cd),
    KEY idx_transaction_deals_location (latitude, longitude),
    KEY idx_transaction_deals_date (deal_date),
    KEY idx_transaction_deals_type (deal_type),
    CONSTRAINT fk_transaction_deals_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
