-- =========================================================
-- V7 — 시설 테이블 통합 (기존 일반 생활시설 + 펫자리 전용 생활시설)
-- 기존 HOSPITAL/SCHOOL/DISABLED_FACILITY는 일반 생활정보 문맥으로 보존하며 펫 적합도 계산에는 사용하지 않는다.
-- 펫 적합도 정본 타입은 VETERINARY/WALKING_PARK/PET_SERVICE/CONVENIENCE/SUBWAY다.
-- 설계(현업 기준):
--   · facility_type(VARCHAR) 판별 컬럼 — ENUM 대신 VARCHAR(종류 추가 시 ALTER 불필요).
--   · 타입별 부가 컬럼(진료과/학교급/브랜드/세부유형 등)은 attributes JSON으로 흡수.
--   · 외부 reference 데이터 — 도메인(properties)과 하드 FK로 안 묶는다. region_id만 soft 연결.
--     property↔facility 연결은 FK가 아니라 좌표 반경(공간) 계산으로 한다.
-- 또한 미사용 bus_cities/bus_stations 제거(점수 카테고리 아님, 0건).
-- =========================================================

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE facilities (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    facility_type   VARCHAR(20)     NOT NULL COMMENT 'VETERINARY | WALKING_PARK | PET_SERVICE | CONVENIENCE | SUBWAY | legacy context types',
    external_id     VARCHAR(400)    NOT NULL COMMENT '원천 자연키(ykiho/wfclt_id/external_id)',
    name            VARCHAR(200)    NOT NULL,
    address         VARCHAR(500)    NULL,
    latitude        DECIMAL(10,7)   NULL,
    longitude       DECIMAL(10,7)   NULL,
    region_id       BIGINT UNSIGNED NULL COMMENT 'soft 연결(외부 reference). properties로의 FK 없음.',
    attributes      JSON            NULL COMMENT '타입별 부가정보(className/schoolLevel/brand/subType 등)',
    source          VARCHAR(40)     NOT NULL,
    content_hash    CHAR(64)        NULL COMMENT '의미 필드 SHA-256(변경없으면 UPDATE 스킵)',
    synced_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_facilities_natural (facility_type, external_id),
    KEY idx_facilities_geo (facility_type, latitude, longitude),
    KEY idx_facilities_region (region_id),
    CONSTRAINT fk_facilities_region FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 기존 데이터 이전 (각 테이블 → facilities). 타입별 컬럼은 JSON_OBJECT로.
INSERT INTO facilities
    (facility_type, external_id, name, address, latitude, longitude, region_id,
     attributes, source, content_hash, synced_at, created_at, updated_at)
SELECT 'HOSPITAL', ykiho, name, address, latitude, longitude, region_id,
       JSON_OBJECT('classCode', class_code, 'className', class_name, 'phone', phone),
       source, content_hash, synced_at, created_at, updated_at
FROM hospitals;

INSERT INTO facilities
    (facility_type, external_id, name, address, latitude, longitude, region_id,
     attributes, source, content_hash, synced_at, created_at, updated_at)
SELECT 'DISABLED_FACILITY', wfclt_id, name, address, latitude, longitude, region_id,
       JSON_OBJECT('subType', facility_type, 'isOperating', is_operating),
       source, content_hash, synced_at, created_at, updated_at
FROM disabled_facilities;

INSERT INTO facilities
    (facility_type, external_id, name, address, latitude, longitude, region_id,
     attributes, source, content_hash, synced_at, created_at, updated_at)
SELECT 'SCHOOL', external_id, name, address, latitude, longitude, region_id,
       JSON_OBJECT('schoolLevel', school_level),
       source, content_hash, synced_at, created_at, updated_at
FROM schools;

INSERT INTO facilities
    (facility_type, external_id, name, address, latitude, longitude, region_id,
     attributes, source, content_hash, synced_at, created_at, updated_at)
SELECT 'CONVENIENCE', external_id, name, address, latitude, longitude, region_id,
       JSON_OBJECT('category', category, 'brand', brand),
       source, content_hash, synced_at, created_at, updated_at
FROM convenience_stores;

-- 통합 완료 → 옛 시설 테이블 제거
DROP TABLE hospitals;
DROP TABLE schools;
DROP TABLE convenience_stores;
DROP TABLE disabled_facilities;

-- 미사용(점수 카테고리 아님, 0건) 버스 테이블 제거
DROP TABLE IF EXISTS bus_stations;
DROP TABLE IF EXISTS bus_cities;

SET FOREIGN_KEY_CHECKS = 1;
