> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# 마루 코드베이스 입문 가이드

> 이 문서는 마루(MARU) 프로젝트의 실제 코드를 처음 읽는 사람을 위해 작성한 상세 해설이다.
> 설명 기준은 현재 리포지토리의 백엔드, 프론트엔드, DB 마이그레이션, 테스트, 스크립트 코드다.

## 1. 이 문서를 읽는 법

코딩을 처음 배우는 사람에게 프로젝트는 보통 세 가지가 한꺼번에 몰려와서 어렵다.

1. 화면을 만드는 코드
2. 데이터를 처리하는 서버 코드
3. 데이터를 저장하는 DB 구조

마루도 이 세 가지가 같이 움직인다. 예를 들어 사용자가 지도에서 매물을 누르면 다음 흐름이 생긴다.

```text
브라우저 화면
  -> Vue 페이지/컴포넌트
  -> frontend/src/api.js
  -> /maru/api/... HTTP 요청
  -> Spring Controller
  -> Service
  -> Repository
  -> MySQL
  -> JSON 응답
  -> Vue 화면 갱신
```

이 문서는 먼저 전체 구조를 설명하고, 그 다음 백엔드, 프론트엔드, DB, 테스트, 스크립트 순서로 내려간다. 마지막에는 대표 기능을 따라가며 어떤 파일을 보면 되는지 정리한다.

## 2. 프로젝트 한 줄 요약

마루는 접근성이 필요한 사람과 가족이 엘리베이터, 경사로, 출입문 폭, 병원/학교/편의시설 접근성 같은 조건으로 매물을 찾고, 집주인이 직접 매물을 올리면 여러 중개사가 경쟁 제안하는 부동산 플랫폼이다.

현재 코드는 크게 두 축으로 나뉜다.

| 축 | 실제 코드에서 하는 일 |
|---|---|
| 접근성 기반 매물 탐색 | 매물, 주변 시설, 건축물 정보, 접근성 점수를 지도/검색/추천에 사용 |
| 역경매 제안 | 집주인이 직접 올린 매물에 중개사가 중개 조건과 금액을 제안 |

기술 스택은 Spring Boot 3.4, Vue 3, Vite, MySQL이다. 문서 일부에는 MyBatis/JPA 언급이 남아 있지만, 현재 백엔드 코드의 DB 접근은 주로 `JdbcTemplate`과 `NamedParameterJdbcTemplate`를 사용한다.

## 3. 루트 폴더 구조

```text
maru/
  backend/          Spring Boot 서버
  frontend/         Vue 3 웹 앱
  docs/             제품/요구사항/아키텍처/컨벤션/DB 문서
  prompts/          슬래시 커맨드 원본 프롬프트
  scripts/          데이터 덤프, 시드, 프롬프트 동기화 스크립트
```

초보자 관점에서는 다음 순서로 보면 이해가 쉽다.

1. `docs/product/core-features.md`에서 제품이 무엇인지 본다.
2. `docs/requirements/requirements-definition.md`에서 기능 ID를 본다.
3. `backend/src/main/java/org/example/maru/controller/`에서 API 입구를 본다.
4. `frontend/src/router.js`에서 화면 주소와 페이지 연결을 본다.
5. `frontend/src/pages/`에서 실제 화면 코드를 본다.
6. `docs/database/maru-schema.sql`과 `backend/src/main/resources/db/migration/`에서 DB 구조를 본다.

## 4. 백엔드 전체 그림

백엔드는 Spring Boot 앱이다. 진입점은 `backend/src/main/java/org/example/maru/MaruApplication.java`다.

백엔드 코드는 대체로 다음 계층으로 나뉜다.

| 계층 | 폴더 | 쉬운 설명 |
|---|---|---|
| Controller | `controller/` | HTTP 요청을 받는 입구 |
| Service | `service/` | 실제 업무 규칙을 처리 |
| Repository | `repository/` | DB에 SQL을 보내고 결과를 가져옴 |
| Model | `model/` | 요청/응답/DB 행을 표현하는 데이터 모양 |
| Config | `config/`, `web/`, `security/` | 보안, CORS, DB, 외부 API 설정 |
| Batch/Ingest | `hospital/`, `facility/`, `deal/`, `building/`, `ingest/` | 공공데이터를 가져와 DB에 넣는 코드 |
| Support/Util | `support/`, `util/` | JSON, 문자열 검색, 비밀번호 생성 같은 공통 도구 |

### 4.1 Controller, Service, Repository가 나뉘는 이유

예를 들어 매물 등록을 생각해 보자.

```text
PropertyApiController
  -> PropertyService
  -> PropertyRepository
  -> properties / property_images / property_accessibility 테이블
```

`Controller`는 "누가 어떤 URL로 어떤 데이터를 보냈는가"를 받는다. `Service`는 "이 요청이 유효한가, 어떤 순서로 저장해야 하는가"를 판단한다. `Repository`는 "실제 SQL을 실행해서 DB에 넣는다"를 맡는다.

이렇게 나누면 장점이 있다.

| 장점 | 설명 |
|---|---|
| 읽기 쉽다 | API 입구, 업무 규칙, SQL이 섞이지 않는다 |
| 테스트하기 쉽다 | Service만 따로 테스트할 수 있다 |
| 수정 범위가 줄어든다 | SQL이 바뀌면 Repository 위주로 보면 된다 |

## 5. 백엔드 설정과 실행 흐름

### 5.1 `MaruApplication.java`

Spring Boot 애플리케이션의 시작점이다.

```text
main() 실행
  -> SpringApplication.run()
  -> Controller, Service, Repository Bean 생성
  -> HTTP 서버 시작
```

### 5.2 `application.yml`

`backend/src/main/resources/application.yml`은 서버 설정의 중심이다.

중요한 설정은 다음과 같다.

| 설정 | 의미 |
|---|---|
| `server.servlet.context-path: /maru` | 모든 백엔드 API 앞에 `/maru`가 붙음 |
| `spring.batch.job.enabled: false` | 서버 시작 시 Batch Job을 자동 실행하지 않음 |
| `spring.flyway.enabled: true` | DB 마이그레이션을 Flyway로 적용 |
| `maru.datasource` | 기존/레거시 DB 연결 |
| `maru.batch.datasource` | 현재 주요 DB 연결 |
| `maru.s3` | 매물 이미지 업로드용 S3 설정 |
| `maru.ai.openai` | AI 채팅용 OpenAI API 설정 |
| `maru.kakao.local` | 주소를 좌표로 바꾸는 Kakao Local API 설정 |
| `maru.api.*` | HIRA 병원, 장애인 시설, 건축물, 실거래가 API 설정 |

테스트에서는 `backend/src/test/resources/application.yml`이 별도로 사용된다. 테스트 DB는 H2를 사용한다.

### 5.3 보안 설정

`backend/src/main/java/org/example/maru/security/SecurityConfig.java`가 Spring Security 설정을 담당한다.

현재 특징은 다음과 같다.

| 설정 | 설명 |
|---|---|
| CSRF 비활성화 | API 서버 형태에 맞춰 CSRF를 끔 |
| Form Login/Basic Auth 비활성화 | 기본 로그인 화면과 Basic 인증을 쓰지 않음 |
| JWT 인증 | `SessionCreationPolicy.STATELESS` + `Authorization: Bearer <accessToken>` |
| `/api/auth/**` 허용 | 로그인/회원가입 등은 인증 없이 가능 |
| 관리자 API 보호 | 프론트 라우터는 ADMIN만 접근시키고, 백엔드는 `/api/admin/**` 인증을 요구한다. 세부 ADMIN 강제는 서비스/컨트롤러별 구현을 함께 확인한다. |
| 일부 사용자 API 보호 | `/api/member/**`, `/api/favorites/**`, `/api/me/**`, `/api/offers/**` 등은 로그인 필요 |
| JSON 401 응답 | 미인증 요청에 HTML 대신 JSON 오류를 반환 |

주의할 점도 있다. 설정 끝에 `/api/**`를 허용하는 규칙이 있어서, 별도로 보호되지 않은 API는 공개될 수 있다. Batch나 Ingest 같은 운영성 API는 추후 더 강하게 막아야 한다.

### 5.4 사용자 인증 관련 클래스

| 파일 | 역할 |
|---|---|
| `security/MaruUserDetailsService.java` | 로그인 시 이메일이나 ID로 사용자를 찾음 |
| `security/MaruUserPrincipal.java` | Spring Security가 이해하는 사용자 객체로 감쌈 |
| `web/WebSupport.java` | 현재 로그인 사용자, 관리자 여부, 로그인/로그아웃 보조 기능 |
| `model/UserSession.java` | JWT/principal 기반 현재 사용자 요약 정보 |
| `repository/UserRepository.java` | `users` 테이블에서 사용자 조회/저장 |

현재 코드는 Spring Security 인증 principal을 기준으로 로그인 사용자를 해석한다. 그래서 `WebSupport.currentUser()` 같은 헬퍼가 중요하다.

## 6. 백엔드 API 입구

아래 표는 주요 Controller가 어떤 URL을 담당하는지 정리한 것이다.

| Controller | 대표 URL | 담당 기능 |
|---|---|---|
| `AuthApiController` | `/api/auth` | 로그인, 로그아웃, 회원가입, 내 정보, 임시 비밀번호 |
| `MemberApiController` | `/api/member` | 내 프로필 조회/수정/탈퇴 |
| `PropertyApiController` | `/api/properties` | 매물 목록, 상세, 등록, 수정, 삭제, 이미지 |
| `AccessibilityScoreController` | `/api/properties/{id}/accessibility-score`, `/api/accessibility-search` | 접근성 점수 조회/검색/가중치 |
| `FavoriteApiController` | `/api/favorites` | 관심 매물 목록, 추가, 삭제 |
| `PropertyViewHistoryApiController` | `/api/properties/{id}/views`, `/api/me/recent-properties` | 최근 본 매물 |
| `RecommendationApiController` | `/api/me/recommendations` | 개인화 추천 |
| `ReviewApiController` | `/api/properties/{id}/reviews` | 매물 리뷰 |
| `CommunityReviewApiController` | `/api/reviews` | 커뮤니티 리뷰 목록 |
| `ReportApiController` | `/api/reports` | 매물 신고, 커뮤니티 신고 목록 |
| `OfferApiController` | `/api/offers` | 역경매 제안 등록/조회/선택/거절 |
| `AdminUserApiController` | `/api/admin/users` | 관리자 계정 관리 |
| `AdminPropertyApiController` | `/api/admin/properties` | 관리자 매물 관리 |
| `AdminReportApiController` | `/api/admin/reports` | 관리자 신고 관리 |
| `AdminStatisticsApiController` | `/api/admin/statistics` | 관리자 통계 |
| `ApiController` | `/api/regions`, `/api/deal-complexes`, `/api/hospitals` 등 | 지역, 지도, 실거래, 뉴스, 가격 예측, 시설 |
| `NearbyFacilityChatApiController` | `/api/nearby-facilities/chat` | AI 주변 시설 상담 |
| `BatchTriggerController` | `/api/batch/...` | 공공데이터 Batch 수동 실행 |
| `IngestController` | `/api/ingest/...` | CSV 파일 적재 |

초보자가 API 하나를 추적할 때는 먼저 Controller에서 URL을 찾고, 그 안에서 호출하는 Service를 따라가면 된다.

## 7. 백엔드 주요 기능별 설명

### 7.1 로그인, 회원가입, 내 정보

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/AuthApiController.java` | `/api/auth/login`, `/signup`, `/me`, `/logout` |
| `controller/MemberApiController.java` | `/api/member` |
| `repository/UserRepository.java` | `users` 테이블 SQL |
| `model/User.java` | 사용자 데이터 모양 |
| `util/PasswordGenerator.java` | 임시 비밀번호 생성 |

로그인 흐름은 다음과 같다.

```text
프론트엔드 LoginPage
  -> POST /maru/api/auth/login
  -> AuthApiController.login()
  -> UserRepository.findByEmail()
  -> 비밀번호 확인
  -> JwtTokenProvider.issue()
  -> accessToken 응답
  -> frontend stores/auth.js가 토큰 저장
```

회원가입은 이메일 중복, 필수값, 역할 등을 확인한 뒤 `users` 테이블에 저장한다. 임시 비밀번호 찾기는 실제 메일 발송이 아니라 새 임시 비밀번호를 만들어 응답으로 돌려주는 학습용 흐름이다.

`UserRepository.ensureDefaultUser()`는 기본 사용자 `ssafy`를 자동으로 보장한다. 개발/학습 편의를 위한 코드다.

### 7.2 매물 등록, 수정, 삭제

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/PropertyApiController.java` | 매물 API 입구 |
| `service/PropertyService.java` | 매물 등록/수정/삭제 규칙 |
| `repository/PropertyRepository.java` | 매물 관련 SQL |
| `service/PropertyImageStorageService.java` | 이미지 파일 업로드 |
| `service/KakaoAddressGeocodingService.java` | 주소를 위도/경도로 변환 |
| `model/PropertyForm.java` | 매물 등록/수정 요청 모양 |
| `model/Property.java` | 매물 응답 모양 |

매물 등록 흐름은 다음과 같다.

```text
PropertyCreatePage
  -> POST /maru/api/properties
  -> PropertyApiController.create()
  -> PropertyService.createProperty()
  -> 주소/좌표/가격/면적/접근성 정보 검증
  -> 좌표가 없으면 Kakao 주소 검색
  -> PropertyRepository.findOrCreateRegion()
  -> properties 저장
  -> property_images 저장
  -> property_accessibility 저장
  -> AccessibilityScoreService.recalculateProperty()
```

매물에는 `listing_type`이 있다.

| 값 | 의미 |
|---|---|
| `BY_AGENT` | 중개사가 일반 매물로 올림 |
| `BY_OWNER` | 집주인이 직접 올리고 중개사 제안을 받음 |

`BY_OWNER` 매물은 `accepting_offers`가 true가 되며, 중개사들이 `/api/offers`로 제안할 수 있다.

삭제는 실제 행을 바로 지우기보다 상태를 바꾸는 soft delete 방식이다. 그래서 데이터 추적이 가능하다.

### 7.3 매물 이미지

프론트엔드의 `PropertyImageUploader.vue`가 파일을 선택해 `/api/properties/images`로 보낸다. 백엔드의 `PropertyImageStorageService`는 다음을 검사한다.

| 검사 | 내용 |
|---|---|
| 용량 | 최대 5MB |
| 형식 | JPEG, PNG, WebP, GIF |
| 저장소 | S3 |
| 결과 | 공개 URL 반환 |

현재 로컬에서 S3 설정이 없으면 이미지 업로드 기능은 동작하지 않을 수 있다. 이 경우 매물 등록 자체는 이미지 없이도 가능하도록 설계되어 있다.

### 7.4 접근성 점수

접근성 점수는 마루의 핵심 로직이다.

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `service/AccessibilityScoreCalculator.java` | 점수 계산 공식 |
| `service/AccessibilityScoreService.java` | DB 조회, 재계산, 검색 |
| `repository/AccessibilityScoreRepository.java` | 접근성 SQL |
| `model/AccessibilityScore.java` | 점수 응답 모양 |
| `model/AccessibilityWeights.java` | 사용자 가중치 |
| `model/PropertyAccessibility.java` | 매물 접근성 원본 정보 |

점수 카테고리는 다음과 같다.

| 카테고리 | 의미 |
|---|---|
| elevator | 엘리베이터 접근성 |
| wheelchair | 휠체어 이동성 |
| ramp | 경사로/무단차 접근성 |
| hospital | 병원 접근성 |
| school | 학교 접근성 |
| convenience | 편의시설 접근성 |
| disabledFacility | 장애인 복지시설 접근성 |

계산은 크게 두 종류다.

1. 매물 자체 접근성: 엘리베이터, 출입문 폭, 경사로 등
2. 주변 시설 접근성: 반경 2km 안의 병원, 학교, 편의시설, 장애인 시설 개수

점수 계산 흐름은 다음과 같다.

```text
매물 저장/수정
  -> AccessibilityScoreService.recalculateProperty()
  -> property_accessibility 조회
  -> 주변 facilities 개수 조회
  -> AccessibilityScoreCalculator.calculate()
  -> property_accessibility_scores 저장
```

사용자는 카테고리별 가중치를 바꿀 수 있다. 예를 들어 병원을 중요하게 보는 사람은 hospital 가중치를 높일 수 있다. 계산기는 값이 없는 카테고리는 제외하고, 실제 존재하는 카테고리의 가중치만 정규화해서 총점을 만든다.

등급 기준은 다음과 같다.

| 등급 | 점수 |
|---|---|
| A | 90 이상 |
| B | 75 이상 |
| C | 60 이상 |
| D | 40 이상 |
| F | 40 미만 |

### 7.5 지도, 지역, 실거래가, 주변 시설

지도 화면은 백엔드 여러 API를 동시에 사용한다.

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/ApiController.java` | 지도와 공통 데이터 API |
| `repository/RegionRepository.java` | 시도/시군구/읍면동 JSON 로드 |
| `repository/DealComplexRepository.java` | 실거래 단지/상세 거래 조회 |
| `repository/HospitalQueryRepository.java` | 병원/장애인 시설/학교 조회 |
| `service/ExploreService.java` | 주변 상권 탐색용 임시 데이터 생성 |
| `service/PricePredictionService.java` | 실거래 기반 가격 예측 |

주요 API는 다음과 같다.

| API | 설명 |
|---|---|
| `/api/regions` | 지역 선택 드롭다운 데이터 |
| `/api/sigungu-coords` | 시군구 중심 좌표 |
| `/api/properties` | 지도에 표시할 매물 |
| `/api/deal-complexes` | 실거래 단지 목록 |
| `/api/deal-complexes/detail` | 단지 상세 거래 내역 |
| `/api/hospitals` | 병원 시설 |
| `/api/disabled-facilities` | 장애인 시설 |
| `/api/schools` | 학교 |
| `/api/explore-stores` | 주변 상권 탐색 임시 데이터 |

`RegionRepository`는 `backend/src/main/resources/data/`의 JSON 파일을 읽는다.

| 파일 | 의미 |
|---|---|
| `sido.json` | 시도 |
| `sigungu.json` | 시군구 |
| `emd.json` | 읍면동 |
| `sigungu-coords.json` | 시군구 대표 좌표 |

### 7.6 가격 예측

가격 예측은 머신러닝 모델이 아니라 비교 거래 기반 추정이다.

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `service/PricePredictionService.java` | 가격 예측 계산 |
| `repository/PricePredictionRepository.java` | 비교 실거래 조회 |
| `model/PricePrediction.java` | 가격 예측 응답 |

흐름은 다음과 같다.

```text
PricePredictionPage
  -> GET /maru/api/price-prediction
  -> PricePredictionService.predict()
  -> 같은 시군구/유형/면적대의 최근 거래 조회
  -> 비교 거래가 부족하면 조건을 넓힘
  -> 제곱미터당 중간값 계산
  -> 층/연식/접근성 보정
  -> 예상가, 낮은 범위, 높은 범위, 신뢰도 반환
```

즉, "AI가 집값을 맞춘다"보다는 "비슷한 거래를 찾아 규칙으로 보정한다"에 가깝다.

### 7.7 관심 매물과 최근 본 매물

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/FavoriteApiController.java` | 관심 매물 API |
| `service/FavoriteService.java` | 관심 매물 규칙 |
| `repository/FavoriteRepository.java` | `property_favorites` SQL |
| `controller/PropertyViewHistoryApiController.java` | 최근 본 매물 API |
| `service/PropertyViewHistoryService.java` | 최근 본 매물 규칙 |
| `repository/PropertyViewHistoryRepository.java` | `property_view_histories` SQL |

관심 매물 추가는 활성 매물이고 거래 완료가 아닌 경우만 허용한다. 같은 사용자가 같은 매물을 두 번 추가하면 두 번째는 실패가 아니라 `false` 성격으로 처리된다.

최근 본 매물은 같은 매물을 다시 보면 시간을 갱신하고, 사용자당 최신 30개만 유지한다.

### 7.8 추천

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/RecommendationApiController.java` | 추천 API |
| `service/RecommendationService.java` | 추천 점수 계산 |
| `repository/RecommendationRepository.java` | 추천 후보 데이터 조회 |
| `model/PropertyRecommendation.java` | 추천 결과 |

추천은 규칙 기반이다. 사용자의 관심 매물은 높은 가중치, 최근 본 매물은 낮은 가중치로 사용한다.

추천 점수 요소는 다음과 같다.

| 요소 | 설명 |
|---|---|
| 관심 매물 유사도 | 관심 매물과 가격/면적/지역/유형이 비슷한지 |
| 최근 본 매물 유사도 | 최근 조회 이력과 비슷한지 |
| 지역 | 선호 지역과 가까운지 |
| 가격 | 선호 가격대와 비슷한지 |
| 면적 | 선호 면적대와 비슷한지 |
| 접근성 | 접근성 점수가 높은지 |
| 최신성 | 최근 등록된 매물인지 |

관심/최근 이력이 없으면 cold-start 모드로 접근성 점수와 최신성을 중심으로 추천한다.

### 7.9 리뷰와 신고

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/ReviewController.java` | 매물 리뷰 작성/조회 |
| `controller/CommunityReviewApiController.java` | 커뮤니티 리뷰 목록 |
| `service/ReviewService.java` | 리뷰 저장 규칙 |
| `repository/ReviewRepository.java` | 리뷰 SQL |
| `controller/ReportController.java` | 신고 작성/조회 |
| `service/ReportService.java` | 신고 검증/상태 변경 |
| `repository/ReportRepository.java` | 신고 SQL |

`ReviewService`는 인증 principal과 새 `users` 테이블 사용자를 연결하기 위해 `MaruUserRepository.resolveOrCreateId()`를 사용한다. 기존 학습용 계정이 있어도 MARU의 `users` 테이블 기반 기능과 연결되도록 한 브리지 코드다.

신고는 같은 사용자가 같은 매물에 대해 열린 신고를 중복으로 만들지 못하게 막는다. 관리자 화면에서는 신고 상태와 처리 결과를 바꿀 수 있다.

### 7.10 역경매 제안

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/OfferController.java` | 제안 API |
| `service/OfferService.java` | 제안 등록/선택/거절 규칙 |
| `repository/PropertyOfferRepository.java` | `property_offers` SQL |
| `model/PropertyOffer.java` | 제안 데이터 |

역경매 흐름은 다음과 같다.

```text
집주인
  -> BY_OWNER 매물 등록
  -> accepting_offers = true

중개사
  -> /offers/available에서 제안 가능한 매물 확인
  -> POST /offers로 제안 등록

집주인
  -> /offers/received에서 받은 제안 확인
  -> 하나 선택 또는 거절
```

제안을 선택하면 선택된 제안은 `SELECTED`가 되고, 같은 매물의 다른 대기 제안은 거절되며, 매물은 더 이상 제안을 받지 않도록 바뀐다.

프론트엔드는 금액을 만원 단위로 입력받고, 서버에는 원 단위로 보낸다.

### 7.11 관리자 기능

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/AdminUserApiController.java` | 계정 관리 |
| `controller/AdminPropertyApiController.java` | 매물 관리 |
| `controller/AdminReportApiController.java` | 신고 관리 |
| `controller/AdminStatisticsApiController.java` | 통계 |
| `service/AdminUserService.java` | 계정 관리 규칙 |
| `service/AdminStatisticsService.java` | 통계 서비스 |
| `repository/AdminStatisticsRepository.java` | 통계 SQL |

관리자는 사용자 역할 변경, 사용자 삭제, 매물 상태 변경, 매물 삭제, 신고 처리, 대시보드 통계 조회를 할 수 있다. 자기 자신의 역할 변경/삭제는 막는다.

통계에는 사용자 수, 매물 수, 접근성 점수 분포, 지역별 매물, 중개사 성과, 신고 처리 현황 등이 포함된다.

### 7.12 AI 주변 시설 채팅

관련 파일은 다음과 같다.

| 파일 | 역할 |
|---|---|
| `controller/NearbyFacilityChatApiController.java` | AI 채팅 API |
| `service/NearbyFacilityChatService.java` | OpenAI Chat Completions API 호출 |
| `model/NearbyFacilityChat.java` | 요청/응답/메시지 모양 |

`NearbyFacilityChatService`는 사용자 질문과 최근 대화 일부를 OpenAI Chat Completions API로 보낸다. 시스템 프롬프트는 접근성 관점의 부동산/생활 편의 상담에 맞춰져 있다.

실제 정확한 주변 시설 정보는 지도 API 결과나 DB 데이터를 함께 제공해야 더 좋아진다. 현재 AI 채팅은 별도 외부 모델 설정이 있어야 동작한다.

## 8. 공공데이터 Batch와 Ingest

마루는 병원, 장애인 시설, 실거래가, 건축물, 학교, 상권, 지하철, 인구 데이터를 다룬다.

### 8.1 Batch와 Ingest의 차이

| 구분 | 의미 |
|---|---|
| Batch | 외부 공공 API를 호출해서 데이터를 가져옴 |
| Ingest | 로컬 CSV 파일을 읽어서 DB에 넣음 |

### 8.2 병원 데이터

관련 파일은 `backend/src/main/java/org/example/maru/hospital/`에 있다.

| 파일 | 역할 |
|---|---|
| `HiraHospitalApiClient.java` | HIRA 병원 API 호출 |
| `HospitalApiItemReader.java` | 페이지 단위로 병원 데이터 읽기 |
| `RawHospitalProcessor.java` | 원본 병원 데이터 정제 |
| `HospitalNormalizeProcessor.java` | DB에 넣기 좋은 형태로 변환 |
| `HospitalUpsertWriter.java` | `facilities` 테이블에 저장 |
| `HospitalSyncJobConfig.java` | Spring Batch Job 구성 |

병원은 최종적으로 통합 시설 테이블 `facilities`에 `type = HOSPITAL`로 저장된다.

### 8.3 장애인 시설 데이터

관련 파일은 `backend/src/main/java/org/example/maru/facility/`에 있다.

| 파일 | 역할 |
|---|---|
| `WelfareDisabledFacilityApiClient.java` | 장애인 시설 XML API 호출 |
| `DisabledFacilityApiItemReader.java` | 페이지 단위 읽기 |
| `DisabledFacilityNormalizeProcessor.java` | 정규화 |
| `DisabledFacilityUpsertWriter.java` | `facilities` 저장 |
| `DisabledFacilitySyncJobConfig.java` | Batch Job 구성 |

XML 파서는 XXE 같은 XML 외부 엔티티 보안 문제를 피하도록 보호 설정을 한다.

### 8.4 실거래가 데이터

관련 파일은 `backend/src/main/java/org/example/maru/deal/`에 있다.

| 파일 | 역할 |
|---|---|
| `RtmsDealApiClient.java` | 국토부 실거래가 XML API 호출 |
| `RtmsDealItemReader.java` | 실거래 데이터 읽기 |
| `DealScoringProcessor.java` | 거래 데이터 정규화와 주변 접근성 점수 계산 |
| `TransactionDealUpsertWriter.java` | `transaction_deals` 저장 |
| `DealSyncJobConfig.java` | Batch Job 구성 |
| `DealGeocodeBackfillService.java` | 좌표가 없는 거래 데이터 보정 |

실거래 데이터는 매물은 아니지만 지도에서 시세 참고용으로 보여준다.

### 8.5 건축물 정보

관련 파일은 `backend/src/main/java/org/example/maru/building/`에 있다.

| 파일 | 역할 |
|---|---|
| `BuildingRegisterApiClient.java` | 건축물대장 API 호출 |
| `BuildingEnrichmentService.java` | 매물과 건축물대장 정보 연결 |
| `BuildingRepository.java` | `buildings`, `property_buildings` 저장 |

건축물대장에 엘리베이터 수가 있으면 접근성 점수 계산에서 공식 데이터가 우선될 수 있다.

### 8.6 CSV Ingest

관련 파일은 `backend/src/main/java/org/example/maru/ingest/`에 있다.

| 파일 | 역할 |
|---|---|
| `IngestController.java` | CSV 적재 API |
| `SimpleCsvParser.java` | UTF-8/MS949 CSV 파싱 |
| `SchoolIngestService.java` | 학교 데이터 적재 |
| `StoreIngestService.java` | 상권 데이터 적재 |
| `SubwayIngestService.java` | 지하철 데이터 적재 |
| `PopulationIngestService.java` | 인구 데이터 적재 |
| `FacilityUpsertDao.java` | 통합 시설 저장 |
| `StoreUpsertDao.java` | 상권 테이블 저장 |

상권 데이터는 `commercial_stores`에 저장되고, 일부 편의시설은 `facilities`의 `CONVENIENCE` 타입으로도 들어간다.

### 8.7 Batch 실행 API

`BatchTriggerController`는 다음 API를 제공한다.

| API | 설명 |
|---|---|
| `/api/batch/hospitals/sync` | 병원 동기화 |
| `/api/batch/facilities/sync` | 장애인 시설 동기화 |
| `/api/batch/deals/sync` | 실거래가 동기화 |
| `/api/batch/deals/geocode` | 실거래 좌표 보정 |
| `/api/batch/buildings/enrich` | 매물 건축물 정보 보강 |

이 API들은 운영 환경에서는 반드시 관리자 권한으로 보호해야 한다.

## 9. DB 구조와 마이그레이션

정본 스키마 문서는 `docs/architecture/erd-mysql.md`와 `docs/database/maru-schema.sql`이다. 실제 백엔드는 Flyway 마이그레이션도 사용한다.

마이그레이션 파일은 `backend/src/main/resources/db/migration/`에 있다.

| 파일 | 주요 내용 |
|---|---|
| `V1__core_schema.sql` | 사용자, 지역, 매물, 이미지, 접근성, 점수, 관심, 리뷰, 신고, 감사 로그 |
| `V2__external_data_batch.sql` | 외부 데이터와 Batch 기반 테이블 |
| `V3__accessibility_score.sql` | 접근성 점수 컬럼, 사용자 가중치 |
| `V4__spring_batch_metadata.sql` | Spring Batch 메타 테이블 |
| `V5__disabled_facilities.sql` | 장애인 시설 확장 |
| `V6__transaction_deals.sql` | 실거래가 |
| `V7__unify_facilities.sql` | 병원/학교/시설을 `facilities`로 통합 |
| `V8__reverse_auction_offers.sql` | 역경매 제안 |
| `V9__commercial_stores.sql` | 상권 데이터 |
| `V10__region_population.sql` | 지역 인구 |
| `V11__property_view_histories.sql` | 최근 본 매물 |

초보자는 DB를 볼 때 테이블을 기능별로 묶어서 이해하면 쉽다.

| 기능 | 테이블 |
|---|---|
| 사용자 | `users`, `agent_profiles` |
| 지역 | `regions`, `region_population` |
| 매물 | `properties`, `property_images`, `property_accessibility`, `property_accessibility_scores` |
| 사용자 행동 | `property_favorites`, `property_view_histories` |
| 커뮤니티 | `reviews`, `reports` |
| 관리자 | `admin_audit_logs` |
| 역경매 | `property_offers` |
| 외부 데이터 | `facilities`, `transaction_deals`, `buildings`, `property_buildings`, `commercial_stores` |
| Batch 기록 | `sync_jobs`, Spring Batch 메타 테이블 |

## 10. 프론트엔드 전체 그림

프론트엔드는 Vue 3와 Vite로 만들어져 있다. 진입점은 `frontend/src/main.js`다.

프론트엔드 주요 흐름은 다음과 같다.

```text
main.js
  -> auth.refresh()
  -> createApp(App)
  -> router 등록
  -> App.vue 렌더링
  -> RouterView가 현재 페이지 표시
```

### 10.1 핵심 파일

| 파일 | 역할 |
|---|---|
| `frontend/src/main.js` | 앱 시작 |
| `frontend/src/App.vue` | 전체 레이아웃, Header/Footer/AI 채팅 |
| `frontend/src/router.js` | URL과 페이지 연결, 로그인/권한 가드 |
| `frontend/src/api.js` | 백엔드 API 호출 공통 함수 |
| `frontend/src/stores/auth.js` | 로그인 사용자 상태 |
| `frontend/src/assets/styles.css` | 전역 스타일 |

### 10.2 API 호출 공통 함수

`frontend/src/api.js`는 프론트엔드가 백엔드와 통신하는 공통 입구다.

| 함수 | 역할 |
|---|---|
| `apiFetch()` | JSON 요청/응답 처리, JWT Bearer 헤더 포함 |
| `apiUpload()` | 이미지 같은 multipart 업로드 |
| `queryString()` | URL 쿼리 문자열 생성 |
| `formatPrice()` | 원 단위 가격을 화면용 문자열로 변환 |
| `regionDisplayName()` | 지역 표시 문자열 생성 |

백엔드 API 기본 경로는 `/maru/api`다. 개발 서버에서는 `vite.config.js`가 `/maru` 요청을 `http://localhost:8080`으로 프록시한다.

### 10.3 라우터와 권한 가드

`frontend/src/router.js`는 화면 주소를 정의한다.

예시는 다음과 같다.

| 경로 | 페이지 | 의미 |
|---|---|---|
| `/` | `HomePage` | 홈 |
| `/login` | `LoginPage` | 로그인 |
| `/properties/map` | `PropertyMapPage` | 지도 탐색 |
| `/properties/new` | `PropertyCreatePage` | 매물 등록 |
| `/properties/manage` | `PropertyManagePage` | 내 매물 관리 |
| `/offers/create` | `OfferCreatePage` | 중개사 제안하기 |
| `/offers/received` | `OffersReceivedPage` | 집주인 받은 제안 |
| `/admin/accounts` | `AdminAccountsPage` | 관리자 계정 |
| `/admin/properties` | `AdminPropertiesPage` | 관리자 매물 |

라우터에는 권한 조건도 있다.

| meta | 의미 |
|---|---|
| `requiresAuth` | 로그인 필요 |
| `guestOnly` | 로그인하지 않은 사용자만 접근 |
| `requiresPropertyManager` | 중개사 또는 관리자 필요 |
| `requiresAdmin` | 관리자 필요 |

프론트엔드 가드는 사용자 경험을 위한 1차 방어다. 진짜 보안은 백엔드에서도 반드시 적용되어야 한다.

## 11. 프론트엔드 컴포넌트

컴포넌트는 여러 페이지에서 재사용하는 작은 화면 조각이다.

| 컴포넌트 | 역할 |
|---|---|
| `AppHeader.vue` | 상단 메뉴, 로그인/로그아웃, 관리자 메뉴 |
| `AppFooter.vue` | 하단 영역 |
| `FloatingAiChat.vue` | 전역 AI 채팅 버튼/패널 |
| `AddressSearchField.vue` | Kakao 주소 검색 |
| `AddressMapPreview.vue` | 주소 선택 후 작은 지도 미리보기 |
| `RegionSelectors.vue` | 시도/시군구/읍면동 선택 |
| `PropertyImageUploader.vue` | 매물 이미지 업로드 |
| `AccessibilityScoreCard.vue` | 접근성 점수 카드 |
| `AccessibilityWeightPanel.vue` | 접근성 가중치 슬라이더 |
| `PropertyReportModal.vue` | 매물 신고 모달 |
| `ReviewModal.vue` | 리뷰 작성 모달 |
| `PropertyReviewList.vue` | 리뷰 목록 |
| `AdminMetricCard.vue` | 관리자 KPI 카드 |
| `AdminBarChart.vue` | 막대 그래프 |
| `AdminDonutChart.vue` | 도넛 그래프 |
| `AdminTrendChart.vue` | 추세 그래프 |
| `AdminPropertyControls.vue` | 관리자 매물 필터 |
| `AdminPropertyTable.vue` | 관리자 매물 테이블 |
| `AdminReportControls.vue` | 관리자 신고 필터 |
| `AdminReportTable.vue` | 관리자 신고 테이블 |
| `AlertMessage.vue` | 알림 메시지 |

접근성 관점에서 모달은 키보드 포커스, 닫기 버튼, `aria-*` 속성을 고려해야 한다. `PropertyReportModal.vue`처럼 포커스 트랩과 Esc 닫기를 처리하는 코드는 좋은 참고가 된다.

## 12. 프론트엔드 페이지별 설명

### 12.1 인증과 회원

| 페이지 | 역할 | 주요 API |
|---|---|---|
| `LoginPage.vue` | 로그인 | `POST /auth/login` |
| `SignupPage.vue` | 회원가입 | `POST /auth/signup` |
| `FindPasswordPage.vue` | 임시 비밀번호 발급 | `POST /auth/find-password` |
| `MemberPage.vue` | 내 정보 조회/수정/탈퇴 | `GET/PUT/DELETE /member` |

`stores/auth.js`는 로그인 사용자와 access token을 전역 상태로 가진다. 앱 시작 시 `auth.refresh()`가 `/auth/me`를 호출하고, `src/api.js`가 저장된 토큰을 `Authorization: Bearer <token>` 헤더에 붙인다.

### 12.2 홈, 메뉴, 커뮤니티

| 페이지 | 역할 | 주요 API |
|---|---|---|
| `HomePage.vue` | 홈 화면과 핵심 진입점 | 없음 |
| `MenuSearchPage.vue` | 라우터에 등록된 메뉴 검색 | 없음 |
| `FeaturePlaceholderPage.vue` | 아직 구현되지 않은 기능 안내 | 없음 |
| `PressPage.vue` | 뉴스 목록 | `GET /news` |
| `NoticeListPage.vue` | 공지 목록 | `GET /notices` |
| `NoticeDetailPage.vue` | 공지 상세 | `GET /notices/{id}` |
| `NoticeFormPage.vue` | 공지 작성/수정 | `POST/PUT /notices` |
| `CommunityReviewsPage.vue` | 커뮤니티 리뷰 | `GET /reviews` |
| `CommunityReportsPage.vue` | 커뮤니티 신고 | `GET /reports` |
| `FavoritePropertiesPage.vue` | 관심 매물 | `GET /favorites`, `DELETE /favorites/{id}` |

공지사항은 `notices` 테이블 기반 CRUD로 동작한다. 뉴스/보도자료는 Google News RSS를 조회하고 짧은 TTL 캐시와 이미지 보강을 사용한다.

### 12.3 지도 탐색

`PropertyMapPage.vue`는 프론트엔드에서 가장 큰 파일이다. 지도, 검색, 필터, 매물 상세, 관심 매물, 리뷰, 신고, 비교, 주변 시설, 실거래가를 거의 모두 연결한다.

주요 흐름은 다음과 같다.

```text
페이지 열림
  -> Kakao 지도 로드
  -> 시군구 좌표 로드
  -> 접근성 가중치 로드
  -> 관심 매물 ID 로드
  -> 최근 본 매물 로드
  -> 매물 목록 로드

지역 검색
  -> /deal-complexes
  -> /explore-stores
  -> Kakao 장소 검색
  -> /disabled-facilities
  -> /schools
  -> 지도 마커 생성

매물 선택
  -> /properties/{id}/views 기록
  -> /properties/{id}/images
  -> /properties/{id}/reviews
  -> /properties/{id}/accessibility-score
  -> 상세 패널 표시
```

이 페이지를 읽을 때는 한 번에 다 이해하려 하지 말고, 아래 순서로 보는 것이 좋다.

1. `items`, `selectedItem`, `displayItems` 같은 상태를 본다.
2. `loadProperties()`처럼 데이터를 가져오는 함수를 본다.
3. `propertyToMapItem()`처럼 백엔드 데이터를 지도 아이템으로 바꾸는 함수를 본다.
4. `renderMarkers()`처럼 지도에 표시하는 함수를 본다.
5. 템플릿에서 어떤 버튼이 어떤 함수와 연결되는지 본다.

### 12.4 매물 등록과 관리

| 페이지 | 역할 | 주요 API |
|---|---|---|
| `PropertyCreatePage.vue` | 매물 신규 등록/수정 | `POST /properties`, `PUT /properties/{id}`, `GET /properties/mine/{id}` |
| `PropertyManagePage.vue` | 내가 등록한 매물 관리 | `GET /properties/mine`, `DELETE /properties/{id}` |
| `PropertyComparePage.vue` | 매물 2개 비교 | `GET /properties/{id}`, `GET /properties/{id}/accessibility-score` |

`PropertyCreatePage.vue`는 입력값이 많다. 핵심은 화면 입력값을 서버가 기대하는 `PropertyForm.Request` 형태로 바꾸는 것이다.

중요한 변환은 다음과 같다.

| 화면 입력 | 서버 전송 |
|---|---|
| 가격 만원 단위 | 원 단위 |
| 보증금/월세 만원 단위 | 원 단위 |
| 주소 검색 결과 | `address`, `latitude`, `longitude` |
| 지역 선택 | `sidoCode`, `sigunguCode`, `emdCode` 등 |
| 접근성 체크박스/숫자 | `accessibility` 객체 |
| 집주인 직접 등록 | `listingType=BY_OWNER` |
| 중개사 일반 등록 | `listingType=BY_AGENT` |

### 12.5 접근성 점수와 추천

| 페이지 | 역할 | 주요 API |
|---|---|---|
| `AccessibilityScoresPage.vue` | 접근성 가중치 검색 | `GET /accessibility-search`, `GET/PUT /me/accessibility-weights` |
| `RecommendationsPage.vue` | 개인화 추천 | `GET /me/recommendations` |
| `MyAnalysisPage.vue` | 내 접근성/관심 매물 분석 | `GET/PUT /me/accessibility-weights`, `GET /favorites` |
| `NearbyFacilitiesPage.vue` | AI 주변 시설 상담 | `POST /nearby-facilities/chat` |

프론트엔드에도 `utils/accessibility-score.js`가 있다. 이는 화면에서 즉시 점수를 보여주기 위한 계산 보조 코드다. 최종 정본 계산은 백엔드의 `AccessibilityScoreCalculator`다.

### 12.6 역경매 제안

| 페이지 | 역할 | 주요 API |
|---|---|---|
| `OfferCreatePage.vue` | 중개사가 제안 가능한 매물에 제안 | `GET /offers/available`, `GET /offers/sent`, `POST /offers` |
| `OffersReceivedPage.vue` | 집주인이 받은 제안 확인/선택/거절 | `GET /offers/received`, `GET /offers/received/{propertyId}`, `POST /offers/{id}/select`, `POST /offers/{id}/reject` |

중개사는 제안 금액, 수수료율, 메시지, 만료일을 입력한다. 집주인은 받은 제안 중 하나를 선택할 수 있다.

### 12.7 관리자 화면

| 페이지 | 역할 | 주요 API |
|---|---|---|
| `AdminAccountsPage.vue` | 사용자/중개사 관리 | `/admin/users` |
| `AdminPropertiesPage.vue` | 매물 상태 관리 | `/admin/properties` |
| `AdminReportsPage.vue` | 신고 처리 | `/admin/reports` |
| `AdminStatisticsPage.vue` | 통계 대시보드 | `/admin/statistics` |

관리자 페이지는 라우터에서 `requiresAdmin`으로 막고, 백엔드에서도 `/api/admin/**`을 `ADMIN` 권한으로 보호한다.

## 13. 프론트엔드 유틸과 컴포저블

| 파일 | 역할 |
|---|---|
| `utils/accessibility-score.js` | 접근성 점수 화면 계산 |
| `utils/auth-role.js` | 사용자 역할 판별 |
| `utils/user-role.js` | 역할 라벨 |
| `utils/report-admin.js` | 신고 상태/유형 라벨 |
| `utils/property-form.js` | 매물 폼 기본값/정규화 보조 |
| `utils/kakaoMap.js` | Kakao 지도 로딩과 지도 헬퍼 |
| `utils/kakaoPostcode.js` | Kakao 우편번호 스크립트 로딩 |
| `composables/useAiChat.js` | AI 채팅 상태와 API 호출 |
| `composables/useMenuSearch.js` | 메뉴 검색 데이터 생성 |

`utils/kakaoMap.js`는 Kakao 지도 API를 직접 쓰기 쉽게 감싼 파일이다. 지도 라이브러리 로드 실패 시 화면 전체가 죽지 않도록 일부 noop 처리를 둔다.

## 14. CSS와 화면 스타일

전역 CSS는 `frontend/src/assets/styles.css`에 있다. 이 파일은 매우 크고 여러 화면 스타일을 한 곳에서 관리한다.

대략 다음 영역으로 나뉜다.

| 영역 | 설명 |
|---|---|
| reset/base | 기본 여백, 폰트, 색상 |
| header/footer | 공통 레이아웃 |
| home/hero | 홈 화면 |
| board/press/community | 공지, 뉴스, 커뮤니티 |
| map | 지도 탐색 화면 |
| property create/manage | 매물 등록/관리 |
| accessibility/recommendation | 접근성 점수와 추천 |
| offer | 역경매 제안 |
| admin | 관리자 화면 |
| responsive | 반응형 스타일 |

마루는 접근성 플랫폼이므로 스타일 작업 시 색 대비, 키보드 포커스, 버튼 라벨, 모달 포커스 이동을 항상 같이 봐야 한다.

## 15. 테스트 코드

테스트는 "이 로직이 기대한 대로 동작한다"를 코드로 확인하는 파일이다.

### 15.1 백엔드 테스트

백엔드 테스트는 `backend/src/test/java/org/example/maru/` 아래에 있다.

| 테스트 | 확인하는 내용 |
|---|---|
| `AccessibilityScoreCalculatorTest` | 접근성 점수 공식, 가중치, 등급 |
| `PropertyServiceTest` | 매물 생성, 좌표 보정, 관리자 상태 변경/삭제 |
| `FavoriteServiceTest` | 관심 매물 추가/중복/거래 완료 매물 차단 |
| `RecommendationServiceTest` | 관심/최근 이력 기반 추천, cold-start 추천 |
| `PropertyViewHistoryServiceTest` | 최근 본 매물 순서와 30개 제한 |
| `ReportServiceTest` | 신고 생성, 중복 신고 차단, 관리자 처리 |
| `ReviewServiceTest` | 인증 principal과 MARU 사용자 연결 |
| `NearbyFacilityChatServiceTest` | AI 채팅 요청 검증과 Authorization 헤더 |
| `AdminUserServiceTest` | 관리자 계정 관리 |
| `AdminStatisticsRepositoryTest` | 통계 SQL |
| `UserRepositoryTest` | 사용자 저장 |
| `HospitalNormalizeProcessorTest` | 병원 데이터 정규화 |
| `RawHospitalProcessorTest` | 원본 병원 필터링 |
| `HospitalSyncJobTest` | 병원 Batch 전체 흐름 |

테스트는 초보자에게도 좋은 설명서다. 어떤 입력을 넣으면 어떤 결과가 나와야 하는지 예제로 보여주기 때문이다.

### 15.2 프론트엔드 테스트

프론트엔드 테스트는 `frontend/src/**/*.spec.js` 형태다.

현재 확인한 핵심 테스트는 `frontend/src/utils/accessibility-score.spec.js`다.

이 테스트는 다음을 확인한다.

| 검증 | 의미 |
|---|---|
| null 카테고리 제외 | 값이 없는 점수는 총점에서 빼야 함 |
| 0 가중치 무시 | 사용자가 중요하지 않다고 둔 항목은 점수에 영향 없음 |
| 등급 기준 | 백엔드와 같은 등급 기준 유지 |

## 16. 스크립트

### 16.1 `scripts/`

| 파일 | 역할 |
|---|---|
| `dump-data.ps1` | MySQL 데이터를 `docs/database/maru-seed-data.sql`로 덤프 |
| `seed-data.ps1` | 실행 중인 서버의 Batch API를 호출해 데이터 적재 |
| `sync-prompts.ps1` | `prompts/`를 Claude/Codex용 위치로 동기화 |
| `sync-prompts.sh` | 같은 작업의 shell 버전 |

## 17. 대표 기능을 따라가며 읽기

### 17.1 로그인 버튼을 눌렀을 때

```text
frontend/src/pages/LoginPage.vue
  -> auth.login()
  -> frontend/src/stores/auth.js
  -> apiFetch('/auth/login')
  -> backend/controller/AuthApiController.java
  -> backend/repository/UserRepository.java
  -> users 테이블
```

핵심은 프론트엔드가 JWT를 `Authorization` 헤더에 담아 요청하고, 백엔드가 토큰 검증 결과를 인증 principal로 세운다는 점이다.

### 17.2 매물을 등록할 때

```text
frontend/src/pages/PropertyCreatePage.vue
  -> AddressSearchField / PropertyImageUploader / RegionSelectors
  -> apiFetch('/properties', { method: 'POST' })
  -> backend/controller/PropertyApiController.java
  -> backend/service/PropertyService.java
  -> backend/repository/PropertyRepository.java
  -> AccessibilityScoreService.recalculateProperty()
  -> properties / property_images / property_accessibility / property_accessibility_scores
```

이 흐름은 마루의 핵심 기능이 많이 모여 있어서 꼭 읽어볼 가치가 있다.

### 17.3 지도에서 매물을 클릭할 때

```text
frontend/src/pages/PropertyMapPage.vue
  -> 지도 마커 클릭
  -> selectedItem 변경
  -> /properties/{id}/views 기록
  -> /properties/{id}/images 조회
  -> /properties/{id}/reviews 조회
  -> /properties/{id}/accessibility-score 조회
  -> 상세 패널 렌더링
```

지도 화면은 여러 API를 동시에 쓰기 때문에 처음에는 복잡하다. 하지만 "데이터를 지도 아이템으로 바꾼 뒤 마커를 그린다"는 큰 구조만 잡으면 읽기 쉬워진다.

### 17.4 추천 매물을 볼 때

```text
frontend/src/pages/RecommendationsPage.vue
  -> GET /me/recommendations
  -> RecommendationApiController
  -> RecommendationService
  -> RecommendationRepository
  -> favorites + recent views + active properties
```

추천은 사용자의 관심 매물과 최근 본 매물을 기준으로 비슷한 매물을 찾는다.

### 17.5 중개사가 제안할 때

```text
frontend/src/pages/OfferCreatePage.vue
  -> GET /offers/available
  -> POST /offers
  -> OfferController
  -> OfferService
  -> PropertyOfferRepository
  -> property_offers
```

집주인이 직접 올린 `BY_OWNER` 매물만 제안 대상이 된다.

### 17.6 집주인이 제안을 선택할 때

```text
frontend/src/pages/OffersReceivedPage.vue
  -> GET /offers/received
  -> GET /offers/received/{propertyId}
  -> POST /offers/{offerId}/select
  -> OfferService.selectOffer()
  -> 선택 제안 SELECTED
  -> 나머지 대기 제안 REJECTED
  -> 매물 accepting_offers false
```

이 기능은 마루의 역경매 모델을 가장 잘 보여준다.

## 18. 파일별 빠른 요약

이 절은 "이 파일을 열면 무엇을 기대해야 하는가"를 빠르게 찾기 위한 색인이다.

### 18.1 백엔드 Controller

| 파일 | 한 줄 설명 |
|---|---|
| `AccessibilityScoreController.java` | 접근성 점수, 가중치, 접근성 검색 API |
| `AdminPropertyApiController.java` | 관리자 매물 상태/삭제 API |
| `AdminReportApiController.java` | 관리자 신고 처리 API |
| `AdminStatisticsApiController.java` | 관리자 통계 API |
| `AdminUserApiController.java` | 관리자 사용자/중개사 계정 API |
| `ApiController.java` | 지역, 지도, 실거래, 뉴스, 가격 예측, 시설 API |
| `AuthApiController.java` | 인증 API |
| `CommunityReviewApiController.java` | 커뮤니티 리뷰 API |
| `FavoriteApiController.java` | 관심 매물 API |
| `MemberApiController.java` | 내 회원 정보 API |
| `NearbyFacilityChatApiController.java` | AI 채팅 API |
| `NoticeApiController.java` | 공지 API |
| `OfferController.java` | 역경매 제안 API |
| `PropertyApiController.java` | 매물 API |
| `PropertyViewHistoryApiController.java` | 최근 본 매물 API |
| `RecommendationApiController.java` | 추천 API |
| `ReportController.java` | 신고 API |
| `ReviewController.java` | 매물 리뷰 API |

### 18.2 백엔드 Service

| 파일 | 한 줄 설명 |
|---|---|
| `AccessibilityScoreCalculator.java` | 접근성 점수 순수 계산기 |
| `AccessibilityScoreService.java` | 접근성 점수 저장/조회/검색 |
| `AdminStatisticsService.java` | 관리자 통계 전달 |
| `AdminUserService.java` | 관리자 계정 관리 규칙 |
| `BuildingEnrichmentService.java` | 매물과 건축물대장 정보 연결 |
| `DealGeocodeBackfillService.java` | 실거래 좌표 보정 |
| `ExploreService.java` | 주변 상권 임시 데이터 생성 |
| `FavoriteService.java` | 관심 매물 규칙 |
| `KakaoAddressGeocodingService.java` | 주소 좌표 변환 |
| `NearbyFacilityChatService.java` | AI 채팅 외부 API 호출 |
| `OfferService.java` | 역경매 제안 규칙 |
| `PricePredictionService.java` | 비교 거래 기반 가격 예측 |
| `PropertyImageStorageService.java` | S3 이미지 업로드 |
| `PropertyService.java` | 매물 등록/수정/삭제 핵심 |
| `PropertyViewHistoryService.java` | 최근 본 매물 관리 |
| `RecommendationService.java` | 개인화 추천 |
| `ReportService.java` | 신고 검증과 처리 |
| `ReviewService.java` | 리뷰 작성과 사용자 브리지 |

### 18.3 백엔드 Repository

| 파일 | 한 줄 설명 |
|---|---|
| `AccessibilityScoreRepository.java` | 접근성 점수와 주변 시설 SQL |
| `AdminStatisticsRepository.java` | 관리자 통계 SQL |
| `BuildingRepository.java` | 건축물 정보 SQL |
| `DealComplexRepository.java` | 실거래 단지 SQL |
| `FavoriteRepository.java` | 관심 매물 SQL |
| `HospitalQueryRepository.java` | 시설 조회 SQL |
| `InterestRepository.java` | 레거시 관심 지역 저장소. 현재 핵심 관심 매물은 `FavoriteRepository`가 담당 |
| `MaruUserRepository.java` | 인증 principal과 `users` 연결 |
| `NewsRepository.java` | Google News RSS 조회와 캐시 |
| `NoticeRepository.java` | `notices` 테이블 기반 공지 저장소 |
| `PricePredictionRepository.java` | 가격 예측 비교 거래 SQL |
| `PropertyOfferRepository.java` | 역경매 제안 SQL |
| `PropertyRepository.java` | 매물 핵심 SQL |
| `PropertyViewHistoryRepository.java` | 최근 본 매물 SQL |
| `RecommendationRepository.java` | 추천 후보/이력 SQL |
| `RegionRepository.java` | 지역 JSON 로딩 |
| `ReportRepository.java` | 신고 SQL |
| `ReviewRepository.java` | 리뷰 SQL |
| `UserRepository.java` | 사용자 SQL |

### 18.4 프론트엔드 주요 페이지

| 파일 | 한 줄 설명 |
|---|---|
| `HomePage.vue` | 홈 |
| `LoginPage.vue` | 로그인 |
| `SignupPage.vue` | 회원가입 |
| `FindPasswordPage.vue` | 임시 비밀번호 |
| `MemberPage.vue` | 마이페이지 |
| `PropertyMapPage.vue` | 지도 탐색 핵심 화면 |
| `PropertyCreatePage.vue` | 매물 등록/수정 |
| `PropertyManagePage.vue` | 내 매물 관리 |
| `PropertyComparePage.vue` | 매물 비교 |
| `AccessibilityScoresPage.vue` | 접근성 점수 검색 |
| `RecommendationsPage.vue` | 추천 매물 |
| `MyAnalysisPage.vue` | 내 접근성 분석 |
| `NearbyFacilitiesPage.vue` | AI 시설 상담 |
| `OfferCreatePage.vue` | 중개사 제안하기 |
| `OffersReceivedPage.vue` | 집주인 받은 제안 |
| `AdminAccountsPage.vue` | 관리자 계정 |
| `AdminPropertiesPage.vue` | 관리자 매물 |
| `AdminReportsPage.vue` | 관리자 신고 |
| `AdminStatisticsPage.vue` | 관리자 통계 |
| `FavoritePropertiesPage.vue` | 관심 매물 |
| `PricePredictionPage.vue` | 가격 예측 |
| `CommunityReviewsPage.vue` | 커뮤니티 리뷰 |
| `CommunityReportsPage.vue` | 커뮤니티 신고 |
| `NoticeListPage.vue` | 공지 목록 |
| `NoticeDetailPage.vue` | 공지 상세 |
| `NoticeFormPage.vue` | 공지 작성/수정 |
| `PressPage.vue` | 뉴스 |
| `MenuSearchPage.vue` | 메뉴 검색 |
| `FeaturePlaceholderPage.vue` | 일부 독립 기능의 placeholder 화면 |

## 19. 현재 코드에서 알아둘 점

코드를 읽으면서 확인한 실제 상태다. 버그라고 단정하기보다, 초보자가 헷갈리지 않도록 현재 코드의 성격을 구분한다.

| 항목 | 설명 |
|---|---|
| 문서 기준 | 현재 구현 기준 README와 정본 문서는 갱신되어 있다. 충돌 시 `docs/README.md`에서 정본을 찾는다 |
| DB 접근 | 현재 DB 접근은 MyBatis mapper와 repository 래퍼 중심이다 |
| 보안 설정 | `/api/**` 허용 규칙 때문에 별도 보호되지 않은 API는 공개될 수 있다 |
| Batch/Ingest API | 운영 환경에서는 관리자 보호가 필요하다 |
| 뉴스/상권 일부 | 뉴스는 RSS 캐시, 상권 일부는 원천 데이터 상황에 따라 생성/요약 성격이 섞인다 |
| 화면 placeholder | 라우터에는 요구사항 추적용 placeholder 화면이 일부 있다 |
| 마이페이지 일부 | 접근성 프로필, 알림 설정 등은 UI 중심으로 남은 부분이 있다 |
| AI 채팅 | 외부 API 토큰과 엔드포인트 설정이 있어야 동작한다 |
| 이미지 업로드 | S3 설정이 필요하다 |
| 실거래/시설 데이터 | 외부 API 키나 CSV 원천 데이터가 있어야 풍부하게 동작한다 |

## 20. 초보자를 위한 코드 읽기 순서

처음부터 모든 파일을 위에서 아래로 읽으면 지치기 쉽다. 기능 하나를 정해서 흐름을 따라가는 것이 좋다.

추천 순서는 다음과 같다.

1. 로그인: `LoginPage.vue` -> `auth.js` -> `AuthApiController` -> `UserRepository`
2. 매물 등록: `PropertyCreatePage.vue` -> `PropertyApiController` -> `PropertyService` -> `PropertyRepository`
3. 접근성 점수: `AccessibilityScoreController` -> `AccessibilityScoreService` -> `AccessibilityScoreCalculator`
4. 지도: `PropertyMapPage.vue` -> `ApiController` -> `PropertyRepository`/`DealComplexRepository`/`HospitalQueryRepository`
5. 추천: `RecommendationsPage.vue` -> `RecommendationService`
6. 역경매: `OfferCreatePage.vue`/`OffersReceivedPage.vue` -> `OfferService`
7. 관리자: `AdminStatisticsPage.vue` -> `AdminStatisticsRepository`

각 단계에서 "데이터 모양"이 궁금하면 `model/` 폴더를 같이 보면 된다.

## 21. 용어 풀이

| 용어 | 쉬운 설명 |
|---|---|
| API | 화면과 서버가 데이터를 주고받는 약속 |
| Controller | API 요청을 처음 받는 백엔드 코드 |
| Service | 업무 규칙을 처리하는 코드 |
| Repository | DB에 SQL을 보내는 코드 |
| Model/DTO | 데이터를 담는 그릇 |
| Migration | DB 구조 변경 파일 |
| Batch | 많은 데이터를 정해진 작업 단위로 처리하는 방식 |
| Ingest | 외부 파일을 읽어서 DB에 넣는 작업 |
| Reactive | Vue에서 값이 바뀌면 화면이 자동 갱신되는 상태 |
| Router | URL과 화면을 연결하는 장치 |
| Guard | 특정 화면에 들어가기 전 로그인/권한을 확인하는 코드 |
| Soft delete | 데이터를 지우지 않고 상태만 삭제처럼 바꾸는 방식 |
| Upsert | 있으면 업데이트, 없으면 삽입 |

## 22. 문서 작성 시 확인한 범위

이 문서는 다음 범위를 기준으로 작성했다.

| 범위 | 확인 내용 |
|---|---|
| 백엔드 Java | Controller, Service, Repository, Model, Security, Web, Batch, Ingest, Util |
| 백엔드 설정 | `pom.xml`, `application.yml`, 테스트 설정 |
| DB | 정본 DDL, Flyway 마이그레이션 |
| 백엔드 테스트 | Service/Repository/Batch/AI/접근성 테스트 |
| 프론트엔드 Vue/JS | 라우터, API, 상태, 페이지, 컴포넌트, 유틸, 컴포저블 |
| 프론트엔드 설정 | Vite, Vitest, ESLint, Prettier, package scripts |
| 스크립트 | 데이터 덤프, 시드, 프롬프트 동기화 |
| 정본 문서 | 제품, 요구사항, ERD, 기술 스택, 컨벤션 |

다음은 코드 의미 분석 대상에서 제외했다.

| 제외 대상 | 이유 |
|---|---|
| `node_modules/`, `target/`, `dist/` | 의존성/빌드 산출물 |
| 이미지/PDF | 바이너리 산출물 |
| lock 파일 전체 행 해설 | 의존성 잠금 파일이라 사람이 로직을 읽는 대상은 아님 |

## 23. 작성 후 검증 내역

작성일 기준으로 다음 검증을 실행했다.

| 검증 | 결과 |
|---|---|
| `git diff --check` | 통과 |
| `npx vitest run src/utils/accessibility-score.test.js --reporter=verbose` | 통과, 1개 파일 4개 테스트 |
| `mvn -Dtest=RecommendationServiceTest test` | 통과, 2개 테스트 |
| `mvn test` | 전체 실행 중 `RecommendationServiceTest.recommendsSimilarPropertiesWithReasons` 1개 실패 |

`mvn test`의 실패는 단독 실행에서 재현되지 않았다. 전체 테스트 실행 순서나 테스트 데이터 격리 문제로 의심된다. 이 문서 변경은 Markdown과 문서 색인만 수정하므로 애플리케이션 실행 코드에는 영향을 주지 않는다.

## 24. 다음에 개선하면 좋은 문서

이 문서 다음 단계로는 아래 문서를 만들면 좋다.

| 문서 | 목적 |
|---|---|
| API 명세서 | 프론트엔드와 백엔드 URL, 요청, 응답을 한눈에 정리 |
| 화면별 데이터 흐름표 | 각 페이지가 어떤 API와 상태를 쓰는지 정리 |
| DB 테이블별 예시 데이터 | 초보자가 테이블 관계를 쉽게 이해 |
| 운영 보안 점검표 | Batch/Ingest/Admin/API 공개 범위 점검 |
| 접근성 UI 체크리스트 | NFR-005 기준으로 화면 구현 검증 |
