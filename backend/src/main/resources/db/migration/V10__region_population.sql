-- 행정동별 주민등록 인구(연령대 집계). 일반 지역 통계용이며,
-- 좌표 없는 집계 데이터이므로 facilities와 펫 적합도 점수에서 분리한다.
--
-- 원본은 1세별 230컬럼이지만 10세 구간으로 집계해 저장한다. 시도/시군구/읍면동 명으로
-- commercial_stores(행정동)와 매칭한다.
--
-- Flyway가 테이블을 만들고, 원본 파일은 이후 관리자 전용 ingest API로 적재한다.
CREATE TABLE IF NOT EXISTS region_population (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    admin_code      VARCHAR(15)     NOT NULL COMMENT '행정기관코드',
    base_ym         VARCHAR(10)     NOT NULL COMMENT '기준연월(YYYY-MM-DD)',
    sido_name       VARCHAR(40)     NULL,
    sigungu_name    VARCHAR(40)     NULL,
    dong_name       VARCHAR(60)     NULL COMMENT '읍면동명',
    total           INT             NOT NULL DEFAULT 0,
    male            INT             NOT NULL DEFAULT 0,
    female          INT             NOT NULL DEFAULT 0,
    age_0_9         INT             NOT NULL DEFAULT 0,
    age_10_19       INT             NOT NULL DEFAULT 0,
    age_20_29       INT             NOT NULL DEFAULT 0,
    age_30_39       INT             NOT NULL DEFAULT 0,
    age_40_49       INT             NOT NULL DEFAULT 0,
    age_50_59       INT             NOT NULL DEFAULT 0,
    age_60_69       INT             NOT NULL DEFAULT 0,
    age_70_79       INT             NOT NULL DEFAULT 0,
    age_80_plus     INT             NOT NULL DEFAULT 0,
    elderly_65_plus INT             NOT NULL DEFAULT 0 COMMENT '65세 이상 인구 — 일반 지역 통계, 펫 적합도 미반영',
    source          VARCHAR(40)     NOT NULL DEFAULT 'MOIS',
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_region_population (admin_code, base_ym),
    KEY idx_region_population_region (sido_name, sigungu_name, dong_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
