-- =========================================================
-- 펫자리(PETJARI) 운영 DB 스키마
-- MySQL 8.0.16+ (CHECK constraint enforced)
-- 정본: docs/architecture/erd-mysql.md
-- 학습 가이드: docs/architecture/erd-design-guide.md
-- =========================================================
-- 신규 환경 적용:
--   1) 빈 petjari 데이터베이스와 전용 계정을 생성한다.
--   2) backend 애플리케이션을 실행해 Flyway가 이 디렉터리의 V*.sql을 순서대로 적용하게 한다.
-- docs/database 스냅샷은 검토·참조용이며 Flyway보다 먼저 수동 적용하지 않는다.
-- =========================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =========================================================
-- 1. 지역 마스터
-- =========================================================

CREATE TABLE regions (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sido            VARCHAR(50)     NOT NULL,
    sigungu         VARCHAR(80)     NULL,
    eupmyeondong    VARCHAR(80)     NULL,
    legal_dong_code VARCHAR(20)     NULL,
    latitude        DECIMAL(10,7)   NULL,
    longitude       DECIMAL(10,7)   NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_regions_full (sido, sigungu, eupmyeondong),
    UNIQUE KEY uk_regions_legal_dong_code (legal_dong_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 2. 회원
-- =========================================================

CREATE TABLE users (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    email               VARCHAR(255)    NOT NULL,
    password_hash       VARCHAR(255)    NOT NULL,
    name                VARCHAR(100)    NOT NULL,
    phone               VARCHAR(30)     NULL,
    role                ENUM('USER','AGENT','ADMIN') NOT NULL DEFAULT 'USER',
    status              ENUM('ACTIVE','SUSPENDED','WITHDRAWN') NOT NULL DEFAULT 'ACTIVE',
    last_login_at       DATETIME(6)     NULL,
    password_changed_at DATETIME(6)     NULL,
    withdrawn_at        DATETIME(6)     NULL,
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    deleted_at          DATETIME(6)     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    KEY idx_users_role (role),
    KEY idx_users_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 3. 가구 반려동물 프로필 (1:0..1)
-- =========================================================

CREATE TABLE user_pet_profiles (
    user_id                 BIGINT UNSIGNED NOT NULL,
    primary_pet_type        ENUM('DOG','CAT','BOTH','OTHER') NOT NULL,
    pet_size                ENUM('SMALL','MEDIUM','LARGE','MIXED') NOT NULL,
    pet_count               TINYINT UNSIGNED NOT NULL,
    has_mobility_needs      BOOLEAN NOT NULL DEFAULT FALSE,
    needs_quiet_home        BOOLEAN NOT NULL DEFAULT FALSE,
    needs_nearby_vet        BOOLEAN NOT NULL DEFAULT FALSE,
    needs_walking_space     BOOLEAN NOT NULL DEFAULT FALSE,
    note                    VARCHAR(500) NULL,
    created_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_pet_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_user_pet_profiles_count CHECK (pet_count BETWEEN 1 AND 20)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 4. 중개사 부가 정보 (1:0..1)
-- =========================================================

CREATE TABLE agent_profiles (
    id                          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id                     BIGINT UNSIGNED NOT NULL,
    office_name                 VARCHAR(150)    NOT NULL,
    business_registration_no    VARCHAR(50)     NULL,
    realtor_license_no          VARCHAR(80)     NULL,
    office_phone                VARCHAR(30)     NULL,
    office_address              VARCHAR(500)    NULL,
    verified                    BOOLEAN         NOT NULL DEFAULT FALSE,
    verified_at                 DATETIME(6)     NULL,
    created_at                  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at                  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_profiles_user_id (user_id),
    UNIQUE KEY uk_agent_profiles_business (business_registration_no),
    KEY idx_agent_profiles_verified (verified),
    CONSTRAINT fk_agent_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 5. 매물 본체
-- =========================================================

CREATE TABLE properties (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    agent_user_id       BIGINT UNSIGNED NOT NULL,
    region_id           BIGINT UNSIGNED NOT NULL,
    title               VARCHAR(200)    NOT NULL,
    description         TEXT            NULL,
    property_type       ENUM('APARTMENT','OFFICETEL','VILLA','HOUSE','ROOM','OTHER') NOT NULL,
    trade_type          ENUM('MONTHLY_RENT','JEONSE','SALE') NOT NULL,
    status              ENUM('PENDING','ACTIVE','REJECTED') NOT NULL DEFAULT 'ACTIVE',
    is_sold             BOOLEAN         NOT NULL DEFAULT FALSE,
    address             VARCHAR(500)    NOT NULL,
    address_detail      VARCHAR(200)    NULL,
    latitude            DECIMAL(10,7)   NULL,
    longitude           DECIMAL(10,7)   NULL,
    deposit_amount      BIGINT          NULL COMMENT '보증금(원, KRW)',
    monthly_rent        BIGINT          NULL COMMENT '월세(원, KRW)',
    sale_amount         BIGINT          NULL COMMENT '매매가(원, KRW)',
    maintenance_fee     BIGINT          NULL COMMENT '관리비(원, KRW)',
    area_m2             DECIMAL(8,2)    NULL,
    floor               INT             NULL,
    total_floors        INT             NULL,
    room_count          INT             NULL,
    bathroom_count      INT             NULL,
    available_from      DATE            NULL,
    view_count          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    rejection_reason    TEXT            NULL,
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    deleted_at          DATETIME(6)     NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_properties_agent FOREIGN KEY (agent_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_properties_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE RESTRICT,
    CONSTRAINT chk_properties_floor CHECK (floor IS NULL OR total_floors IS NULL OR floor <= total_floors),
    CONSTRAINT chk_properties_deposit CHECK (deposit_amount IS NULL OR deposit_amount >= 0),
    CONSTRAINT chk_properties_monthly_rent CHECK (monthly_rent IS NULL OR monthly_rent >= 0),
    CONSTRAINT chk_properties_sale_amount CHECK (sale_amount IS NULL OR sale_amount >= 0),
    CONSTRAINT chk_properties_area CHECK (area_m2 IS NULL OR area_m2 > 0),
    KEY idx_properties_status_region (status, region_id),
    KEY idx_properties_is_sold (is_sold, status),
    KEY idx_properties_trade_type (trade_type, status),
    KEY idx_properties_property_type (property_type, status),
    KEY idx_properties_price_monthly (deposit_amount, monthly_rent),
    KEY idx_properties_price_sale (sale_amount),
    KEY idx_properties_location (latitude, longitude),
    KEY idx_properties_agent (agent_user_id),
    KEY idx_properties_created_at (created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 6. 매물 이미지
-- =========================================================

CREATE TABLE property_images (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    property_id     BIGINT UNSIGNED NOT NULL,
    image_url       TEXT            NOT NULL,
    image_type      VARCHAR(50)     NOT NULL DEFAULT 'GENERAL',
    sort_order      INT             NOT NULL DEFAULT 0,
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_property_images_property (property_id, sort_order),
    CONSTRAINT fk_property_images_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 7. 매물 반려동물 입주 정책·생활 안전 설비 (1:1)
-- =========================================================

CREATE TABLE property_pet_policies (
    property_id                 BIGINT UNSIGNED NOT NULL,
    pet_allowed                 BOOLEAN         NULL COMMENT 'TRUE=허용, FALSE=불가, NULL=확인 필요',
    allowed_pet_types           VARCHAR(100)    NULL COMMENT 'DOG,CAT,OTHER 쉼표 구분 코드',
    max_pet_size                ENUM('SMALL','MEDIUM','LARGE','ANY') NULL,
    max_pet_count               TINYINT UNSIGNED NULL,
    extra_deposit               BIGINT          NULL COMMENT '반려동물 추가 보증금(원)',
    has_elevator                BOOLEAN         NULL,
    has_safety_gate             BOOLEAN         NULL,
    has_non_slip_floor          BOOLEAN         NULL,
    has_balcony_safety          BOOLEAN         NULL,
    has_pet_wash_station        BOOLEAN         NULL,
    has_soundproofing           BOOLEAN         NULL,
    note                        VARCHAR(500)    NULL,
    created_at                  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at                  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (property_id),
    CONSTRAINT fk_property_pet_policies_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE,
    CONSTRAINT chk_property_pet_policy_count CHECK (max_pet_count IS NULL OR max_pet_count BETWEEN 0 AND 20),
    CONSTRAINT chk_property_pet_policy_extra_deposit CHECK (extra_deposit IS NULL OR extra_deposit >= 0),
    CONSTRAINT chk_property_pet_policy_allowed CHECK (
        pet_allowed IS NULL OR pet_allowed = FALSE OR
        (allowed_pet_types IS NOT NULL AND max_pet_size IS NOT NULL AND max_pet_count >= 1)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 8. 펫 적합도 점수 (1:0..1)
-- =========================================================

CREATE TABLE property_pet_fit_scores (
    property_id                 BIGINT UNSIGNED NOT NULL,
    total_score                 DECIMAL(5,2)    NOT NULL,
    access_score                DECIMAL(5,2)    NULL,
    pet_mobility_safety_score   DECIMAL(5,2)    NULL,
    veterinary_score            DECIMAL(5,2)    NULL,
    walking_parks_score         DECIMAL(5,2)    NULL,
    daily_convenience_score     DECIMAL(5,2)    NULL,
    pet_services_score          DECIMAL(5,2)    NULL,
    transit_score               DECIMAL(5,2)    NULL,
    grade                       VARCHAR(5)      NOT NULL,
    calculation_detail          JSON            NULL,
    calculated_at               DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (property_id),
    CONSTRAINT fk_pas_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE,
    CONSTRAINT chk_pas_total CHECK (total_score BETWEEN 0 AND 100),
    KEY idx_pas_total (total_score DESC),
    KEY idx_pas_grade (grade)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 9. 관심 매물 (M:N, 복합 PK)
-- =========================================================

CREATE TABLE property_favorites (
    user_id         BIGINT UNSIGNED NOT NULL,
    property_id     BIGINT UNSIGNED NOT NULL,
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, property_id),
    KEY idx_property_favorites_property (property_id),
    CONSTRAINT fk_property_favorites_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_property_favorites_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 10. 후기
-- =========================================================

CREATE TABLE reviews (
    id                      BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT,
    property_id             BIGINT UNSIGNED  NOT NULL,
    user_id                 BIGINT UNSIGNED  NOT NULL,
    rating                  TINYINT UNSIGNED NOT NULL,
    pet_living_rating       TINYINT UNSIGNED NULL,
    content                 TEXT             NOT NULL,
    created_at              DATETIME(6)      NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6)      NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    deleted_at              DATETIME(6)      NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_reviews_property FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT chk_reviews_pet_living_rating CHECK (pet_living_rating IS NULL OR pet_living_rating BETWEEN 1 AND 5),
    KEY idx_reviews_property (property_id, created_at DESC),
    KEY idx_reviews_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 11. 신고 (대상: 매물 XOR 후기)
-- =========================================================

CREATE TABLE reports (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    reporter_user_id    BIGINT UNSIGNED NOT NULL,
    property_id         BIGINT UNSIGNED NULL,
    review_id           BIGINT UNSIGNED NULL,
    report_type         VARCHAR(80)     NOT NULL,
    reason              TEXT            NOT NULL,
    status              ENUM('RECEIVED','REVIEWING','RESOLVED','REJECTED') NOT NULL DEFAULT 'RECEIVED',
    handled_by          BIGINT UNSIGNED NULL,
    handled_at          DATETIME(6)     NULL,
    result_message      TEXT            NULL,
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_reports_property FOREIGN KEY (property_id) REFERENCES properties(id),
    CONSTRAINT fk_reports_review FOREIGN KEY (review_id) REFERENCES reviews(id),
    CONSTRAINT fk_reports_handled_by FOREIGN KEY (handled_by) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_reports_target CHECK ((property_id IS NULL) <> (review_id IS NULL)),
    KEY idx_reports_status (status, created_at DESC),
    KEY idx_reports_property (property_id),
    KEY idx_reports_review (review_id),
    KEY idx_reports_reporter (reporter_user_id, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 12. 관리자 감사 로그
-- =========================================================

CREATE TABLE admin_audit_logs (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    admin_user_id   BIGINT UNSIGNED NULL,
    action          ENUM('APPROVE_PROPERTY','REJECT_PROPERTY','DELETE_PROPERTY','SUSPEND_USER','RESOLVE_REPORT','REJECT_REPORT','OTHER') NOT NULL,
    target_table    VARCHAR(100)    NULL,
    target_id       BIGINT UNSIGNED NULL,
    before_value    JSON            NULL,
    after_value     JSON            NULL,
    ip_address      VARCHAR(45)     NULL,
    user_agent      TEXT            NULL,
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_aal_admin (admin_user_id, created_at DESC),
    KEY idx_aal_target (target_table, target_id),
    KEY idx_aal_action (action, created_at DESC),
    CONSTRAINT fk_aal_admin FOREIGN KEY (admin_user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;

-- PETJARI 신규 저장소의 핵심 도메인 기준선. 후속 외부 데이터·점수·운영 테이블은
-- 같은 디렉터리의 버전 마이그레이션에서 순서대로 확장한다.
