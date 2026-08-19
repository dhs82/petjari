> [!WARNING]
> 역사자료: 폐기된 raw-table/메달리온 설계입니다. 현재 DB에 적용하지 마세요.

# 이전 외부 데이터 ERD — 폐기된 설계

> 펫자리가 사용하는 4개 공공 API의 데이터 적재·정규화 스키마. **이 문서가 정본이다.** 실행 가능한 DDL은 [`../database/petjari-external-schema.sql`](../database/petjari-external-schema.sql).
> 운영 본체 ERD는 [`erd-mysql.md`](erd-mysql.md). 외부 데이터는 그쪽과 같은 DB에 별도 네임스페이스(테이블명 접두사 `raw_` / 도메인 그대로)로 공존한다.

## 1. 설계 방향

### 1-1. 채택한 패턴 — Bronze / Silver(/Gold)

```
[외부 API]
   │  ItemReader (Spring Batch)
   ▼
raw_<source>            ← Bronze: API 응답 1:1 미러, 원본 JSON 보존, append/upsert
   │  ItemProcessor (검증·매핑·정제)
   ▼
<domain> 테이블          ← Silver/Gold: 정규화·중복 제거·FK 매핑, 앱이 SELECT
   │
   └─ v_nearby_facilities (VIEW): "매물 주변 시설" 통합 검색용
```

### 1-2. 핵심 원칙

1. **raw는 손대지 않는다** — 외부 API 응답을 가능한 그대로 보존. 가공은 도메인 테이블에서. 스키마 변경/장애 발생 시 raw에서 재처리 가능.
2. **JSON 보존** — `raw_payload JSON` 컬럼에 응답 row 통째로 저장. API 스키마 변경에 강함.
3. **자연키 = UNIQUE** — 외부 시스템의 자연키(`ykiho`, `wfclt_id`, `nodeid`, `mgm_bldrgst_pk` 등)에 UNIQUE 인덱스. **idempotent upsert** 가능 → 같은 잡을 여러 번 돌려도 중복 적재 없음.
4. **`processed_at` 픽업** — raw에 `processed_at DATETIME NULL` 두고, Spring Batch Processor가 `WHERE processed_at IS NULL`로 미가공분만 픽업. 처리 완료 시 NOW(6) 갱신.
5. **`batch_sync_jobs` 자체 운영지표** — Spring Batch의 `BATCH_JOB_EXECUTION`은 잡 일반 메타만. 도메인 단위(병원/편의시설/...) 잡 이력은 별도 테이블로 두어 운영자 친화적으로 관리.
6. **도메인 분리 + 검색용 VIEW** — 병원·편의시설·버스정류장은 도메인 고유 필드가 크게 달라 분리. 단, 펫자리의 핵심 쿼리 "매물 주변 시설"은 `v_nearby_facilities` VIEW 1개로 단일 진입.
7. **건축물대장은 표제부만 정규화** — 매물의 엘리베이터·연면적·층수 등 건물 정보를 `buildings`로 끌어올림. 나머지 오퍼레이션은 실제 요구가 생길 때 정규화한다.

### 1-3. 기존 ERD와의 관계

- 같은 MySQL 인스턴스, 같은 데이터베이스(`petjari`) 안에서 운영.
- `regions` 테이블 보강: 행정표준코드(`sigungu_cd`, `bjdong_cd`) 컬럼 추가 → 모든 외부 API의 조회/매핑 키.
- `properties.building_pk` FK 추가: 매물 ↔ 건축물대장 연결 (nullable).
- `hospitals`/`disabled_facilities`/`bus_stations` → `regions` FK (시군구 매핑).

## 2. 테이블 매트릭스

### 2-1. 운영 메타 (1)

| 테이블 | 책임 |
|---|---|
| `batch_sync_jobs` | 도메인 단위 수집 잡 실행 이력 (Spring Batch 메타와 별개) |

### 2-2. RAW (Bronze, 15)

| # | 테이블 | 출처 API · 오퍼레이션 | 자연키 |
|---|---|---|---|
| 1 | `raw_hospitals` | 심평원 HospInfoService1 · getHospBasisList1 | `ykiho` |
| 2 | `raw_disabled_facilities` | 한국사회보장정보원 · getDisConvFaclList | `wfclt_id` |
| 3 | `raw_disabled_facility_features` | 한국사회보장정보원 · getFacInfoOpenApiJpEvalInfoList | `wfclt_id` |
| 4 | `raw_bus_stations` | 국토부 BusSttnInfoInqireService · getSttnNoList / getCrdntPrxmtSttnList | `nodeid` |
| 5 | `raw_bus_city_codes` | 국토부 BusSttnInfoInqireService · getCtyCodeList | `citycode` |
| 6 | `raw_buildings_basis` | 국토부 BldRgstHubService · getBrBasisOulnInfo | `mgm_bldrgst_pk` |
| 7 | `raw_buildings_recap_title` | 국토부 BldRgstHubService · getBrRecapTitleInfo | `mgm_bldrgst_pk` |
| 8 | `raw_buildings_title` | 국토부 BldRgstHubService · getBrTitleInfo | `mgm_bldrgst_pk` |
| 9 | `raw_buildings_floor` | 국토부 BldRgstHubService · getBrFlrOulnInfo | `(pk, flr_gb_cd, flr_no)` |
| 10 | `raw_buildings_atch_jibun` | 국토부 BldRgstHubService · getBrAtchJibunInfo | `(pk, atch_bun, atch_ji)` |
| 11 | `raw_buildings_expos_pubuse_area` | 국토부 BldRgstHubService · getBrExposPubuseAreaInfo | `source_pk_hash` (복합 SHA-256) |
| 12 | `raw_buildings_wclf` | 국토부 BldRgstHubService · getBrWclfInfo | `(pk, mode_cd)` |
| 13 | `raw_buildings_house_price` | 국토부 BldRgstHubService · getBrHsprcInfo | `(pk, std_day)` |
| 14 | `raw_buildings_expos` | 국토부 BldRgstHubService · getBrExposInfo | `mgm_bldrgst_pk` |
| 15 | `raw_buildings_jijigu` | 국토부 BldRgstHubService · getBrJijiguInfo | `(pk, jijigu_gb_cd, jijigu_cd)` |

### 2-3. 도메인 (Silver/Gold, 5) + VIEW (1)

| 테이블 | 책임 | 자연키 ← raw |
|---|---|---|
| `hospitals` | 정규화된 병원 마스터 | `ykiho` ← `raw_hospitals` |
| `disabled_facilities` | 정규화된 장애인편의시설 마스터 | `wfclt_id` ← `raw_disabled_facilities` |
| `disabled_facility_features` | 시설별 기구표 (1:N) | `(facility_id, feature_code)` ← `raw_disabled_facility_features.eval_info` 토큰화 |
| `bus_cities` | 버스 도시코드 마스터 | `city_code` ← `raw_bus_city_codes` |
| `bus_stations` | 정규화된 버스정류장 마스터 | `node_id` ← `raw_bus_stations` |
| `buildings` | 정규화된 건축물대장 표제부 (매물·출입 편의 보강) | `mgm_bldrgst_pk` ← `raw_buildings_title` |
| `v_nearby_facilities` (VIEW) | 병원 ∪ 편의시설 ∪ 정류장 — 매물 주변 시설 검색 단일 진입 | — |

## 3. 공통 raw 컬럼 규약

| 컬럼 | 타입 | 의미 |
|---|---|---|
| `id` | BIGINT UNSIGNED AUTO_INCREMENT | 내부 PK |
| `sync_job_id` | BIGINT UNSIGNED NULL FK → `batch_sync_jobs.id` | 어느 잡에서 수집됐는지 |
| `<자연키>` | VARCHAR | 외부 자연키. UNIQUE 인덱스 |
| `request_params` | JSON NULL | 호출 시 사용한 파라미터 (재현/디버깅) |
| `raw_payload` | JSON NOT NULL | API 응답 row 1건 그대로 |
| `<발췌 컬럼들>` | 각 타입 | 검색·매핑·발췌용. raw_payload와 중복이지만 인덱스 가능 |
| `fetched_at` | DATETIME(6) NOT NULL | 수집 시각 |
| `processed_at` | DATETIME(6) NULL | 도메인 테이블 반영 시각. NULL = 미가공 |
| `processing_error` | TEXT NULL | 처리 실패 메시지 (null이면 정상) |

**인덱스 패턴**:
- `UNIQUE KEY uk_<table>_<자연키>` — UPSERT 키
- `KEY idx_<table>_unprocessed (processed_at, fetched_at)` — Processor 픽업 쿼리
- `KEY idx_<table>_sync (sync_job_id)` — 잡 단위 재처리

## 4. Spring Batch 도입 시 구현 가이드

> **구현 상태(2026-05-29)**: 이 가이드대로 `HOSPITAL_SYNC` 잡(FETCH→NORMALIZE)이 구현·테스트되었다. 코드는 `backend/src/main/java/org/example/petjari/batch/`, 실행·테스트 절차는 [`../runbook/external-data-batch.md`](../runbook/external-data-batch.md). 나머지 3개 API는 이 잡을 템플릿으로 복제한다.

### 4-1. 의존성 추가

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-batch</artifactId>
</dependency>
```

→ `BATCH_JOB_INSTANCE`, `BATCH_JOB_EXECUTION`, `BATCH_STEP_EXECUTION` 등 메타 테이블은 Spring Batch가 자동 생성 (또는 `schema-mysql.sql` 적용). 이 테이블들과 우리 `batch_sync_jobs`는 별개 — Spring Batch는 잡 실행 기술 메타, `batch_sync_jobs`는 도메인 운영 메타.

### 4-2. 표준 잡 구조

각 API당 2-Step 잡:

```
Job: HOSPITAL_SYNC
├── Step 1: FETCH (API → raw_hospitals UPSERT)
│   ├── Reader  : HospitalApiItemReader (페이지네이션, 인코딩 키, 응답 파싱)
│   ├── Processor: 검증 (필수 필드, 좌표 범위)
│   └── Writer  : JdbcBatchItemWriter (INSERT ... ON DUPLICATE KEY UPDATE)
│
└── Step 2: NORMALIZE (raw_hospitals → hospitals UPSERT)
    ├── Reader  : JdbcCursorItemReader (SELECT WHERE processed_at IS NULL)
    ├── Processor: regions 매핑 (sigungu_cd로 지역 ID 조회), 좌표 보정
    └── Writer  : 복합 Writer (hospitals UPSERT + raw_hospitals.processed_at = NOW())
```

### 4-3. 권장 잡 구현 순서

| 순서 | 잡 이름 | 데이터 특성 | 비고 |
|---|---|---|---|
| 1 | `HOSPITAL_SYNC` | 전국 ~7만 건. 시도/시군구 단위 페이지네이션 | 매물 무관, 독립 적재 |
| 2 | `BUS_STATION_SYNC` | 전국 ~40만 건. citycode 단위 페이지네이션 | 매물 무관, 독립 적재 |
| 3 | `DISABLED_FACILITY_SYNC` | 전국 ~100만 건 (시설유형 74종). 시설유형/시도 조합으로 분할 | 적재 후 별도 features Step |
| 4 | `BUILDING_SYNC` | 매물 등록 시 주소 기반 단건 호출 (대량 일괄 X). 트리거형 | properties 등록 흐름에 통합 |

### 4-4. 운영 패턴

- **스케줄링**: 1·2·3은 일 1회 야간 배치 (각 API의 갱신 주기 = 일 1회). 4는 매물 등록 트리거.
- **재처리**: `UPDATE raw_<table> SET processed_at = NULL WHERE sync_job_id = ?` → Step 2 재실행.
- **장애 격리**: API 통신 실패는 `processing_error` 기록 후 다음 row 진행. 잡 단위 SUCCESS/PARTIAL/FAILED 구분.
- **모니터링**: `batch_sync_jobs` SELECT로 잡별 fetched/processed/failed 한눈에 확인.

## 5. 자연키와 멱등성

외부 API의 자연키를 UNIQUE로 고정해 idempotent upsert를 보장한다.

```sql
-- 예: 병원 적재 (Step 1 Writer)
INSERT INTO raw_hospitals (ykiho, raw_payload, yadm_nm, ..., fetched_at)
VALUES (?, ?, ?, ..., NOW(6))
ON DUPLICATE KEY UPDATE
    raw_payload = VALUES(raw_payload),
    yadm_nm     = VALUES(yadm_nm),
    fetched_at  = NOW(6),
    processed_at = NULL,           -- 재가공 트리거
    processing_error = NULL;
```

`processed_at = NULL`로 되돌리면 Step 2가 다시 픽업 → 도메인 갱신.

## 6. 좌표·주소·코드 표준화 노트

- **좌표**: API가 위/경도 순서가 제각각 (HIRA는 `XPos=경도, YPos=위도`, 장애인편의시설은 `faclLat/faclLng` 명시). raw에서는 API 원본 컬럼명 유지, 도메인 테이블에서 `latitude`/`longitude`로 통일.
- **WGS84**: 모두 WGS84 가정 (API 문서 명시). 변환 없음.
- **법정동코드**: 행정안전부 표준. 10자리 = 시도(2) + 시군구(3) + 읍면동(3) + 리(2). 단, 건축물대장 API의 `sigunguCd`는 5자리(시도+시군구), `bjdongCd`는 5자리(읍면동+리). 두 코드를 이어붙이면 10자리 완성. `regions` 테이블에 두 코드 분리 컬럼 추가됨.
- **HIRA 시도/시군구 코드**: 행정표준코드와 다른 자체 코드(`110000=서울` 등). `raw_hospitals`에 원본 보존하고 도메인 `hospitals`는 `region_id` FK로 매핑.

## 7. 보안 / 운영 노트

- **API Key**: `backend/.env`의 `DATA_GO_KR_SERVICE_KEY_ENCODED` / `DATA_GO_KR_SERVICE_KEY_DECODED` 사용. `apis.data.go.kr` 일반 인증키는 서비스별로 분리하지 않는다. 호출 방식(직접 조립 vs HTTP 클라이언트 자동 인코딩)에 맞춰 하나만 선택. [`external-api/external-api.md`](external-api/external-api.md) 참조.
- **트래픽 제한**: 모든 API가 일별 호출 제한 있음. `batch_sync_jobs`의 `last_cursor`로 분할 적재 + 재개.
- **개인정보**: 4개 API 모두 시설 공개정보로 개인정보 미포함. raw_payload JSON을 그대로 보관해도 무방.
- **백업**: raw 테이블은 큰 JSON 비중. `mysqldump --single-transaction` 시 시간 소요. 별도 백업 정책 검토 (예: raw는 월 1회, 도메인은 일 1회).

## 8. 변경 이력

| 일자 | 변경 | 비고 |
|---|---|---|
| 2026-05-29 | 최초 작성 — 4개 외부 API에 대한 Bronze/Silver 스키마 정본 도입 | `feat/external-data-tables` 브랜치 |
