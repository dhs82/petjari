# 펫자리 (PETJARI)

> 반려동물 정책, 주거 안전과 주변 생활권을 함께 비교하고 중개사 확인 제안까지 연결하는 반려동물 동반 주거 플랫폼

펫자리는 일반 매물의 모호한 “반려동물 가능” 표시를 허용 동물·크기·마릿수·추가 보증금, 주거 시설과 주변 환경으로 나누어 보여 줍니다. 보호자는 본인의 반려동물 프로필과 중요도에 맞춰 매물을 찾고, 집주인은 직접 등록한 매물에 대해 여러 중개사의 정책 확인·현장 방문·중개 조건 제안을 비교할 수 있습니다.

## 핵심 흐름

```text
반려동물 프로필·주거 조건
  → 지도/목록 검색
  → 펫 정책 + 7개 적합도 + 미확인 항목 확인
  → 관심/최근/비교/추천
  → 집주인 매물 등록
  → 중개사 정책·현장방문·중개 조건 제안
  → 제안 선택·채팅·거래 후기·신고·관리
```

## 주요 기능

| 영역 | 기능 |
|---|---|
| 인증·회원 | 공개 `USER` 회원가입·로그인, JWT, Kakao OAuth, 회원정보, 관리자 역할 변경 기반 `AGENT`/`ADMIN` 권한 |
| 펫 프로필 | 주 반려동물 유형, 크기, 마릿수, 이동·조용한 집·병원·산책 요구와 메모 |
| 매물 | 지도·목록·상세, 등록·수정·삭제, 이미지, 일반 옵션, 운영 상태 |
| 펫 정책 | 허용 여부·동물 종류·최대 크기·마릿수·추가 보증금과 시설·메모 |
| 펫 적합도 | 출입 편의, 이동·안전, 동물병원, 산책·공원, 생활 편의, 펫 서비스, 교통 |
| 개인화 | 사용자 가중치, 관심·최근 본 매물, 비교, 추천과 근거 |
| 거래 연결 | 집주인 직접 등록, 중개사 경쟁 제안, 정책 현장 확인, 선택·거절, 채팅 |
| 신뢰·운영 | 거래·펫 생활 후기, 허위 정책 신고, 알림, 공지, 관리자 큐·통계 |
| 보조 분석 | 실거래가·건축물·일부 생활 데이터, 뉴스 기반 분석, 선택적 AI 챗 |

구현·부분 구현·계획·제외 경계는 [`docs/requirements/software-specification.md`](docs/requirements/software-specification.md)가 정본입니다.

## 펫 적합도

펫 적합도는 계약 허용 판정이 아니라 후보 비교용 보조 지표입니다.

| 키 | 표시명 |
|---|---|
| `access` | 엘리베이터·공용부 출입 편의 |
| `petMobilitySafety` | 미끄럼·추락·이탈 등 이동 안전 |
| `veterinary` | 동물병원 접근 |
| `walkingParks` | 산책로·공원 접근 |
| `dailyConvenience` | 보호자의 생활 편의 |
| `petServices` | 미용·호텔·돌봄 등 펫 서비스 |
| `transit` | 대중교통 접근 |

총점과 함께 정책 충돌, 카테고리별 점수와 미확인을 확인해야 합니다. 현재 점수 API는 상세 source/evidence를 노출하지 않으며 후속 계약입니다. 상세 산식은 [`docs/product/scoring-methodology.md`](docs/product/scoring-methodology.md)를 따릅니다.

## 이미지 AI의 실제 범위

현재 FastAPI 이미지 분석은 다음만 제공합니다.

- 냉장고, 전자레인지, TV, 침대, 세탁기, 에어컨 6종 옵션 탐지
- 이미지 종횡비 왜곡 검사

반려동물, 안전문, 미끄럼 방지 바닥, 발코니 안전, 방음이나 펫 세척 시설을 탐지하지 않습니다. 펫 정책은 등록자 입력과 중개사 현장 확인을 사용하며, AI 결과를 펫 적합도 근거로 사용하지 않습니다.

## 기술 스택

| 영역 | 기술 |
|---|---|
| Backend | Java 21, Spring Boot 3.4, Maven, MyBatis, Flyway, MySQL 8 |
| Frontend | Vue 3, Vite 8, Vue Router, Bootstrap, Vitest 4 |
| AI service | Python 3.10+, FastAPI, Uvicorn, 선택적 Ultralytics YOLO 모델 |
| Integrations | Kakao 지도/OAuth, 공공 부동산·건축·시설 API, 선택적 S3·OpenAI |

### 기술 식별자

- Java package: `org.example.petjari`
- Backend context path: `/petjari`
- API base: `http://localhost:8080/petjari/api`
- WebSocket: `/petjari/ws`
- DB/schema: `petjari`
- 환경 변수 prefix: `PETJARI_`

## 빠른 시작

전체 설정은 [`docs/runbook/onboarding.md`](docs/runbook/onboarding.md)를 먼저 확인하세요. 실제 비밀 값은 `.env`에만 두고 커밋하지 않습니다.

### 1. MySQL

```sql
CREATE DATABASE petjari CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

스키마는 백엔드 시작 시 Flyway가 적용합니다. `docs/database`의 스냅샷 SQL을 Flyway보다 먼저 수동 적용하지 마세요.

### 2. Backend

```powershell
cd backend
Copy-Item .env.example .env
mvn spring-boot:run
```

기본 주소: `http://localhost:8080/petjari`

### 3. Frontend

```powershell
cd frontend
Copy-Item .env.example .env
npm install
npm run dev
```

기본 주소: `http://localhost:5173`

### 4. AI service

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
Copy-Item .env.example .env
uvicorn app.main:app --env-file .env --host 0.0.0.0 --port 8001
```

AI 설정 코드는 `.env`를 자체 로드하지 않으므로 로컬 파일 값을 쓰려면 Uvicorn의 `--env-file .env`가 필요합니다. `models/best.pt`는 선택 사항이며 저장소에 포함하지 않습니다. 모델이나 AI 서비스가 없어도 일반 옵션과 펫 정책을 수동 입력할 수 있어야 합니다.

## 주요 API

모든 경로 앞에는 `/petjari` context path가 붙습니다.

| 목적 | 메서드·경로 |
|---|---|
| 내 펫 프로필 | `GET/PUT /api/me/pet-profile` |
| 펫 적합도 검색 | `GET /api/pet-fit-search` |
| 매물 펫 적합도 | `GET /api/properties/{id}/pet-fit-score` |
| 내 점수 가중치 | `GET/PUT /api/me/pet-fit-weights` |
| 매물 | `/api/properties` 하위 조회·등록·수정·삭제 |
| 제안 | `/api/offers` 하위 등록·선택·거절 |
| 채팅 | `/api/chats`, WebSocket `/petjari/ws` |
| 관리자 | `/api/admin` 하위 회원·매물·신고·통계 |

WebSocket STOMP 연결은 `CONNECT` native header의 `Authorization: Bearer <JWT>`가 필수다. 본인 알림 topic과 참여 중인 채팅방 topic만 구독할 수 있으며 handshake Origin은 `PETJARI_CORS_ALLOWED_ORIGINS` allowlist를 따른다.

세부 요청·응답 계약은 코드와 [`docs/requirements/`](docs/requirements/)를 함께 확인합니다.

## 검증

### Backend

```powershell
cd backend
mvn spotless:check
mvn test
mvn package
```

### Frontend

```powershell
cd frontend
npm test -- --run
npm run lint
npm run build
```

### AI service

```powershell
cd ai-service
python -m compileall app tests
python -m unittest discover -s tests -v
```

## 저장소 구조

```text
new/
├── backend/       Spring Boot REST API
├── frontend/      Vue 3 SPA
├── ai-service/    FastAPI 이미지·분석 서비스
├── docs/          제품·요구사항·아키텍처·실행 문서
├── prompts/       AI 슬래시 커맨드 정본
├── scripts/       데이터·프롬프트 도구
├── .claude/       Claude Code 명령 사본
├── .codex/        Codex skill 사본
└── .gitlab/       이슈·MR 템플릿
```

## 문서

| 주제 | 시작점 |
|---|---|
| 제품 | [`docs/product/core-features.md`](docs/product/core-features.md) |
| 요구사항·상태 | [`docs/requirements/software-specification.md`](docs/requirements/software-specification.md) |
| 펫 적합도 | [`docs/product/scoring-methodology.md`](docs/product/scoring-methodology.md) |
| DB/ERD | [`docs/architecture/erd-mysql.md`](docs/architecture/erd-mysql.md) |
| 환경 변수 | [`docs/architecture/environment-keys.md`](docs/architecture/environment-keys.md) |
| 온보딩 | [`docs/runbook/onboarding.md`](docs/runbook/onboarding.md) |
| 기여 | [`CONTRIBUTING.md`](CONTRIBUTING.md) |

## 현재 제한

- 공개 회원가입은 `USER`만 발급한다. `AGENT`는 관리자가 회원 역할을 변경해 부여하며, 중개사 사무소·자격 정보를 입력하고 `verified`를 심사하는 운영용 온보딩 흐름은 아직 없다.
- 검증된 이메일·SMS 전달 채널이 없어 안전한 비밀번호 복구를 제공하지 않는다. `/api/auth/find-password`는 PII 조회나 비밀번호 변경을 하지 않고 평문 비밀 값을 반환하지 않으며, 계정 존재 여부와 무관하게 동일한 `501 Not Implemented` 응답을 반환한다.
- 새 매물은 현재 `ACTIVE`로 즉시 저장된다. 관리자는 이후 `PENDING`·`ACTIVE`·`REJECTED` 상태 변경, 반려 사유 기록과 삭제를 수행하며, 등록 전 의무 승인 절차로 설명하지 않는다.
- 외부 시설 데이터의 지역별 완전성과 동물병원·펫 서비스 분류는 별도 검증이 필요합니다.
- 현재 주변 시설 점수의 0은 실제 0건과 데이터 미수집을 구분하지 못합니다. source·상세 근거·데이터 충족률은 후속 계약입니다.
- 공원 존재는 반려동물 출입 허용이나 이용 규칙을 보증하지 않습니다.
- 구조화된 계약 특약, 전자서명, 결제, 대출·보험과 법률 자문은 제공하지 않습니다.
- 펫 적합도는 정보 비교용이며 계약 전 최신 정책을 집주인·중개사에게 다시 확인해야 합니다.

## 기여와 라이선스

기여 절차는 [`CONTRIBUTING.md`](CONTRIBUTING.md), AI 에이전트 규칙은 [`AGENTS.md`](AGENTS.md)를 따릅니다. SSAFY 학습 프로젝트이며 별도 라이선스는 아직 정하지 않았습니다.
