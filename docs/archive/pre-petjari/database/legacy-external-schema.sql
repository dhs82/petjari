-- =========================================================
-- [DEPRECATED 2026-06-04] 메달리온(Bronze raw_* 17테이블)을 운영 MySQL에 둔 설계.
-- 재검토 결과 레이크하우스 패턴의 OLTP 오적용으로 판단 → 대체본 사용:
--   스키마: docs/database/petjari-batch-ingestion-schema.sql
--   설계:   docs/architecture/external-data-batch-design.md
-- 이 파일은 참고용으로만 남긴다. 신규 적용 금지(대체본과 함께 적용하지 말 것).
-- 삭제는 팀 합의(MR) 후.
-- =========================================================
-- 펫자리(PETJARI) 외부 데이터 수집 스키마
-- MySQL 8.0.16+ (CHECK constraint enforced)
-- 정본 ERD: docs/architecture/erd-external-data.md
-- 운영 DB 정본 ERD: docs/architecture/erd-mysql.md (병행)
-- =========================================================
-- 패턴: Bronze(raw_*) → Silver/Gold(도메인) → 통합 VIEW
-- Spring Batch 도입 시:
--   1) Reader  : 외부 API → raw_* INSERT/UPSERT
--   2) Processor: raw_* WHERE processed_at IS NULL 픽업
--   3) Writer  : 도메인 테이블 UPSERT + raw_*.processed_at 갱신
-- =========================================================
-- 적용 순서: petjari-schema.sql 먼저 적용 후 이 파일 적용.
-- =========================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =========================================================
-- 0. regions 보강 — 행정표준코드(시도/시군구/법정동) 컬럼 추가
-- 사유: 모든 외부 API가 sigunguCd(5) + bjdongCd(5)로 조회한다.
-- 기존 legal_dong_code(VARCHAR 20)는 10자리 통합 코드를 보존하고,
-- 분해 컬럼을 추가해 외부 데이터 join 키로 사용한다.
-- 마이그레이션 도구 도입 시 V2__regions_admin_codes.sql 로 분리 후보.
-- =========================================================

ALTER TABLE regions
    ADD COLUMN sido_cd    VARCHAR(2)  NULL COMMENT '행정표준 시도코드 (2자리)' AFTER eupmyeondong,
    ADD COLUMN sigungu_cd VARCHAR(5)  NULL COMMENT '행정표준 시군구코드 (5자리)' AFTER sido_cd,
    ADD COLUMN bjdong_cd  VARCHAR(5)  NULL COMMENT '행정표준 읍면동 법정동코드 (5자리)' AFTER sigungu_cd,
    ADD KEY idx_regions_sigungu (sigungu_cd),
    ADD KEY idx_regions_bjdong (sigungu_cd, bjdong_cd);

-- =========================================================
-- 1. 배치 잡 이력 — 도메인 단위 수집 잡 추적
--    Spring Batch의 BATCH_JOB_EXECUTION과 별개로,
--    펫자리 도메인(병원/편의시설/버스/건축물)에 친화적인 운영 지표를 둔다.
-- =========================================================

CREATE TABLE batch_sync_jobs (
    id                              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    job_name                        VARCHAR(100)    NOT NULL COMMENT 'HOSPITAL_FETCH | DISABLED_FACILITY_FETCH | BUS_STATION_FETCH | BUILDING_FETCH 등',
    job_params                      JSON            NULL COMMENT '실행 파라미터 (시도코드, 검색 반경, 페이지 범위 등)',
    status                          ENUM('RUNNING','SUCCESS','FAILED','PARTIAL') NOT NULL DEFAULT 'RUNNING',
    started_at                      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at                     DATETIME(6)     NULL,
    fetched_count                   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'API에서 받은 row 수',
    processed_count                 BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '도메인 테이블 반영 row 수',
    failed_count                    BIGINT UNSIGNED NOT NULL DEFAULT 0,
    last_cursor                     VARCHAR(500)    NULL COMMENT '재개용 커서 (마지막 페이지/PK 등)',
    error_message                   TEXT            NULL,
    spring_batch_job_execution_id   BIGINT          NULL COMMENT 'Spring Batch 메타 연계 (선택)',
    PRIMARY KEY (id),
    KEY idx_bsj_job_started (job_name, started_at DESC),
    KEY idx_bsj_status (status, started_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 2. RAW (Bronze) — 병원정보 (HIRA hospInfoService1.getHospBasisList1)
--    자연키: ykiho (암호화 요양기호)
-- =========================================================

CREATE TABLE raw_hospitals (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id     BIGINT UNSIGNED NULL,
    ykiho           VARCHAR(400)    NOT NULL COMMENT '암호화 요양기호 (자연키)',
    request_params  JSON            NULL COMMENT '조회 파라미터',
    raw_payload     JSON            NOT NULL COMMENT 'API 응답 row 1건',
    -- 발췌 컬럼 (자주 쓰는 검색/매핑용)
    yadm_nm         VARCHAR(200)    NULL COMMENT '병원명',
    cl_cd           VARCHAR(2)      NULL COMMENT '종별코드',
    cl_cd_nm        VARCHAR(100)    NULL COMMENT '종별코드명 (종합병원/병원/의원 등)',
    sido_cd         VARCHAR(6)      NULL COMMENT 'HIRA 시도코드 (행정표준과 다를 수 있음)',
    sgg_cd          VARCHAR(6)      NULL COMMENT 'HIRA 시군구코드',
    emdong_nm       VARCHAR(150)    NULL,
    post_no         VARCHAR(6)      NULL,
    addr            VARCHAR(500)    NULL,
    telno           VARCHAR(30)     NULL,
    hosp_url        VARCHAR(500)    NULL,
    estb_dd         CHAR(8)         NULL COMMENT '개설일자 YYYYMMDD',
    dr_tot_cnt      INT             NULL COMMENT '의사총수',
    x_pos           DECIMAL(13,10)  NULL COMMENT '경도 (lng)',
    y_pos           DECIMAL(12,10)  NULL COMMENT '위도 (lat)',
    -- 처리 메타
    fetched_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at    DATETIME(6)     NULL COMMENT '도메인 테이블 반영 시각 (NULL=미가공)',
    processing_error TEXT           NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_hospitals_ykiho (ykiho),
    KEY idx_raw_hospitals_unprocessed (processed_at, fetched_at) COMMENT '미가공 픽업용',
    KEY idx_raw_hospitals_sync (sync_job_id),
    KEY idx_raw_hospitals_sido_sgg (sido_cd, sgg_cd),
    CONSTRAINT fk_raw_hospitals_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 3. RAW (Bronze) — 장애인편의시설 목록 (DisabledPersonConvenientFacility.getDisConvFaclList)
--    자연키: wfclt_id (시설 ID)
-- =========================================================

CREATE TABLE raw_disabled_facilities (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    wfclt_id            VARCHAR(40)     NOT NULL COMMENT '복지로 시설 ID (자연키)',
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    -- 발췌
    facl_nm             VARCHAR(200)    NULL COMMENT '시설명',
    facl_ty_cd          VARCHAR(110)    NULL COMMENT '시설유형 (코드표 74종 중 1)',
    lc_mnad             VARCHAR(500)    NULL COMMENT '시설기본주소',
    sal_sta_div_cd      CHAR(1)         NULL COMMENT 'Y:영업 N:폐업',
    sal_sta_nm          VARCHAR(10)     NULL,
    wfclt_div_cd        VARCHAR(3)      NULL COMMENT '복지로관리시설구분코드 (017 고정)',
    estb_date           CHAR(8)         NULL COMMENT '설립일자 YYYYMMDD',
    facl_lat            DECIMAL(12,8)   NULL,
    facl_lng            DECIMAL(12,8)   NULL,
    -- 처리
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_dfacl_wfclt (wfclt_id),
    KEY idx_raw_dfacl_unprocessed (processed_at, fetched_at),
    KEY idx_raw_dfacl_sync (sync_job_id),
    KEY idx_raw_dfacl_type (facl_ty_cd),
    KEY idx_raw_dfacl_status (sal_sta_div_cd),
    CONSTRAINT fk_raw_dfacl_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 4. RAW (Bronze) — 장애인편의시설 기구표 (DisabledPersonConvenientFacility.getFacInfoOpenApiJpEvalInfoList)
--    자연키: wfclt_id (시설당 1행, eval_info는 콤마 구분 문자열)
-- =========================================================

CREATE TABLE raw_disabled_facility_features (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    wfclt_id            VARCHAR(40)     NOT NULL,
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    facl_nm             VARCHAR(200)    NULL,
    eval_info           TEXT            NULL COMMENT '기구표 콤마 구분 (승강기, 장애인사용가능화장실 등)',
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_dfacl_feat_wfclt (wfclt_id),
    KEY idx_raw_dfacl_feat_unprocessed (processed_at, fetched_at),
    KEY idx_raw_dfacl_feat_sync (sync_job_id),
    CONSTRAINT fk_raw_dfacl_feat_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 5. RAW (Bronze) — 버스정류장 (BusSttnInfoInqireService)
--    자연키: nodeid (정류소 ID, 시도별 prefix 포함)
-- =========================================================

CREATE TABLE raw_bus_stations (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id     BIGINT UNSIGNED NULL,
    nodeid          VARCHAR(40)     NOT NULL COMMENT '정류소 ID (자연키, 예: DJB8001793)',
    request_params  JSON            NULL,
    raw_payload     JSON            NOT NULL,
    nodenm          VARCHAR(100)    NULL COMMENT '정류소명',
    nodeno          VARCHAR(20)     NULL COMMENT '정류소번호 (인쇄용)',
    citycode        VARCHAR(10)     NULL COMMENT '도시코드',
    gpslati         DECIMAL(12,8)   NULL COMMENT 'WGS84 위도',
    gpslong         DECIMAL(12,8)   NULL COMMENT 'WGS84 경도',
    fetched_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at    DATETIME(6)     NULL,
    processing_error TEXT           NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bus_stations_nodeid (nodeid),
    KEY idx_raw_bus_stations_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bus_stations_sync (sync_job_id),
    KEY idx_raw_bus_stations_city (citycode),
    CONSTRAINT fk_raw_bus_stations_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 6. RAW (Bronze) — 버스 도시코드 목록 (BusSttnInfoInqireService.getCtyCodeList)
--    마스터 성격이지만 일관성 위해 raw에 그대로 적재.
-- =========================================================

CREATE TABLE raw_bus_city_codes (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id     BIGINT UNSIGNED NULL,
    citycode        VARCHAR(10)     NOT NULL,
    cityname        VARCHAR(100)    NULL,
    raw_payload     JSON            NOT NULL,
    fetched_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at    DATETIME(6)     NULL,
    processing_error TEXT           NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bus_city_citycode (citycode),
    KEY idx_raw_bus_city_unprocessed (processed_at),
    CONSTRAINT fk_raw_bus_city_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 7. RAW (Bronze) — 건축물대장 기본개요 (BldRgstHubService.getBrBasisOulnInfo)
--    자연키: mgm_bldrgst_pk (관리건축물대장 PK)
-- =========================================================

CREATE TABLE raw_buildings_basis (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL COMMENT '관리건축물대장 PK (자연키)',
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    -- 발췌
    sigungu_cd          VARCHAR(5)      NULL,
    bjdong_cd           VARCHAR(5)      NULL,
    plat_gb_cd          CHAR(1)         NULL COMMENT '0:대지 1:산 2:블록',
    bun                 VARCHAR(20)     NULL,
    ji                  VARCHAR(20)     NULL,
    mgm_up_bldrgst_pk   VARCHAR(30)     NULL COMMENT '관리상위건축물대장 PK',
    bldg_id             BIGINT UNSIGNED NULL,
    regstr_gb_cd        VARCHAR(2)      NULL COMMENT '대장구분코드 (1:일반 2:집합)',
    regstr_kind_cd      VARCHAR(2)      NULL COMMENT '대장종류코드 (1:총괄표제부 2:일반 3:표제부 4:전유부)',
    plat_plc            VARCHAR(500)    NULL COMMENT '대지위치 (지번주소)',
    new_plat_plc        VARCHAR(500)    NULL COMMENT '도로명대지위치',
    bld_nm              VARCHAR(200)    NULL,
    crtn_day            CHAR(8)         NULL COMMENT '생성일자 YYYYMMDD',
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_basis_pk (mgm_bldrgst_pk),
    KEY idx_raw_bld_basis_addr (sigungu_cd, bjdong_cd, bun, ji),
    KEY idx_raw_bld_basis_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_basis_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_basis_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 8. RAW (Bronze) — 건축물대장 총괄표제부 (BldRgstHubService.getBrRecapTitleInfo)
-- =========================================================

CREATE TABLE raw_buildings_recap_title (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    sigungu_cd          VARCHAR(5)      NULL,
    bjdong_cd           VARCHAR(5)      NULL,
    plat_plc            VARCHAR(500)    NULL,
    new_plat_plc        VARCHAR(500)    NULL,
    bld_nm              VARCHAR(200)    NULL,
    plat_area           DECIMAL(15,4)   NULL COMMENT '대지면적 (㎡)',
    arch_area           DECIMAL(15,4)   NULL COMMENT '건축면적 (㎡)',
    tot_area            DECIMAL(15,4)   NULL COMMENT '연면적 (㎡)',
    bc_rat              DECIMAL(8,4)    NULL COMMENT '건폐율 (%)',
    vl_rat              DECIMAL(8,4)    NULL COMMENT '용적률 (%)',
    main_purps_cd       VARCHAR(5)      NULL,
    main_purps_cd_nm    VARCHAR(200)    NULL,
    hhld_cnt            INT             NULL COMMENT '세대수',
    fmly_cnt            INT             NULL COMMENT '가구수',
    ho_cnt              INT             NULL COMMENT '호수',
    main_bld_cnt        INT             NULL COMMENT '주건축물수',
    atch_bld_cnt        INT             NULL COMMENT '부속건축물수',
    tot_pkng_cnt        INT             NULL COMMENT '총주차수',
    engr_grade          VARCHAR(20)     NULL COMMENT '에너지효율등급',
    gn_bld_grade        VARCHAR(20)     NULL COMMENT '친환경건축물등급',
    itg_bld_grade       VARCHAR(20)     NULL COMMENT '지능형건축물등급',
    pms_day             CHAR(8)         NULL COMMENT '허가일',
    stcns_day           CHAR(8)         NULL COMMENT '착공일',
    use_apr_day         CHAR(8)         NULL COMMENT '사용승인일',
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_recap_pk (mgm_bldrgst_pk),
    KEY idx_raw_bld_recap_addr (sigungu_cd, bjdong_cd),
    KEY idx_raw_bld_recap_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_recap_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_recap_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 9. RAW (Bronze) — 건축물대장 표제부 (BldRgstHubService.getBrTitleInfo)
--    1차 정규화 대상: 이 raw로부터 buildings 테이블 채움.
--    자연키: mgm_bldrgst_pk (표제부 동별 1행)
-- =========================================================

CREATE TABLE raw_buildings_title (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    -- 주소·식별
    sigungu_cd          VARCHAR(5)      NULL,
    bjdong_cd           VARCHAR(5)      NULL,
    plat_gb_cd          CHAR(1)         NULL,
    bun                 VARCHAR(20)     NULL,
    ji                  VARCHAR(20)     NULL,
    plat_plc            VARCHAR(500)    NULL,
    new_plat_plc        VARCHAR(500)    NULL,
    bld_nm              VARCHAR(200)    NULL,
    dong_nm             VARCHAR(200)    NULL,
    regstr_gb_cd        VARCHAR(2)      NULL,
    regstr_kind_cd      VARCHAR(2)      NULL,
    main_atch_gb_cd     CHAR(1)         NULL COMMENT '0:주건축물 1:부속건축물',
    -- 면적·구조·용도
    plat_area           DECIMAL(15,4)   NULL,
    arch_area           DECIMAL(15,4)   NULL,
    tot_area            DECIMAL(15,4)   NULL,
    bc_rat              DECIMAL(8,4)    NULL,
    vl_rat              DECIMAL(8,4)    NULL,
    strct_cd            VARCHAR(2)      NULL COMMENT '구조코드',
    strct_cd_nm         VARCHAR(200)    NULL,
    main_purps_cd       VARCHAR(5)      NULL,
    main_purps_cd_nm    VARCHAR(200)    NULL,
    roof_cd             VARCHAR(2)      NULL,
    roof_cd_nm          VARCHAR(200)    NULL,
    -- 층·승강기
    heit                DECIMAL(8,2)    NULL COMMENT '높이 (m)',
    grnd_flr_cnt        INT             NULL COMMENT '지상층수',
    ugrnd_flr_cnt       INT             NULL COMMENT '지하층수',
    ride_use_elvt_cnt   INT             NULL COMMENT '승용승강기수',
    emgen_use_elvt_cnt  INT             NULL COMMENT '비상용승강기수',
    -- 세대·호
    hhld_cnt            INT             NULL,
    fmly_cnt            INT             NULL,
    ho_cnt              INT             NULL,
    -- 등급
    engr_grade          VARCHAR(20)     NULL,
    gn_bld_grade        VARCHAR(20)     NULL,
    itg_bld_grade       VARCHAR(20)     NULL,
    rserthqk_dsgn_apply_yn CHAR(1)      NULL COMMENT '내진설계적용여부 (0/1)',
    rserthqk_ablty      VARCHAR(200)    NULL COMMENT '내진능력',
    -- 일자
    use_apr_day         CHAR(8)         NULL,
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_title_pk (mgm_bldrgst_pk),
    KEY idx_raw_bld_title_addr (sigungu_cd, bjdong_cd, bun, ji),
    KEY idx_raw_bld_title_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_title_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_title_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 10. RAW (Bronze) — 건축물대장 층별개요 (BldRgstHubService.getBrFlrOulnInfo)
--     복합 자연키: mgm_bldrgst_pk + flr_gb_cd + flr_no
-- =========================================================

CREATE TABLE raw_buildings_floor (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    flr_gb_cd           VARCHAR(2)      NOT NULL COMMENT '층구분코드 (10:지하 20:지상 등)',
    flr_no              INT             NOT NULL COMMENT '층번호',
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    flr_no_nm           VARCHAR(50)     NULL,
    flr_gb_cd_nm        VARCHAR(50)     NULL,
    strct_cd            VARCHAR(2)      NULL,
    strct_cd_nm         VARCHAR(200)    NULL,
    main_purps_cd       VARCHAR(5)      NULL,
    main_purps_cd_nm    VARCHAR(200)    NULL,
    main_atch_gb_cd     CHAR(1)         NULL,
    area                DECIMAL(15,4)   NULL,
    area_exct_yn        CHAR(1)         NULL COMMENT '면적제외여부 (0:N 1:Y)',
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_floor (mgm_bldrgst_pk, flr_gb_cd, flr_no),
    KEY idx_raw_bld_floor_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_floor_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_floor_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 11. RAW (Bronze) — 건축물대장 부속지번 (BldRgstHubService.getBrAtchJibunInfo)
--     복합 자연키: mgm_bldrgst_pk + atch_bun + atch_ji
-- =========================================================

CREATE TABLE raw_buildings_atch_jibun (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id             BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk          VARCHAR(30)     NOT NULL,
    atch_bun                VARCHAR(20)     NOT NULL,
    atch_ji                 VARCHAR(20)     NOT NULL,
    request_params          JSON            NULL,
    raw_payload             JSON            NOT NULL,
    atch_sigungu_cd         VARCHAR(5)      NULL,
    atch_bjdong_cd          VARCHAR(5)      NULL,
    atch_plat_gb_cd         CHAR(1)         NULL,
    atch_regstr_gb_cd       VARCHAR(2)      NULL,
    crtn_day                CHAR(8)         NULL,
    fetched_at              DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at            DATETIME(6)     NULL,
    processing_error        TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_atch (mgm_bldrgst_pk, atch_bun, atch_ji),
    KEY idx_raw_bld_atch_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_atch_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_atch_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 12. RAW (Bronze) — 건축물대장 전유공용면적 (BldRgstHubService.getBrExposPubuseAreaInfo)
--     식별이 복잡(동/호/층/전유공용)해 source_pk_hash로 dedupe 처리.
-- =========================================================

CREATE TABLE raw_buildings_expos_pubuse_area (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id             BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk          VARCHAR(30)     NOT NULL,
    dong_nm                 VARCHAR(200)    NULL,
    ho_nm                   VARCHAR(200)    NULL,
    flr_gb_cd               VARCHAR(2)      NULL,
    flr_no                  INT             NULL,
    expos_pubuse_gb_cd      CHAR(1)         NULL COMMENT '1:전유 2:공용',
    main_atch_gb_cd         CHAR(1)         NULL,
    main_purps_cd_nm        VARCHAR(200)    NULL,
    strct_cd_nm             VARCHAR(200)    NULL,
    area                    DECIMAL(15,4)   NULL,
    source_pk_hash          CHAR(64)        NOT NULL COMMENT 'SHA-256(mgm_bldrgst_pk|dong|ho|flr_gb|flr_no|expos_gb) 멱등 키',
    request_params          JSON            NULL,
    raw_payload             JSON            NOT NULL,
    crtn_day                CHAR(8)         NULL,
    fetched_at              DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at            DATETIME(6)     NULL,
    processing_error        TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_expos_area_hash (source_pk_hash),
    KEY idx_raw_bld_expos_area_pk (mgm_bldrgst_pk),
    KEY idx_raw_bld_expos_area_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_expos_area_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_expos_area_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 13. RAW (Bronze) — 건축물대장 오수정화시설 (BldRgstHubService.getBrWclfInfo)
--     복합 자연키: mgm_bldrgst_pk + mode_cd
-- =========================================================

CREATE TABLE raw_buildings_wclf (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    mode_cd             VARCHAR(10)     NOT NULL COMMENT '형식코드',
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    mode_cd_nm          VARCHAR(200)    NULL,
    capa_psper          DECIMAL(15,4)   NULL COMMENT '용량 (인용)',
    capa_lube           DECIMAL(15,4)   NULL COMMENT '용량 (루베)',
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_wclf (mgm_bldrgst_pk, mode_cd),
    KEY idx_raw_bld_wclf_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_wclf_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_wclf_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 14. RAW (Bronze) — 건축물대장 주택가격 (BldRgstHubService.getBrHsprcInfo)
--     복합 자연키: mgm_bldrgst_pk + std_day (기준일자별 시계열)
-- =========================================================

CREATE TABLE raw_buildings_house_price (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    std_day             CHAR(8)         NOT NULL COMMENT '기준일자 YYYYMMDD',
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    bld_nm              VARCHAR(200)    NULL,
    hsprc               DECIMAL(20,2)   NULL COMMENT '주택가격 (원)',
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_hsprc (mgm_bldrgst_pk, std_day),
    KEY idx_raw_bld_hsprc_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_hsprc_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_hsprc_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 15. RAW (Bronze) — 건축물대장 전유부 (BldRgstHubService.getBrExposInfo)
--     자연키: mgm_bldrgst_pk (전유부 PK, 호당 1행)
-- =========================================================

CREATE TABLE raw_buildings_expos (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    sigungu_cd          VARCHAR(5)      NULL,
    bjdong_cd           VARCHAR(5)      NULL,
    bld_nm              VARCHAR(200)    NULL,
    dong_nm             VARCHAR(200)    NULL,
    ho_nm               VARCHAR(200)    NULL,
    flr_gb_cd           VARCHAR(2)      NULL,
    flr_no              INT             NULL,
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_expos_pk (mgm_bldrgst_pk),
    KEY idx_raw_bld_expos_addr (sigungu_cd, bjdong_cd),
    KEY idx_raw_bld_expos_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_expos_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_expos_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 16. RAW (Bronze) — 건축물대장 지역지구구역 (BldRgstHubService.getBrJijiguInfo)
--     복합 자연키: mgm_bldrgst_pk + jijigu_gb_cd + jijigu_cd
-- =========================================================

CREATE TABLE raw_buildings_jijigu (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sync_job_id         BIGINT UNSIGNED NULL,
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL,
    jijigu_gb_cd        VARCHAR(2)      NOT NULL COMMENT '구분코드 (1:용도지역 2:용도지구 3:용도구역)',
    jijigu_cd           VARCHAR(10)     NOT NULL,
    request_params      JSON            NULL,
    raw_payload         JSON            NOT NULL,
    jijigu_gb_cd_nm     VARCHAR(200)    NULL,
    jijigu_cd_nm        VARCHAR(200)    NULL,
    repr_yn             CHAR(1)         NULL COMMENT '대표여부 0:일반 1:대표',
    etc_jijigu          VARCHAR(500)    NULL,
    crtn_day            CHAR(8)         NULL,
    fetched_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at        DATETIME(6)     NULL,
    processing_error    TEXT            NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_bld_jijigu (mgm_bldrgst_pk, jijigu_gb_cd, jijigu_cd),
    KEY idx_raw_bld_jijigu_unprocessed (processed_at, fetched_at),
    KEY idx_raw_bld_jijigu_sync (sync_job_id),
    CONSTRAINT fk_raw_bld_jijigu_sync FOREIGN KEY (sync_job_id) REFERENCES batch_sync_jobs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 17. 도메인 (Silver/Gold) — hospitals
--     앱이 조회하는 정규화 테이블. raw_hospitals → UPSERT.
-- =========================================================

CREATE TABLE hospitals (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ykiho               VARCHAR(400)    NOT NULL COMMENT '암호화 요양기호 (외부 자연키)',
    name                VARCHAR(200)    NOT NULL,
    class_code          VARCHAR(2)      NULL COMMENT 'HIRA 종별코드',
    class_name          VARCHAR(100)    NULL COMMENT '종별코드명',
    region_id           BIGINT UNSIGNED NULL COMMENT 'regions FK (시군구 매핑)',
    address             VARCHAR(500)    NULL,
    post_no             VARCHAR(6)      NULL,
    phone               VARCHAR(30)     NULL,
    homepage_url        VARCHAR(500)    NULL,
    established_on      DATE            NULL,
    doctor_total_count  INT             NULL,
    latitude            DECIMAL(10,7)   NULL,
    longitude           DECIMAL(10,7)   NULL,
    last_synced_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospitals_ykiho (ykiho),
    KEY idx_hospitals_region (region_id),
    KEY idx_hospitals_class (class_code),
    KEY idx_hospitals_location (latitude, longitude),
    CONSTRAINT fk_hospitals_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 18. 도메인 (Silver/Gold) — disabled_facilities + features (1:N)
--     features는 eval_info(콤마 문자열)를 정규화한 1:N 자식.
-- =========================================================

CREATE TABLE disabled_facilities (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    wfclt_id            VARCHAR(40)     NOT NULL COMMENT '복지로 시설 ID (외부 자연키)',
    name                VARCHAR(200)    NOT NULL,
    facility_type       VARCHAR(110)    NULL COMMENT '시설유형 (74종 텍스트)',
    region_id           BIGINT UNSIGNED NULL,
    address             VARCHAR(500)    NULL,
    is_operating        BOOLEAN         NOT NULL DEFAULT TRUE COMMENT 'sal_sta_div_cd=Y 매핑',
    established_on      DATE            NULL,
    latitude            DECIMAL(10,7)   NULL,
    longitude           DECIMAL(10,7)   NULL,
    last_synced_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_disabled_facilities_wfclt (wfclt_id),
    KEY idx_disabled_facilities_region (region_id),
    KEY idx_disabled_facilities_type (facility_type),
    KEY idx_disabled_facilities_location (latitude, longitude),
    KEY idx_disabled_facilities_operating (is_operating),
    CONSTRAINT fk_disabled_facilities_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE disabled_facility_features (
    facility_id         BIGINT UNSIGNED NOT NULL,
    feature_code        VARCHAR(50)     NOT NULL COMMENT '기구표 항목 (예: ELEVATOR, ACCESSIBLE_TOILET, MAIN_ENTRANCE_DOOR)',
    feature_label       VARCHAR(200)    NULL COMMENT '원본 한글 라벨 (승강기, 장애인사용가능화장실 등)',
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (facility_id, feature_code),
    KEY idx_dfacl_features_code (feature_code),
    CONSTRAINT fk_dfacl_features_facility FOREIGN KEY (facility_id) REFERENCES disabled_facilities(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 19. 도메인 (Silver/Gold) — bus_cities, bus_stations
-- =========================================================

CREATE TABLE bus_cities (
    city_code           VARCHAR(10)     NOT NULL,
    city_name           VARCHAR(100)    NOT NULL,
    last_synced_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (city_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bus_stations (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    node_id             VARCHAR(40)     NOT NULL COMMENT '정류소 ID (외부 자연키)',
    node_no             VARCHAR(20)     NULL COMMENT '정류소번호 (인쇄용)',
    name                VARCHAR(100)    NOT NULL,
    city_code           VARCHAR(10)     NULL,
    latitude            DECIMAL(10,7)   NULL,
    longitude           DECIMAL(10,7)   NULL,
    last_synced_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_bus_stations_node (node_id),
    KEY idx_bus_stations_city (city_code),
    KEY idx_bus_stations_location (latitude, longitude),
    CONSTRAINT fk_bus_stations_city FOREIGN KEY (city_code) REFERENCES bus_cities(city_code) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 20. 도메인 (Silver/Gold) — buildings
--     raw_buildings_title을 정본으로 정규화.
--     매물(properties)이 building_pk로 참조해 접근성 보강 데이터 활용.
-- =========================================================

CREATE TABLE buildings (
    mgm_bldrgst_pk      VARCHAR(30)     NOT NULL COMMENT '관리건축물대장 PK (외부 자연키)',
    region_id           BIGINT UNSIGNED NULL COMMENT 'regions FK',
    sigungu_cd          VARCHAR(5)      NULL,
    bjdong_cd           VARCHAR(5)      NULL,
    bun                 VARCHAR(20)     NULL,
    ji                  VARCHAR(20)     NULL,
    address             VARCHAR(500)    NULL COMMENT '지번주소 (plat_plc)',
    road_address        VARCHAR(500)    NULL COMMENT '도로명주소 (new_plat_plc)',
    bld_nm              VARCHAR(200)    NULL,
    dong_nm             VARCHAR(200)    NULL,
    main_purpose_code   VARCHAR(5)      NULL,
    main_purpose_name   VARCHAR(200)    NULL,
    structure_code      VARCHAR(2)      NULL,
    structure_name      VARCHAR(200)    NULL,
    -- 면적
    plat_area_m2        DECIMAL(15,4)   NULL,
    arch_area_m2        DECIMAL(15,4)   NULL,
    total_area_m2       DECIMAL(15,4)   NULL,
    -- 층·승강기 (접근성 핵심)
    ground_floor_count  INT             NULL,
    underground_floor_count INT         NULL,
    height_m            DECIMAL(8,2)    NULL,
    elevator_count      INT             NULL COMMENT '승용승강기수 (>0 이면 has_elevator=TRUE)',
    emergency_elevator_count INT        NULL,
    -- 세대·호
    household_count     INT             NULL,
    family_count        INT             NULL,
    unit_count          INT             NULL,
    -- 등급
    energy_grade        VARCHAR(20)     NULL,
    green_building_grade VARCHAR(20)    NULL,
    intelligent_building_grade VARCHAR(20) NULL,
    seismic_design_applied BOOLEAN      NULL COMMENT 'rserthqk_dsgn_apply_yn 매핑',
    -- 일자
    use_approval_date   DATE            NULL COMMENT '사용승인일',
    last_synced_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (mgm_bldrgst_pk),
    KEY idx_buildings_region (region_id),
    KEY idx_buildings_addr (sigungu_cd, bjdong_cd, bun, ji),
    KEY idx_buildings_road_addr (road_address),
    KEY idx_buildings_use_apr (use_approval_date),
    CONSTRAINT fk_buildings_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- 21. properties.building_pk 추가 — 매물 ↔ 건축물대장 연결
--     매물 등록 시 주소 기반으로 buildings 매칭 (nullable, 못 찾으면 NULL)
-- =========================================================

ALTER TABLE properties
    ADD COLUMN building_pk VARCHAR(30) NULL COMMENT '관리건축물대장 PK (buildings FK, 선택)' AFTER region_id,
    ADD KEY idx_properties_building (building_pk),
    ADD CONSTRAINT fk_properties_building FOREIGN KEY (building_pk) REFERENCES buildings(mgm_bldrgst_pk) ON DELETE SET NULL;

-- =========================================================
-- 22. VIEW — v_nearby_facilities (병원 ∪ 장애인편의시설 ∪ 버스정류장)
--     "매물 주변 시설 검색" 단일 쿼리 지점.
--     각 도메인 테이블이 진실 위치이고 이 뷰는 읽기 전용 통합.
-- =========================================================

CREATE OR REPLACE VIEW v_nearby_facilities AS
SELECT
    'HOSPITAL' AS facility_type,
    id          AS facility_id,
    name        AS name,
    address     AS address,
    latitude,
    longitude,
    last_synced_at
FROM hospitals
WHERE latitude IS NOT NULL AND longitude IS NOT NULL
UNION ALL
SELECT
    'DISABLED_FACILITY' AS facility_type,
    id          AS facility_id,
    name        AS name,
    address     AS address,
    latitude,
    longitude,
    last_synced_at
FROM disabled_facilities
WHERE latitude IS NOT NULL AND longitude IS NOT NULL AND is_operating = TRUE
UNION ALL
SELECT
    'BUS_STATION' AS facility_type,
    id          AS facility_id,
    name        AS name,
    NULL        AS address,
    latitude,
    longitude,
    last_synced_at
FROM bus_stations
WHERE latitude IS NOT NULL AND longitude IS NOT NULL;

SET FOREIGN_KEY_CHECKS = 1;

-- =========================================================
-- 끝.
-- 다음 단계:
--   - Spring Batch 도입: spring-batch-core 의존성 추가 → BATCH_* 메타 테이블 자동 생성
--   - 잡 구현 순서: HOSPITAL_FETCH → DISABLED_FACILITY_FETCH → BUS_STATION_FETCH → BUILDING_FETCH
--   - 각 잡은 Reader(API) → Processor(검증/매핑) → Writer(raw_*) + 후행 Step(raw_* → 도메인)
-- 참고: docs/architecture/erd-external-data.md
-- =========================================================
