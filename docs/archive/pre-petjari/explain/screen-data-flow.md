> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# 마루 화면–데이터 흐름 정의서

> 각 화면이 **어떤 데이터를 어디서(API·DB 테이블) 가져와 어디에 쓰는지** 정리한다. ERD([`../architecture/erd-mysql.md`](../architecture/erd-mysql.md))·화면정의서와 나란히 본다. 핵심 구현 화면 중심이며, placeholder와 별도 주의 흐름은 §6에 요약한다.

## 1. 읽는 법 (범례)

- **API base**: 모든 경로 앞에 `/maru/api` 가 붙는다. (표에는 생략, 예: `/properties` = `/maru/api/properties`)
- **인증**: JWT Bearer 토큰 기반. 화면 진입 권한은 라우터 `meta`가 제어하고, API 요청은 `Authorization` 헤더로 인증한다.
- **흐름 방향**:
  - 읽기 `R` = DB → 화면 (조회/표시)
  - 쓰기 `W` = 화면 → DB (생성/수정/삭제)
- **테이블**: ERD 정본 기준. `JOIN`으로 함께 읽는 보조 테이블은 괄호로 표기.

```
화면  ──(사용자 동작)──▶  API 엔드포인트  ──▶  Service/Repository  ──▶  DB 테이블(R/W)
```

---

## 2. 화면 ↔ 핵심 테이블 매트릭스

| 화면 | users | properties | property_accessibility(_scores) | property_images | property_favorites | user_accessibility_weights | reviews | reports | facilities | transaction_deals | regions |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| 회원가입/로그인 | **W/R** | | | | | | | | | | |
| 회원정보 | R/W | | | | | | | | | | |
| 지도 탐색 | | R | R | R | R/W | R/W | R | | R | | R |
| 매물 등록 | | **W** | **W** | **W** | | | | | (R) | | R |
| 매물 관리 | | R/W | R/W | R/W | | | | | | | R |
| 관심 매물 | | R | R | R | R/W | | | | | | |
| 접근성 점수 | | R | R | | | R/W | | | | R | R |
| 주변 시설 | | R | | | R | | | | R | | |
| 후기·검증 | (R) | (R) | | | | | R | | | | |
| 신고하기 | (R) | (R) | | | | | | R/W | | | |
| 회원 관리(관리자) | R/W | | | | | | | | | | |
| 중개사 관리(관리자) | R/W (+agent_profiles) | | | | | | | | | | |
| 매물 승인(관리자) | | R/W | | | | | | | | | |
| 신고 처리(관리자) | | | | | | | | R/W | | | |

> 셀의 `R/W`는 그 화면이 해당 테이블을 읽고/쓰는지를 뜻한다. 괄호 `(R)`는 JOIN/표시용 보조 읽기.

---

## 3. 핵심 화면별 데이터 흐름

### 3.1 회원가입 · 로그인 · 비밀번호 찾기 (`/signup`, `/login`, `/find-password`)

> FR: 인증 기반. 모든 개인화의 출발점.

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 회원가입 | `/auth/signup` | POST | `users` **W** | 입력값 → `password_hash`(BCrypt 해시) 저장 |
| 로그인 | `/auth/login` | POST | `users` **R** | 이메일로 조회 → 해시 비교 → JWT 발급 |
| 비밀번호 찾기 | `/auth/find-password` | POST | `users` **R** | 이메일/정보 확인 |
| 로그인 상태 확인 | `/auth/me` | GET | `users` **R** | Bearer 토큰 → 현재 사용자 |

- 가입 시 `status='ACTIVE'`, `role='USER'` 기본. `user_accessibility_weights`는 **만들지 않음**(개인화 설정 시 지연 생성).
- 비밀번호는 평문 저장 안 함 → `password_hash`만 저장(되돌리기 불가).

### 3.2 회원 정보 (`/member`) — 내 활동

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 내 정보 조회 | `/member` | GET | `users` **R** | 인증 principal 사용자 정보 |
| 정보 수정 | `/member` | PUT | `users` **W** | 이름·전화·비밀번호 변경 |
| 회원 탈퇴 | `/member` | DELETE | `users` **W** | `status='WITHDRAWN'`, `withdrawn_at` 기록(소프트 삭제) |

- 탈퇴는 행 삭제가 아니라 **상태 딱지 변경**(FK로 엮인 후기·신고 보존).

### 3.3 지도 탐색 (`/map`) — FR-036~038 · 가장 데이터가 많은 화면

> 지도 위에 매물·실거래·주변시설을 겹쳐 보고, 클릭 시 접근성 점수·후기를 본다.

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 매물 목록 | `/properties` | GET | `properties` **R** (+`regions`, `property_accessibility_scores`, `property_images`) | 지도 영역/필터로 조회 |
| 관심 매물 ID | `/favorites/property-ids` | GET | `property_favorites` **R** | 하트 표시용 |
| 관심 추가/해제 | `/favorites/{id}` | POST/DELETE | `property_favorites` **W** | 하트 토글 |
| 매물 접근성 점수 | `/properties/{id}/accessibility-score` | GET | `property_accessibility_scores` **R** + `user_accessibility_weights` **R** | 저장된 카테고리 점수 + 내 가중치 → 개인화 종합 |
| 매물 후기 | `/properties/{id}/reviews` | GET | `reviews` **R** | 클릭한 매물 후기 |
| 내 가중치 조회/저장 | `/me/accessibility-weights` | GET/PUT | `user_accessibility_weights` **R/W** | 슬라이더로 가중치 조정 |
| 좌표 기준 데이터 | `/sigungu-coords`, `/explore-stores`, `/hospitals` | GET | `regions` **R**, `facilities`/외부 **R** | 지도 중심·주변 시설 |

- 개인화 점수: **카테고리 점수는 DB에서 읽고**, 종합점수는 **내 가중치로 즉석 가중평균** → 같은 매물도 사람마다 점수 다름.

### 3.4 매물 등록 (`/properties/new`) — FR-008,013~018 · 중개사

> 한 번의 등록이 **여러 테이블에 동시에 쓰고**, 점수 산정까지 연쇄로 일어난다.

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 매물 등록 | `/properties` | POST | `properties` **W**, `property_accessibility` **W**, `property_images` **W** | 기본정보+접근성+이미지 한 폼 |
| (연쇄) 점수 산정 | 내부 호출 | — | `property_accessibility_scores` **W** (+`facilities` R, `buildings` R) | 등록 직후 `recalculate` 자동 |

**연쇄 흐름:**
```
폼 제출 → properties INSERT (status=PENDING/ACTIVE)
        → property_accessibility INSERT (문폭·경사로 등 입력값)
        → property_images INSERT (사진 N장)
        → [점수 산정] property_accessibility 입력 + buildings(엘베) + facilities(반경 2km 개수)
                     → 산식 → property_accessibility_scores UPSERT
```
- 점수 산정은 **fail-soft**: 실패해도 매물 등록은 성공(점수는 파생 데이터).
- `region_id`(필수), `agent_user_id`(필수 = 등록 중개사), `building_pk`(선택).

### 3.5 매물 관리 (`/properties/manage`) — FR-011,012,048~050 · 중개사

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 내 매물 목록 | `/properties/mine` | GET | `properties` **R** (`WHERE agent_user_id=나`) | 등록자 본인 것만 |
| 내 매물 상세 | `/properties/mine/{id}` | GET | `properties`(+`property_accessibility`, `property_images`) **R** | 수정 폼 채우기 |
| 매물 수정 | `/properties/{id}` | PUT | `properties`/`property_accessibility`/`property_images` **W** → 점수 재산정 | 수정 시 점수도 갱신 |
| 매물 삭제 | `/properties/{id}` | DELETE | `properties` **W** | `deleted_at` 소프트 삭제 |

### 3.6 관심 매물 (`/favorites`) — FR-007 · 내 활동

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 관심 목록 | `/favorites` | GET | `property_favorites` **R** JOIN `properties`(+점수·이미지) | 내가 찜한 매물 카드 |
| 관심 해제 | `/favorites/{id}` | DELETE | `property_favorites` **W** | 행 삭제 |

- `property_favorites`는 `(user_id, property_id)` 복합 PK = 사용자↔매물 **M:N** 연결 테이블.

### 3.7 접근성 점수 (`/accessibility/scores`) — FR-025~028 · 개인화 핵심

> 내 가중치를 조정하고, 매물·실거래를 **내 기준 점수 순**으로 본다.

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 내 가중치 조회 | `/me/accessibility-weights` | GET | `user_accessibility_weights` **R** | 없으면 DEFAULT |
| 내 가중치 저장 | `/me/accessibility-weights` | PUT | `user_accessibility_weights` **W** | 슬라이더 → UPSERT(지연 생성) |
| 점수순 검색 | `/accessibility-search` | GET | `properties`+`property_accessibility_scores` **R**, `transaction_deals` **R** | 지역 필터 → 카테고리 점수 목록 |

- 매물(`properties`)과 실거래(`transaction_deals`) 둘 다 카테고리 점수를 갖고 있어 **한 목록에 섞어** 표시.
- 종합점수·정렬은 **내 가중치로 프론트/서비스가 계산**.

### 3.8 주변 시설 (`/nearby-facilities`) — LFR-001~010

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 관심 매물 기준점 | `/favorites` | GET | `property_favorites` **R** JOIN `properties` | 어느 매물 주변을 볼지 |
| 주변 시설 조회 | `/hospitals`, `/explore-stores` 등 | GET | `facilities` **R** | 매물 좌표 반경 내 병원·편의시설 |

- 점수 산정의 `facilities` 데이터를 **사용자가 직접 지도로** 확인하는 화면.

### 3.9 후기·검증 (`/reviews`) — FR-044,045 · 커뮤니티

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 후기 목록 | `/reviews` | GET | `reviews` **R** (+`users`, `properties` 표시) | 접근성 방문 후기 |
| 매물별 후기 | `/properties/{id}/reviews` | GET | `reviews` **R** | (지도 상세에서도 호출) |

### 3.10 신고하기 (`/reports/new`) — FR-046,047 · 커뮤니티

| 동작 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 신고 목록 | `/reports` | GET | `reports` **R** | 내 신고 현황 |
| 매물 신고 | `/reports/properties/{id}` | POST | `reports` **W** | 허위/부정확 신고 접수(`status=RECEIVED`) |

- `reports`는 `property_id`·`review_id`가 **둘 다 nullable** → 매물 신고면 review_id 비움(선택 FK).

### 3.11 관리자 화면 4종 (`/admin/*`) — FR-051~055

| 화면 | API | HTTP | 테이블(R/W) | 흐름 |
|---|---|---|---|---|
| 회원 관리 | `/admin/users?role=` | GET / PATCH `/role` / DELETE | `users` **R/W** | 조회·권한변경·삭제 |
| 중개사 관리 | `/admin/users?role=AGENT` | GET/PATCH/DELETE | `users`(+`agent_profiles`) **R/W** | 중개사 부가정보 포함 |
| 매물 승인 | `/admin/properties` | GET / PATCH `/status` / DELETE | `properties` **R/W** | `status` PENDING→ACTIVE/REJECTED |
| 신고 처리 | `/admin/reports` | GET / PATCH `/status` | `reports` **W** | `status`·`handled_by`·`result_message` |

- 매물 승인은 `properties.status`·`rejection_reason`을 바꾸는 화면 → 지도/검색 노출 여부를 결정.

---

## 4. End-to-End 시나리오 (데이터가 화면을 가로지르는 흐름)

### 시나리오 A. 매물 등록 → 점수 → 탐색
```
[중개사] 매물 등록 화면
   POST /properties → properties + property_accessibility + property_images (W)
        └ 자동 recalculate → facilities(반경개수 R) + buildings(엘베 R)
                            → property_accessibility_scores (W)
[관리자] 매물 승인 화면
   PATCH /admin/properties/{id}/status → properties.status = ACTIVE (W)
[사용자] 지도 탐색 화면
   GET /properties → 위에서 만든 매물·점수·이미지 표시 (R)
   GET /properties/{id}/accessibility-score + 내 가중치 → 개인화 점수 (R)
```

### 시나리오 B. 개인화 가중치가 점수에 반영되는 흐름
```
[사용자] 접근성 점수 화면에서 슬라이더 조정
   PUT /me/accessibility-weights → user_accessibility_weights (W, 지연 생성)
[같은/다른 화면] 매물 점수 조회
   GET /properties/{id}/accessibility-score
     → property_accessibility_scores(카테고리 점수 R)
     → user_accessibility_weights(내 가중치 R)
     → 정규화 가중평균 → 화면마다 "내 기준" 종합점수
```

### 시나리오 C. 외부 공공데이터 → 점수 재료 (배치, 화면 밖)
```
[배치] sync_jobs 시작 → API 수집 → staging_external_records (W)
     → 변환·content_hash 비교 → facilities / buildings / transaction_deals (W)
     → recalculateAll → property_accessibility_scores 전체 갱신 (W)
[사용자] 지도/주변시설 화면에서 그 결과를 봄 (R)
```
> 배치 테이블(`sync_jobs`·`staging_external_records`·`sync_dead_letters`)은 **화면이 직접 안 읽는다.** `facilities`·`transaction_deals`를 통해 간접적으로 화면에 닿는다.

---

## 5. 데이터 출처 한눈에 (어떤 데이터가 어디서 오나)

| 데이터 | 출처 | 화면 |
|---|---|---|
| 회원·중개사 | 사람 입력(가입) | 가입/회원/관리자 |
| 매물 기본·가격·위치 | **집주인 또는 중개사 입력** | 매물 등록/관리 |
| 매물 접근성 측정값(문폭·경사로) | **집주인/중개사 입력 또는 실측** | 매물 등록 |
| 엘리베이터·층수 | **건축물대장(buildings)** 자동 | 매물 등록(보강) |
| 주변 병원·학교·편의·장애인시설 | **공공 API 배치(facilities)** | 지도/주변시설/점수 |
| 실거래가 | **국토부 RTMS 배치(transaction_deals)** | 접근성 점수/검색 |
| 접근성 점수 | 위 입력+배치를 **산식으로 계산** | 지도/점수/관심 |
| 개인화 가중치 | **사용자 설정** | 접근성 점수 |
| 매물 옵션 | **사진 AI 인식 + 사용자 수정** | 매물 등록/상세 |
| 사진 왜곡 여부 | **ai-service 판정** | 매물 이미지 메타 |
| 제안·채팅·알림 | **사용자 거래 활동** | 제안/채팅/알림 |

---

## 6. Placeholder·주의 화면 (요약)

### 6.1 Placeholder — `FeaturePlaceholderPage` (독립 화면 데이터 흐름 없음)

현재 `FeaturePlaceholderPage`로 연결되는 독립 화면은 다음이다.

| 라우트 | 상태 |
|---|---|
| `/accessibility/checklist` | 실제 접근성 입력은 매물 등록/수정 플로우에서 처리 |
| `/accessibility/image-analysis` | 현재 AI는 매물 등록의 옵션 인식·사진 왜곡 감지에 사용 |
| `/accessibility/reports` | 점수·비교 화면이 리포트 역할 일부를 대체 |

### 6.2 별도 주의 흐름
| 화면 | API | 테이블/출처 |
|---|---|---|
| 실거래가 단지 | `/deal-complexes`, `/deal-complexes/detail` | `transaction_deals`, `regions` |
| 주변 시설·상권 | `/hospitals`, `/disabled-facilities`, `/schools`, `/explore-stores` | `facilities`, `commercial_stores`, 외부/CSV 데이터 |
| 공지사항 | `/notices` | `notices` |
| 보도자료 | `/news` | Google News RSS 캐시 |
| 알림 | `/notifications` | `notifications` |

---

## 7. 변경 이력

| 일자 | 변경 | 비고 |
|---|---|---|
| 2026-06-05 | 최초 작성 — 핵심 구현 화면 데이터 흐름 매핑 | docs/screen-data-flow |
