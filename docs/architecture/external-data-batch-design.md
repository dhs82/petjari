# 외부 데이터 배치 적재 — DB 설계 (현업 기준)

> 공공 open-data를 배치로 수집해 통합 `facilities`, `buildings`, `transaction_deals` 등에 저장하는 구조의 정본 설계. V2 단계 snapshot은 [`../database/petjari-batch-ingestion-schema.sql`](../database/petjari-batch-ingestion-schema.sql)이며 현재 구조는 V7 이후 migration까지 적용해야 한다. 일반 병원·장애인 편의시설 원천을 동물병원·공원·펫 서비스 데이터로 치환하지 않는다.

## 1. 왜 "메달리온 in MySQL"을 버렸나

이전 [`../archive/pre-petjari/database/legacy-external-schema.sql`](../archive/pre-petjari/database/legacy-external-schema.sql)는 Bronze(`raw_*` 17개)→Silver/Gold→VIEW 의 **메달리온(레이크하우스) 패턴**을 운영 MySQL 안에 구현했다. 재검토 결과 이는 **패턴 오적용**이다.

- 메달리온은 객체 스토리지(S3) + Spark/Delta + 웨어하우스(Snowflake/BigQuery)에서 **분석·BI·ML** 을 위해 쓰는 레이크하우스 개념이다. Bronze는 "레이크"에 사는 불변 원본이다.
- 그 Bronze를 **앱 서빙용 OLTP MySQL** 안에 영구 모델링 테이블로 두면:
  - 운영 DB 비대화 → 백업/복구 비용·시간 증가, OLTP 서빙과 ETL 관심사 혼재.
  - 외부 API 오퍼레이션마다 테이블 1개 = 외부 API 스키마에 DB가 강결합. API 변경 시 스키마 마이그레이션 발생.
  - 영구 raw 보관의 **다운스트림 소비자가 없음**(분석/ML 부재) → YAGNI.

**유지할 것**(이건 패턴 무관하게 현업 표준): 자연키 멱등 UPSERT, 잡 실행 로그, 증분 처리, 원본 페이로드의 디버그/리플레이 보관.
**버릴 것**: 운영 MySQL 내 영구 per-operation raw 테이블, 모델링된 Bronze 레이어.

## 2. 채택 설계 — "ETL → 운영 직적재" (방식 ①)

규모(단일 MySQL·MVP)에 맞는 표준. 배치가 API를 가져와 **메모리에서 변환**하고 **clean 도메인 테이블에 바로 UPSERT**한다. 원본은 영구 모델링하지 않는다.

```text
공공 API ──fetch──> [Spring Batch: Reader→Processor]
                          │  (메모리 변환·검증)
                          ▼
                    통합 테이블 UPSERT (facilities/buildings/...)  ← 앱이 서빙
                          │
              실패 건만 ──┴──> sync_dead_letters (재시도/조사)
              실행 메타 ─────> sync_jobs (1 run = 1 row)
```

### 2-1. 3개 레이어(테이블 그룹)

| 레이어 | 테이블 | 성격 | 영구성 |
|---|---|---|---|
| **서빙(도메인)** | `facilities`, `buildings`, `transaction_deals` 등 | 앱이 직접 조회. 자연키 UNIQUE + 출처/해시 컬럼 | 영구 |
| **ETL 컨트롤** | `sync_jobs`, `sync_dead_letters` | 운영 메타. 잡 추적 + 실패 DLQ | 영구(운영 보존) |
| **스테이징(선택)** | `staging_external_records` | 단일 제네릭 버퍼(schema-on-read JSON). fetch/load 분리·리플레이용 | **임시**(처리 후 삭제/TTL) |

→ 17개 raw 테이블이 **컨트롤 2 + (선택)스테이징 1** 로 줄고, 모델링 부담이 도메인에만 남는다.

### 2-2. 도메인 테이블 표준 컬럼 (멱등·증분·출처)

| 컬럼 | 용도 |
|---|---|
| `external_id` / `mgm_bldrgst_pk` 등 UNIQUE key | 외부 자연키 — UPSERT 멱등 키 |
| `source` | 출처 식별 ('HIRA','EDU_SCHOOL','SBIZ_STORE',...) |
| `content_hash CHAR(64)` | 의미 필드 SHA-256. **변경 없으면 UPDATE 스킵**(불필요한 churn·updated_at bump 방지) |
| `synced_at` | 마지막 동기화(=마지막으로 API에 존재 확인) 시각 |
| `created_at`, `updated_at` | 표준 |

증분/삭제 감지: 잡마다 `synced_at` 갱신 → 특정 잡 이후 `synced_at`이 안 바뀐 row는 **소스에서 사라진 것**으로 보고 비활성/삭제 판단(soft).

### 2-3. 원본(raw)이 정말 필요하면

플레이키한 공공 API 리플레이/감사가 필요할 때만. 영구 모델링 테이블이 아니라:
- **단일 제네릭** `staging_external_records`(JSON blob, schema-on-read)에 적재 후 처리 완료분은 **TTL 삭제**, 또는
- **파일/객체 스토리지**(`s3://.../{source}/{yyyymmdd}/...jsonl`)에 덤프.

per-operation 모델링 테이블로 두지 않는다.

## 3. 인덱스·지오쿼리

- 도메인 테이블: `UNIQUE(external_id)`, `KEY(latitude, longitude)`, `KEY(region_id)`.
- 펫 적합도 주변 시설 계산은 `(latitude, longitude)` B-tree **bbox**로 후보를 줄인 뒤 MySQL `ST_Distance_Sphere`를 적용해 실제 2km 원형 반경만 센다. bbox 단독 결과를 반경 결과로 사용하지 않는다.
- 대량화(수십만 row) 시 **`POINT` 컬럼 + `SPATIAL INDEX`(R-tree)** 로 후보 탐색을 최적화하되 정확 거리 조건은 유지한다.

## 4. Spring Batch 매핑

| 단계 | 구현 |
|---|---|
| Reader | 공공 API 페이지 호출(HTTP), item 단위 emit |
| Processor | 검증·정규화·`content_hash` 계산. 실패 시 `sync_dead_letters`로 분기 |
| Writer | 도메인 테이블 `INSERT ... ON DUPLICATE KEY UPDATE`(해시 동일 시 no-op) |
| Listener | `sync_jobs` row 시작/종료·카운트 기록, `last_cursor`로 재개 |

스테이징 테이블은 **기본 미사용**(메모리 청크 처리). fetch와 load를 시간 분리해야 할 때만 도입.

## 5. 기존 파일 처리

- 이전 17개 raw-table schema는 archive로 이동하고 신규 적용을 금지한다.
- 병원·장애인 편의시설 배치는 이름과 원천 모델을 유지하지만 writer는 통합 `facilities`에 각각 `HOSPITAL`, `DISABLED_FACILITY` 유형으로 UPSERT한다. V7에서 삭제된 옛 타입별 테이블을 직접 조회하거나 기록하지 않는다.

## 변경 이력

| 일자 | 변경 | 비고 |
|---|---|---|
| 2026-06-04 | 메달리온(in-MySQL) → ETL 직적재로 재설계 | 이전 기준선 |
