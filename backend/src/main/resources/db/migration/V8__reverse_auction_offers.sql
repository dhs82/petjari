-- =========================================================
-- V8. 역경매(헤이딜러식) — 개인이 올린 매물에 중개사가 제안 → 집주인이 선택
-- 정본: docs/architecture/erd-mysql.md (오퍼 도메인 추가)
-- =========================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 1. 매물: 등록 주체(집주인 직접/중개사) + 제안 수신 여부 + 요청 조건
-- ---------------------------------------------------------
ALTER TABLE properties
    ADD COLUMN listing_type ENUM('BY_AGENT','BY_OWNER') NOT NULL DEFAULT 'BY_AGENT' AFTER status,
    ADD COLUMN accepting_offers BOOLEAN NOT NULL DEFAULT FALSE AFTER listing_type,
    ADD COLUMN requested_conditions VARCHAR(500) NULL AFTER accepting_offers,
    ADD KEY idx_properties_accepting_offers (accepting_offers, status);

-- ---------------------------------------------------------
-- 2. 중개사 프로필: 받은제안 카드 표시용(경력/거래건수/평점)
-- ---------------------------------------------------------
ALTER TABLE agent_profiles
    ADD COLUMN career_years INT          NULL AFTER office_address,
    ADD COLUMN deal_count    INT          NULL AFTER career_years,
    ADD COLUMN rating        DECIMAL(2,1) NULL AFTER deal_count;

-- ---------------------------------------------------------
-- 3. 매물 제안(역경매 입찰)
--    금액 단위는 properties와 동일한 원(KRW). 한 매물에 중개사당 1건(갱신은 upsert).
-- ---------------------------------------------------------
CREATE TABLE property_offers (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    property_id         BIGINT UNSIGNED NOT NULL,
    agent_user_id       BIGINT UNSIGNED NOT NULL,
    offer_amount        BIGINT          NOT NULL,                    -- 제안 거래가(매매가/전세보증금, 원)
    monthly_rent        BIGINT          NULL,                        -- 월세 제안 시 월세액(원)
    brokerage_fee_rate  DECIMAL(4,2)    NULL,                        -- 중개보수율(%)
    pet_policy_visit ENUM('POSSIBLE','NEGOTIABLE','IMPOSSIBLE') NOT NULL DEFAULT 'NEGOTIABLE',
    message             TEXT            NULL,
    status              ENUM('PENDING','SELECTED','REJECTED','CLOSED') NOT NULL DEFAULT 'PENDING',
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_property_offers_property_agent (property_id, agent_user_id),
    KEY idx_property_offers_property (property_id, status),
    KEY idx_property_offers_agent (agent_user_id, status),
    CONSTRAINT fk_property_offers_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE,
    CONSTRAINT fk_property_offers_agent FOREIGN KEY (agent_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_property_offers_amount CHECK (offer_amount >= 0),
    CONSTRAINT chk_property_offers_fee CHECK (brokerage_fee_rate IS NULL OR brokerage_fee_rate >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
