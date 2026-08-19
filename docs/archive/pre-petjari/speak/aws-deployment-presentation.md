> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# AWS 배포 발표/Q&A 가이드

> 마루를 AWS에 올렸을 때 사용자의 요청이 CloudFront, S3, Elastic Beanstalk, RDS, ai-service로 어떻게 흘러가는지 초보자 기준으로 설명한다.

## 1. 한 줄 요약

AWS 배포는 "내 컴퓨터에서만 돌아가던 마루를 인터넷 사용자가 접속할 수 있게 AWS의 여러 서비스에 나눠 올리는 작업"이다.

마루는 역할별로 나뉜다.

| 구성 | AWS 서비스 | 역할 |
|---|---|---|
| Vue 프론트엔드 | S3, CloudFront | 화면 파일을 저장하고 HTTPS로 빠르게 내려준다. |
| Spring Boot 백엔드 | Elastic Beanstalk | 로그인, 매물, 채팅, S3 업로드, DB 조회 API를 실행한다. |
| FastAPI AI 서버 | Elastic Beanstalk Docker | YOLO 옵션 인식, 사진 왜곡 감지, 뉴스 가격 신호 API를 실행한다. |
| MySQL DB | RDS for MySQL | 사용자, 매물, 외부 데이터, 실거래가, 채팅 데이터를 저장한다. |
| 매물 이미지 저장소 | S3 | 사용자가 올린 매물 사진을 저장한다. |

발표에서는 "AWS 하나에 올렸다"보다 "정적 화면, API 서버, AI 서버, DB, 이미지 저장소를 역할별로 나눴다"라고 설명하는 편이 정확하다.

## 2. 초보자용 큰 그림

로컬 개발 환경에서는 브라우저가 내 컴퓨터의 서버에 붙는다.

```text
브라우저
  -> localhost:5173  Vue 개발 서버
  -> localhost:8080  Spring Boot
  -> localhost:8001  FastAPI ai-service
  -> localhost:3306  MySQL
```

AWS 배포 환경에서는 사용자가 `https://...cloudfront.net` 같은 공개 주소로 들어온다. CloudFront가 요청 경로를 보고 어디로 보낼지 결정한다.

```text
사용자 브라우저
  -> CloudFront
      -> S3: Vue 정적 파일
      -> Backend Elastic Beanstalk: /maru/* API
      -> AI Elastic Beanstalk: /ai/* API
  -> RDS MySQL
```

CloudFront는 "정문"이다. 사용자는 CloudFront만 기억하면 되고, 내부에서는 CloudFront가 S3, 백엔드, AI 서버로 요청을 나눠 보낸다.

## 3. 전체 배포 흐름도

```mermaid
flowchart TD
    User["사용자 브라우저"] --> CF["CloudFront HTTPS"]
    CF -->|"/", "/assets/*"| S3Front["S3 프론트 정적 파일"]
    CF -->|"/maru/*"| EBBackend["Elastic Beanstalk Spring Boot"]
    CF -->|"/ai/*"| EBAI["Elastic Beanstalk FastAPI AI"]
    EBBackend --> RDS["RDS MySQL"]
    EBBackend --> S3Image["S3 매물 이미지 버킷"]
    EBBackend -->|"/detect", "/distortion/detect"| EBAI
    EBAI --> Models["YOLO / 뉴스 가격 모델 파일"]
    EBBackend --> External["Kakao, data.go.kr, Google News RSS, OpenAI API"]
```

이 그림에서 기억할 점은 세 가지다.

1. 프론트엔드는 서버에서 실행되는 코드가 아니라 S3에 저장된 정적 파일이다.
2. 백엔드는 RDS와 S3 이미지 버킷을 직접 사용한다.
3. AI 서버는 Python 모델 의존성이 커서 Spring Boot 안에 넣지 않고 별도 FastAPI 서버로 분리했다.

## 4. 요청 경로별 실행 흐름

### 4.1 사용자가 첫 화면에 접속할 때

```text
1. 사용자가 CloudFront 주소로 접속한다.
2. CloudFront는 기본 요청을 S3 프론트 버킷으로 보낸다.
3. S3가 index.html, JS, CSS 파일을 반환한다.
4. 브라우저가 Vue 앱을 실행한다.
5. Vue 앱이 필요한 API를 /maru/api/... 경로로 호출한다.
```

발표 멘트:

```text
"프론트엔드는 서버에서 매번 HTML을 만드는 방식이 아니라, Vite로 빌드된 정적 파일을 S3에 올리고 CloudFront가 배포합니다. 사용자가 접속하면 브라우저가 그 파일을 내려받아 Vue 앱을 실행합니다."
```

### 4.2 매물 목록 API를 호출할 때

```text
1. Vue가 /maru/api/properties 같은 API를 호출한다.
2. CloudFront는 /maru/* 요청을 Spring Boot Elastic Beanstalk로 보낸다.
3. Spring Boot Controller가 요청을 받는다.
4. Service가 조건을 해석한다.
5. Repository 또는 Mapper가 RDS MySQL을 조회한다.
6. JSON 응답이 다시 CloudFront를 거쳐 브라우저로 간다.
```

이 흐름은 일반적인 백엔드 API 흐름이다.

```text
Controller -> Service -> Repository/Mapper -> RDS
```

### 4.3 매물 사진을 업로드할 때

마루는 매물 사진을 DB에 직접 저장하지 않는다. DB에는 이미지 URL만 저장하고, 실제 파일은 S3에 저장한다.

```mermaid
sequenceDiagram
    participant Browser as 브라우저
    participant Backend as Spring Boot
    participant S3 as S3 이미지 버킷
    participant DB as RDS MySQL

    Browser->>Backend: POST /maru/api/properties/images multipart file
    Backend->>Backend: 파일 형식, 5MB 제한 검사
    Backend->>Backend: gzip 압축
    Backend->>S3: putObject(Content-Type, Content-Encoding=gzip)
    S3-->>Backend: 저장 완료
    Backend-->>Browser: imageUrl 반환
    Browser->>Backend: 매물 등록 요청에 imageUrl 포함
    Backend->>DB: 매물 이미지 URL 저장
```

핵심 설명:

- JPEG, PNG, WebP, GIF만 허용한다.
- 장당 5MB 제한이 있다.
- 업로드 직전에 `gzip`으로 압축한다.
- S3 객체에 `Content-Encoding: gzip`을 붙인다.
- 브라우저는 이미지를 볼 때 HTTP 표준에 따라 자동으로 압축을 푼다.
- 프론트는 별도 압축 해제 코드를 갖지 않는다.

발표 때 조심할 점:

```text
"모든 이미지가 항상 크게 줄어든다"라고 말하면 안 된다. JPEG, WebP는 이미 압축된 포맷이라 효과가 작을 수 있다. 이 구현의 핵심은 S3 저장 계층에서 압축 저장 구조를 만들고, 화면 표시는 표준 HTTP 헤더로 유지한 점이다.
```

### 4.4 AI 옵션 인식을 할 때

매물 등록자가 사진을 선택하면 프론트는 업로드와 별도로 옵션 인식 API도 호출할 수 있다.

```text
1. 브라우저가 사진 파일을 선택한다.
2. Vue가 /maru/api/properties/detect-options로 파일을 보낸다.
3. Spring Boot가 파일 개수와 빈 파일을 검사한다.
4. Spring Boot의 YoloDetectionClient가 ai-service /detect로 multipart 요청을 보낸다.
5. FastAPI가 YOLO 모델로 냉장고, 세탁기, 에어컨 등 옵션을 찾는다.
6. Spring Boot가 결과를 프론트에 전달한다.
7. 프론트가 체크박스를 자동으로 켠다.
8. 사용자는 AI 결과를 확인하고 직접 수정할 수 있다.
```

여기서 Spring Boot가 중간에 있는 이유:

- 브라우저가 AI 서버 주소를 직접 알 필요가 없다.
- 인증과 권한 흐름을 백엔드에서 통제할 수 있다.
- AI 서버 장애가 나도 백엔드가 사용자에게 "직접 선택" fallback 메시지를 줄 수 있다.

### 4.5 뉴스 가격 신호를 볼 때

프론트의 뉴스 가격 신호 기능은 `/ai` 경로를 통해 FastAPI로 바로 갈 수 있다. AWS에서는 CloudFront가 `/ai/*`를 AI Elastic Beanstalk로 보낸다.

```text
1. Vue가 /ai/crawl-news로 지역과 키워드를 보낸다.
2. FastAPI가 Google News RSS에서 후보 뉴스를 수집한다.
3. Vue가 수집된 articles를 /ai/news-price-signal로 보낸다.
4. FastAPI가 감성, 카테고리, 최신성, 시장 지표를 feature로 만든다.
5. LightGBM/CatBoost 모델이 있으면 모델 추론을 한다.
6. 모델 파일이 없거나 실패하면 rule fallback으로 방향성을 계산한다.
7. UP, DOWN, NEUTRAL, 확률, 설명을 반환한다.
```

## 5. 배포 작업이 실제로 진행되는 순서

처음 배포할 때는 아래 순서대로 진행한다.

1. 로컬에서 빌드 확인
2. RDS MySQL 생성
3. `maru` 빈 DB와 `ssafy_home` 스키마 준비
4. Spring Boot jar 패키징
5. Elastic Beanstalk 백엔드 환경 생성
6. 백엔드 환경변수 설정
7. RDS Security Group에서 백엔드 접근 허용
8. FastAPI AI 서버 Docker 배포
9. 백엔드 환경변수에 AI 서버 주소 설정
10. 프론트엔드 Vite 빌드
11. S3 프론트 버킷 업로드
12. CloudFront origin과 behavior 설정
13. CloudFront 주소로 전체 기능 검증

로컬 빌드 확인 명령:

```powershell
cd backend
mvn clean package

cd ..\frontend
npm ci
npm run build
```

AI 서버는 Docker로 묶는다.

```powershell
cd ai-service
docker build -t maru-ai-service .
docker run -p 8001:8001 -v ${PWD}/models:/app/models maru-ai-service
```

발표에서 세부 명령을 모두 외울 필요는 없다. 중요한 것은 "빌드한 산출물을 어디에 올리는가"다.

| 산출물 | 만들어지는 위치 | 올라가는 곳 |
|---|---|---|
| `backend/target/maru.jar` | Maven 빌드 | Elastic Beanstalk 백엔드 |
| `frontend/dist` | Vite 빌드 | S3 프론트 버킷 |
| `ai-service` Docker 이미지 | Docker build | Elastic Beanstalk Docker 환경 |
| `models/*.pt`, `models/*.pkl` | 학습 또는 다운로드 | AI 서버 모델 경로 주입 |

## 6. 환경변수 설명

운영에서는 비밀키를 코드에 넣지 않는다. Elastic Beanstalk 환경변수 또는 서버 환경변수로 주입한다.

| 환경변수 | 쓰는 곳 | 설명 |
|---|---|---|
| `SERVER_PORT` | 백엔드 | Elastic Beanstalk Java SE에서 `5000`으로 덮어쓴다. |
| `MARU_BATCH_DB_URL` | 백엔드 | `maru` 운영 DB에 연결한다. Flyway가 이 DB에 마이그레이션을 적용한다. |
| `MARU_DATASOURCE_URL` | 백엔드 | 레거시 `ssafy_home` 조회용 DB에 연결한다. |
| `MARU_JWT_SECRET` | 백엔드 | 로그인 토큰 서명용 비밀값이다. |
| `MARU_S3_BUCKET` | 백엔드 | 매물 사진을 저장할 S3 버킷 이름이다. |
| `AWS_REGION` | 백엔드 | AWS 리전이다. 서울 리전은 `ap-northeast-2`다. |
| `MARU_AI_SERVICE_BASE_URL` | 백엔드 | FastAPI AI 서버 주소다. |
| `OPENAI_BASE_URL` | 백엔드 | OpenAI API base URL이다. 기본값은 `https://api.openai.com`이다. |
| `OPENAI_API_KEY` | 백엔드 | OpenAI API 호출 키다. |

주의:

- `MARU_S3_BUCKET`이 없으면 이미지 업로드가 실패한다.
- `OPENAI_API_KEY`가 없으면 GPT 채팅은 서비스 불가 응답을 줄 수 있다.
- AI 서버 모델 파일이 없으면 YOLO 모델은 로드 실패할 수 있지만, 뉴스 신호 기능은 rule fallback으로 일부 동작할 수 있다.

## 7. DB 생성과 Flyway 설명

마루는 DB가 두 갈래다.

| DB | 목적 | 생성 방식 |
|---|---|---|
| `maru` | 사용자, 매물, 채팅, 외부 데이터, 배치 테이블 | 빈 DB만 만들고 Spring Boot가 Flyway로 테이블 생성 |
| `ssafy_home` | SSAFY 학습용 레거시 지역/거래 조회 | SQL 파일을 직접 적용 |

초보자에게는 이렇게 설명하면 된다.

```text
"RDS는 MySQL 서버이고, 그 안에 maru와 ssafy_home이라는 데이터베이스를 둡니다. maru는 백엔드가 켜질 때 Flyway가 테이블을 자동으로 맞추고, ssafy_home은 기존 학습 데이터를 읽기 위해 별도 스키마를 넣습니다."
```

왜 `maru-schema.sql`을 직접 넣지 않는가:

- 현재 운영 기준은 Flyway migration 파일이 테이블 생성의 기준이다.
- `maru-schema.sql`을 먼저 넣으면 Flyway가 같은 테이블을 만들려고 하면서 충돌할 수 있다.
- 배포에서는 빈 `maru` DB를 만들고 백엔드를 켜서 Flyway가 적용되게 한다.

## 8. 장애가 났을 때 흐름

| 장애 | 사용자에게 보이는 현상 | 확인할 곳 | 설명 |
|---|---|---|---|
| S3 프론트 업로드 누락 | 첫 화면이 안 뜨거나 JS/CSS 404 | S3, CloudFront invalidation | 프론트 빌드 산출물이 S3에 없거나 캐시가 남은 상태다. |
| `/maru/*` 라우팅 오류 | API 404 또는 CORS 오류 | CloudFront behavior | API 요청이 백엔드 EB가 아니라 S3로 가고 있을 수 있다. |
| 백엔드 포트 오류 | EB Health fail | `SERVER_PORT=5000` | EB Java SE 환경의 포트와 Spring Boot 포트가 맞아야 한다. |
| DB 연결 실패 | 백엔드 부팅 실패 또는 API 500 | RDS endpoint, Security Group, DB env | RDS 방화벽이나 접속 정보 문제다. |
| 이미지 업로드 실패 | 사진 등록 실패 | `MARU_S3_BUCKET`, S3 권한 | 버킷 설정 또는 IAM 권한 문제다. |
| YOLO 인식 실패 | 옵션 자동 체크 실패 | AI EB health, 모델 파일 | 등록 자체는 수동 옵션 선택으로 계속 가능해야 한다. |
| GPT 실패 | AI 답변 불가 | `OPENAI_API_KEY`, OpenAI endpoint | 질문 기능만 실패하고 일반 매물 기능은 유지된다. |

## 9. 예상 질문과 답변

### Q1. 왜 프론트엔드는 Elastic Beanstalk에 같이 올리지 않았나요?

Vue/Vite 프론트엔드는 빌드 후 정적 파일이 된다. 정적 파일은 서버 프로세스를 띄울 필요 없이 S3에 저장하고 CloudFront로 배포하는 것이 단순하고 빠르다. 백엔드는 요청마다 DB 조회와 비즈니스 로직을 수행해야 하므로 Elastic Beanstalk에서 실행한다.

### Q2. CloudFront가 꼭 필요한가요?

필수는 아니지만 배포 구조를 단순하게 만든다. 사용자는 CloudFront 주소 하나만 쓰고, CloudFront가 `/maru/*`는 백엔드, `/ai/*`는 AI 서버, 나머지는 S3로 라우팅한다. HTTPS와 캐시도 담당한다.

### Q3. RDS를 왜 쓰나요? EC2 안에 MySQL을 깔면 안 되나요?

EC2에 직접 MySQL을 설치할 수도 있지만 백업, 재시작, 스토리지, 보안 관리 책임이 커진다. RDS는 MySQL 운영을 AWS 관리형 서비스로 맡기는 방식이라 프로젝트 배포와 시연에서 안정적이다.

### Q4. Elastic Beanstalk는 EC2와 뭐가 다른가요?

EC2는 서버 한 대를 직접 빌리는 느낌이고, Elastic Beanstalk는 그 EC2 위에 애플리케이션 배포, 실행, 헬스 체크, 로그 관리를 얹어주는 서비스다. 마루는 직접 서버 운영보다 앱 배포에 집중하기 위해 Elastic Beanstalk를 사용한다.

### Q5. 왜 AI 서버를 백엔드와 분리했나요?

Spring Boot는 Java 런타임이고, YOLO와 뉴스 모델은 Python, PyTorch, Ultralytics, LightGBM, CatBoost 같은 의존성이 필요하다. 하나의 서버에 억지로 넣으면 배포와 의존성 관리가 복잡해진다. 그래서 Spring Boot는 API와 저장을 맡고, FastAPI는 모델 추론을 맡게 분리했다.

### Q6. 이미지 업로드에서 DB에는 무엇이 저장되나요?

DB에는 이미지 파일 자체가 아니라 S3 URL과 이미지 메타데이터가 저장된다. 실제 바이트는 S3에 저장된다. 이렇게 하면 DB 용량과 백업 부담을 줄이고, 브라우저가 S3 또는 CloudFront URL로 이미지를 바로 받을 수 있다.

### Q7. gzip으로 이미지를 저장하면 브라우저가 볼 수 있나요?

S3 객체에 `Content-Type: image/*`와 `Content-Encoding: gzip`을 같이 넣으면 브라우저가 HTTP 계층에서 먼저 압축을 풀고 이미지로 렌더링한다. 프론트엔드가 압축 해제 코드를 직접 만들 필요가 없다.

### Q8. 비밀키는 어디에 저장하나요?

코드나 문서에 저장하지 않는다. AWS Elastic Beanstalk 환경변수, 로컬 `.env`, 또는 IAM role로 주입한다. S3는 가능하면 EC2 instance profile 권한을 쓰고, 액세스 키를 직접 넣는 방식은 최소화한다.

### Q9. 배포 후 화면은 뜨는데 API가 안 되면 무엇을 확인하나요?

CloudFront behavior에서 `/maru/*`가 백엔드 Elastic Beanstalk origin으로 가는지 확인한다. 그 다음 백엔드 EB health, `SERVER_PORT`, RDS 연결, CORS 허용 origin을 순서대로 본다.

### Q10. 비용을 줄이려면 어떤 구성을 조심해야 하나요?

처음에는 작은 RDS, Single instance EB, CloudFront 기본 캐시, 필요한 모델만 올리는 방식으로 시작한다. GPU 서버나 큰 인스턴스는 비용이 크므로 시연 범위에서는 CPU 추론 또는 로컬 학습 산출물 주입을 우선한다.

## 10. 발표 순서 예시

1. "마루는 Vue, Spring Boot, FastAPI AI, MySQL로 나뉘어 있습니다."
2. "AWS에서는 이 네 역할을 S3/CloudFront, Elastic Beanstalk, RDS로 나눠 배포했습니다."
3. "사용자는 CloudFront 주소 하나로 들어오고, CloudFront가 경로별로 요청을 분기합니다."
4. "백엔드는 RDS와 S3 이미지 버킷을 사용하고, 필요한 경우 AI 서버를 내부 호출합니다."
5. "사진 업로드는 S3에 저장하고 DB에는 URL만 저장합니다."
6. "AI 옵션 인식은 실패해도 수동 선택으로 이어지게 설계했습니다."
7. "운영 비밀값은 코드가 아니라 환경변수와 IAM 권한으로 관리합니다."

## 11. 30초 요약 멘트

```text
마루의 AWS 배포는 CloudFront를 정문으로 두고, 화면은 S3, 백엔드 API는 Elastic Beanstalk, AI 추론은 별도 FastAPI Elastic Beanstalk, 데이터는 RDS MySQL로 나누는 구조입니다. Vue는 정적 파일이라 S3에 올리고, Spring Boot는 로그인·매물·채팅·S3 업로드·DB 조회를 처리합니다. Python 모델은 의존성이 달라 ai-service로 분리했고, CloudFront가 /maru와 /ai 경로를 각각 알맞은 서버로 라우팅합니다. 비밀키는 코드에 넣지 않고 환경변수와 IAM 권한으로 주입합니다.
```
