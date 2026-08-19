-- =========================================================
-- PETJARI 외부 데이터 배치 적재 스키마
-- MySQL 8.0.16+
-- 정본 설계: docs/architecture/external-data-batch-design.md
-- =========================================================
-- 방식: ETL → 운영 직적재 (방식 ①).
--   공공 API fetch → 메모리 변환 → 도메인 테이블 UPSERT.
--   원본은 운영 MySQL에 영구 모델링하지 않는다(레이크하우스 메달리온 미적용).
--   레이어: 서빙(도메인) + ETL컨트롤(sync_jobs/dead_letters) + 선택 staging 1개.
-- =========================================================
-- Flyway V1 핵심 스키마 다음에 적용한다. 별도 수동 스키마 파일과 중복 적용하지 않는다.
-- =========================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =========================================================
-- 0. regions 보강 — 행정표준코드(시군구/법정동) join 키
-- =========================================================

ALTER TABLE regions
    ADD COLUMN sido_cd    VARCHAR(2) NULL COMMENT '행정표준 시도코드'        AFTER eupmyeondong,
    ADD COLUMN sigungu_cd VARCHAR(5) NULL COMMENT '행정표준 시군구코드(5)'   AFTER sido_cd,
    ADD COLUMN bjdong_cd  VARCHAR(5) NULL COMMENT '행정표준 법정동코드(5)'   AFTER sigungu_cd,
    ADD KEY idx_regions_sigungu (sigungu_cd),
    ADD KEY idx_regions_bjdong (sigungu_cd, bjdong_cd);

-- =========================================================
-- 1. ETL 컨트롤 — sync_jobs (1 배치 실행 = 1 row)
-- =========================================================

CREATE TABLE sync_jobs (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    job_name        VARCHAR(100)    NOT NULL COMMENT 'HOSPITAL_SYNC | SCHOOL_SYNC | STORE_SYNC | BUS_SYNC | BUILDING_SYNC',
    source          VARCHAR(40)     NOT NULL COMMENT 'HIRA | EDU_SCHOOL | SBIZ_STORE | MOLIT_BUS | MOLIT_BLD',
    job_params      JSON            NULL COMMENT '시도코드/반경/페이지 등',
    status          ENUM('RUNNING','SUCCESS','FAILED','PARTIAL') NOT NULL DEFAULT 'RUNNING',
    started_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at     DATETIME(6)     NULL,
    fetched_count   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'API에서 받은 row',
    upserted_count  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '도메인 반영 row',
    skipped_count   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'content_hash 동일 → 스킵',
    failed_count    BIGINT UNSIGNED NOT NULL DEFAULT 0,
    last_cursor     VARCHAR(500)    NULL COMMENT '재개용 커서(마지막 페이지/PK)',
    error_message   TEXT            NULL,
    PRIMARY KEY (id),
    KEY idx_sync_jobs_name_started (job_name, started_at DESC),
    KEY idx_sync_jobs_status (status, started_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 2. ETL 컨트롤 — sync_dead_letters (실패 건 DLQ, 재시도/조사)
--    raw 17테이블 대신 "실패한 것만" 페이로드와 함께 남긴다.
-- =========================================================

CREATE TABLE sync_dead_letters (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    job_id          BIGINT UNSIGNED NULL,
    source          VARCHAR(40)     NOT NULL,
    natural_key     VARCHAR(200)    NULL COMMENT '실패 레코드 자연키(있으면)',
    stage           ENUM('FETCH','TRANSFORM','LOAD') NOT NULL,
    payload         JSON            NULL COMMENT '실패 시점 원본/중간 데이터',
    error_message   TEXT            NULL,
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at     DATETIME(6)     NULL COMMENT '재처리 완료 시각(NULL=미해결)',
    PRIMARY KEY (id),
    KEY idx_dlq_unresolved (resolved_at, created_at),
    KEY idx_dlq_source (source, created_at DESC),
    KEY idx_dlq_job (job_id),
    CONSTRAINT fk_dlq_job FOREIGN KEY (job_id) REFERENCES sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 3. (선택) staging_external_records — 단일 제네릭 임시 버퍼
--    fetch/load 시점 분리나 리플레이가 필요할 때만 사용.
--    처리 완료분은 삭제하거나 TTL(예: 7일)로 정리한다. 영구 이력 아님.
--    Spring Batch 메모리 청크 처리면 미사용.
-- =========================================================

CREATE TABLE staging_external_records (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    job_id          BIGINT UNSIGNED NULL,
    source          VARCHAR(40)     NOT NULL,
    natural_key     VARCHAR(200)    NULL,
    payload         JSON            NOT NULL COMMENT 'schema-on-read 원본 1건',
    fetched_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at    DATETIME(6)     NULL COMMENT '도메인 반영 시각(NULL=미처리)',
    PRIMARY KEY (id),
    KEY idx_staging_unprocessed (processed_at, fetched_at),
    KEY idx_staging_source (source),
    CONSTRAINT fk_staging_job FOREIGN KEY (job_id) REFERENCES sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 4. 서빙(도메인) — hospitals (심평원 병원정보)
--    배치가 INSERT ... ON DUPLICATE KEY UPDATE 로 직접 UPSERT.
-- =========================================================

CREATE TABLE hospitals (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ykiho               VARCHAR(400)    NOT NULL COMMENT '암호화 요양기호(외부 자연키)',
    name                VARCHAR(200)    NOT NULL,
    class_code          VARCHAR(2)      NULL,
    class_name          VARCHAR(100)    NULL COMMENT '종합병원/병원/의원 등',
    region_id           BIGINT UNSIGNED NULL,
    address             VARCHAR(500)    NULL,
    phone               VARCHAR(30)     NULL,
    latitude            DECIMAL(10,7)   NULL,
    longitude           DECIMAL(10,7)   NULL,
    -- 출처·멱등·증분
    source              VARCHAR(40)     NOT NULL DEFAULT 'HIRA',
    content_hash        CHAR(64)        NULL COMMENT '의미 필드 SHA-256(변경없으면 UPDATE 스킵)',
    synced_at           DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospitals_ykiho (ykiho),
    KEY idx_hospitals_region (region_id),
    KEY idx_hospitals_location (latitude, longitude),
    CONSTRAINT fk_hospitals_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 5. 서빙(도메인) — schools (교육부 전국초중등학교위치표준데이터)
-- =========================================================

CREATE TABLE schools (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    external_id     VARCHAR(40)     NOT NULL COMMENT '표준학교코드(외부 자연키)',
    name            VARCHAR(200)    NOT NULL,
    school_level    VARCHAR(20)     NULL COMMENT 'ELEMENTARY | MIDDLE | HIGH | SPECIAL | OTHER',
    region_id       BIGINT UNSIGNED NULL,
    address         VARCHAR(500)    NULL,
    latitude        DECIMAL(10,7)   NULL,
    longitude       DECIMAL(10,7)   NULL,
    source          VARCHAR(40)     NOT NULL DEFAULT 'EDU_SCHOOL',
    content_hash    CHAR(64)        NULL,
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_schools_external (external_id),
    KEY idx_schools_region (region_id),
    KEY idx_schools_location (latitude, longitude),
    CONSTRAINT fk_schools_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 6. 서빙(도메인) — convenience_stores (소상공인 상가정보 등)
-- =========================================================

CREATE TABLE convenience_stores (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    external_id     VARCHAR(60)     NOT NULL COMMENT '상가업소번호 등(외부 자연키)',
    name            VARCHAR(200)    NOT NULL,
    category        VARCHAR(30)     NULL COMMENT 'CONVENIENCE_STORE | MART | OTHER',
    brand           VARCHAR(100)    NULL,
    region_id       BIGINT UNSIGNED NULL,
    address         VARCHAR(500)    NULL,
    latitude        DECIMAL(10,7)   NULL,
    longitude       DECIMAL(10,7)   NULL,
    source          VARCHAR(40)     NOT NULL DEFAULT 'SBIZ_STORE',
    content_hash    CHAR(64)        NULL,
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_convenience_external (external_id),
    KEY idx_convenience_region (region_id),
    KEY idx_convenience_category (category),
    KEY idx_convenience_location (latitude, longitude),
    CONSTRAINT fk_convenience_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 7. 서빙(도메인) — bus_cities, bus_stations (국토부 버스정류소)
-- =========================================================

CREATE TABLE bus_cities (
    city_code       VARCHAR(10)     NOT NULL,
    city_name       VARCHAR(100)    NOT NULL,
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (city_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bus_stations (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    node_id         VARCHAR(40)     NOT NULL COMMENT '정류소 ID(외부 자연키)',
    node_no         VARCHAR(20)     NULL,
    name            VARCHAR(100)    NOT NULL,
    city_code       VARCHAR(10)     NULL,
    latitude        DECIMAL(10,7)   NULL,
    longitude       DECIMAL(10,7)   NULL,
    source          VARCHAR(40)     NOT NULL DEFAULT 'MOLIT_BUS',
    content_hash    CHAR(64)        NULL,
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_bus_stations_node (node_id),
    KEY idx_bus_stations_city (city_code),
    KEY idx_bus_stations_location (latitude, longitude),
    CONSTRAINT fk_bus_stations_city FOREIGN KEY (city_code) REFERENCES bus_cities(city_code) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 8. 서빙(도메인) — buildings (건축물대장 표제부 핵심만)
--    raw 9개 오퍼레이션 모델링 대신, 앱·점수화가 쓰는 필드만 정규화.
--    엘리베이터·면적·사용승인일은 반려동물 이동 안전과 매물 정보 보강에 사용한다.
-- =========================================================

CREATE TABLE buildings (
    mgm_bldrgst_pk          VARCHAR(30)     NOT NULL COMMENT '관리건축물대장 PK(외부 자연키)',
    region_id               BIGINT UNSIGNED NULL,
    sigungu_cd              VARCHAR(5)      NULL,
    bjdong_cd               VARCHAR(5)      NULL,
    bun                     VARCHAR(20)     NULL,
    ji                      VARCHAR(20)     NULL,
    address                 VARCHAR(500)    NULL COMMENT '지번주소',
    road_address            VARCHAR(500)    NULL COMMENT '도로명주소',
    building_name           VARCHAR(200)    NULL,
    main_purpose_name       VARCHAR(200)    NULL,
    total_area_m2           DECIMAL(15,4)   NULL,
    ground_floor_count      INT             NULL,
    underground_floor_count INT             NULL,
    elevator_count          INT             NULL COMMENT '승용승강기수(>0 → 엘리베이터 있음)',
    use_approval_date       DATE            NULL,
    source                  VARCHAR(40)     NOT NULL DEFAULT 'MOLIT_BLD',
    content_hash            CHAR(64)        NULL,
    synced_at               DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at              DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (mgm_bldrgst_pk),
    KEY idx_buildings_region (region_id),
    KEY idx_buildings_addr (sigungu_cd, bjdong_cd, bun, ji),
    KEY idx_buildings_road_addr (road_address),
    CONSTRAINT fk_buildings_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 매물 ↔ 건축물대장 연결 (주소 기반 매칭, 못 찾으면 NULL)
ALTER TABLE properties
    ADD COLUMN building_pk VARCHAR(30) NULL COMMENT 'buildings FK(선택)' AFTER region_id,
    ADD KEY idx_properties_building (building_pk),
    ADD CONSTRAINT fk_properties_building FOREIGN KEY (building_pk) REFERENCES buildings(mgm_bldrgst_pk) ON DELETE SET NULL;

-- =========================================================
-- 9. 시설 통합 전 단계
--    이 버전에서 만든 타입별 서빙 테이블은 V7에서 facilities로 통합된다.
--    펫 적합도는 통합 후 전용 타입(VETERINARY/WALKING_PARK/PET_SERVICE 등)만 반경 집계하며,
--    여기의 일반 병원·학교 데이터를 동물병원이나 펫 시설로 재분류하지 않는다.
-- =========================================================

SET FOREIGN_KEY_CHECKS = 1;

-- =========================================================
-- 끝.
-- UPSERT 예시(병원):
--   INSERT INTO hospitals (ykiho, name, ..., content_hash, synced_at)
--   VALUES (:ykiho, :name, ..., :hash, NOW(6))
--   ON DUPLICATE KEY UPDATE
--     name=IF(content_hash<=>VALUES(content_hash), name, VALUES(name)),
--     ... , synced_at=NOW(6);
--   (content_hash 동일 시 의미 필드는 그대로, synced_at만 갱신 → skipped_count++)
-- 확장성: 반경 검색 대량화 시 POINT + SPATIAL INDEX 전환.
-- =========================================================
