# 네이밍 컨벤션

> DB·API·Java·JavaScript·파일명의 일관된 이름 규칙. 헷갈리면 이 문서.

## 1. 데이터베이스 (MySQL/PostgreSQL)

| 대상 | 규칙 | 예시 |
|---|---|---|
| 테이블 | `snake_case`, **복수형** | `users`, `properties`, `property_pet_policies` |
| 컬럼 | `snake_case` | `created_at`, `pet_allowed` |
| PK | `id` 단일 (가능하면 UUID/CHAR(36)) | `id CHAR(36) PRIMARY KEY` |
| FK | `<참조테이블 단수형>_id` | `user_id`, `property_id` |
| 인덱스 | `idx_<테이블>_<컬럼>` | `idx_properties_status` |
| 유니크 키 | `uk_<테이블>_<컬럼>` | `uk_users_email` |
| 외래키 제약 | `fk_<테이블>_<참조>` | `fk_property_pet_policies_property` |
| ENUM 값 | `UPPER_SNAKE_CASE` | `'ACTIVE'`, `'DOG'` |
| 타임스탬프 | `created_at`, `updated_at`, `deleted_at` | (소프트 삭제 기본) |

## 2. REST API

| 대상 | 규칙 | 예시 |
|---|---|---|
| 경로 | `/api/<리소스-kebab-case>` | `/api/properties`, `/api/pet-fit-search` |
| 리소스 | **복수형** | `/api/properties/{id}` |
| 액션 | HTTP 메서드 (GET/POST/PUT/PATCH/DELETE) | `POST /api/properties` |
| 하위 액션 | 동사 자제, 명사 우선. 불가피하면 동사 | `POST /api/properties/{id}/analyze-image` |
| 쿼리 파라미터 | `snake_case` 또는 `camelCase` (한쪽 일관) — 펫자리는 `snake_case` | `?has_elevator=true&min_score=70` |
| 응답 JSON 키 | `snake_case` (백엔드와 일치) | `{ "entrance_door_width_cm": 0 }` |
| 페이지네이션 | `?page=1&size=20` | |
| 정렬 | `?sort=score_desc` 또는 `?sort=created_at&order=desc` | |

## 3. Java (Spring Boot)

| 대상 | 규칙 | 예시 |
|---|---|---|
| 패키지 | `lowercase`, 도메인 역순 + 모듈 | `org.example.petjari.controller` |
| 클래스 | `PascalCase` | `PropertyService`, `PetFitScoreCalculator` |
| 인터페이스 | `PascalCase` (접두사 `I` 금지) | `PropertyRepository` (구현체는 `PropertyRepositoryImpl` 필요 시) |
| 메서드 | `camelCase`, 동사로 시작 | `findById`, `calculateScore`, `isAvailable` |
| 변수 | `camelCase` | `propertyId`, `scoreDetails` |
| 상수 | `UPPER_SNAKE_CASE` | `MAX_RETRY_COUNT`, `DEFAULT_PAGE_SIZE` |
| 제네릭 타입 | 한 글자 대문자 또는 의미 있는 PascalCase | `T`, `K`, `V`, `Property` |
| 테스트 | `<클래스명>Test`, `<클래스명>IT` | `PropertyServiceTest`, `PropertyControllerIT` |

### 3-1. Java 패키지 구조

```text
org.example.petjari
├── controller       REST 컨트롤러
├── service          비즈니스 로직
├── repository       데이터 접근 (JDBC/MyBatis/JPA)
├── model            DTO/Entity/도메인
│   ├── dto          요청/응답 DTO
│   ├── entity       DB 엔티티
│   └── enums        ENUM
├── config           설정 클래스
├── exception        커스텀 예외
├── util             유틸리티
└── web              MVC 설정·인터셉터
```

(펫자리 도메인 추가 시 점진 확장. [`repo-structure.md`](repo-structure.md) 참조)

## 4. JavaScript / Vue

| 대상 | 규칙 | 예시 |
|---|---|---|
| 변수·함수 | `camelCase` | `propertyList`, `fetchProperties()` |
| 컴포넌트 | `PascalCase` | `PropertyCard.vue`, `PetFitScoreCard.vue` |
| 페이지 컴포넌트 | `<도메인>Page.vue` | `SearchPage.vue`, `PropertyDetailPage.vue` |
| Store | `<도메인>.js` (camelCase) | `auth.js`, `petProfile.js` |
| 유틸 | `kebab-case.js` | `format-currency.js`, `leaflet-helpers.js` |
| Props | `camelCase` (JS), 템플릿에선 `kebab-case` | `<PropertyCard :property-id="id" />` |
| Emit 이벤트 | `kebab-case` | `@update:filter`, `@property-selected` |
| 상수 | `UPPER_SNAKE_CASE` | `MAX_RESULTS`, `API_BASE_URL` |
| CSS 클래스 | `kebab-case` | `.property-card`, `.is-active` |

### 4-1. 디렉터리/파일

```text
frontend/src/
├── pages/           PascalCasePage.vue
├── components/      PascalCase.vue
├── stores/          camelCase.js
├── utils/           kebab-case.js
├── api.js
├── router.js
├── main.js
└── App.vue
```

## 5. 일반 파일

| 파일 | 규칙 | 예시 |
|---|---|---|
| 문서 (.md) | `kebab-case.md` | `repo-structure.md`, `tech-stack.md` |
| 이미지 | `kebab-case.<ext>` | `petjari-domain-erd.png` |
| 설정 (.yml, .json) | `kebab-case` 또는 도구 표준 | `application.yml`, `package.json` |
| 루트 메타 | 관습 따름 (대문자) | `README.md`, `CLAUDE.md`, `AGENTS.md`, `LICENSE` |
| 환경 변수 파일 | `.env`, `.env.local`, `.env.example` | (git 무시) |

## 6. 자주 헷갈리는 케이스

### 6-1. ID 컬럼 명
- DB: `user_id`, `property_id`
- Java DTO 필드: `userId`, `propertyId`
- JSON: `user_id`, `property_id` (DB와 일치)
- URL 경로변수: `{userId}`, `{propertyId}` (Java 변수와 일치)

### 6-2. Boolean
- DB: `has_elevator`, `is_active` (`is_/has_` 접두사 권장)
- Java: `hasElevator()`, `isActive()`
- JSON: `has_elevator`, `is_active`

### 6-3. 시간 단위
- DB: `created_at`, `verified_at` (TIMESTAMP/DATETIME)
- Java: `createdAt` (`LocalDateTime` 또는 `Instant`)
- JSON: `created_at` (ISO 8601 문자열)

## 7. 충돌 시 우선순위

1. 이 문서
2. 각 언어/프레임워크 공식 컨벤션 (Java Code Conventions, Vue Style Guide)
3. 기존 코드 패턴

새 컨벤션 추가가 필요하면 [`git.md`](git.md)의 RFC 절차.
