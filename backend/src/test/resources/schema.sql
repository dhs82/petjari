-- =========================================================
-- 테스트 전용 H2 스키마 (MODE=MySQL)
-- HOSPITAL_SYNC 잡이 건드리는 테이블만, 이식성 있는 타입으로 정의한다.
-- 운영 정본은 src/main/resources/db/migration (MySQL Flyway)이다.
--   - JSON  → CLOB (writer가 JSON 문자열을 setString으로 넣으므로 호환)
--   - BIGINT UNSIGNED → BIGINT
--   - DATETIME(6)     → TIMESTAMP(6)
-- BATCH_* 메타 테이블은 spring.batch.jdbc.initialize-schema=always 로 자동 생성된다.
-- =========================================================

CREATE TABLE IF NOT EXISTS users (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    email               VARCHAR(255) NOT NULL,
    identity_email_hash CHAR(64) NOT NULL,
    password_hash       VARCHAR(255) NOT NULL,
    name                VARCHAR(100) NOT NULL,
    phone               VARCHAR(30) NULL,
    role                VARCHAR(20) NOT NULL DEFAULT 'USER',
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    manner_temperature  DECIMAL(3,1) NOT NULL DEFAULT 36.5,
    last_login_at       TIMESTAMP(6) NULL,
    password_changed_at TIMESTAMP(6) NULL,
    withdrawn_at        TIMESTAMP(6) NULL,
    created_at          TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at          TIMESTAMP(6) NULL,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_identity_email_hash UNIQUE (identity_email_hash)
);

CREATE TABLE IF NOT EXISTS social_accounts (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT NOT NULL,
    provider         VARCHAR(30) NOT NULL,
    provider_user_id VARCHAR(191) NOT NULL,
    email            VARCHAR(255) NULL,
    created_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_social_accounts_provider_user UNIQUE (provider, provider_user_id),
    CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS user_pet_profiles (
    user_id                BIGINT PRIMARY KEY,
    primary_pet_type       VARCHAR(20) NOT NULL,
    pet_size               VARCHAR(20) NOT NULL,
    pet_count              INT NOT NULL,
    has_mobility_needs     BOOLEAN NOT NULL DEFAULT FALSE,
    needs_quiet_home       BOOLEAN NOT NULL DEFAULT FALSE,
    needs_nearby_vet       BOOLEAN NOT NULL DEFAULT FALSE,
    needs_walking_space    BOOLEAN NOT NULL DEFAULT FALSE,
    note                   VARCHAR(500) NULL,
    created_at             TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at             TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_user_pet_profiles_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT chk_user_pet_profiles_count CHECK (pet_count BETWEEN 1 AND 20)
);

-- 중개사 프로필 — 마이그레이션의 base + V8(career_years/deal_count/rating). 받은제안 쿼리가 LEFT JOIN.
CREATE TABLE IF NOT EXISTS agent_profiles (
    id                       BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                  BIGINT NOT NULL,
    office_name              VARCHAR(150) NOT NULL,
    business_registration_no VARCHAR(50) NULL,
    realtor_license_no       VARCHAR(80) NULL,
    office_phone             VARCHAR(30) NULL,
    office_address           VARCHAR(500) NULL,
    career_years             INT NULL,
    deal_count               INT NULL,
    rating                   DECIMAL(2,1) NULL,
    verified                 BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at              TIMESTAMP(6) NULL,
    created_at               TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at               TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_agent_profiles_user_id UNIQUE (user_id),
    CONSTRAINT fk_agent_profiles_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS regions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    sido            VARCHAR(50) NOT NULL,
    sigungu         VARCHAR(80) NULL,
    eupmyeondong    VARCHAR(80) NULL,
    legal_dong_code VARCHAR(20) NULL,
    latitude        DECIMAL(10,7) NULL,
    longitude       DECIMAL(10,7) NULL,
    CONSTRAINT uk_regions_full UNIQUE (sido, sigungu, eupmyeondong),
    CONSTRAINT uk_regions_legal_dong_code UNIQUE (legal_dong_code)
);

CREATE TABLE IF NOT EXISTS properties (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    agent_user_id    BIGINT NOT NULL,
    region_id        BIGINT NOT NULL,
    building_pk      VARCHAR(30) NULL,
    title            VARCHAR(200) NOT NULL,
    description      CLOB NULL,
    property_type    VARCHAR(30) NOT NULL,
    trade_type       VARCHAR(30) NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    listing_type     VARCHAR(20) NOT NULL DEFAULT 'BY_AGENT',
    accepting_offers BOOLEAN NOT NULL DEFAULT FALSE,
    requested_conditions CLOB NULL,
    is_sold          BOOLEAN NOT NULL DEFAULT FALSE,
    address          VARCHAR(500) NOT NULL,
    address_detail   VARCHAR(200) NULL,
    latitude         DECIMAL(10,7) NULL,
    longitude        DECIMAL(10,7) NULL,
    deposit_amount   BIGINT NULL,
    monthly_rent     BIGINT NULL,
    sale_amount      BIGINT NULL,
    maintenance_fee  BIGINT NULL,
    area_m2          DECIMAL(8,2) NULL,
    floor            INT NULL,
    total_floors     INT NULL,
    room_count       INT NULL,
    bathroom_count   INT NULL,
    available_from   DATE NULL,
    view_count       BIGINT NOT NULL DEFAULT 0,
    rejection_reason CLOB NULL,
    created_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at       TIMESTAMP(6) NULL,
    CONSTRAINT fk_properties_agent FOREIGN KEY (agent_user_id) REFERENCES users(id),
    CONSTRAINT fk_properties_region FOREIGN KEY (region_id) REFERENCES regions(id)
);

CREATE TABLE IF NOT EXISTS property_images (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    property_id BIGINT NOT NULL,
    image_url   CLOB NOT NULL,
    image_type  VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    sort_order  INT NOT NULL DEFAULT 0,
    is_aspect_distorted BOOLEAN NULL DEFAULT NULL,
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_property_images_property FOREIGN KEY (property_id) REFERENCES properties(id)
);

CREATE TABLE IF NOT EXISTS property_pet_policies (
    property_id              BIGINT PRIMARY KEY,
    pet_allowed              BOOLEAN NULL,
    allowed_pet_types        VARCHAR(100) NULL,
    max_pet_size             VARCHAR(20) NULL,
    max_pet_count            INT NULL,
    extra_deposit            BIGINT NULL,
    has_elevator             BOOLEAN NULL,
    has_safety_gate          BOOLEAN NULL,
    has_non_slip_floor       BOOLEAN NULL,
    has_balcony_safety       BOOLEAN NULL,
    has_pet_wash_station     BOOLEAN NULL,
    has_soundproofing        BOOLEAN NULL,
    note                     CLOB NULL,
    created_at               TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at               TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_property_pet_policies_property FOREIGN KEY (property_id) REFERENCES properties(id)
);

CREATE TABLE IF NOT EXISTS reviews (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    property_id          BIGINT NOT NULL,
    user_id              BIGINT NOT NULL,
    rating               INT NOT NULL,
    pet_living_rating INT NULL,
    content              CLOB NOT NULL,
    created_at           TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at           TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at           TIMESTAMP(6) NULL,
    CONSTRAINT fk_reviews_property FOREIGN KEY (property_id) REFERENCES properties(id),
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT uk_reviews_property_user UNIQUE (property_id, user_id)
);

CREATE TABLE IF NOT EXISTS property_favorites (
    user_id     BIGINT NOT NULL,
    property_id BIGINT NOT NULL,
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, property_id),
    CONSTRAINT fk_property_favorites_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_property_favorites_property FOREIGN KEY (property_id) REFERENCES properties(id)
);

CREATE TABLE IF NOT EXISTS property_view_histories (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    property_id BIGINT NOT NULL,
    viewed_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_property_view_histories_user_property UNIQUE (user_id, property_id),
    CONSTRAINT fk_property_view_histories_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_property_view_histories_property FOREIGN KEY (property_id) REFERENCES properties(id)
);

CREATE TABLE IF NOT EXISTS property_offers (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    property_id         BIGINT NOT NULL,
    agent_user_id       BIGINT NOT NULL,
    offer_amount        BIGINT NOT NULL,
    monthly_rent        BIGINT NULL,
    brokerage_fee_rate  DECIMAL(4,2) NULL,
    pet_policy_visit VARCHAR(20) NOT NULL DEFAULT 'NEGOTIABLE',
    message             CLOB NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at          TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_property_offers_property_agent UNIQUE (property_id, agent_user_id),
    CONSTRAINT fk_property_offers_property FOREIGN KEY (property_id) REFERENCES properties(id),
    CONSTRAINT fk_property_offers_agent FOREIGN KEY (agent_user_id) REFERENCES users(id),
    CONSTRAINT chk_property_offers_amount CHECK (offer_amount >= 0),
    CONSTRAINT chk_property_offers_fee CHECK (brokerage_fee_rate IS NULL OR brokerage_fee_rate >= 0)
);

-- 매물 옵션(가전/가구) — 마이그레이션 V12. ENUM은 H2 호환 위해 VARCHAR로.
CREATE TABLE IF NOT EXISTS property_options (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    property_id BIGINT NOT NULL,
    option_type VARCHAR(20) NOT NULL,
    source      VARCHAR(20) NOT NULL DEFAULT 'USER_MANUAL',
    confidence  DECIMAL(4,3) NULL,
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_property_options UNIQUE (property_id, option_type),
    CONSTRAINT fk_property_options_property FOREIGN KEY (property_id) REFERENCES properties(id),
    CONSTRAINT chk_property_options_confidence CHECK (confidence IS NULL OR (confidence >= 0 AND confidence <= 1))
);

-- 채팅(마이그레이션 V14)
CREATE TABLE IF NOT EXISTS chat_rooms (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    property_id     BIGINT NOT NULL,
    buyer_user_id   BIGINT NOT NULL,
    seller_user_id  BIGINT NOT NULL,
    last_message_at TIMESTAMP(6) NULL,
    completed_at       TIMESTAMP(6) NULL,
    buyer_reviewed_at  TIMESTAMP(6) NULL,
    seller_reviewed_at TIMESTAMP(6) NULL,
    created_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_chat_rooms UNIQUE (property_id, buyer_user_id, seller_user_id),
    CONSTRAINT fk_chat_rooms_property FOREIGN KEY (property_id) REFERENCES properties(id),
    CONSTRAINT fk_chat_rooms_buyer FOREIGN KEY (buyer_user_id) REFERENCES users(id),
    CONSTRAINT fk_chat_rooms_seller FOREIGN KEY (seller_user_id) REFERENCES users(id),
    CONSTRAINT chk_chat_rooms_distinct CHECK (buyer_user_id <> seller_user_id)
);

CREATE TABLE IF NOT EXISTS chat_messages (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_room_id   BIGINT NOT NULL,
    sender_user_id BIGINT NOT NULL,
    content        CLOB NOT NULL,
    read_at        TIMESTAMP(6) NULL,
    created_at     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_chat_messages_room FOREIGN KEY (chat_room_id) REFERENCES chat_rooms(id),
    CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    type       VARCHAR(40) NOT NULL,
    title      VARCHAR(200) NOT NULL,
    body       VARCHAR(500) NULL,
    link       VARCHAR(300) NULL,
    read_at    TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS notices (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    title      VARCHAR(200) NOT NULL,
    content    CLOB NOT NULL,
    category   VARCHAR(20) NOT NULL DEFAULT '자유',
    views      INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at TIMESTAMP(6) NULL
);

CREATE TABLE IF NOT EXISTS reports (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    reporter_user_id BIGINT NOT NULL,
    property_id      BIGINT NULL,
    review_id        BIGINT NULL,
    report_type      VARCHAR(80) NOT NULL,
    reason           CLOB NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'RECEIVED',
    handled_by       BIGINT NULL,
    handled_at       TIMESTAMP(6) NULL,
    result_message   CLOB NULL,
    created_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_user_id) REFERENCES users(id),
    CONSTRAINT fk_reports_property FOREIGN KEY (property_id) REFERENCES properties(id),
    CONSTRAINT fk_reports_review FOREIGN KEY (review_id) REFERENCES reviews(id),
    CONSTRAINT fk_reports_handled_by FOREIGN KEY (handled_by) REFERENCES users(id)
);

-- ETL 컨트롤 (현업 재설계: docs/database/petjari-batch-ingestion-schema.sql)
CREATE TABLE IF NOT EXISTS sync_jobs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_name        VARCHAR(100) NOT NULL,
    source          VARCHAR(40)  NOT NULL,
    job_params      CLOB         NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'RUNNING',
    started_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at     TIMESTAMP(6) NULL,
    fetched_count   BIGINT       NOT NULL DEFAULT 0,
    upserted_count  BIGINT       NOT NULL DEFAULT 0,
    skipped_count   BIGINT       NOT NULL DEFAULT 0,
    failed_count    BIGINT       NOT NULL DEFAULT 0,
    last_cursor     VARCHAR(500) NULL,
    error_message   CLOB         NULL
);

CREATE TABLE IF NOT EXISTS sync_dead_letters (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id          BIGINT       NULL,
    source          VARCHAR(40)  NOT NULL,
    natural_key     VARCHAR(200) NULL,
    stage           VARCHAR(20)  NOT NULL,
    payload         CLOB         NULL,
    error_message   CLOB         NULL,
    created_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at     TIMESTAMP(6) NULL
);

-- 통합 시설 테이블. 펫 점수 전용 종류와 일반 지역정보 종류를 명확히 구분한다.
CREATE TABLE IF NOT EXISTS facilities (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    facility_type VARCHAR(20)  NOT NULL,
    external_id   VARCHAR(400) NOT NULL,
    name          VARCHAR(200) NOT NULL,
    address       VARCHAR(500) NULL,
    latitude      DECIMAL(10,7) NULL,
    longitude     DECIMAL(10,7) NULL,
    region_id     BIGINT       NULL,
    attributes    VARCHAR(2000) NULL,
    source        VARCHAR(40)  NOT NULL,
    content_hash  CHAR(64)     NULL,
    synced_at     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_facilities_natural UNIQUE (facility_type, external_id)
);

CREATE TABLE IF NOT EXISTS buildings (
    mgm_bldrgst_pk          VARCHAR(30) PRIMARY KEY,
    region_id               BIGINT NULL,
    sigungu_cd              VARCHAR(5) NULL,
    bjdong_cd               VARCHAR(5) NULL,
    bun                     VARCHAR(20) NULL,
    ji                      VARCHAR(20) NULL,
    address                 VARCHAR(500) NULL,
    road_address            VARCHAR(500) NULL,
    building_name           VARCHAR(200) NULL,
    main_purpose_name       VARCHAR(200) NULL,
    total_area_m2           DECIMAL(15,4) NULL,
    ground_floor_count      INT NULL,
    underground_floor_count INT NULL,
    elevator_count          INT NULL,
    use_approval_date       DATE NULL,
    source                  VARCHAR(40) NOT NULL DEFAULT 'MOLIT_BLD',
    content_hash            CHAR(64) NULL,
    synced_at               TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at              TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE TABLE IF NOT EXISTS transaction_deals (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    deal_type           VARCHAR(20)  NOT NULL,
    apt_name            VARCHAR(200) NOT NULL,
    sigungu_cd          VARCHAR(5)   NULL,
    umd_cd              VARCHAR(5)   NULL,
    umd_name            VARCHAR(80)  NULL,
    jibun               VARCHAR(20)  NULL,
    exclusive_area_m2   DECIMAL(8,2) NULL,
    floor               INT          NULL,
    build_year          INT          NULL,
    deal_amount         BIGINT       NULL,
    monthly_rent        BIGINT       NULL,
    deal_date           DATE         NULL,
    region_id           BIGINT       NULL,
    latitude            DECIMAL(10,7) NULL,
    longitude           DECIMAL(10,7) NULL,
    veterinary_score        DECIMAL(5,2) NULL,
    walking_parks_score     DECIMAL(5,2) NULL,
    daily_convenience_score DECIMAL(5,2) NULL,
    pet_services_score      DECIMAL(5,2) NULL,
    transit_score           DECIMAL(5,2) NULL,
    total_score             DECIMAL(5,2) NULL,
    grade                   VARCHAR(5)   NULL,
    source              VARCHAR(40)  NOT NULL DEFAULT 'MOLIT_RTMS',
    source_hash         CHAR(64)     NOT NULL,
    synced_at           TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_transaction_deals_hash UNIQUE (source_hash)
);

-- 펫 적합도 점수 (카테고리 객관 점수 + 기본 가중치 종합)
CREATE TABLE IF NOT EXISTS property_pet_fit_scores (
    property_id        BIGINT PRIMARY KEY,
    total_score        DECIMAL(5,2) NOT NULL,
    access_score               DECIMAL(5,2) NULL,
    pet_mobility_safety_score  DECIMAL(5,2) NULL,
    veterinary_score           DECIMAL(5,2) NULL,
    walking_parks_score        DECIMAL(5,2) NULL,
    daily_convenience_score    DECIMAL(5,2) NULL,
    pet_services_score         DECIMAL(5,2) NULL,
    transit_score      DECIMAL(5,2) NULL,
    grade              VARCHAR(5)   NOT NULL,
    calculation_detail CLOB         NULL,
    calculated_at      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_pas_property FOREIGN KEY (property_id) REFERENCES properties(id)
);

CREATE TABLE IF NOT EXISTS user_pet_fit_weights (
    user_id            BIGINT PRIMARY KEY,
    access_weight              INT NOT NULL DEFAULT 15,
    pet_mobility_safety_weight INT NOT NULL DEFAULT 20,
    veterinary_weight          INT NOT NULL DEFAULT 20,
    walking_parks_weight       INT NOT NULL DEFAULT 15,
    daily_convenience_weight   INT NOT NULL DEFAULT 10,
    pet_services_weight        INT NOT NULL DEFAULT 10,
    transit_weight             INT NOT NULL DEFAULT 10,
    updated_at         TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_uaw_user FOREIGN KEY (user_id) REFERENCES users(id)
);
