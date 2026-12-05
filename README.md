<a id="top"></a>

<p align="center">
  <img src="docs/assets/readme/project-cover.jpg" alt="펫자리 (PETJARI) 프로젝트 표지" width="100%">
</p>

<h1 align="center">‘반려동물 가능’ 다음에 물어볼 조건까지, 펫자리</h1>

<p align="center">우리 집 반려동물의 종류·크기·마릿수를 기준으로 매물을 찾습니다.<br>추가 보증금과 출입 조건을 읽고, 병원과 산책로까지 비교한 뒤 중개사에게 확인을 요청합니다.</p>

### 내가 맡은 일과 검증 결과

기존 주거 플랫폼을 반려동물 보호자용으로 바꾸면서 동반 정책과 추천 기준을 정의하고, AI와 함께 수정한 API와 화면을 검수했습니다. 중형견 한 마리로 예시 매물 네 건을 조회해, 정책에 맞는 두 건이 추천되고 허용 여부가 비어 있는 집에는 확인 안내가 표시되는지 확인했습니다. [중형견 한 마리를 위한 매물 비교](#case-study)

<p align="center">
  <a href="#tech-stack">기술 스택</a> &nbsp;·&nbsp;
  <a href="#features">정책과 적합도</a> &nbsp;·&nbsp;
  <a href="#screenshots">실행 화면</a> &nbsp;·&nbsp;
  <a href="#architecture">기술 아키텍처</a> &nbsp;·&nbsp;
  <a href="#getting-started">실행과 검증</a> &nbsp;·&nbsp;
  <a href="#documentation">상세 문서</a>
</p>

---

<a id="tech-stack"></a>

## 01. 기술 스택

<p><strong>웹 · 지도</strong><br>
  <img alt="Vue 3" src="https://img.shields.io/badge/Vue%203-348268?style=flat-square&amp;logo=vuedotjs&amp;logoColor=white">
  <img alt="Vite" src="https://img.shields.io/badge/Vite-6556A5?style=flat-square&amp;logo=vite&amp;logoColor=white">
  <img alt="Bootstrap" src="https://img.shields.io/badge/Bootstrap-7752AE?style=flat-square&amp;logo=bootstrap&amp;logoColor=white">
  <img alt="Kakao Maps" src="https://img.shields.io/badge/Kakao%20Maps-7B6017?style=flat-square">
</p>

<p><strong>API · 데이터</strong><br>
  <img alt="Java 21" src="https://img.shields.io/badge/Java%2021-456078?style=flat-square">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-477936?style=flat-square&amp;logo=springboot&amp;logoColor=white">
  <img alt="MyBatis" src="https://img.shields.io/badge/MyBatis-475569?style=flat-square">
  <img alt="MySQL" src="https://img.shields.io/badge/MySQL-356987?style=flat-square&amp;logo=mysql&amp;logoColor=white">
  <img alt="Flyway" src="https://img.shields.io/badge/Flyway-A64042?style=flat-square&amp;logo=flyway&amp;logoColor=white">
</p>

<p><strong>사진 옵션 인식</strong><br>
  <img alt="Python" src="https://img.shields.io/badge/Python-386085?style=flat-square&amp;logo=python&amp;logoColor=white">
  <img alt="FastAPI" src="https://img.shields.io/badge/FastAPI-007D73?style=flat-square&amp;logo=fastapi&amp;logoColor=white">
  <img alt="YOLO" src="https://img.shields.io/badge/YOLO-514780?style=flat-square">
</p>

<details>
<summary>세부 기술과 서비스 경로</summary>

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

</details>

<a id="features"></a>

## 02. 정책을 읽고 생활 조건을 비교하는 방식

<table>
  <tr><th width="33%">프로필 입력</th><th width="33%">매물 비교</th><th width="33%">현장 확인</th></tr>
  <tr><td valign="top">반려동물 유형·크기·마릿수와 조용한 집, 이동, 진료, 산책에 대한 요구를 기록합니다.</td><td valign="top">허용 정책과 추가 보증금을 먼저 확인하고 출입 편의·이동 안전 등 일곱 항목을 비교합니다.</td><td valign="top">집주인과 중개사가 정책 확인, 현장 방문, 중개 조건을 제안하고 선택합니다.</td></tr>
</table>

적합도는 후보를 추리는 참고 지표입니다. 총점과 함께 **정책 충돌과 미확인 항목**을 살펴보세요. 주변 시설의 점수 `0`에는 데이터 미수집도 포함될 수 있어, 계약 전에는 집주인이나 중개사의 확인이 필요합니다.

<details>
<summary>일곱 가지 적합도 항목과 산식</summary>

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

</details>

<details>
<summary>회원·매물·제안·운영 기능</summary>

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

</details>

<a id="screenshots"></a>

## 03. 실행 화면

### 산책 환경을 더 중요하게 보면 어떤 집이 1위일까? · 8초

처음에는 ‘한빛 산책길 아파트’가 80점으로 1위입니다. 일곱 가지 평가 기준 중 ‘산책로·공원’의 가중치만 15에서 50으로 높이면 ‘공원 앞 테라스’가 83점으로 올라섭니다. 로컬 DB에서 예시 매물을 조회한 뒤 슬라이더를 움직여 점수와 순위가 함께 바뀌는 과정을 촬영했습니다.

![산책로와 공원의 가중치를 높여 1위 매물이 공원 앞 테라스로 바뀌는 과정](docs/assets/readme/pet-fit-weights.gif)

### 반려견에게 맞는 매물과 추천 근거 살펴보기 · 9초

중형견을 기르는 예시 가구의 추천 목록입니다. ‘펫자리 적합도순’으로 바꾸면 ‘공원 앞 테라스’가 첫 번째로 올라옵니다. ‘추천 계산 보기’를 펼치면 이 매물의 점수가 어떻게 계산됐는지 확인할 수 있습니다.

![반려견 동반 매물을 적합도순으로 정렬한 뒤 첫 매물의 추천 점수 계산을 펼치는 과정](docs/assets/readme/pet-fit-recommendation.gif)

### 홈과 주요 화면

<a href="docs/assets/readme/home.jpg"><img src="docs/assets/readme/home.jpg" alt="보호자와 반려견이 있는 집 이미지와 동반 매물 찾기 버튼이 보이는 홈" width="100%"></a>

<table>
  <tr>
    <td width="50%" valign="top"><strong>펫 적합도 설정</strong><br><a href="docs/assets/readme/fit.jpg"><img src="docs/assets/readme/fit.jpg" alt="일곱 가지 생활 조건의 중요도를 조절하는 슬라이더" width="100%"></a><br>동물병원, 산책·공원, 이동·안전 등 내게 중요한 조건의 비중을 조정합니다.</td>
    <td width="50%" valign="top"><strong>메뉴에서 기능 찾기</strong><br><a href="docs/assets/readme/menu.jpg"><img src="docs/assets/readme/menu.jpg" alt="매물을 검색어로 입력한 메뉴 검색 결과" width="100%"></a><br>‘매물’을 입력해 탐색·등록 등 원하는 메뉴를 찾습니다.</td>
  </tr>
</table>

홈, 적합도 설정과 메뉴 검색은 로그인과 외부 지도 API 연결 전에 촬영했습니다. [로그인 후 매물 추천·비교 결과](#case-study)에서는 예시 데이터를 연결했습니다.

<a id="case-study"></a>

### 중형견 한 마리를 위한 매물 비교

Vue와 Spring Boot를 로컬 MySQL에 연결해 예시 매물 네 건을 조회했습니다. 프로필은 **중형견 한 마리**로 고정했고, 매물·가격·점수는 시연용으로 입력했습니다. 대표 사진은 프로젝트의 기존 이미지를 사용했습니다.

| 예시 매물 | 등록한 동반 조건 | 추천 결과 |
| --- | --- | --- |
| 한빛 산책길 아파트 | 강아지 크기 제한 없음, 한 마리까지 | 포함 |
| 공원 앞 테라스 | 중형견까지, 두 마리까지 | 포함 |
| 정원 옆 빌라 | 허용 여부 미등록 | 제외, 비교 화면에서 정책 확인 안내 |
| 소형견 동반 원룸 | 소형견 한 마리까지 | 중형견 조건과 충돌해 제외 |

**맞춤 추천**에서 두 집이 남습니다. 카드에는 추천 순위를 정하는 점수와 생활환경을 평가한 펫자리 적합도가 각각 표시됩니다.

![중형견 한 마리 조건을 충족한 한빛 산책길 아파트와 공원 앞 테라스의 추천 카드](docs/assets/readme/profile-recommendations.png)

**매물 비교**에서 ‘공원 앞 테라스’는 적합도 87점, ‘정원 옆 빌라’는 ‘반려동물 정책 확인 필요’로 표시됩니다. 정책을 모르는 집의 점수를 그대로 보여주면 허용이 확인된 집으로 오해할 수 있어, 먼저 정책 확인을 안내합니다.

![공원 앞 테라스의 동반 가능 표시와 정원 옆 빌라의 정책 확인 안내가 나란히 보이는 비교 화면](docs/assets/readme/policy-compare.png)

[추천 조건 테스트](backend/src/test/java/org/example/petjari/service/RecommendationServiceTest.java) · [정책 표시 테스트](frontend/src/utils/pet-policy.test.js)

<a id="architecture"></a>

## 04. 기술 아키텍처

<a href="docs/assets/readme/architecture.png"><img src="docs/assets/readme/architecture.png" alt="Vue에서 Kakao 지도로 매물을 탐색하고 Spring Boot가 MySQL의 정책 데이터와 FastAPI의 사진 분석을 연결하는 펫자리 아키텍처" width="100%"></a>

<details>
<summary>요청 흐름을 Mermaid로 보기</summary>

```mermaid
flowchart LR
    P["보호자 · 집주인 · 중개사"] --> W["Vue 웹"]
    W --> S["Spring Boot API"]
    S --> D[("MySQL · 프로필과 매물 정책")]
    S --> F["FastAPI · 가전과 가구 옵션 인식"]
    W --> K["Kakao 지도"]
```

도식에 사용한 아이콘 · [Devicon](https://github.com/devicons/devicon/tree/v2.17.0) · [Simple Icons](https://github.com/simple-icons/simple-icons/tree/13.21.0)

</details>

반려동물 허용 조건과 안전 시설은 **등록자가 입력하고 중개사가 현장에서 확인**합니다. 사진 분석은 냉장고·침대 등 여섯 가지 가전·가구 옵션과 이미지 비율 왜곡을 점검합니다.

<details>
<summary>API 경로와 실시간 채팅 인증</summary>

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

</details>

<details>
<summary>저장소 구조와 구현 범위</summary>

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

- 공개 회원가입은 `USER`만 발급한다. `AGENT`는 관리자가 회원 역할을 변경해 부여하며, 중개사 사무소·자격 정보를 입력하고 `verified`를 심사하는 운영용 온보딩 흐름은 아직 없다.
- 검증된 이메일·SMS 전달 채널이 없어 안전한 비밀번호 복구를 제공하지 않는다. `/api/auth/find-password`는 PII 조회나 비밀번호 변경을 하지 않고 평문 비밀 값을 반환하지 않으며, 계정 존재 여부와 무관하게 동일한 `501 Not Implemented` 응답을 반환한다.
- 새 매물은 현재 `ACTIVE`로 즉시 저장된다. 관리자는 이후 `PENDING`·`ACTIVE`·`REJECTED` 상태 변경, 반려 사유 기록과 삭제를 수행하며, 등록 전 의무 승인 절차로 설명하지 않는다.
- 외부 시설 데이터의 지역별 완전성과 동물병원·펫 서비스 분류는 별도 검증이 필요합니다.
- 현재 주변 시설 점수의 0은 실제 0건과 데이터 미수집을 구분하지 못합니다. source·상세 근거·데이터 충족률은 후속 계약입니다.
- 공원 존재는 반려동물 출입 허용이나 이용 규칙을 보증하지 않습니다.
- 구조화된 계약 특약, 전자서명, 결제, 대출·보험과 법률 자문은 제공하지 않습니다.
- 펫 적합도는 정보 비교용이며 계약 전 최신 정책을 집주인·중개사에게 다시 확인해야 합니다.

</details>

<a id="getting-started"></a>

## 05. 로컬 실행과 검증

기본 구성은 MySQL → Spring Boot → Vue 순서로 준비합니다. 사진 분석을 사용할 때는 FastAPI와 모델 경로도 설정하세요. [처음 실행하는 방법](docs/runbook/onboarding.md)

<details>
<summary>데이터베이스와 서비스별 실행 명령</summary>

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

</details>

<details>
<summary>백엔드 · 프론트엔드 · AI 검증 명령</summary>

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

</details>

<a id="documentation"></a>

## 06. 더 살펴보기

| 주제 | 시작점 |
|---|---|
| 제품 | [`docs/product/core-features.md`](docs/product/core-features.md) |
| 요구사항·상태 | [`docs/requirements/software-specification.md`](docs/requirements/software-specification.md) |
| 펫 적합도 | [`docs/product/scoring-methodology.md`](docs/product/scoring-methodology.md) |
| DB/ERD | [`docs/architecture/erd-mysql.md`](docs/architecture/erd-mysql.md) |
| 환경 변수 | [`docs/architecture/environment-keys.md`](docs/architecture/environment-keys.md) |
| 온보딩 | [`docs/runbook/onboarding.md`](docs/runbook/onboarding.md) |
| 기여 | [`CONTRIBUTING.md`](CONTRIBUTING.md) |

<details>
<summary>기여와 라이선스</summary>

기여 절차는 [`CONTRIBUTING.md`](CONTRIBUTING.md), AI 에이전트 규칙은 [`AGENTS.md`](AGENTS.md)를 따릅니다. SSAFY 학습 프로젝트이며 별도 라이선스는 아직 정하지 않았습니다.

</details>

---

<p align="center"><strong>펫자리 · PETJARI</strong> &nbsp;·&nbsp; <a href="#top">맨 위로 돌아가기 ↑</a></p>
