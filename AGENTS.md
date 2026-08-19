# AGENTS.md — 펫자리 에이전트 공통 지침

> 이 파일은 이 저장소에서 작업하는 모든 AI 에이전트의 공통 규칙이다. 하위 디렉터리의 `AGENTS.md`가 더 구체적인 규칙을 추가할 수 있다.

## 1. 프로젝트 정의

**펫자리(PETJARI)**는 반려동물과 함께 살 집을 찾는 보호자가 매물의 반려동물 정책과 주변 생활 환경을 한 번에 비교하고, 집주인·중개사와 조건을 조율하도록 돕는 주거 플랫폼이다.

- 사용자: 반려동물 보호자/집주인(`USER`), 중개사(`AGENT`), 운영자(`ADMIN`)
- 핵심 흐름: 반려동물 프로필과 주거 조건 → 지도·목록 검색 → 펫 적합도 비교 → 관심·비교·추천 → 매물 등록 → 중개사 제안 → 채팅·후기·신고·관리
- 기술 기반: Java 21, Spring Boot 3.4, MyBatis, MySQL, Vue 3/Vite, FastAPI
- 기술 식별자: Java 패키지 `org.example.petjari`, DB `petjari`, context path `/petjari`, 환경 변수 접두사 `PETJARI_`

제품 정본은 [`docs/product/core-features.md`](docs/product/core-features.md), 구현 범위 정본은 [`docs/requirements/software-specification.md`](docs/requirements/software-specification.md)다.

현재 구현 경계를 바꾸거나 설명할 때는 다음을 지킨다.

- 공개 회원가입은 `USER`만 허용한다. `AGENT`는 `ADMIN` 역할 변경으로 부여하며 구조화된 중개사 프로필 온보딩·검증은 아직 부분 구현이다.
- 검증된 이메일·SMS 채널이 없는 비밀번호 복구를 구현된 기능으로 설명하지 않는다. 현재 endpoint는 generic `501`을 반환한다.
- Kakao OAuth 애플리케이션 JWT는 query가 아닌 URL fragment로 전달하고, 프론트 callback이 읽은 즉시 주소에서 제거하는 경계를 유지한다.
- 새 매물은 `ACTIVE`로 저장된다. 관리자 상태·반려·삭제 관리를 등록 전 의무 승인 절차로 과장하지 않는다.
- 제안 선택과 매물 buyer·seller 채팅은 직접 FK나 자동 생성으로 연결되지 않는다.

## 2. 반드시 지킬 원칙

1. 문서와 코드가 충돌하면 실제 구현을 확인하고 정본 문서의 상태를 함께 갱신한다.
2. 비밀 값, 개인 정보, 실사용자·실거래 데이터를 커밋하지 않는다.
3. `reset --hard`, 강제 push, 운영 DB 초기화처럼 복구하기 어려운 작업은 명시적 승인을 받는다.
4. 커밋은 Conventional Commits 형식(`<type>(<scope>): <요약>`)을 사용하고 `main`에는 직접 push하지 않는다.
5. 새 외부 API나 AI 기능을 구현한 것처럼 문서에 쓰지 않는다. 미연동 기능은 `계획` 또는 `placeholder`로 표시한다.
6. 웹 접근성(ARIA, 키보드, 대체 텍스트, label, 포커스, 색 대비)은 제품 주제와 별개로 항상 지킨다.

## 3. 펫 도메인 계약

### 펫 적합도 카테고리

API의 카테고리 키는 다음 7개를 사용한다.

| 키 | 의미 |
|---|---|
| `access` | 엘리베이터·공용부 출입 편의 |
| `petMobilitySafety` | 미끄럼, 추락, 이탈 등 실내외 이동 안전 |
| `veterinary` | 동물병원 접근성 |
| `walkingParks` | 산책로·공원 접근성 |
| `dailyConvenience` | 보호자의 일상 편의시설 |
| `petServices` | 미용·호텔·돌봄 등 반려동물 서비스 |
| `transit` | 대중교통 접근성 |

정본 API는 `/api/pet-fit-search`, `/api/properties/{id}/pet-fit-score`, `/api/me/pet-fit-weights`다. 리팩터링 이전 점수 경로를 새 코드나 문서에 추가하지 않는다.

### 매물 반려동물 정책

`petPolicy`는 `petAllowed`, `allowedPetTypes`, `maxPetSize`, `maxPetCount`, `extraDeposit`, `hasElevator`, `hasSafetyGate`, `hasNonSlipFloor`, `hasBalconySafety`, `hasPetWashStation`, `hasSoundproofing`, `note`를 사용한다. 제안의 현장 확인 필드는 `petPolicyVisit`, 후기 평점은 `petLivingRating`, 허위 정책 신고 유형은 `WRONG_PET_POLICY`다.

### 이미지 AI 경계

현재 이미지 AI는 **냉장고, 전자레인지, TV, 침대, 세탁기, 에어컨 6종 옵션 탐지와 이미지 비율 왜곡 검사만** 제공한다. 반려동물, 안전문, 미끄럼 방지 바닥, 방음, 펫 세척 시설을 판별하는 모델이 아니다. 이 정보는 등록자 입력과 중개사 현장 확인을 기준으로 다룬다.

## 4. 정본 문서

| 주제 | 정본 |
|---|---|
| 서비스 정체성·기능 | [`docs/product/core-features.md`](docs/product/core-features.md) |
| 점수 정책 | [`docs/product/scoring-methodology.md`](docs/product/scoring-methodology.md) |
| 구현/부분 구현/계획 범위 | [`docs/requirements/software-specification.md`](docs/requirements/software-specification.md) |
| 요구사항 ID | [`docs/requirements/requirements-definition.md`](docs/requirements/requirements-definition.md) |
| 유스케이스 | [`docs/requirements/use-cases.md`](docs/requirements/use-cases.md) |
| DB 관계·스키마 | [`docs/architecture/erd-mysql.md`](docs/architecture/erd-mysql.md), [`docs/database/petjari-schema.sql`](docs/database/petjari-schema.sql) |
| 환경 변수 | [`docs/architecture/environment-keys.md`](docs/architecture/environment-keys.md) |
| 실행·검증 | [`docs/runbook/onboarding.md`](docs/runbook/onboarding.md) |

## 5. 코드 작업 규칙

### Backend

- Controller → Service → Repository/Mapper 책임을 유지하고 생성자 주입을 사용한다.
- DTO와 영속 모델을 분리하고 입력은 `jakarta.validation`으로 검증한다.
- 스키마 변경은 새 Flyway migration으로 추가하며, 이미 적용된 migration을 고쳐 쓰지 않는다.
- 검증: `mvn spotless:check`, `mvn test`, 가능하면 `mvn package`.

### Frontend

- Vue 3 Composition API와 `<script setup>`을 사용한다.
- HTTP 호출은 공통 API 계층을 통하고, 컴포넌트에서 직접 `fetch`하지 않는다.
- 페이지는 `PascalCasePage.vue`, 재사용 컴포넌트는 `PascalCase.vue`로 명명한다.
- 검증: `npm test -- --run`, `npm run lint`, `npm run build`.

### AI service

- 학습 정본은 Python 모듈에 두며 노트북은 정본 함수를 호출한다.
- feature 순서나 schema 변경 시 학습·추론·API·테스트 호환성을 함께 확인한다.
- 모델과 학습 산출물은 명시적 요청 없이 저장소에 넣지 않는다.
- 검증: Python compile 검사와 `unittest` 전체.

## 6. 문서·도구 컨텍스트

@docs/conventions/repo-structure.md
@docs/conventions/git.md
@docs/conventions/naming.md
@docs/conventions/code-backend.md
@docs/conventions/code-frontend.md
@docs/conventions/testing.md
@docs/conventions/documentation.md
@docs/ai/usage-rules.md

- `backend/` 작업: [`backend/AGENTS.md`](backend/AGENTS.md)
- `frontend/` 작업: [`frontend/AGENTS.md`](frontend/AGENTS.md)
- `docs/` 작업: [`docs/AGENTS.md`](docs/AGENTS.md)

슬래시 커맨드 정본은 [`prompts/`](prompts/)이고 `.claude/commands/`와 `.codex/skills/`는 동기화 사본이다.

## 7. 완료 전 확인

- 서비스명, 문구, 샘플이 펫자리 도메인과 일치한다.
- UI·API·DB·문서가 같은 필드와 상태를 사용한다.
- 반려동물 정책의 미확인 값은 거짓 `false`가 아니라 `unknown`/`null`로 보존한다.
- 기존 장애인 특화 서비스 설명이 현재 제품 설명처럼 남아 있지 않다.
- 이미지 AI를 반려동물 시설 탐지기로 오해하게 하는 문구가 없다.
- 변경 범위에 맞는 테스트·린트·빌드 결과를 실제 실행한 범위만 보고한다.
