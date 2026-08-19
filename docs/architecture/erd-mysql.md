# 펫자리 ERD — MySQL 8 정본

> 이 문서는 펫자리의 관계·명명·무결성 설명 정본이다. 실제 적용 순서와 DDL의 최종 정본은 `backend/src/main/resources/db/migration/V*.sql`이다.

## 1. 설계 원칙

1. 사용자 역할은 `users` 하나에서 `USER`, `AGENT`, `ADMIN`으로 관리한다. 공개 가입은 `USER`만 만들고 관리자가 역할 변경으로 `AGENT`를 부여한다.
2. 대표 펫 프로필은 사용자와 1:0..1, 매물 펫 정책과 계산 점수는 매물과 각각 1:0..1 관계다.
3. 반려동물 정책의 미확인 불리언은 `NULL`로 저장하고 `FALSE`와 구분한다.
4. 객관 카테고리 점수와 사용자 가중치를 분리하여 같은 매물을 다른 우선순위로 계산한다.
5. 외부 시설 데이터는 원천 분류를 보존하며 일반 병원·상가를 동물병원·펫 서비스로 오인하지 않는다.
6. schema 변경은 Flyway 순방향 migration으로 추가한다.

## 2. 핵심 관계

```mermaid
erDiagram
    REGIONS ||--o{ PROPERTIES : contains
    USERS ||--o| USER_PET_PROFILES : has
    USERS ||--o| AGENT_PROFILES : has
    USERS ||--o{ PROPERTIES : registers
    USERS ||--o| USER_PET_FIT_WEIGHTS : saves
    USERS ||--o{ PROPERTY_FAVORITES : marks
    USERS ||--o{ PROPERTY_VIEW_HISTORIES : views
    USERS ||--o{ PROPERTY_OFFERS : submits
    USERS ||--o{ REVIEWS : writes
    USERS ||--o{ REPORTS : reports

    PROPERTIES ||--o{ PROPERTY_IMAGES : has
    PROPERTIES ||--o{ PROPERTY_OPTIONS : has
    PROPERTIES ||--o| PROPERTY_PET_POLICIES : declares
    PROPERTIES ||--o| PROPERTY_PET_FIT_SCORES : scores
    PROPERTIES ||--o{ PROPERTY_FAVORITES : receives
    PROPERTIES ||--o{ PROPERTY_VIEW_HISTORIES : receives
    PROPERTIES ||--o{ PROPERTY_OFFERS : receives
    PROPERTIES ||--o{ CHAT_ROOMS : opens
    PROPERTIES ||--o{ REVIEWS : receives
    PROPERTIES ||--o{ REPORTS : target

    USERS ||--o{ CHAT_ROOMS : participates
    CHAT_ROOMS ||--o{ CHAT_MESSAGES : contains
    USERS ||--o{ CHAT_MESSAGES : sends
```

다이어그램은 핵심 제품 관계만 보여 준다. 알림·공지·감사, 외부 데이터와 Spring Batch 메타는 아래 카탈로그에 별도로 정리한다.

## 3. 테이블 카탈로그

### 3.1 사용자·인증

| 테이블 | 역할 | 핵심 관계 |
|---|---|---|
| `users` | 회원·중개사·관리자 계정. V22 이후 정규화 이메일 SHA-256을 재가입 방지 식별자로 보존 | 모든 사용자 소유 데이터의 부모 |
| `user_pet_profiles` | 대표 반려동물 유형·크기·마릿수·생활 요구 | `users` 1:0..1 |
| `agent_profiles` | 중개사 사무소·자격·검증 상태를 위한 확장 테이블 | `users` 1:0..1. 현재 demo seed와 조회만 있고 운영용 작성·심사 API는 없음 |
| `social_accounts` | OAuth provider 계정 연결 | `users` 1:N |
| `user_pet_fit_weights` | 7개 펫 적합도 개인 가중치 | `users` 1:0..1 |

현재 `AGENT` 권한은 `users.role` 변경으로 부여한다. `agent_profiles`의 사무소·자격 입력과 `verified` 심사를 완료해야만 권한이 활성화되는 온보딩 워크플로는 구현되지 않았다.

### 3.2 매물·탐색

| 테이블 | 역할 | 핵심 관계 |
|---|---|---|
| `regions` | 법정동·좌표 지역 마스터 | `properties`와 외부 데이터의 기준 |
| `properties` | 주소·거래·가격·면적·상태 등 매물 본체 | 사용자·지역 N:1 |
| `property_images` | 이미지 URL·정렬·왜곡 상태 | 매물 1:N |
| `property_options` | 냉장고 등 일반 6종 옵션과 AI/수동 출처 | 매물 1:N, `(property_id, option_type)` 유일 |
| `property_pet_policies` | 허용 정책·제한·추가 보증금·펫 생활 시설 | 매물 1:0..1 |
| `property_pet_fit_scores` | 7개 객관 카테고리·기본 총점·계산 상세 | 매물 1:0..1 |
| `property_favorites` | 사용자와 관심 매물 M:N | 복합 PK |
| `property_view_histories` | 사용자별 최근 본 매물 | 사용자·매물 유일 관계와 조회 시점 |

`properties.deposit_amount`, `monthly_rent`, `sale_amount`, `maintenance_fee`는 모두 원(KRW) 단위다. 프론트 등록·수정 폼이 만원 단위를 사용하더라도 API 요청 전에 `× 10,000`으로 변환한다.

### 3.3 제안·대화·후기

| 테이블 | 역할 | 핵심 관계 |
|---|---|---|
| `property_offers` | 중개사의 금액·보수·`pet_policy_visit`·메시지 제안 | 매물·중개사 N:1 |
| `chat_rooms` | 매물의 buyer·seller 채팅·거래 상태 | 매물·buyer·seller N:1, 세 값 조합 유일 |
| `chat_messages` | 채팅 메시지와 읽음 정보 | 방·발신자 N:1 |
| `reviews` | 매물 후기와 `pet_living_rating` | 매물·작성자 N:1 |
| `reports` | 매물 XOR 후기 신고를 표현할 수 있는 처리 상태 | 신고자·처리자·대상 관계. 현재 write API는 매물 신고만 제공 |
| `notifications` | 제안·채팅·운영 알림 | 수신 사용자 N:1 |

### 3.4 운영

| 테이블 | 역할 |
|---|---|
| `notices` | 공지사항 |
| `admin_audit_logs` | 관리자 조치의 전후 값과 대상 기록 |

### 3.5 외부 데이터·배치

| 테이블 | 역할 | 펫 도메인 주의 |
|---|---|---|
| `transaction_deals` | 실거래가 통합 저장 | 가격·지역 보조 데이터 |
| `buildings` | 건축물대장 보강 | 엘리베이터 등 공식 값 우선 가능 |
| `facilities` | 일반·펫 시설을 `facility_type`으로 구분하는 통합 좌표 테이블 | `VETERINARY`, `WALKING_PARK`, `PET_SERVICE`는 실제 분류된 데이터만 사용. `HOSPITAL`, `DISABLED_FACILITY`, `SCHOOL`은 펫 점수에 사용하지 않음 |
| `commercial_stores`, `region_population` | 상권·인구 분석 | 펫 서비스 분류 전에는 펫 점수로 사용하지 않음 |
| `sync_jobs`, `sync_dead_letters`, `staging_external_records` | 적재 실행·실패·staging | 배치 재시작·감사 |
| `BATCH_*` | Spring Batch 메타 | 도메인 테이블이 아님 |

V2·V5에서 생성된 `hospitals`, `schools`, `convenience_stores`, `disabled_facilities`의 데이터는 V7에서 `facilities`로 이전된 뒤 원래 테이블이 삭제됐다. 사용하지 않던 `bus_cities`, `bus_stations`도 V7에서 삭제됐다. 현재 schema 설명과 운영 SQL은 이 중간 migration 테이블을 현재 테이블로 취급하지 않는다.

## 4. 펫 도메인 상세

### 4.1 `user_pet_profiles`

| 컬럼 | 타입/제약 | 설명 |
|---|---|---|
| `user_id` | BIGINT PK/FK | 사용자와 1:0..1 |
| `primary_pet_type` | ENUM | `DOG`, `CAT`, `BOTH`, `OTHER` |
| `pet_size` | ENUM | `SMALL`, `MEDIUM`, `LARGE`, `MIXED` |
| `pet_count` | TINYINT, 1..20 | 대표 가구의 마릿수 |
| `has_mobility_needs` | BOOLEAN | 이동 지원이 필요한지 |
| `needs_quiet_home` | BOOLEAN | 조용한 주거가 중요한지 |
| `needs_nearby_vet` | BOOLEAN | 가까운 동물병원이 중요한지 |
| `needs_walking_space` | BOOLEAN | 산책 공간이 중요한지 |
| `note` | VARCHAR(500) | 보호자 메모 |

현재 구조는 가구 대표 프로필 1개다. 개체별 이름·품종·생년월일·의료 기록을 저장하지 않는다.

### 4.2 `property_pet_policies`

| 컬럼 | 타입/제약 | 설명 |
|---|---|---|
| `property_id` | BIGINT PK/FK | 매물과 1:0..1 |
| `pet_allowed` | nullable BOOLEAN | 허용/불가/미확인 |
| `allowed_pet_types` | VARCHAR(100) | API의 `string[]`을 `DOG,CAT,OTHER` 코드로 직렬화 |
| `max_pet_size` | ENUM nullable | `ANY`, `SMALL`, `MEDIUM`, `LARGE` |
| `max_pet_count` | TINYINT nullable | 허용 최대 마릿수 |
| `extra_deposit` | BIGINT nullable | 원(KRW) 단위 추가 보증금 |
| `has_elevator` | nullable BOOLEAN | 엘리베이터 |
| `has_safety_gate` | nullable BOOLEAN | 안전문 |
| `has_non_slip_floor` | nullable BOOLEAN | 미끄럼 방지 바닥 |
| `has_balcony_safety` | nullable BOOLEAN | 발코니 추락·이탈 방지 |
| `has_pet_wash_station` | nullable BOOLEAN | 펫 세척 시설 |
| `has_soundproofing` | nullable BOOLEAN | 방음 정보 |
| `note` | VARCHAR(500) | 제한·공용부 규칙 등 메모 |

`pet_allowed=TRUE`이면 허용 동물, 크기와 최소 한 마리 이상의 제한 정보가 필요하다. 현재 애플리케이션은 enum과 1~20 범위를 검증하고 DB CHECK는 필수 값·최소 구조를 방어한다. DB가 허용 동물 문자열의 모든 원소를 재검증하는 구조는 아니다.

### 4.3 `property_pet_fit_scores`

| 컬럼 | API 키 | 설명 |
|---|---|---|
| `access_score` | `access` | 출입 편의 |
| `pet_mobility_safety_score` | `petMobilitySafety` | 이동·안전 |
| `veterinary_score` | `veterinary` | 동물병원 |
| `walking_parks_score` | `walkingParks` | 산책·공원 |
| `daily_convenience_score` | `dailyConvenience` | 생활 편의 |
| `pet_services_score` | `petServices` | 펫 서비스 |
| `transit_score` | `transit` | 교통 |
| `total_score` | `totalScore` | 기본 가중치 총점 |
| `grade` | `grade` | 표시 등급 |
| `calculation_detail` | 내부 계산 상세 | 반경·주변 개수 등 JSON. 현재 점수 응답에는 직접 노출하지 않음 |
| `calculated_at` | `calculatedAt` | 계산 시점 |

카테고리 컬럼은 nullable이지만 현재 계산에서 `NULL`은 주로 확인되지 않은 정책 입력에 사용된다. 주변 시설은 미수집과 실제 0건을 모두 0점으로 저장하는 한계가 있다. `total_score`만으로 정책 허용 여부나 실제 시설 부재를 판단하지 않는다.

### 4.4 `user_pet_fit_weights`

`access_weight`, `pet_mobility_safety_weight`, `veterinary_weight`, `walking_parks_weight`, `daily_convenience_weight`, `pet_services_weight`, `transit_weight`를 저장한다. 현재 서버는 각 값을 0~100으로 clamp하고 합계 100은 요구하지 않는다. all-zero도 저장 가능하며 이때 총점은 0이다. 기본값 정본은 Java `PetFitWeights.DEFAULT`다.

### 4.5 제안·후기·신고

- `property_offers.offer_amount`, `monthly_rent`: 원(KRW) 단위
- `property_offers.brokerage_fee_rate`: 퍼센트 단위
- `property_offers.pet_policy_visit`: `POSSIBLE`, `NEGOTIABLE`, `IMPOSSIBLE`
- `reviews.pet_living_rating`: nullable 1~5
- `reports.report_type`: 문자열 코드이며 허위 정책은 `WRONG_PET_POLICY`

DB에서 신고 대상은 매물 또는 후기 중 정확히 하나여야 한다. 현재 서비스/API validation과 INSERT는 매물 신고만 제공하며 후기 신고 write 흐름은 후속 구현이다.

## 5. 호환 명명

`properties.agent_user_id`는 이전 구조에서 유지된 컬럼명이다. 현재는 애플리케이션 권한에 따라 `USER` 집주인 또는 `AGENT` 등록자를 가리킬 수 있다. 새 코드에서는 “등록자/소유자” 의미로 사용하고, 컬럼 rename은 별도 migration과 모든 mapper 계약을 함께 바꾸는 작업으로 분리한다.

## 6. 인덱스 원칙

- 공개 매물: `(status, region_id)`, 거래·매물 유형, 가격, 생성일
- 지도: 위도·경도 및 반드시 영역·limit 조건
- 펫 적합도: 총점·등급 정렬, 정책 조건 조회 빈도에 따른 보조 인덱스
- 관심·최근: 사용자 기준 최신순, 중복 방지 유일 키
- 제안: 매물·중개사 유일 관계, 상태·생성일
- 채팅·알림: 방/수신자 기준 최신순과 읽음 상태
- 신고·관리: 처리 상태와 생성일
- 외부 데이터: 원천 자연키 unique, 지역·좌표·유형 조회 인덱스

실제 실행 계획을 확인하기 전에 인덱스를 무조건 추가하지 않는다. 쓰기 비용과 데이터 크기를 함께 고려한다.

## 7. 삭제 정책

- 본인 탈퇴와 관리자 강제 탈퇴는 같은 트랜잭션을 사용한다. 사용자 행은 FK·감사 이력을 위해 soft-delete하고 원문 이메일·이름·전화번호·비밀번호를 익명화한다. 정규화 이메일 SHA-256과 소셜 provider 식별자는 재가입·재연결 방지 tombstone으로만 보존한다.
- 펫 프로필·가중치·관심 매물·최근 열람·알림과 메모리 관심 지역은 탈퇴 시 물리 삭제한다. 중개사 프로필은 FK 행을 남기되 사업자·자격·연락·주소 정보를 익명화한다.
- 탈퇴자가 소유한 매물은 제안 수신을 닫고 soft-delete하며 관련 `PENDING` 제안은 `CLOSED`로 전환한다. 익명화된 사용자 FK, 숨긴 매물, 제안·채팅·메시지·후기·신고는 거래·분쟁 감사 이력으로 보존하되 새 조회·거래·구독 대상에서는 제외한다.
- 매물 이미지·옵션·펫 정책·점수는 매물 삭제 시 cascade한다.
- 거래·후기·신고처럼 감사 가치가 있는 데이터는 soft delete 또는 `RESTRICT`를 우선한다.
- 관리자 감사 로그는 관리자 계정 삭제와 분리하여 보존할 수 있다.
- 보존한 거래·분쟁 이력의 실제 운영 보존 기간과 파기 주기는 법무·개인정보 정책으로 별도 결정해야 한다.

## 8. Migration과 snapshot

- 적용 정본: `backend/src/main/resources/db/migration/V*.sql`
- 기준 schema snapshot: [`../database/petjari-schema.sql`](../database/petjari-schema.sql)
- 배치 snapshot: [`../database/petjari-batch-ingestion-schema.sql`](../database/petjari-batch-ingestion-schema.sql)
- 점수 snapshot: [`../database/petjari-pet-fit-score-schema.sql`](../database/petjari-pet-fit-score-schema.sql)

새 DB는 빈 `petjari` schema를 만든 뒤 백엔드를 실행하여 Flyway 전체 이력을 적용한다. snapshot 파일을 먼저 수동 실행하면 Flyway와 충돌할 수 있다.

## 9. 데이터 품질 확인

- `pet_allowed=NULL`과 `FALSE`가 API에서 구분되는가
- 허용 동물 배열의 코드·중복·빈 값 validation이 일치하는가
- 금액과 마릿수 단위·범위가 명확한가
- 일반 병원 데이터가 `VETERINARY`로 잘못 분류되지 않는가
- 폐업·좌표 누락·중복 시설이 점수에 포함되지 않는가
- score 계산 시점과 정책 갱신 시점이 어긋나지 않는가
- 외부 API 실패가 시설 0개로 영구 저장되지 않는가

## 10. 관련 문서

- [펫 적합도 방법론](../product/scoring-methodology.md)
- [요구사항 정의](../requirements/requirements-definition.md)
- [환경 변수](environment-keys.md)
- [데이터베이스 파일 안내](../database/README.md)
