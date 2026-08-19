> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# 프로젝트 전체 구조 발표 자료

> 마루 프로젝트가 어떤 폴더와 실행 구성으로 나뉘고, 사용자의 요청이 프론트엔드에서 백엔드, DB, AI 서비스까지 어떻게 흘러가는지 설명하는 발표용 자료.

## 1. 한 문장 요약

마루는 **접근성이 필요한 사용자가 살기 편한 매물을 찾고, 개인 매도자가 여러 중개사의 제안을 비교할 수 있게 돕는 부동산 플랫폼**이다.

발표에서는 먼저 전체를 이렇게 말하면 이해가 쉽다.

```text
사용자 화면은 Vue가 담당하고,
업무 규칙과 데이터 저장은 Spring Boot가 담당하고,
실제 데이터는 MySQL에 저장하고,
이미지 인식과 GPT 보조 기능은 별도 AI 흐름으로 분리되어 있다.
```

## 2. 초보자용 비유

마루를 식당으로 비유하면 구조가 쉽다.

| 프로젝트 구성 | 식당 비유 | 실제 역할 |
|---|---|---|
| `frontend/` | 손님이 보는 메뉴판과 주문 화면 | 사용자가 클릭하고 입력하는 화면 |
| `backend/` | 주문을 받아 주방과 창고에 전달하는 직원 | 로그인, 매물 등록, 검색, 검증, 저장 처리 |
| MySQL | 재료와 주문 기록을 보관하는 창고 | 회원, 매물, 이미지, 점수, 제안, 채팅 데이터 저장 |
| `ai-service/` | 사진 판독이나 분석을 도와주는 보조 전문가 | 이미지 옵션 인식, 뉴스 분석, AI 보조 기능 |
| AWS | 식당 건물과 외부 간판 | 서버 실행, 파일 저장, 외부 접속 |
| `docs/` | 운영 매뉴얼과 발표 자료 | 요구사항, 구조, 실행법, 발표 자료 정리 |

핵심은 **한 곳이 모든 일을 하지 않는다**는 점이다. 화면, 업무 처리, 저장소, AI가 역할을 나누어 협업한다.

## 3. 최상위 폴더 구조

프로젝트 루트 기준으로 주요 폴더는 다음과 같다.

| 폴더 | 초보자 기준 설명 | 발표 때 강조할 점 |
|---|---|---|
| `backend/` | Java와 Spring Boot로 만든 서버 | 데이터 검증, 권한 확인, DB 저장, 외부 API 연동을 담당 |
| `frontend/` | Vue 3와 Vite로 만든 웹 화면 | 사용자가 보는 페이지와 버튼, 입력 폼을 담당 |
| `ai-service/` | Python 기반 AI 보조 서버 | ML/GPT와 가까운 분석 기능을 분리해서 담당 |
| `docs/` | 프로젝트 문서 | 요구사항, ERD, 실행법, 발표 자료가 모여 있음 |
| `scripts/` | 보조 스크립트 | 반복 작업이나 운영 보조 명령을 담는 위치 |
| `prompts/` | AI 작업 프롬프트 | 팀이 쓰는 슬래시 커맨드와 AI 작업 흐름의 원본 |
| `.codex/` | Codex용 설정과 스킬 | 로컬 AI 작업 자동화 설정 |
| `.claude/` | Claude Code용 설정 | 다른 AI 도구와 공유하는 작업 규칙 일부 |
| `.gitlab/` | GitLab CI와 템플릿 | MR, 이슈, CI 파이프라인 관련 파일 |

발표 때는 `backend`, `frontend`, `ai-service`, `docs` 네 개만 먼저 잡고 가면 된다. 나머지는 협업과 자동화를 돕는 보조 폴더라고 설명하면 된다.

## 4. 전체 실행 구조

마루의 기본 흐름은 웹 서비스의 전형적인 구조다.

```mermaid
flowchart LR
    User[사용자 브라우저] --> Frontend[Vue 프론트엔드]
    Frontend -->|/maru/api 요청| Backend[Spring Boot 백엔드]
    Backend -->|조회/저장| DB[(MySQL)]
    Backend -->|파일 업로드| S3[AWS S3]
    Backend -->|이미지/분석 요청| AI[Python ai-service]
    Backend -->|공공데이터/지도/주소| External[외부 API]
    AI -->|분석 결과| Backend
    Backend -->|JSON 응답| Frontend
    Frontend --> User
```

이 그림의 핵심은 다음이다.

- 사용자는 `frontend/` 화면만 직접 본다.
- 화면은 데이터를 직접 DB에서 꺼내지 않는다.
- 모든 중요한 데이터 요청은 `backend/`를 지나간다.
- 백엔드는 권한과 입력값을 확인한 뒤 DB, S3, AI 서비스, 외부 API를 호출한다.
- 결과는 JSON 형태로 프론트엔드에 돌아오고, Vue가 화면에 보여준다.

## 5. 백엔드 구조

백엔드는 `backend/src/main/java/org/example/maru` 아래에 기능별 패키지로 나뉜다.

| 패키지 | 역할 | 쉽게 말하면 |
|---|---|---|
| `controller` | HTTP 요청을 받는 입구 | 사용자가 누른 버튼의 요청이 처음 도착하는 곳 |
| `service` | 실제 업무 규칙 처리 | 매물 등록 가능 여부, 접근성 점수 계산, 추천 로직 처리 |
| `mapper` | MyBatis로 DB SQL 실행 | DB에 저장하거나 조회하는 통로 |
| `model` | 요청, 응답, DB 데이터 모양 | 데이터 운반용 객체 |
| `repository` | 일부 저장소 접근 추상화 | 데이터 접근을 정리하는 계층 |
| `security` | 로그인, JWT, 권한 처리 | 누가 요청했는지 확인 |
| `config` | Spring 설정 | 보안, CORS, 외부 연동 설정 |
| `batch` | 배치 작업 | 공공데이터 수집 같은 반복 작업 |
| `ingest` | 외부 데이터 적재 | 외부 데이터를 가져와 내부 DB에 넣는 흐름 |
| `util` | 공통 도구 | 여러 곳에서 쓰는 보조 함수 |
| `web` | 웹 공통 처리 | API 응답, 예외 처리 등 웹 관련 보조 |

백엔드 요청 하나는 보통 아래 순서로 진행된다.

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as Controller
    participant S as Service
    participant M as Mapper
    participant D as MySQL

    B->>C: API 요청
    C->>C: 요청값과 로그인 정보 확인
    C->>S: 업무 처리 요청
    S->>S: 권한, 상태, 규칙 검증
    S->>M: DB 조회/저장 요청
    M->>D: SQL 실행
    D-->>M: 결과 반환
    M-->>S: 데이터 반환
    S-->>C: 응답 DTO 반환
    C-->>B: JSON 응답
```

초보자에게는 `Controller는 접수창구`, `Service는 실제 판단`, `Mapper는 DB 담당`이라고 설명하면 된다.

## 6. 주요 백엔드 API 묶음

컨트롤러 이름을 보면 기능 묶음이 드러난다.

| 컨트롤러 | 대표 기능 | 대표 URL |
|---|---|---|
| `AuthApiController` | 로그인, 회원가입, 내 정보 확인 | `/api/auth/*` |
| `MemberApiController` | 회원 프로필 조회, 수정, 탈퇴 | `/api/member` |
| `PropertyApiController` | 매물 목록, 상세, 등록, 수정, 삭제, 이미지 업로드 | `/api/properties/*` |
| `AccessibilityScoreController` | 접근성 점수 조회, 검색, 가중치 저장 | `/api/properties/{id}/accessibility-score` |
| `OfferApiController` | 역경매 제안 조회, 제출, 선택, 거절 | `/api/offers/*` |
| `ChatApiController` | 채팅방과 메시지 | `/api/chats/*` |
| `FavoriteApiController` | 관심 매물 | `/api/favorites/*` |
| `RecommendationApiController` | 개인 추천 매물 | `/api/me/recommendations` |
| `ReportApiController` | 신고 | `/api/reports/*` |
| `Admin*Controller` | 관리자 기능 | `/api/admin/*` |
| `ApiController` | 지도, 지역, 뉴스, 가격 예측, 주변 시설 | `/api/regions`, `/api/news`, `/api/price-prediction` 등 |

발표 때 모든 URL을 외울 필요는 없다. 중요한 것은 **URL 앞부분만 봐도 기능 영역이 보인다**는 점이다.

## 7. 프론트엔드 구조

프론트엔드는 `frontend/src` 아래에서 화면과 상태를 관리한다.

| 폴더 또는 파일 | 역할 | 쉽게 말하면 |
|---|---|---|
| `main.js` | 앱 시작점 | Vue 앱을 처음 켜는 파일 |
| `router.js` | 페이지 주소와 화면 연결 | `/map`이면 지도 페이지를 보여주는 규칙 |
| `api.js` | 백엔드 API 호출 공통 함수 | fetch 요청을 한곳에서 관리 |
| `pages/` | 실제 페이지 단위 화면 | 지도, 로그인, 매물 등록, 관리자 화면 등 |
| `components/` | 재사용 가능한 작은 UI | 버튼, 카드, 채팅창, 검색 패널 등 |
| `stores/` | 로그인 상태 같은 전역 상태 | 현재 사용자, 토큰, 공통 상태 저장 |
| `composables/` | Vue Composition API 재사용 로직 | 여러 화면에서 반복되는 로직 분리 |
| `utils/` | 공통 유틸 함수 | 날짜, 포맷, 계산 보조 |
| `assets/` | 정적 리소스 | 이미지, 스타일 등 |

프론트엔드가 처음 켜질 때 흐름은 다음과 같다.

```mermaid
flowchart TD
    A[브라우저가 index.html 로드] --> B[main.js 실행]
    B --> C[auth.refresh로 로그인 상태 복원]
    C --> D[Vue 앱 mount]
    D --> E[router.js가 현재 URL 확인]
    E --> F[해당 pages 컴포넌트 표시]
    F --> G[api.js로 백엔드 데이터 요청]
    G --> H[응답을 화면에 렌더링]
```

이 흐름에서 `auth.refresh`가 중요한 이유는 새로고침 후에도 로그인 상태를 복원해야 하기 때문이다.

## 8. 라우터와 화면 흐름

`frontend/src/router.js`는 URL과 화면을 연결한다. 대표 화면은 다음과 같다.

| URL | 화면 의미 | 권한 |
|---|---|---|
| `/` | 메인 홈 | 누구나 |
| `/login`, `/signup` | 로그인, 회원가입 | 비로그인 사용자 중심 |
| `/map` | 지도 기반 매물 탐색 | 누구나 또는 로그인 사용자 |
| `/properties/new` | 매물 등록 | 로그인 필요 |
| `/properties/manage` | 내 매물 관리 | 매물 등록 권한 필요 |
| `/favorites` | 관심 매물 | 로그인 필요 |
| `/recommendations` | 추천 매물 | 로그인 필요 |
| `/offers`, `/offers/received` | 중개사 제안과 받은 제안 | 역할에 따라 다름 |
| `/chats` | 채팅 | 로그인 필요 |
| `/admin/*` | 관리자 화면 | 관리자 필요 |

권한이 필요한 페이지는 라우터 가드가 먼저 확인한다. 예를 들어 로그인하지 않은 사용자가 `/favorites`로 가면 로그인 화면으로 보내는 식이다.

## 9. DB와 마이그레이션 구조

마루의 실제 데이터는 MySQL에 저장된다. DB 구조는 Flyway 마이그레이션 파일로 관리한다.

경로는 `backend/src/main/resources/db/migration`이다.

| 마이그레이션 예시 | 의미 |
|---|---|
| `V1__create_core_schema.sql` | 회원, 매물 등 핵심 테이블 생성 |
| `V3__create_accessibility_score.sql` | 접근성 점수 테이블 추가 |
| `V8__create_reverse_auction_offers.sql` | 역경매 제안 테이블 추가 |
| `V11__create_property_view_histories.sql` | 최근 본 매물 기록 추가 |
| `V14__create_chat_and_manner.sql` | 채팅과 매너 관련 테이블 추가 |
| `V15__create_notifications.sql` | 알림 테이블 추가 |
| `V20__create_notices.sql` | 공지사항 테이블 추가 |

실행 시에는 Spring Boot가 켜질 때 Flyway가 DB에 적용되지 않은 마이그레이션을 순서대로 실행한다.

```mermaid
flowchart TD
    A[Spring Boot 시작] --> B[DB 연결]
    B --> C[Flyway가 적용 이력 확인]
    C --> D{새 마이그레이션 있음?}
    D -->|예| E[V1, V2, V3 순서대로 SQL 적용]
    D -->|아니오| F[그대로 앱 실행]
    E --> F
    F --> G[API 요청 처리 가능]
```

발표 때는 “DB를 사람이 매번 손으로 고치는 것이 아니라, 버전이 붙은 SQL 파일로 관리한다”고 설명하면 된다.

## 10. AI 서비스 구조

`ai-service/`는 백엔드와 분리된 Python 기반 보조 서버다. 백엔드 안에 모든 AI 코드를 넣지 않고 분리한 이유는 다음과 같다.

- Java 백엔드는 서비스 규칙과 DB 처리에 집중한다.
- Python은 ML 라이브러리와 모델 실행에 적합하다.
- AI 기능이 실패해도 전체 서비스가 무너지지 않게 분리할 수 있다.
- 나중에 모델만 교체하거나 확장하기 쉽다.

대표 흐름은 다음과 같다.

```mermaid
sequenceDiagram
    participant F as Frontend
    participant B as Backend
    participant A as ai-service
    participant D as DB

    F->>B: 이미지 옵션 인식 요청
    B->>A: 이미지 분석 요청
    A-->>B: 감지된 옵션 후보 반환
    B->>B: 응답값 검증 및 정리
    B-->>F: 옵션 후보 반환
    F->>F: 사용자가 최종 확인
    F->>B: 매물 등록 요청
    B->>D: 최종 데이터 저장
```

중요한 점은 AI 결과가 곧바로 DB에 확정 저장되는 것이 아니라, 사용자가 확인하고 백엔드가 다시 검증한다는 점이다.

## 11. 문서 구조

`docs/`는 프로젝트의 정본 문서와 발표 자료를 담는다.

| 폴더 | 역할 |
|---|---|
| `docs/product/` | 마루가 어떤 서비스인지, 핵심 기능이 무엇인지 |
| `docs/requirements/` | 기능 요구사항, 비기능 요구사항, 유스케이스 |
| `docs/architecture/` | 기술 스택, ERD, 외부 API 구조 |
| `docs/database/` | DB 스키마 SQL |
| `docs/runbook/` | 실행과 운영 방법 |
| `docs/conventions/` | 코드, 문서, Git 규칙 |
| `docs/ai/` | AI 도구 사용 규칙 |
| `docs/speak/` | 발표와 Q&A 준비 자료 |

발표 준비 문서는 정본이 아니라 “말하기 쉽게 풀어쓴 자료”다. 정확한 요구사항이나 DB 구조를 확인할 때는 `docs/requirements/`, `docs/architecture/`, `docs/database/`를 봐야 한다.

## 12. 로컬 실행 순서

로컬에서 전체 앱을 실행한다고 가정하면 큰 순서는 다음과 같다.

```mermaid
flowchart TD
    A[MySQL 실행] --> B[환경변수와 application 설정 확인]
    B --> C[Spring Boot backend 실행]
    C --> D[Flyway 마이그레이션 적용]
    D --> E[백엔드 API 대기]
    E --> F[Vite frontend 실행]
    F --> G[브라우저에서 화면 접속]
    G --> H{AI 기능 시연 필요?}
    H -->|예| I[ai-service 실행]
    H -->|아니오| J[일반 기능 시연]
    I --> J
```

초보자 관점에서 순서를 외우려면 `DB 먼저`, `백엔드 다음`, `프론트엔드 마지막`, `AI는 필요한 기능 시연 때 같이`라고 기억하면 된다.

## 13. 사용자가 버튼을 눌렀을 때 전개

예를 들어 사용자가 지도 화면에서 매물을 검색하면 다음과 같이 전개된다.

```mermaid
sequenceDiagram
    participant U as 사용자
    participant V as Vue 화면
    participant API as api.js
    participant B as Spring Boot
    participant DB as MySQL

    U->>V: 지도에서 검색 조건 입력
    V->>API: 매물 목록 API 호출
    API->>B: GET /maru/api/properties
    B->>B: 검색 조건 검증
    B->>DB: 조건에 맞는 매물 조회
    DB-->>B: 매물 목록 반환
    B-->>API: JSON 응답
    API-->>V: 데이터 전달
    V-->>U: 지도와 목록에 매물 표시
```

여기서 중요한 것은 `화면이 바로 DB를 보지 않는다`는 점이다. 화면은 백엔드에 물어보고, 백엔드는 DB를 조회해서 안전한 응답만 돌려준다.

## 14. 로그인 상태 전개

로그인은 JWT 토큰 기반으로 처리된다.

```mermaid
flowchart TD
    A[사용자가 로그인 폼 제출] --> B[프론트엔드가 로그인 API 호출]
    B --> C[백엔드가 아이디/비밀번호 검증]
    C --> D{성공?}
    D -->|아니오| E[오류 메시지 반환]
    D -->|예| F[JWT 토큰과 사용자 정보 반환]
    F --> G[프론트엔드가 토큰 저장]
    G --> H[이후 요청에 Authorization 헤더 포함]
    H --> I[백엔드가 토큰으로 사용자 확인]
```

발표에서는 “매 요청마다 서버가 토큰을 보고 누구인지 확인한다”고 설명하면 된다.

## 15. 구조를 설명할 때 자주 나오는 질문

| 질문 | 답변 |
|---|---|
| 왜 프론트엔드와 백엔드를 나눴나요? | 화면 개발과 서버 로직을 분리하면 각자 역할이 명확해지고, 화면을 바꿔도 DB 처리 로직을 덜 건드릴 수 있기 때문이다. |
| 왜 DB를 프론트엔드에서 직접 조회하지 않나요? | 보안과 검증 때문이다. 사용자가 마음대로 DB를 조회하거나 수정하지 못하게 백엔드가 중간에서 권한과 입력값을 확인한다. |
| Controller와 Service는 뭐가 다른가요? | Controller는 요청을 받는 입구이고, Service는 실제 업무 판단을 하는 곳이다. 예를 들어 “이 사용자가 매물을 등록할 수 있는가” 같은 판단은 Service가 맡는다. |
| Mapper는 왜 필요한가요? | Java 코드에서 SQL을 실행하기 위한 통로다. DB 조회와 저장을 한곳에 모아 관리하기 위해 사용한다. |
| ai-service를 왜 따로 뒀나요? | ML 라이브러리는 Python 환경이 편하고, AI 기능이 실패해도 핵심 서비스 전체가 멈추지 않게 분리할 수 있기 때문이다. |
| AWS는 코드 안에 있나요? | AWS 자체는 코드가 아니라 실행 환경이다. 다만 S3 파일 업로드, 환경변수, 배포 설정처럼 AWS와 연결되는 코드와 설정이 있다. |
| 마이그레이션 파일은 왜 필요한가요? | DB 구조 변경 이력을 코드처럼 관리하기 위해서다. 팀원이 같은 버전의 테이블 구조를 재현할 수 있다. |
| 문서는 왜 이렇게 많나요? | 요구사항, 구조, 실행법, 발표 자료의 목적이 다르기 때문이다. 정본 문서와 발표용 문서를 분리해 혼동을 줄인다. |

## 16. 발표용 1분 설명

마루는 Vue 프론트엔드, Spring Boot 백엔드, MySQL DB, Python AI 서비스로 나뉜 웹 서비스다. 사용자는 Vue 화면에서 매물을 검색하거나 등록하고, 화면은 `/maru/api`로 백엔드에 요청한다. 백엔드는 로그인과 권한을 확인하고, Service에서 업무 규칙을 처리한 뒤, Mapper를 통해 MySQL에 저장하거나 조회한다. 이미지 파일은 S3에 저장하고, 이미지 인식이나 GPT 보조 분석처럼 AI가 필요한 부분은 `ai-service`와 연동한다. 그래서 화면, 업무 로직, 저장소, AI가 각각 분리되어 있고, 문제가 생겼을 때 어느 계층을 봐야 하는지도 비교적 명확하다.

## 17. 발표자가 외우면 좋은 핵심 문장

- "프론트엔드는 보여주고, 백엔드는 판단하고, DB는 저장한다."
- "AI는 사용자의 입력과 이해를 돕는 보조 기능이고, 최종 저장은 백엔드 검증을 거친다."
- "마루의 핵심 도메인은 접근성 기반 매물 탐색과 개인 매도자 대상 중개사 경쟁 제안이다."
- "DB 구조는 Flyway 마이그레이션으로 버전 관리한다."
- "권한이 필요한 기능은 라우터와 백엔드 보안 로직에서 함께 막는다."

## 18. 관련 문서

- 프로젝트 핵심 기능: [`../product/core-features.md`](../product/core-features.md)
- 요구사항 정의: [`../requirements/requirements-definition.md`](../requirements/requirements-definition.md)
- 기술 스택: [`../architecture/tech-stack.md`](../architecture/tech-stack.md)
- DB ERD: [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md)
- AWS 발표 자료: [`aws-deployment-presentation.md`](aws-deployment-presentation.md)
- ML 발표 자료: [`ml-presentation.md`](ml-presentation.md)
- GPT 발표 자료: [`gpt-presentation.md`](gpt-presentation.md)
