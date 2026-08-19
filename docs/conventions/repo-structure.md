# 리포지토리 구조 컨벤션

> 새 파일의 위치와 디렉터리 책임을 정한다. 현재 파일 목록은 `rg --files`로 확인하고 문서에 버전 상한·파일 수를 하드코딩하지 않는다.

## 1. 최상위 구조

```text
petjari/
├── README.md        프로젝트 진입점
├── AGENTS.md        범용 AI 에이전트 공통 규칙
├── CLAUDE.md        Claude Code 컨텍스트
├── CONTRIBUTING.md  사람용 기여 가이드
├── backend/         Spring Boot REST API
├── frontend/        Vue 3 SPA
├── ai-service/      FastAPI 분석 서비스
├── docs/            제품·요구사항·기술·운영 문서
├── prompts/         슬래시 커맨드 정본
├── scripts/         데이터·프롬프트 도구
├── .claude/         Claude Code 설정·명령 사본
├── .codex/          Codex skill 사본
└── .gitlab/         issue/MR 템플릿
```

## 2. 코드

### Backend

```text
backend/src/main/java/org/example/petjari/
├── controller/    HTTP 경계·validation·권한 진입
├── service/       유스케이스·트랜잭션·도메인 조합
├── repository/    저장소 추상·row mapping
├── mapper/        MyBatis mapper interface
├── model/         도메인·DTO
├── config/        Spring 구성
├── security/      인증·인가
└── batch/         외부 데이터 batch

backend/src/main/resources/
├── mapper/        MyBatis XML
├── db/migration/  Flyway 정본
└── data/          안전한 코드·분류 fixture
```

새 REST 기능은 controller만 만들지 않고 service, repository/mapper, DTO·validation과 테스트의 책임을 함께 결정한다.

### Frontend

```text
frontend/src/
├── pages/         route 단위 화면
├── components/    재사용 UI
├── stores/        공유 상태
├── utils/         순수 함수·format·계산 보조
├── assets/        앱 정적 자산
├── api.js         공통 HTTP 계층
└── router.js      route·guard
```

페이지는 `PascalCasePage.vue`, 컴포넌트는 `PascalCase.vue`를 사용한다. API 호출을 컴포넌트마다 새로 구현하지 않는다.

### AI service

```text
ai-service/
├── app/           FastAPI route·추론·학습 정본 모듈
├── tests/         unittest
├── notebooks/     정본 모듈을 호출하는 실험/설명
└── models/        로컬 선택 모델, git 제외
```

## 3. 문서

| 디렉터리 | 둔다 | 정본 예시 |
|---|---|---|
| `docs/product/` | 비전·핵심 기능·점수 정책 | `core-features.md`, `scoring-methodology.md` |
| `docs/requirements/` | 시스템 범위·FR/NFR·유스케이스·상태 | `software-specification.md` |
| `docs/architecture/` | 기술·ERD·외부 API·환경 키 | `erd-mysql.md` |
| `docs/database/` | SQL snapshot·seed·복원 참고 | Flyway는 backend가 정본 |
| `docs/conventions/` | 코드·Git·테스트·문서 규칙 | 이 파일 |
| `docs/runbook/` | 실행·배포·장애 대응 절차 | `onboarding.md` |
| `docs/ai/` | AI 협업·명령 사용법 | `usage-rules.md` |
| `docs/planning/` | WBS·마일스톤 | `wbs.md` |
| `docs/explain/` | 현재 코드·화면 흐름 해설 | `codebase-walkthrough.md` |
| `docs/presentation/`, `docs/speak/` | 현재 구현 근거의 발표 자료 | 각 README |
| `docs/assets/` | 현재 문서 이미지 | 이미지·다이어그램 |
| `docs/archive/` | 이전 기준선 역사 자료 | 현재 계약으로 인용 금지 |

새 문서는 같은 내용을 복제하지 말고 정본 링크를 사용한다. 리팩터링 전 스크린샷·발표·화면 정의는 현재 문서로 억지로 이름만 바꾸지 않고 archive로 이동한다.

## 4. 파일 위치 결정

```text
코드인가?
├─ Backend HTTP/도메인/저장/배치 책임에 맞는 package
├─ Frontend route인가? pages/, 재사용 UI인가? components/
└─ AI route/추론/학습/테스트 책임에 맞는 directory

문서인가?
├─ 무엇/왜 → product 또는 requirements
├─ 어떻게 구성 → architecture
├─ 어떻게 실행/복구 → runbook
├─ 어떻게 작성 → conventions
├─ SQL snapshot/seed → database
└─ 이전 기준선 증거 → archive
```

위치가 둘 이상이면 수명과 정본 책임을 기준으로 하나를 고르고 다른 문서는 링크한다.

## 5. 명명

- 문서: `kebab-case.md`(루트 표준 파일 제외)
- SQL snapshot: `petjari-<purpose>-schema.sql`
- migration: `V<n>__<snake_case_description>.sql`
- Java: class `PascalCase`, package lowercase
- Vue: component `PascalCase.vue`
- JS utility: `kebab-case.js`
- 이미지: 내용이 드러나는 kebab-case와 확장자

리팩터링 이전 브랜드·context path·Java package·환경 변수 prefix는 archive 또는 명시적 migration 기록 밖의 현재 파일에 추가하지 않는다.

## 6. 생성 금지

- `.env`, 키, 인증서, 실사용자·실거래 데이터
- `node_modules`, `target`, `dist`, `.venv`, cache·log
- 모델·학습 데이터·대용량 dump
- 다른 위치에 복제한 migration 또는 mapper SQL
- 현재 기능처럼 보이는 placeholder 빈 페이지·문서
- 근거 없이 펫 시설을 자동 판별한다고 설명하는 AI 코드·문서

## 7. 변경 체크리스트

- 관련 하위 `AGENTS.md`를 읽었는가
- 새 파일이 한 가지 책임을 가지는가
- 기존 정본·공통 구현을 재사용했는가
- 프론트/API/DB/AI 계약을 함께 확인했는가
- `null`/미확인 의미를 보존했는가
- README/인덱스와 상대 링크를 갱신했는가
- 관련 테스트·lint·build를 실제로 실행했는가
