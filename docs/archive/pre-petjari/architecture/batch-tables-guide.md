> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 배치 가이드입니다. 현재 문서는 `docs/architecture/batch-tables-guide.md`입니다.

# Flyway & 배치 테이블 설계 — 이전 기준선 학습 가이드

> Flyway가 무엇을 해주는지, 그리고 외부 데이터 배치를 위해 늘어난 테이블들이 **왜 이렇게 설계됐고 어떻게 연결되는지** 처음 보는 사람도 이해하도록 풀어 쓴 공부용 문서.
> 정본(요약 아님)은 [`erd-mysql.md`](erd-mysql.md), [`external-data-batch-design.md`](external-data-batch-design.md). 이 문서는 그걸 **쉽게 설명**하는 학습 가이드다.

---

# Part 1. Flyway — "DB를 코드로 관리하기"

## 1.1 Flyway가 없으면 뭐가 힘든가

DB 테이블은 SQL(`CREATE TABLE …`)로 만든다. 팀 프로젝트에서 이걸 손으로 관리하면 이런 문제가 생긴다.

- A는 `users` 테이블에 컬럼을 추가했는데, B의 로컬 DB엔 그 컬럼이 없다 → "내 PC에선 되는데?"
- "이 SQL 돌렸나 안 돌렸나?" 기억에 의존 → 누구는 두 번 돌리고 누구는 빼먹음
- 운영 DB와 개발 DB의 스키마가 서로 달라짐

**즉, "어떤 SQL을, 어떤 순서로, 한 번씩만, 모두가 똑같이" 적용하는 게 어렵다.**

## 1.2 Flyway가 하는 일 (딱 3가지)

Flyway는 이걸 자동화하는 도구다.

1. **버전 매긴 SQL 파일을 순서대로 적용** — `V1 → V2 → V3 …`
2. **이미 적용한 건 다시 안 함** — 어디까지 했는지 DB에 기록해 둠
3. **앱이 켜질 때 자동 실행** — 사람이 SQL을 손으로 돌릴 필요 없음

비유하면 **게임 세이브 + 자동 업데이트**다. 어디까지 진행했는지(세이브) 알고, 새 버전이 생기면 부족한 만큼만 자동으로 채워 넣는다.

## 1.3 우리 프로젝트에서 — 어디에, 어떻게 동작하나

### 파일 위치와 이름 규칙
```
backend/src/main/resources/db/migration/
├── V1__core_schema.sql            ← 핵심 도메인 (회원·매물·후기·신고…)
├── V2__external_data_batch.sql    ← 외부 데이터 배치 인프라 + 시설 테이블
├── V3__accessibility_score.sql    ← 접근성 점수 + 사용자 가중치
├── V4__spring_batch_metadata.sql  ← Spring Batch 프레임워크 테이블
├── V5__disabled_facilities.sql    ← 장애인편의시설 + 점수 항목
├── V6__transaction_deals.sql      ← 국토부 실거래가
└── V7__unify_facilities.sql       ← 시설 4종 → facilities 통합, bus_* 제거
```

이름 규칙: **`V<번호>__<설명>.sql`** (밑줄 **2개** 주의). 번호 순서대로 적용된다.

### 언제 도나
**앱을 켤 때(부팅 시) 자동으로** 돈다. `mvn spring-boot:run`이나 IntelliJ Run 버튼을 누르면, Spring Boot가 시작되면서 Flyway가 먼저 DB를 점검하고 빠진 마이그레이션을 적용한다. 우리 부팅 로그에 이렇게 찍힌다.
```
Flyway ... Successfully validated 7 migrations
Migrating schema `petjari` to version "6 - transaction deals"
```

### 어디까지 했는지 기록 — `flyway_schema_history`
Flyway는 DB 안에 `flyway_schema_history`라는 **자기 장부 테이블**을 만들어 둔다. 우리 것을 실제로 보면:

| version | description | success | installed_on |
|---|---|---|---|
| 0 | << Flyway Baseline >> | ✅ | 2026-06-04 10:56 |
| 1 | core schema | ✅ | 10:56 |
| 2 | external data batch | ✅ | 10:56 |
| 3 | accessibility score | ✅ | 10:56 |
| 4 | spring batch metadata | ✅ | 10:56 |
| 5 | disabled facilities | ✅ | 11:36 |
| 6 | transaction deals | ✅ | 16:08 |

→ 다음에 앱을 켜면 Flyway는 "V6까지 했네, 새 파일 없네" 하고 아무것도 안 한다. V7을 추가하면 그것만 적용한다.

### 설정 (`application.yml`)
```yaml
spring:
  flyway:
    locations: classpath:db/migration   # 마이그레이션 파일 폴더
    baseline-on-migrate: true           # 기존 DB에도 적용 시작 허용
    baseline-version: 0                 # V1부터 모두 적용(잔존 객체 있어도)
```

## 1.4 황금 규칙 (초보자가 꼭 지킬 것)

> **이미 적용된 마이그레이션 파일은 절대 수정하지 않는다.**

Flyway는 각 파일의 **체크섬(지문)**을 저장한다. 이미 적용된 `V3` 파일을 한 글자라도 고치면, 다음 부팅 때 "지문이 안 맞다"며 **에러로 멈춘다**. 스키마를 바꾸고 싶으면 **새 파일 `V7__…`을 추가**한다.

- ✅ 컬럼 추가하고 싶다 → `V7__add_xxx.sql` 새로 만들기
- ❌ 기존 `V3` 파일을 직접 수정 → 빌드/부팅 실패

## 1.5 새 테이블/컬럼 추가하는 법 (실습)

1. `backend/src/main/resources/db/migration/V7__add_something.sql` 생성
2. 안에 평범한 SQL 작성:
   ```sql
   ALTER TABLE schools ADD COLUMN phone VARCHAR(20) NULL;
   ```
3. 앱 재시작 → Flyway가 V7을 자동 적용, `flyway_schema_history`에 7번 행 추가
4. 끝. 팀원도 pull 후 앱 켜면 똑같이 적용된다.

---

# Part 2. 배치 테이블 설계 — "왜 테이블이 이렇게 많아졌나"

## 2.1 큰 그림 — 왜 늘었나

펫자리의 핵심은 **접근성 점수**다. 점수를 매기려면 "이 집 주변에 병원·학교·편의시설·장애인편의시설이 몇 개 있나"를 알아야 한다. 이 정보는 우리가 만드는 게 아니라 **공공데이터(외부 API)**에 있다.

그래서 **외부 데이터를 우리 DB로 가져오는(배치) 구조**가 필요했고, 그 과정에서 테이블이 늘었다. 늘어난 테이블은 크게 **"재료 데이터"** 와 **"배치를 운영·기록하는 표"** 다.

## 2.2 데이터 흐름 한 장으로

```
 ┌─────────────┐   배치(Batch)    ┌──────────────────┐   점수 계산   ┌──────────────────────────┐
 │ 공공 API     │ ───fetch──────▶ │ 도메인 테이블      │ ──────────▶ │ property_accessibility_   │
 │ (병원/학교/   │   변환(transform) │ facilities,       │  주변 개수    │ scores (객관 점수 저장)     │
 │  실거래가 …)  │   UPSERT         │ transaction_deals │  세기        │                          │
 └─────────────┘                  │ …                 │             └──────────────────────────┘
        │                         └──────────────────┘                         │
        │   실행할 때마다 기록                  ▲                                  │ 사용자 가중치로
        ▼                                    │ 좌표(위/경도)로 반경 카운트          ▼ 실시간 합산
 ┌──────────────────────────┐                │                          ┌──────────────────┐
 │ sync_jobs (배치 실행 로그)  │                └──────────────────────────│ 화면: 내 기준 점수 │
 │ sync_dead_letters (실패함)  │                                          └──────────────────┘
 └──────────────────────────┘
```

핵심: **API → (배치가 변환) → 도메인 테이블에 바로 저장(UPSERT) → 그 데이터로 점수 계산.** 원본을 여러 단계로 쌓아두지 않고 **바로 쓸 형태로 적재(ETL 직적재)** 한다.

## 2.3 테이블 5그룹 (한눈에)

| 그룹 | 테이블 | 한 줄 역할 | 만든 마이그레이션 |
|---|---|---|---|
| **A. 핵심 도메인** | users, properties, property_accessibility, property_images, property_favorites, reviews, reports, agent_profiles, admin_audit_logs | 펫자리 서비스 본체(회원·매물·후기·신고) | V1 |
| **B. 외부 시설(점수 재료)** | **facilities**(병원·학교·편의·장애인편의 통합), buildings | 공공데이터로 채우는 "주변 시설" | V2, V5, **V7 통합** |
| **C. 배치 운영(2종)** | ① sync_jobs, sync_dead_letters, staging_external_records ② batch_job_execution, batch_step_execution … | 배치가 **언제/무엇을** 했는지 기록 | V2 / V4 |
| **D. 점수** | property_accessibility_scores, user_accessibility_weights | 계산된 점수 + 사용자별 가중치 | V3 |
| **E. 실거래가** | transaction_deals | 국토부 실거래가(점수 미리 계산 포함) | V6 |
| **공통 허브** | regions | 모든 위치 데이터의 지역 연결 키 | V1/V2 |

## 2.4 그룹별 상세 + 왜 이렇게

### 그룹 B — 외부 시설 테이블 (점수의 재료)
병원·학교·편의·장애인편의는 **모양이 거의 똑같다**: 이름, 주소, **위도/경도**, `region_id`, 그리고 출처 추적용 컬럼(`content_hash`, `synced_at`). 그래서 **V7에서 `facilities` 한 테이블로 통합**했다. `facility_type`(VARCHAR) 컬럼으로 종류를 구분하고, 타입별 부가 컬럼(진료종별/학교급/브랜드 등)은 `attributes`(JSON)에 담는다.

- **왜 위도/경도가 핵심?** 점수는 "매물 좌표 반경 2km 안에 몇 개"로 매긴다. 그래서 시설마다 좌표가 꼭 있어야 한다.
- **왜 통합했나?** 점수 계산이 4종을 동일하게 취급(반경 카운트)하므로, 종류별 테이블을 따로 둘 이유가 없다. 통합 후 점수 쿼리가 **4번 → 1번**(`GROUP BY facility_type`)으로 줄고, 새 시설종류는 행만 추가하면 된다(테이블 추가 X).
- `buildings`(건축물대장)는 결이 다르다 — 매물의 **엘리베이터 수** 같은 "건물 자체" 정보를 보강하는 용도.

### 그룹 C — 배치 운영 테이블 ★ (헷갈리기 쉬움: 두 종류가 있다)

여기가 초보자가 가장 헷갈리는 부분이다. **"배치 관련 표"가 두 세트** 있는데 목적이 다르다.

**① 우리가 만든 ETL 컨트롤 테이블** (V2 — 비즈니스 관점 로그)
| 테이블 | 역할 | 비유 |
|---|---|---|
| `sync_jobs` | 배치 1번 실행 = 1행. 몇 건 받아 몇 건 넣었나, 성공/실패, 에러메시지 | **택배 송장** (이번 배송 내역) |
| `sync_dead_letters` | 적재 실패한 **건만** 따로 보관(나중에 재시도/조사) | **반송 보관함** |
| `staging_external_records` | (선택) 원본을 잠깐 받아두는 임시 버퍼. 우리는 메모리에서 바로 처리해서 **현재 거의 미사용** | **임시 하차장** |

> 장애인편의 쿼터가 걸렸는지 같은 걸 **`sync_jobs`만 봐도** 안다. (`status=FAILED`, `error_message='429 … quota exceeded'`)

**② Spring Batch 프레임워크가 자동 관리하는 메타 테이블** (V4 — 기술 관점 상태)
`batch_job_execution`, `batch_step_execution`, `batch_job_instance` … 이건 우리가 쓰는 **Spring Batch라는 라이브러리가 자기 동작을 위해 요구하는 표**다. (중단된 배치 재시작, 청크 단위 처리 상태 등)

- 우리가 직접 읽고 쓰는 게 아니라 **프레임워크가 알아서** 쓴다.
- V4는 그 라이브러리가 제공하는 **공식 스키마를 그대로** 넣은 것뿐.

> **요약: `sync_jobs` = 우리 말로 "무슨 데이터를 동기화했나"(우리가 봄). `batch_*` = Spring Batch의 내부 살림(프레임워크가 봄).**

### 그룹 D — 점수 테이블 (설계의 핵심 아이디어)

| 테이블 | 담는 것 |
|---|---|
| `property_accessibility_scores` | 매물별 **객관 점수**(엘베/휠체어/경사로/병원/학교/편의/장애인편의 카테고리별 0~100) |
| `user_accessibility_weights` | **사용자별 가중치**(나는 엘베가 중요, 너는 병원이 중요) |

**왜 둘로 나눴나? — 펫자리의 핵심 설계다.**
- **카테고리별 객관 점수는 미리 계산해서 저장**한다(누구에게나 같은 값. 무거운 좌표·반경 계산은 한 번만).
- **종합 점수는 저장하지 않는다.** 대신 `객관점수 × 내 가중치`를 **화면에서 실시간 합산**한다.
- 그래서 사용자가 슬라이더로 가중치를 바꾸면 **즉시 재정렬**된다. (일반인·장애인이 같은 데이터로 각자 다른 순위를 본다)

### 그룹 E — 실거래가 `transaction_deals`
국토부 실거래가(아파트/연립 × 매매/전월세 4종). 특이점:
- 실거래가엔 좌표가 없어 **법정동 중심 좌표로 근사**(동마다 1번만 지오코딩).
- **주변시설 점수를 적재할 때 미리 계산해서 같이 저장**(`hospital_score` 등). 건물 항목(엘베 등)은 데이터가 없어 비움.

## 2.5 테이블이 어떻게 연결되나 (관계도)

펫자리 DB는 **3개의 허브**를 중심으로 별처럼 연결된다.

```
                      ┌──────────┐
         facilities ───┤ regions  ├───── buildings
   transaction_deals ──┤ (지역 허브) ├
                      └────┬─────┘
                           │ region_id
                      ┌────┴─────┐
                      │properties│  ◀── 매물 = 도메인 허브
                      └────┬─────┘
        property_accessibility · _scores · _images · _favorites · reviews · reports
                           │
                      ┌────┴─────┐
                      │  users   │  ◀── 회원 허브
                      └──────────┘
        agent_profiles · favorites · weights · reports · reviews · audit_logs
```

- **regions(지역 허브)**: 모든 위치 데이터(시설·매물·실거래)가 `region_id`로 지역을 가리킨다. "이 데이터가 어느 동인가"의 기준.
- **properties(매물 허브)**: 접근성 입력·점수·사진·찜·후기·신고가 전부 매물에 매달린다.
- **users(회원 허브)**: 중개사 프로필·찜·가중치·신고·후기·관리자 로그가 회원에 매달린다.

> 참고: 현재 `regions`는 거의 비어 있고(시드 1행), 시설들의 `region_id`도 대부분 NULL이다. 점수는 **좌표(위/경도) 기반 반경 검색**으로 동작하므로 당장은 문제없고, `region_id`는 행정코드 매핑이 붙으면 채워진다.

## 2.6 핵심 설계 결정 5가지 (면접/발표용 "왜")

1. **ETL 직적재 (메달리온 안 씀)** — 공공 API 원본을 Bronze/Silver/Gold로 여러 층 쌓지 않고, **변환해서 바로 도메인 테이블에 UPSERT**. 이유: 우리는 데이터레이크가 아니라 **운영 DB(OLTP)**다. 원본 영구보관 대신 "실패한 것만"(`sync_dead_letters`) 남긴다. → 단순·가벼움.
2. **멱등성(idempotency) = `content_hash` / `source_hash`** — 같은 배치를 두 번 돌려도 **중복이 안 쌓이고 갱신만** 된다. 의미 있는 필드들을 SHA-256으로 묶은 지문을 유니크 키로 써서 `INSERT … ON DUPLICATE KEY UPDATE`. → 안심하고 재실행 가능.
3. **운영 로그 2종 분리** — 비즈니스 로그(`sync_jobs`)와 프레임워크 상태(`batch_*`)는 목적이 달라 섞지 않는다.
4. **지역 허브(`regions`)** — 모든 위치 데이터가 같은 지역 키를 공유하도록 설계(추후 지역 단위 집계·조인에 유리).
5. **객관 점수 저장 + 가중치 실시간** — 무거운 계산은 미리(저장), 개인화는 가볍게(실시간). 개개인이 다른 순위를 보는 펫자리의 정체성.

## 2.7 초보자 용어 사전

| 용어 | 뜻 |
|---|---|
| **마이그레이션(migration)** | DB 스키마를 바꾸는 SQL 한 묶음(파일 하나) |
| **배치(batch)** | 대량 데이터를 모아서 한 번에 처리하는 작업(여기선 공공 API 적재) |
| **ETL** | Extract(가져오기)·Transform(변환)·Load(적재) |
| **UPSERT** | 있으면 UPDATE, 없으면 INSERT (`ON DUPLICATE KEY UPDATE`) |
| **멱등성** | 여러 번 실행해도 결과가 같음(중복 안 생김) |
| **DLQ (Dead Letter Queue)** | 처리 실패한 건만 따로 모으는 곳(`sync_dead_letters`) |
| **지오코딩** | 주소 → 위도/경도 좌표로 변환 |
| **content_hash / source_hash** | 데이터의 "지문". 바뀌었는지 판별·중복 방지 |

---

## 더 읽기 (정본 문서)
- 전체 ERD 정본: [`erd-mysql.md`](erd-mysql.md)
- 배치 설계 의도(메달리온→ETL 재설계 이유): [`external-data-batch-design.md`](external-data-batch-design.md)
- 점수 모델(개념): [`../product/livability-score.md`](../product/livability-score.md) · 점수 스키마: [`../database/petjari-pet-fit-score-schema.sql`](../database/petjari-pet-fit-score-schema.sql)
- 실행·적재·팀원 셋업: [`../runbook/external-data-batch.md`](../runbook/external-data-batch.md)
