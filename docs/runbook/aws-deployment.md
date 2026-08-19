# AWS 수동 배포 참고안 (환경별 검증 필요)

> Vue/Vite, Spring Boot, 선택적 FastAPI와 MySQL을 AWS에 구성할 때의 참고 절차다. 새 PETJARI AWS 계정에서 이 전체 절차를 실행·검증했다는 기록은 없으며, AWS 콘솔·서비스 정책은 달라질 수 있다. 실제 배포 전 공식 AWS 문서와 조직의 보안·비용 정책을 확인한다.

현재 이미지 AI 범위는 6종 가전 옵션 탐지와 이미지 종횡비 왜곡 검사뿐이다. AI 서버를 배포해도 반려동물·펫 시설·안전 설비를 판별하지 않는다.

## 1. 최종 목표

이 문서의 목표는 아래 주소 하나로 펫자리에 접속하게 만드는 것이다.

```text
https://<CloudFront 주소 또는 내 도메인>/
```

사용자가 접속하면 AWS 안에서는 다음처럼 나뉘어 동작한다.

```text
사용자 브라우저
  -> CloudFront
       /, /map, /login, /assets/*  -> S3의 Vue 정적 파일
       /petjari/*                     -> Elastic Beanstalk의 Spring Boot API
       /ai/health                  -> Elastic Beanstalk의 FastAPI AI 서버
       /ai/crawl-news              -> Elastic Beanstalk의 FastAPI AI 서버
       /ai/news-price-signal       -> Elastic Beanstalk의 FastAPI AI 서버
  -> Spring Boot API
       /detect, /distortion/detect -> FastAPI AI 서버 내부 호출
  -> RDS MySQL
```

핵심은 **AWS가 프론트, 백엔드, AI 서버를 자동으로 연결해 주지 않는다**는 점이다. CloudFront와 백엔드 환경 변수에 직접 규칙을 만들어야 한다.

```text
기본 요청(*)                     -> S3
/petjari/* 요청                    -> Spring Boot Elastic Beanstalk
/ai/health 요청                 -> FastAPI Elastic Beanstalk
/ai/crawl-news 요청             -> FastAPI Elastic Beanstalk
/ai/news-price-signal 요청      -> FastAPI Elastic Beanstalk
백엔드의 매물 사진 AI 요청       -> FastAPI Elastic Beanstalk
```

## 2. AWS 서비스 역할

AWS 이름이 낯설면 아래 표만 먼저 이해하면 된다.

| 서비스 | 이 프로젝트에서 하는 일 |
|---|---|
| S3 | Vue/Vite 빌드 결과물인 `index.html`, JS, CSS, 이미지 파일을 저장한다. |
| CloudFront | 사용자의 첫 진입점이다. 요청 경로를 보고 S3, 백엔드, AI 서버로 보낸다. CDN과 HTTPS도 담당한다. |
| Elastic Beanstalk | Spring Boot `petjari.jar`와 FastAPI Docker 컨테이너를 각각 별도 환경에서 실행한다. EC2, 로드밸런서, 로그, 헬스 체크를 대신 관리한다. |
| RDS for MySQL | 펫자리 단일 운영 DB `petjari`를 제공한다. |
| Security Group | AWS 방화벽이다. 어떤 포트에 누가 접근할 수 있는지 정한다. |
| Docker | Python FastAPI AI 서버의 실행 환경을 이미지로 묶는다. 로컬 Python 버전 차이를 AWS에서 줄이기 위해 사용한다. |
| ACM | HTTPS 인증서를 발급한다. 커스텀 도메인을 붙일 때 필요하다. |
| Route 53 | AWS DNS 서비스다. 내 도메인을 CloudFront로 연결할 때 사용한다. |

처음 배포할 때는 커스텀 도메인 없이 CloudFront 기본 주소로 먼저 확인한다.

```text
https://dxxxxxxxxxxxxx.cloudfront.net/
```

그 다음 필요하면 `https://petjari.example.com` 같은 도메인을 붙인다.

## 3. 로컬 프로젝트 기준값

펫자리 리포의 현재 설정은 아래와 같다.

| 항목 | 값 | 위치 |
|---|---|---|
| 로컬 백엔드 포트 | `8080` | `backend/src/main/resources/application.yml` |
| 백엔드 context path | `/petjari` | `backend/src/main/resources/application.yml` |
| 프론트 로컬 개발 포트 | `5173` | `frontend/vite.config.js` |
| 프론트 API 기준 경로 | `/petjari/api` | `frontend/src/api.js` |
| 프론트 AI 기준 경로 | `/ai` | `frontend/src/api.js` |
| AI 서버 로컬 포트 | `8001` | `ai-service/Dockerfile`, `ai-service/README.md` |
| AI 서버 health check | `/health` | `ai-service/app/main.py` |
| MySQL 기본 포트 | `3306` | JDBC URL, RDS MySQL 기본 포트 |
| 백엔드 빌드 결과 | `backend/target/petjari.jar` | `backend/pom.xml`의 `finalName` |
| 프론트 빌드 결과 | `frontend/dist` | Vite 기본 빌드 결과 |
| AI 서버 배포 기준 | `ai-service/Dockerfile` | FastAPI Docker 이미지 |

운영 배포에서는 Spring Boot 포트를 `8080`이 아니라 `5000`으로 실행한다. Elastic Beanstalk Java SE가 애플리케이션을 기본적으로 `5000` 포트에서 받는 구조이기 때문이다.

```text
로컬 개발: server.port=8080
AWS 배포: SERVER_PORT=5000 환경 변수로 덮어씀
```

## 4. 준비물

핵심 Web/API/DB 배포에 필요한 항목:

- AWS 계정
- AWS 콘솔 로그인 권한
- JDK 21
- Maven
- Node.js와 npm
- MySQL client
- Git Bash 또는 PowerShell

기능별 선택 항목:

- AWS CLI
- EB CLI
- Docker Desktop 또는 Docker Engine
- 보유 도메인
- AI 서버 배포 시 6종 가전 모델과 왜곡 checkpoint (`ai-service/models/`, `ai-service/distortion_detector/checkpoints/`)
- 지도용 Kakao JavaScript 키
- Kakao OAuth/주소 검색용 REST API 키와 필요한 경우 Client Secret
- 실제로 사용할 공공데이터 API 키
- 매물 사진 영속 업로드를 위한 S3 버킷과 권한
- AI 챗·뉴스 보조 기능을 사용할 때만 OpenAI API 키

초보자 기준으로는 콘솔 중심으로 진행하고, 필요한 곳에 CLI 명령도 함께 적는다. AI 서버는 Docker로 배포하지만, Elastic Beanstalk가 AWS 안에서 이미지를 빌드할 수 있으므로 로컬 Docker는 사전 검증용으로만 필요하다.

## 5. 리전 선택

AWS는 지역별로 리소스를 만든다. 한국 사용자가 주 대상이면 서울 리전을 사용한다.

```text
ap-northeast-2
Asia Pacific (Seoul)
```

콘솔 오른쪽 위 Region 선택에서 `Asia Pacific (Seoul)`을 선택한다.

예외:

- CloudFront는 글로벌 서비스다.
- CloudFront에 붙일 ACM 인증서는 반드시 `us-east-1`에서 발급한다.
- RDS, S3, Elastic Beanstalk는 서울 리전에 만든다.

## 6. 전체 순서

처음부터 끝까지 순서는 아래와 같다.

1. 로컬에서 백엔드/프론트 빌드가 되는지 확인한다.
2. RDS MySQL을 만든다.
3. RDS에 `petjari` 빈 DB를 준비한다.
4. Elastic Beanstalk에 백엔드를 배포한다.
5. RDS Security Group에서 백엔드 접근을 허용한다.
6. Elastic Beanstalk에 AI 서버를 Docker 환경으로 배포한다.
7. 백엔드 환경 변수에 AI 서버 주소를 넣는다.
8. S3 버킷을 만들고 프론트 빌드 결과를 업로드한다.
9. CloudFront를 만들고 S3, 백엔드, AI 서버를 origin으로 연결한다.
10. CloudFront behavior에서 `/petjari/*`를 백엔드로 보내고, `/ai/...`를 AI 서버로 보낸다.
11. CloudFront 주소로 기능을 검증한다.
12. 선택적으로 ACM, Route 53으로 커스텀 도메인을 붙인다.

## 7. 로컬 빌드 확인

배포 전 로컬에서 빌드가 깨지면 AWS에 올려도 실패한다.

백엔드:

```powershell
cd backend
mvn clean package
```

성공하면 아래 파일이 생긴다.

```text
backend/target/petjari.jar
```

프론트엔드:

```powershell
cd frontend
npm ci
npm run build
```

성공하면 아래 폴더가 생긴다.

```text
frontend/dist
```

## 8. RDS MySQL 만들기

### 8.1 RDS가 필요한 이유

Spring Boot는 DB가 필요하다. 로컬에서는 `localhost:3306`에 붙지만, AWS에서는 RDS endpoint에 붙는다.

```text
로컬:
jdbc:mysql://localhost:3306/petjari

AWS:
jdbc:mysql://<RDS_ENDPOINT>:3306/petjari
```

`3306`은 MySQL 기본 포트다.

### 8.2 RDS 생성

AWS 콘솔에서 진행한다.

1. AWS Console 접속
2. 오른쪽 위 Region을 `Asia Pacific (Seoul)`로 선택
3. 검색창에 `RDS` 입력
4. `RDS` 서비스 진입
5. 왼쪽 메뉴 `Databases` 클릭
6. `Create database` 클릭

설정값:

| 항목 | 값 |
|---|---|
| Database creation method | `Standard create` |
| Engine type | `MySQL` |
| Engine version | MySQL 8.x |
| Templates | 처음 실습이면 `Free tier` 또는 `Dev/Test` |
| DB instance identifier | `petjari-mysql` |
| Master username | 예: `admin` |
| Master password | 안전한 비밀번호 |
| DB instance class | 비용을 줄이려면 작은 인스턴스 |
| Storage | 처음은 20GB 내외 |
| Connectivity VPC | 기본 VPC 또는 프로젝트 VPC |
| Public access | 초보 실습은 `Yes`, 운영은 `No` 권장 |
| VPC security group | 새로 생성. 예: `petjari-rds-sg` |
| Database authentication | Password authentication |

`Create database`를 누른다.

주의:

- DB 비밀번호는 다시 볼 수 없으므로 안전하게 보관한다.
- 운영에서는 RDS를 Public access `No`로 두는 것이 원칙이다.
- 이 문서는 처음 배포 실습을 쉽게 하기 위해 Public access `Yes`도 설명한다. Security Group은 반드시 제한한다.

### 8.3 RDS Security Group 임시 설정

스키마를 로컬 PC에서 넣으려면 RDS에 잠시 접근해야 한다.

1. RDS 상세 화면에서 `Connectivity & security` 탭 클릭
2. `VPC security groups`의 security group 클릭
3. `Inbound rules` 클릭
4. `Edit inbound rules` 클릭
5. 규칙 추가

임시 규칙:

| Type | Protocol | Port | Source |
|---|---|---|---|
| MySQL/Aurora | TCP | `3306` | `My IP` |

절대 `0.0.0.0/0`으로 열어두지 않는다.

스키마 적용 후 이 규칙은 삭제하거나, 필요할 때만 잠깐 켠다.

### 8.4 RDS endpoint 확인

RDS 상세 화면에서 endpoint를 복사한다.

```text
petjari-mysql.xxxxxxxxxxxx.ap-northeast-2.rds.amazonaws.com
```

이 값을 뒤에서 `<RDS_ENDPOINT>`로 사용한다.

## 9. DB 생성과 Flyway 적용 기준

펫자리 운영 DB는 `petjari` 하나다.

| 스키마 | 용도 |
|---|---|
| `petjari` | 펫자리 운영 DB. 사용자, 매물, 후기, 신고와 외부 데이터 등. Spring Boot 부팅 시 Flyway가 테이블을 만든다. |

중요한 원칙:

- `petjari`에는 `docs/database/petjari-schema.sql`을 직접 실행하지 않는다.
- `petjari` 스키마는 빈 DB만 만들고, 실제 테이블은 백엔드가 켜질 때 Flyway가 자동 생성한다.
- Flyway 적용 대상은 `backend/src/main/resources/db/migration/V*.sql`이다.

즉 신규 AWS 배포에서는 아래 흐름이 맞다.

```text
1. RDS에 petjari 빈 DB 생성
2. 백엔드 Elastic Beanstalk 배포
3. 백엔드가 `PETJARI_BATCH_DB_URL`의 `petjari` DB에 현재 저장소의 `V*.sql`을 순서대로 자동 적용
```

리포 루트에서 실행한다.

```powershell
mysql -h <RDS_ENDPOINT> -u <DB_USER> -p -e "CREATE DATABASE petjari CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

`docs/database/petjari-*.sql`은 설계 검토용 스냅샷 또는 로컬 운영 보조 파일이다. 운영 DB에 스키마 스냅샷을 직접 적용하지 않는다. 먼저 넣어버리면 백엔드 부팅 시 Flyway가 같은 테이블을 생성하면서 `Table already exists` 오류가 날 수 있다.

시연 데이터가 필요하면 백엔드가 한 번 정상 부팅되어 Flyway 적용이 끝난 뒤, [데모 데이터 가이드](../database/demo-data.md)에 따라 출처와 스키마가 확인된 데이터 전용 덤프만 선택적으로 적재한다. 저장소에 없는 예전 seed 파일을 배포 명령에 사용하지 않는다.

실수로 스키마 스냅샷을 먼저 적용했고 아직 실제 데이터가 없다면, 삭제 전에 대상 DB가 정확히 `petjari`인지 확인하고 새 빈 DB로 다시 시작한다. 실제 데이터가 이미 들어간 DB라면 임의로 삭제하지 말고 Flyway baseline/repair와 백업·복구 절차를 별도로 잡는다.

접속 확인:

```powershell
mysql -h <RDS_ENDPOINT> -u <DB_USER> -p -e "SHOW DATABASES;"
```

정상이라면 아래가 보여야 한다.

```text
petjari
```

## 10. 백엔드 배포 패키지 만들기

Elastic Beanstalk에는 `jar` 파일과 `Procfile`을 zip으로 묶어 올린다.

```powershell
cd backend
mvn clean package
New-Item -ItemType Directory -Force deploy
Copy-Item target/petjari.jar deploy/application.jar
Set-Content deploy/Procfile "web: java -jar application.jar"
Compress-Archive -Path deploy/* -DestinationPath petjari-eb.zip -Force
```

생성 결과:

```text
backend/petjari-eb.zip
```

`Procfile`은 Elastic Beanstalk에게 “이 명령으로 앱을 실행하라”고 알려주는 파일이다.

```text
web: java -jar application.jar
```

포트는 여기에 적지 않고, Elastic Beanstalk 환경 변수 `SERVER_PORT=5000`으로 넣는다.

## 11. Elastic Beanstalk 백엔드 만들기

### 11.1 Elastic Beanstalk가 하는 일

Elastic Beanstalk는 Spring Boot 서버를 실행해 준다. 내부적으로 EC2를 만들고, 로그와 헬스 체크를 관리한다.

처음에는 Elastic Beanstalk 기본 주소로 백엔드가 뜬다.

```text
http://<환경이름>.<랜덤값>.ap-northeast-2.elasticbeanstalk.com
```

CloudFront는 나중에 이 주소를 백엔드 origin으로 사용한다.

### 11.2 환경 생성

AWS 콘솔에서 진행한다.

1. 검색창에 `Elastic Beanstalk` 입력
2. `Elastic Beanstalk` 진입
3. `Create application` 클릭

Application 설정:

| 항목 | 값 |
|---|---|
| Application name | `petjari-backend` |
| Environment | `Web server environment` |
| Environment name | `petjari-backend-prod` |
| Domain | 자동 생성값 사용 |

Platform 설정:

| 항목 | 값 |
|---|---|
| Platform | `Java` |
| Platform branch | `Java SE` 또는 `Corretto 21` 계열 |
| Platform version | 기본 최신 권장 |

Application code:

| 항목 | 값 |
|---|---|
| Upload your code | 선택 |
| Source code origin | Local file |
| 파일 | `backend/petjari-eb.zip` |

Presets:

| 용도 | 값 |
|---|---|
| 시연/학습 | Single instance |
| 운영 | Load balanced |

처음에는 비용을 줄이기 위해 `Single instance`로 시작할 수 있다.

### 11.3 환경 변수 입력

Elastic Beanstalk 생성 화면 또는 생성 후 `Configuration`에서 입력한다.

메뉴:

```text
Elastic Beanstalk
-> Environments
-> petjari-backend-prod
-> Configuration
-> Software
-> Environment properties
```

기본 실행 필수 환경 변수:

```text
SERVER_PORT=5000

PETJARI_BATCH_DB_URL=jdbc:mysql://<RDS_ENDPOINT>:3306/petjari?serverTimezone=Asia/Seoul&characterEncoding=UTF-8&rewriteBatchedStatements=true
PETJARI_BATCH_DB_USERNAME=<DB_USER>
PETJARI_BATCH_DB_PASSWORD=<DB_PASSWORD>
PETJARI_BATCH_INIT_SCHEMA=never

PETJARI_JWT_SECRET=<LONG_RANDOM_SECRET>
PETJARI_JWT_ISSUER=petjari
PETJARI_JWT_ACCESS_TOKEN_TTL_MINUTES=720
```

`PETJARI_BATCH_DB_URL`이 가리키는 `petjari` DB에 Flyway가 적용된다. 이 값이 잘못되어 있으면 앱이 엉뚱한 DB에 테이블을 만들거나, `petjari` DB가 비어 있는데도 마이그레이션이 적용되지 않는다.

`PETJARI_JWT_SECRET`에는 코드 기본값이 없다. 운영 배포 전에 24자 이상의 예측하기 어려운 임의 문자열을 반드시 설정한다.

로그인과 OAuth 리다이렉트를 쓰면 추가:

```text
FRONTEND_BASE_URL=https://<CloudFront 주소 또는 내 도메인>
KAKAO_CLIENT_ID=<KAKAO_LOGIN_REST_API_KEY>
KAKAO_CLIENT_SECRET=<KAKAO_CLIENT_SECRET_IF_USED>
KAKAO_REDIRECT_URI=https://<CloudFront 주소 또는 내 도메인>/petjari/api/auth/oauth/kakao/callback
```

- Kakao Login에서 Client Secret을 쓰지 않도록 설정했다면 `KAKAO_CLIENT_SECRET`은 비워둘 수 있다.
- Kakao Developers의 Redirect URI에도 `KAKAO_REDIRECT_URI`와 같은 값을 등록해야 한다.
- CloudFront를 만들기 전 백엔드만 먼저 확인할 때는 `http://<BACKEND_EB_DOMAIN>/petjari/api/auth/oauth/kakao/callback`을 임시로 쓸 수 있지만, 최종 검증 전에는 CloudFront 또는 커스텀 도메인 HTTPS 주소로 다시 바꾼다.
- 로그인 성공 뒤 애플리케이션 JWT는 프론트 `/oauth/callback`의 URL fragment에 전달되고 프론트가 즉시 주소에서 제거한다. token query parameter나 callback 전체 URL을 로그·모니터링 데이터에 남기지 않는지 확인한다.

외부 API와 AI 상권 채팅을 쓰면 추가:

```text
KAKAO_REST_API_KEY=<KAKAO_REST_API_KEY>
DATA_GO_KR_SERVICE_KEY_DECODED=<DATA_GO_KR_DECODED_KEY>
DATA_GO_KR_SERVICE_KEY_ENCODED=<DATA_GO_KR_ENCODED_KEY>
OPENAI_API_KEY=<OPENAI_API_KEY>
```

- `KAKAO_REST_API_KEY`는 주소 좌표 변환용 Kakao Local API에서 쓴다. Kakao Login의 `KAKAO_CLIENT_ID`와 같은 REST API 키를 쓸 수 있지만, 역할은 구분해서 적는다.
- `OPENAI_API_KEY`는 OpenAI Chat Completions 호출에 사용한다. API 키는 AWS EB 환경 변수나 시크릿 저장소로만 주입한다.

공공 API endpoint를 기본값이 아닌 값으로 덮어쓸 때만 추가:

```text
DISABLED_FACILITY_API_BASE_URL=<DISABLED_FACILITY_API_BASE_URL>
HIRA_HOSP_INFO_API_BASE_URL=<HIRA_HOSP_INFO_API_BASE_URL>
MOLIT_BLD_RGST_HUB_API_BASE_URL=<MOLIT_BLD_RGST_HUB_API_BASE_URL>
MOLIT_APT_TRADE_DEV_API_BASE_URL=<MOLIT_APT_TRADE_DEV_API_BASE_URL>
MOLIT_APT_RENT_API_BASE_URL=<MOLIT_APT_RENT_API_BASE_URL>
MOLIT_ROW_HOUSE_TRADE_API_BASE_URL=<MOLIT_ROW_HOUSE_TRADE_API_BASE_URL>
MOLIT_ROW_HOUSE_RENT_API_BASE_URL=<MOLIT_ROW_HOUSE_RENT_API_BASE_URL>
```

매물 사진 업로드를 쓰면 추가:

```text
PETJARI_S3_BUCKET=<PROPERTY_IMAGE_BUCKET_NAME>
AWS_REGION=ap-northeast-2
PETJARI_S3_KEY_PREFIX=properties
PETJARI_S3_PUBLIC_BASE_URL=<PROPERTY_IMAGE_PUBLIC_BASE_URL>
```

권한은 Elastic Beanstalk EC2 instance profile에 S3 업로드 권한을 주는 방식을 우선한다. 이 방식을 쓰면 `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`를 환경 변수로 넣지 않아도 된다. 실습 사정상 IAM 사용자 키를 직접 넣어야 할 때만 아래를 추가한다.

```text
AWS_ACCESS_KEY_ID=<AWS_ACCESS_KEY_ID>
AWS_SECRET_ACCESS_KEY=<AWS_SECRET_ACCESS_KEY>
```

- 프론트 정적 파일 S3와 매물 사진 S3는 역할이 다르다. 처음에는 버킷을 분리하는 것을 권장한다.
- `PETJARI_S3_PUBLIC_BASE_URL`은 브라우저가 업로드된 사진을 조회할 때 쓰는 공개 기준 URL이다. 버킷을 비공개로 둘 경우 S3 URL 대신 사진 조회용 CloudFront 주소를 넣는다.
- EB instance profile에는 최소한 `arn:aws:s3:::<PROPERTY_IMAGE_BUCKET_NAME>/<PETJARI_S3_KEY_PREFIX>/*`에 대한 `s3:PutObject` 권한이 필요하다.

왜 `SERVER_PORT=5000`인가:

```text
application.yml 기본값: 8080
Elastic Beanstalk 환경 변수: SERVER_PORT=5000
Spring Boot 최종 포트: 5000
```

Spring Boot는 환경 변수를 설정값으로 읽기 때문에 `SERVER_PORT`가 `server.port`를 덮어쓴다.

### 11.4 Health check path 설정

가능하면 Health check path를 아래로 둔다.

```text
/petjari/api/regions
```

이 API는 파라미터 없이도 지역 목록을 반환할 수 있어 헬스 체크 후보로 적합하다.

### 11.5 백엔드 접속 확인

Elastic Beanstalk 환경이 `Health: Ok`가 될 때까지 기다린다.

브라우저 또는 PowerShell에서 확인한다.

```powershell
Invoke-WebRequest "http://<EB_DOMAIN>/petjari/api/regions"
```

예시:

```powershell
Invoke-WebRequest "http://petjari-backend-prod.eba-xxxx.ap-northeast-2.elasticbeanstalk.com/petjari/api/regions"
```

정상이라면 JSON 응답이 온다.

## 12. RDS 접근을 백엔드에 허용하기

Elastic Beanstalk가 만들어지면 백엔드 EC2에 붙은 Security Group이 생긴다.

해야 할 일:

```text
RDS Security Group inbound rule에
Elastic Beanstalk EC2 Security Group을 source로 추가한다.
```

절차:

1. AWS Console에서 `EC2` 검색
2. 왼쪽 메뉴 `Security Groups` 클릭
3. Elastic Beanstalk 환경에 붙은 security group을 찾는다.
4. RDS security group(`petjari-rds-sg`)을 연다.
5. `Inbound rules` -> `Edit inbound rules`
6. 규칙 추가

운영 규칙:

| Type | Protocol | Port | Source |
|---|---|---|---|
| MySQL/Aurora | TCP | `3306` | Elastic Beanstalk EC2 Security Group |

로컬에서 DB 작업을 끝냈다면 `My IP` 임시 규칙은 삭제한다.

## 13. AI 서버 배포

펫자리의 AI 서버는 `ai-service/`에 있는 FastAPI 애플리케이션이다. Spring Boot 백엔드 안에 Python 모델을 넣지 않고 별도 서버로 분리한 이유는 Java 서버와 Python 모델 런타임의 의존성이 다르기 때문이다.

AWS에서는 AI 서버도 Elastic Beanstalk에 올린다. 다만 백엔드는 Java 플랫폼으로 올렸고, AI 서버는 Docker 플랫폼으로 올린다.

```text
Spring Boot 백엔드
  -> Java SE Elastic Beanstalk
  -> petjari.jar 실행

FastAPI AI 서버
  -> Docker Elastic Beanstalk
  -> ai-service/Dockerfile로 이미지 빌드
  -> uvicorn app.main:app --host 0.0.0.0 --port 8001 실행
```

### 13.1 AI 서버가 담당하는 기능

AI 서버 endpoint는 아래와 같다.

| endpoint | 호출 주체 | 역할 |
|---|---|---|
| `GET /health` | 운영자, CloudFront 검증 | AI 서버와 모델 로드 상태 확인 |
| `GET /options` | 개발자 검증 | 지원하는 옵션 코드 확인 |
| `POST /detect` | Spring Boot 백엔드 | 매물 사진에서 가전/가구 옵션 인식 |
| `POST /distortion/detect` | Spring Boot 백엔드 | 매물 사진 가로 늘림/비율 왜곡 탐지 |
| `POST /crawl-news` | 프론트엔드 | 지역 키워드 기반 뉴스 수집 |
| `POST /news-price-signal` | 프론트엔드 | 뉴스와 시장 지표 기반 가격 방향 신호 계산 |

보안 관점에서는 `POST /detect`, `POST /distortion/detect`를 브라우저에 직접 열지 않는 것이 좋다. 매물 사진 업로드는 인증과 등록 흐름이 필요하므로 Spring Boot 백엔드를 통해 호출한다.

프론트가 직접 쓰는 것은 뉴스 기능이다. 그래서 CloudFront에는 나중에 `/ai/health`, `/ai/crawl-news`, `/ai/news-price-signal`만 연결한다.

### 13.2 모델 파일 확인

AI 서버는 코드만으로는 동작하지 않는다. 모델 파일이 필요하다.

확인 명령:

```powershell
Get-ChildItem ai-service/models
Get-ChildItem ai-service/distortion_detector/checkpoints
```

최소 확인할 파일:

| 파일 | 용도 |
|---|---|
| `ai-service/models/best.pt` | 매물 옵션 인식 YOLO 모델 |
| `ai-service/models/news_direction_lgbm.pkl` | 뉴스 가격 방향 LightGBM 모델 |
| `ai-service/models/news_impact_lgbm.pkl` | 뉴스 가격 영향도 LightGBM 모델 |
| `ai-service/models/news_direction_catboost.pkl` | 뉴스 가격 방향 CatBoost 모델 |
| `ai-service/models/news_impact_catboost.pkl` | 뉴스 가격 영향도 CatBoost 모델 |
| `ai-service/distortion_detector/checkpoints/distortion.pt` | 사진 왜곡 탐지 모델 |
| `ai-service/distortion_detector/checkpoints/meta.json` | 왜곡 탐지 모델 메타데이터 |

`models/`와 학습 산출물은 Git에 커밋하지 않는 것이 원칙이다. 하지만 AWS에 배포할 때는 Docker 이미지 안에 들어가야 하므로, 배포 zip을 만들 때 로컬 모델 파일을 포함한다.

### 13.3 Dockerfile 확인

AI 서버 배포는 `ai-service/Dockerfile`을 기준으로 한다.

배포 전에 아래 세 줄이 모두 있는지 확인한다.

```dockerfile
COPY app ./app
COPY distortion_detector ./distortion_detector
COPY models ./models
```

`distortion_detector`가 빠지면 FastAPI 시작 시점에 `ModuleNotFoundError`가 나거나 `/distortion/detect`가 동작하지 않는다.

컨테이너가 여는 포트도 확인한다.

```dockerfile
EXPOSE 8001
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8001"]
```

Elastic Beanstalk Docker 환경은 이 포트를 보고 컨테이너로 요청을 보낸다.

### 13.4 로컬에서 먼저 실행 확인

AWS에 올리기 전에 로컬에서 한 번 확인한다.

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\activate
python -m pip install -r requirements.txt
Copy-Item .env.example .env
uvicorn app.main:app --env-file .env --host 0.0.0.0 --port 8001
```

로컬 `.env` 값은 AI 설정 코드가 직접 읽지 않으므로 Uvicorn의 `--env-file` 옵션으로 주입한다. AWS에서는 실제 값을 `.env` 파일에 넣지 않고 환경 변수·시크릿 저장소로 주입한다.

다른 PowerShell에서 확인:

```powershell
Invoke-WebRequest "http://localhost:8001/health"
```

정상 응답 예시:

```json
{
  "status": "ok",
  "modelsLoaded": true,
  "distortionReady": true,
  "newsSignalLoaded": true,
  "newsCrawlerLoaded": true
}
```

`modelsLoaded`가 `false`이면 옵션 인식 모델을 못 읽은 것이다. `distortionReady`가 `false`이면 `distortion_detector/checkpoints/` 안의 파일을 확인한다.

로컬 Docker가 있다면 컨테이너도 확인할 수 있다.

```powershell
cd ai-service
docker build -t petjari-ai-service .
docker run --rm -p 8001:8001 petjari-ai-service
```

Docker 실행 후에도 같은 방식으로 확인한다.

```powershell
Invoke-WebRequest "http://localhost:8001/health"
```

### 13.5 AI 서버 배포 패키지 만들기

Elastic Beanstalk Docker 환경에는 Dockerfile과 소스 파일을 zip으로 묶어 올린다. 중요한 점은 `Dockerfile`이 zip 파일의 최상단에 있어야 한다는 것이다.

아래 명령은 배포에 필요한 파일만 골라 `petjari-ai-eb.zip`을 만든다.
Windows에서 일반 `Compress-Archive`로 묶으면 zip 내부 경로가 `\`로 들어가 Elastic Beanstalk Linux 인스턴스의 `unzip`이 실패할 수 있으므로, zip 항목 경로를 `/`로 직접 지정한다.

```powershell
cd ai-service

$ErrorActionPreference = "Stop"
$root = (Get-Location).Path
$out = Join-Path $root "petjari-ai-eb.zip"
$items = @("Dockerfile", "requirements.txt", "app", "models", "distortion_detector")

Remove-Item -LiteralPath $out -Force -ErrorAction SilentlyContinue
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$fs = [System.IO.File]::Open($out, [System.IO.FileMode]::CreateNew)
$zip = New-Object System.IO.Compression.ZipArchive($fs, [System.IO.Compression.ZipArchiveMode]::Create)
try {
  foreach ($item in $items) {
    $path = Join-Path $root $item

    if (Test-Path -LiteralPath $path -PathType Leaf) {
      [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $zip,
        $path,
        $item,
        [System.IO.Compression.CompressionLevel]::Optimal
      ) | Out-Null
      continue
    }

    Get-ChildItem -LiteralPath $path -Recurse -File |
      Where-Object {
        $_.FullName -notmatch "\\__pycache__\\" -and $_.Extension -ne ".pyc"
      } |
      ForEach-Object {
        $relative = $_.FullName.Substring($root.Length + 1).Replace("\", "/")
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
          $zip,
          $_.FullName,
          $relative,
          [System.IO.Compression.CompressionLevel]::Optimal
        ) | Out-Null
      }
  }
} finally {
  $zip.Dispose()
  $fs.Dispose()
}
```

생성 결과:

```text
ai-service/petjari-ai-eb.zip
```

zip 내부 구조는 아래처럼 보여야 한다.

```text
petjari-ai-eb.zip
  Dockerfile
  requirements.txt
  app/
  models/
  distortion_detector/
```

아래처럼 `deploy/Dockerfile`이 한 단계 더 들어가면 안 된다.

```text
petjari-ai-eb.zip
  deploy/
    Dockerfile
```

이 구조가 되면 Elastic Beanstalk가 Dockerfile을 찾지 못한다.

### 13.6 Elastic Beanstalk AI 서버 만들기

AWS 콘솔에서 진행한다.

1. 검색창에 `Elastic Beanstalk` 입력
2. `Elastic Beanstalk` 진입
3. `Create application` 클릭

Application 설정:

| 항목 | 값 |
|---|---|
| Application name | `petjari-ai-service` |
| Environment | `Web server environment` |
| Environment name | `petjari-ai-prod` |
| Domain | 자동 생성값 사용 |

Platform 설정:

| 항목 | 값 |
|---|---|
| Platform | `Docker` |
| Platform branch | `Docker running on 64bit Amazon Linux 2023` 계열 |
| Platform version | 기본 최신 권장 |

Application code:

| 항목 | 값 |
|---|---|
| Upload your code | 선택 |
| Source code origin | Local file |
| 파일 | `ai-service/petjari-ai-eb.zip` |

Presets:

| 용도 | 값 |
|---|---|
| 학습/시연 | Single instance |
| 운영 | Load balanced |

처음에는 비용을 줄이기 위해 `Single instance`로 시작한다. 다만 AI 모델은 Spring Boot보다 메모리를 더 쓴다. `t3.micro` 같은 매우 작은 인스턴스는 모델 로딩 중 메모리가 부족할 수 있으므로, 시연 기준은 최소 `t3.medium`, 여유가 필요하면 `t3.large`부터 보는 것이 안전하다.

GPU가 필요한 수준의 추론량이면 Elastic Beanstalk보다 GPU EC2, ECS, SageMaker 같은 구조를 따로 검토한다. 현재 문서는 콘솔 수동 배포와 시연 가능한 CPU 배포를 기준으로 한다.

### 13.7 AI 서버 환경 변수 설정

Elastic Beanstalk 생성 화면 또는 생성 후 `Configuration`에서 입력한다.

메뉴:

```text
Elastic Beanstalk
-> Environments
-> petjari-ai-prod
-> Configuration
-> Software
-> Environment properties
```

처음 배포에서 안정적으로 띄우기 위한 권장값:

```text
YOLO_MODEL=models/best.pt
YOLO_CONF_THRESHOLD=0.40

NEWS_SENTIMENT_BACKEND=rule
NEWS_EMBEDDING_BACKEND=zero
NEWS_RERANK_BACKEND=keyword

NEWS_DIRECTION_MODEL_PATH=models/news_direction_lgbm.pkl
NEWS_IMPACT_MODEL_PATH=models/news_impact_lgbm.pkl
NEWS_CATBOOST_DIRECTION_MODEL_PATH=models/news_direction_catboost.pkl
NEWS_CATBOOST_IMPACT_MODEL_PATH=models/news_impact_catboost.pkl
NEWS_ENSEMBLE_CATBOOST_WEIGHT=0.50
NEWS_SIGNAL_MAX_ARTICLES=80
```

`NEWS_SENTIMENT_BACKEND=rule`, `NEWS_EMBEDDING_BACKEND=zero`, `NEWS_RERANK_BACKEND=keyword`로 두는 이유는 처음 AWS 배포에서 Hugging Face 모델 다운로드와 메모리 사용량 때문에 서버가 늦게 뜨거나 실패하는 일을 줄이기 위해서다. 더 좋은 품질이 필요하면 인스턴스 크기를 키운 뒤 `auto` 또는 `hf` 계열로 바꾼다.

`AI_SERVICE_CORS_ORIGINS`는 처음에는 비워둬도 된다. 프론트는 CloudFront 같은 도메인의 `/ai/...`로 호출하므로 브라우저 입장에서는 같은 출처 요청이다. AI 서버 Elastic Beanstalk 주소를 브라우저에서 직접 호출하게 만들 때만 `https://<CLOUDFRONT_DOMAIN>` 같은 값을 넣는다.

### 13.8 AI 서버 health check 설정

AI 서버의 health check path는 아래로 둔다.

```text
/health
```

Elastic Beanstalk 콘솔에서 설정 위치:

```text
Elastic Beanstalk
-> Environments
-> petjari-ai-prod
-> Configuration
-> Load balancer 또는 Health
-> Health check path
```

단일 인스턴스 환경에서는 콘솔 화면 이름이 조금 다를 수 있다. 핵심은 Elastic Beanstalk가 `GET /health`를 호출했을 때 200 응답을 받게 하는 것이다.

### 13.9 AI 서버 접속 확인

Elastic Beanstalk 환경이 `Health: Ok`가 될 때까지 기다린다.

AI 서버 도메인 예시:

```text
petjari-ai-prod.eba-xxxx.ap-northeast-2.elasticbeanstalk.com
```

브라우저 또는 PowerShell에서 확인한다.

```powershell
Invoke-WebRequest "http://<AI_EB_DOMAIN>/health"
```

예시:

```powershell
Invoke-WebRequest "http://petjari-ai-prod.eba-xxxx.ap-northeast-2.elasticbeanstalk.com/health"
```

정상이라면 JSON 응답이 온다.

### 13.10 백엔드와 AI 서버 연결

Spring Boot 백엔드는 매물 사진 옵션 인식과 왜곡 탐지를 AI 서버로 넘긴다. 그래서 백엔드 Elastic Beanstalk 환경 변수에 AI 서버 주소를 넣어야 한다.

백엔드 환경으로 이동:

```text
Elastic Beanstalk
-> Environments
-> petjari-backend-prod
-> Configuration
-> Software
-> Environment properties
```

아래 값을 추가하거나 수정한다.

```text
PETJARI_AI_SERVICE_BASE_URL=http://<AI_EB_DOMAIN>
PETJARI_AI_SERVICE_DETECT_PATH=/detect
PETJARI_AI_SERVICE_DISTORTION_PATH=/distortion/detect
PETJARI_AI_SERVICE_CONNECT_TIMEOUT_MS=3000
PETJARI_AI_SERVICE_READ_TIMEOUT_MS=30000
PETJARI_AI_SERVICE_ENABLED=true
```

예시:

```text
PETJARI_AI_SERVICE_BASE_URL=http://petjari-ai-prod.eba-xxxx.ap-northeast-2.elasticbeanstalk.com
```

주의할 점:

- 백엔드용 `PETJARI_AI_SERVICE_BASE_URL`에는 `/ai`를 붙이지 않는다.
- `/ai`는 브라우저가 CloudFront를 통해 뉴스 AI 기능을 호출할 때만 쓰는 프론트 경로다.
- 백엔드는 AI 서버 Elastic Beanstalk 주소의 루트로 직접 호출한다.

환경 변수를 저장하면 Elastic Beanstalk가 백엔드를 다시 배포하거나 재시작한다. 완료 후 백엔드 health check를 다시 확인한다.

```powershell
Invoke-WebRequest "http://<BACKEND_EB_DOMAIN>/petjari/api/regions"
```

매물 등록 화면에서 사진을 올렸을 때 옵션 자동 체크와 왜곡 탐지가 실패하더라도 등록 자체는 막지 않도록 설계되어 있다. 그래도 운영에서는 AI 서버 health와 백엔드 로그를 같이 확인한다.

## 14. 프론트엔드 빌드

프론트엔드는 서버가 아니라 정적 파일이다. Vite가 `frontend/dist`를 만들고, 그 폴더를 S3에 업로드한다.

Kakao 지도 키는 빌드 시점에 들어간다. 운영 주소로 배포할 때는 `frontend/.env.local` 파일을 업로드하지 말고, 빌드 명령을 실행하는 터미널 환경 변수로 주입한다.

```powershell
cd frontend
$env:VITE_KAKAO_MAP_APP_KEY="<KAKAO_JAVASCRIPT_KEY>"
npm ci
npm run build
```

결과:

```text
frontend/dist/index.html
frontend/dist/assets/...
```

주의:

- `VITE_KAKAO_MAP_APP_KEY`는 JavaScript 키다.
- Kakao REST API 키와 다르다.
- `VITE_` 환경 변수는 빌드 결과물에 포함된다. 키를 바꾸면 다시 빌드하고 S3에 다시 업로드해야 한다.
- Kakao Developers의 Web 플랫폼 도메인에 CloudFront 주소 또는 커스텀 도메인을 등록해야 한다.

## 15. S3 버킷 만들기

### 15.1 S3가 하는 일

S3는 프론트 파일 저장소다. API를 처리하지 않는다.

```text
S3가 제공하는 것:
- index.html
- JS
- CSS
- 이미지

S3가 못 하는 것:
- /petjari/api 요청 처리
- 백엔드 프록시
- DB 연결
```

백엔드 요청은 CloudFront가 Elastic Beanstalk로 보내야 한다.

### 15.2 버킷 생성

AWS 콘솔:

1. 검색창에 `S3` 입력
2. `S3` 진입
3. `Create bucket` 클릭

설정:

| 항목 | 값 |
|---|---|
| Bucket name | 전 세계에서 유일한 이름. 예: `petjari-frontend-<이니셜>-prod` |
| AWS Region | `Asia Pacific (Seoul)` |
| Object Ownership | 기본값 |
| Block Public Access | `Block all public access` 유지 |
| Bucket Versioning | 선택. 처음은 꺼도 됨 |

`Create bucket` 클릭.

CloudFront OAC를 사용할 것이므로 S3 버킷은 공개하지 않는다.

### 15.3 프론트 파일 업로드

콘솔 방식:

1. 만든 S3 버킷 클릭
2. `Upload` 클릭
3. `frontend/dist` 안의 파일과 폴더를 모두 업로드
4. `Upload` 클릭

CLI 방식:

```powershell
aws s3 sync frontend/dist s3://<FRONTEND_BUCKET_NAME> --delete
```

주의:

- `frontend/dist` 폴더 자체가 아니라 그 안의 내용을 올린다.
- S3 루트에 `index.html`이 있어야 한다.

## 16. CloudFront 만들기

### 16.1 CloudFront가 하는 일

CloudFront는 사용자 요청을 처음 받는 입구다.

```text
사용자 요청: /
CloudFront -> S3

사용자 요청: /petjari/api/regions
CloudFront -> Elastic Beanstalk
```

AWS가 자동으로 이 분기를 만들지 않는다. CloudFront distribution에 origin과 behavior를 직접 설정한다.

### 16.2 Distribution 생성

AWS 콘솔:

1. 검색창에 `CloudFront` 입력
2. `CloudFront` 진입
3. `Create distribution` 클릭

먼저 S3 origin을 만든다.

Origin 설정:

| 항목 | 값 |
|---|---|
| Origin domain | S3 버킷 선택 |
| Origin access | `Origin access control settings` |
| Origin access control | 새로 생성 또는 기존 선택 |
| Viewer protocol policy | `Redirect HTTP to HTTPS` |
| Web Application Firewall | 처음은 비활성화 가능 |

Default cache behavior:

| 항목 | 값 |
|---|---|
| Path pattern | Default `*` |
| Origin | S3 |
| Viewer protocol policy | `Redirect HTTP to HTTPS` |
| Allowed HTTP methods | `GET, HEAD` |
| Cache policy | 정적 파일용 기본 캐시 |

Default root object:

```text
index.html
```

`Create distribution` 클릭.

### 16.3 S3 bucket policy 업데이트

CloudFront에서 OAC를 사용하면 S3 버킷 정책을 수정해야 한다.

보통 CloudFront 콘솔이 “Copy policy” 또는 “Update bucket policy” 안내를 보여준다.

절차:

1. CloudFront distribution 생성 후 `Origins` 또는 알림 영역에서 S3 bucket policy 안내 확인
2. 정책 JSON 복사
3. S3 버킷으로 이동
4. `Permissions` 탭
5. `Bucket policy` 편집
6. 복사한 정책 붙여넣기
7. 저장

이렇게 해야 S3는 직접 공개되지 않고 CloudFront만 접근할 수 있다.

## 17. CloudFront에 백엔드와 AI origin 추가

CloudFront distribution을 만든 뒤 백엔드 origin과 AI origin을 추가한다. origin은 "실제 서버 주소"이고, behavior는 "어떤 경로를 어떤 origin으로 보낼지 정하는 규칙"이다.

먼저 백엔드 origin을 추가한다.

1. CloudFront distribution 클릭
2. `Origins` 탭
3. `Create origin` 클릭

백엔드 origin 설정:

| 항목 | 값 |
|---|---|
| Origin domain | Elastic Beanstalk 환경 도메인 |
| Origin name | `backend-eb` |
| Protocol | `HTTP only` 또는 환경에 맞는 값 |
| HTTP port | `80` |
| HTTPS port | `443` |

예시 origin domain:

```text
petjari-backend-prod.eba-xxxx.ap-northeast-2.elasticbeanstalk.com
```

`http://`는 붙이지 않는다. 도메인만 넣는다.

처음 실습에서는 CloudFront -> Elastic Beanstalk 구간을 HTTP로 둘 수 있다. 운영에서는 ALB에 인증서를 붙여 origin까지 HTTPS로 구성하는 것을 권장한다.

그 다음 AI 서버 origin을 추가한다.

1. 같은 `Origins` 탭에서 `Create origin` 클릭
2. AI 서버 Elastic Beanstalk 도메인을 입력

AI origin 설정:

| 항목 | 값 |
|---|---|
| Origin domain | AI 서버 Elastic Beanstalk 환경 도메인 |
| Origin name | `ai-eb` |
| Protocol | `HTTP only` 또는 환경에 맞는 값 |
| HTTP port | `80` |
| HTTPS port | `443` |

예시 origin domain:

```text
petjari-ai-prod.eba-xxxx.ap-northeast-2.elasticbeanstalk.com
```

여기도 `http://`는 붙이지 않는다. 도메인만 넣는다.

## 18. `/petjari/*`와 AI behavior 추가

이 단계가 프론트, 백엔드, AI 서버를 연결하는 핵심이다.

먼저 백엔드 behavior를 만든다.

1. CloudFront distribution 클릭
2. `Behaviors` 탭
3. `Create behavior` 클릭

설정:

| 항목 | 값 |
|---|---|
| Path pattern | `/petjari/*` |
| Origin | `backend-eb` |
| Viewer protocol policy | `Redirect HTTP to HTTPS` |
| Allowed HTTP methods | `GET, HEAD, OPTIONS, PUT, POST, PATCH, DELETE` |
| Cache policy | `CachingDisabled` |
| Origin request policy | 처음은 `AllViewer` 또는 cookies/query/header forwarding 가능한 정책 |
| Compress objects automatically | Yes |

왜 `/petjari/*`인가:

```text
프론트 코드: fetch("/petjari/api/...")
브라우저 요청: https://<도메인>/petjari/api/...
CloudFront behavior: /petjari/*는 백엔드로 전달
```

이 설정이 없으면 `/petjari/api/...` 요청도 S3로 가서 403 또는 404가 난다.

### 18.1 AI prefix rewrite Function 생성

프론트 코드는 AI 서버를 `/ai` 기준으로 호출한다.

```text
프론트 코드: fetch("/ai/news-price-signal")
브라우저 요청: https://<도메인>/ai/news-price-signal
AI 서버 실제 endpoint: /news-price-signal
```

즉 CloudFront가 AI 서버로 보내기 전에 `/ai`를 떼어야 한다. 로컬 Vite proxy의 `rewrite: path.replace(/^\/ai/, '')`와 같은 역할이다.

CloudFront Function을 만든다.

1. CloudFront 콘솔
2. 왼쪽 메뉴 `Functions`
3. `Create function`
4. 이름: `petjari-ai-prefix-rewrite`
5. Runtime은 기본값 사용

함수 코드:

```javascript
function handler(event) {
  var request = event.request;

  if (request.uri === '/ai') {
    request.uri = '/';
    return request;
  }

  if (request.uri.startsWith('/ai/')) {
    request.uri = request.uri.substring(3);
  }

  return request;
}
```

저장 후 `Publish`까지 해야 behavior에 연결할 수 있다.

### 18.2 AI behavior 추가

AI 서버 전체를 `/ai/*`로 열 수도 있지만, 처음 배포에서는 필요한 endpoint만 여는 것이 안전하다. 사진 인식 `/detect`는 백엔드가 내부 호출하므로 브라우저 경로로 열지 않는다.

아래 behavior를 각각 만든다.

| Path pattern | Origin | Function association |
|---|---|---|
| `/ai/health` | `ai-eb` | Viewer request: `petjari-ai-prefix-rewrite` |
| `/ai/crawl-news` | `ai-eb` | Viewer request: `petjari-ai-prefix-rewrite` |
| `/ai/news-price-signal` | `ai-eb` | Viewer request: `petjari-ai-prefix-rewrite` |

각 behavior 공통 설정:

| 항목 | 값 |
|---|---|
| Viewer protocol policy | `Redirect HTTP to HTTPS` |
| Allowed HTTP methods | `GET, HEAD, OPTIONS, PUT, POST, PATCH, DELETE` |
| Cache policy | `CachingDisabled` |
| Origin request policy | 처음은 `AllViewer` 또는 JSON 요청 전달 가능한 정책 |
| Compress objects automatically | Yes |

동작 흐름:

```text
브라우저 요청: /ai/news-price-signal
CloudFront behavior: /ai/news-price-signal -> ai-eb
CloudFront Function: /ai/news-price-signal -> /news-price-signal
AI 서버 수신: /news-price-signal
```

이 설정이 없으면 뉴스 AI 요청이 S3로 가서 403/404가 나거나, AI 서버가 `/ai/news-price-signal`이라는 존재하지 않는 경로를 받아 404를 반환한다.

## 19. Vue Router 새로고침 처리

펫자리 프론트는 Vue Router `createWebHistory()`를 사용한다. 사용자가 `/map` 같은 주소로 직접 들어가면 S3에는 `/map` 파일이 없기 때문에 403/404가 날 수 있다.

이를 해결하려면 CloudFront Function으로 프론트 경로를 `/index.html`로 rewrite한다.

### 19.1 CloudFront Function 생성

1. CloudFront 콘솔
2. 왼쪽 메뉴 `Functions`
3. `Create function`
4. 이름: `petjari-spa-rewrite`
5. Runtime은 기본값 사용

함수 코드:

```javascript
function handler(event) {
  var request = event.request;
  var uri = request.uri;

  if (uri.startsWith('/petjari/') || uri.startsWith('/ai/')) {
    return request;
  }

  if (uri.includes('.')) {
    return request;
  }

  request.uri = '/index.html';
  return request;
}
```

설명:

- `/petjari/`로 시작하면 백엔드 API이므로 건드리지 않는다.
- `/ai/`로 시작하면 AI 서버 요청이므로 건드리지 않는다.
- `.js`, `.css`, `.png` 같은 파일 요청은 그대로 둔다.
- `/map`, `/login`, `/admin/users` 같은 SPA 경로는 `/index.html`로 바꾼다.

### 19.2 Function publish

1. 코드 저장
2. `Test`로 간단히 확인
3. `Publish` 클릭

테스트 예시:

| 입력 URI | 결과 |
|---|---|
| `/map` | `/index.html` |
| `/assets/app.js` | `/assets/app.js` |
| `/petjari/api/regions` | `/petjari/api/regions` |
| `/ai/news-price-signal` | `/ai/news-price-signal` |

### 19.3 Default behavior에 연결

1. CloudFront distribution으로 이동
2. `Behaviors` 탭
3. Default behavior 선택
4. `Edit`
5. `Function associations`
6. Viewer request에 `petjari-spa-rewrite` 연결
7. 저장

`/petjari/*` behavior와 `/ai/...` behavior에는 이 함수를 연결하지 않는다. AI behavior에는 앞에서 만든 `petjari-ai-prefix-rewrite`만 연결한다.

## 20. CloudFront 배포 대기

CloudFront 설정을 바꾸면 바로 반영되지 않는다.

상태가 아래처럼 바뀔 때까지 기다린다.

```text
Status: Deploying -> Enabled
Last modified: 배포 완료
```

몇 분 걸릴 수 있다.

CloudFront 기본 주소를 확인한다.

```text
https://dxxxxxxxxxxxxx.cloudfront.net
```

## 21. CloudFront 주소로 검증

아래 순서로 확인한다.

프론트:

```text
https://<CLOUDFRONT_DOMAIN>/
```

직접 라우팅:

```text
https://<CLOUDFRONT_DOMAIN>/map
https://<CLOUDFRONT_DOMAIN>/login
```

백엔드 API:

```text
https://<CLOUDFRONT_DOMAIN>/petjari/api/regions
```

PowerShell:

```powershell
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/petjari/api/regions"
```

AI 서버:

```text
https://<CLOUDFRONT_DOMAIN>/ai/health
```

PowerShell:

```powershell
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/ai/health"
```

정상이라면 `status`, `modelsLoaded`, `distortionReady`, `newsSignalLoaded`, `newsCrawlerLoaded`가 포함된 JSON이 온다.

뉴스 AI 기능:

```powershell
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/ai/crawl-news" `
  -Method POST `
  -ContentType "application/json" `
  -Body "{`"region`":{`"sido`":`"서울특별시`",`"sigungu`":`"강남구`",`"dong`":`"역삼동`"},`"keywords`":[`"부동산`",`"개발`"],`"maxArticles`":3,`"daysBack`":7}"
```

여기서 404가 나오면 `/ai/...` behavior 또는 `petjari-ai-prefix-rewrite` Function 연결을 확인한다.

로그인/JWT 인증:

- 회원가입
- 로그인
- 새로고침 후 로그인 유지
- 관심 지역 저장
- 매물 조회
- 후기 등록
- 로그인 JWT를 STOMP `CONNECT`의 Bearer header로 전송했을 때만 WebSocket 연결되는지 확인
- 본인 알림과 참여 중인 채팅방 topic만 구독되고 다른 사용자·방 또는 임의 topic은 거부되는지 확인
- CloudFront Origin이 `PETJARI_CORS_ALLOWED_ORIGINS`에 포함되는지 확인

Kakao 지도:

- Kakao Developers에서 Web 플랫폼 도메인에 CloudFront 주소를 등록해야 한다.
- 예: `https://dxxxxxxxxxxxxx.cloudfront.net`

## 22. 프론트 재배포

프론트 코드를 수정한 뒤 다시 배포하는 절차:

```powershell
cd frontend
$env:VITE_KAKAO_MAP_APP_KEY="<KAKAO_JAVASCRIPT_KEY>"
npm run build
aws s3 sync dist s3://<FRONTEND_BUCKET_NAME> --delete
aws cloudfront create-invalidation --distribution-id <DISTRIBUTION_ID> --paths "/*"
```

리포 루트에서 실행한다면:

```powershell
cd frontend
npm run build
cd ..
aws s3 sync frontend/dist s3://<FRONTEND_BUCKET_NAME> --delete
aws cloudfront create-invalidation --distribution-id <DISTRIBUTION_ID> --paths "/*"
```

CloudFront는 정적 파일을 캐시하므로 invalidation을 해야 최신 파일이 보인다.

## 23. 백엔드와 AI 서버 재배포

### 23.1 백엔드 재배포

백엔드 코드를 수정한 뒤 다시 배포하는 절차:

```powershell
cd backend
mvn clean package
Remove-Item -Recurse -Force deploy -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force deploy
Copy-Item target/petjari.jar deploy/application.jar
Set-Content deploy/Procfile "web: java -jar application.jar"
Compress-Archive -Path deploy/* -DestinationPath petjari-eb.zip -Force
```

그 다음:

1. Elastic Beanstalk 콘솔
2. `petjari-backend-prod` 환경 선택
3. `Upload and deploy`
4. `petjari-eb.zip` 업로드
5. 배포 완료까지 대기
6. `/petjari/api/regions` 확인

환경 변수는 한 번 설정하면 보통 재배포마다 다시 넣지 않는다.

### 23.2 AI 서버 재배포

AI 서버 코드를 수정하거나 모델 파일을 바꿨다면 Docker 배포 zip을 다시 만든다.

```powershell
cd ai-service

$ErrorActionPreference = "Stop"
$root = (Get-Location).Path
$out = Join-Path $root "petjari-ai-eb.zip"
$items = @("Dockerfile", "requirements.txt", "app", "models", "distortion_detector")

Remove-Item -LiteralPath $out -Force -ErrorAction SilentlyContinue
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$fs = [System.IO.File]::Open($out, [System.IO.FileMode]::CreateNew)
$zip = New-Object System.IO.Compression.ZipArchive($fs, [System.IO.Compression.ZipArchiveMode]::Create)
try {
  foreach ($item in $items) {
    $path = Join-Path $root $item

    if (Test-Path -LiteralPath $path -PathType Leaf) {
      [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $zip,
        $path,
        $item,
        [System.IO.Compression.CompressionLevel]::Optimal
      ) | Out-Null
      continue
    }

    Get-ChildItem -LiteralPath $path -Recurse -File |
      Where-Object {
        $_.FullName -notmatch "\\__pycache__\\" -and $_.Extension -ne ".pyc"
      } |
      ForEach-Object {
        $relative = $_.FullName.Substring($root.Length + 1).Replace("\", "/")
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
          $zip,
          $_.FullName,
          $relative,
          [System.IO.Compression.CompressionLevel]::Optimal
        ) | Out-Null
      }
  }
} finally {
  $zip.Dispose()
  $fs.Dispose()
}
```

그 다음:

1. Elastic Beanstalk 콘솔
2. `petjari-ai-prod` 환경 선택
3. `Upload and deploy`
4. `petjari-ai-eb.zip` 업로드
5. 배포 완료까지 대기
6. `/health` 확인
7. CloudFront `/ai/health` 확인

환경 변수는 모델 경로나 backend 종류를 바꿀 때만 다시 수정한다.

## 24. 커스텀 도메인 붙이기

처음에는 CloudFront 기본 주소로 검증하고, 그 다음 도메인을 붙인다.

예시:

```text
https://petjari.example.com
```

### 24.1 ACM 인증서 발급

CloudFront에 붙일 인증서는 `us-east-1` 리전에서 발급해야 한다.

1. AWS 콘솔 오른쪽 위 리전을 `US East (N. Virginia) us-east-1`로 변경
2. 검색창에 `Certificate Manager` 입력
3. `Request certificate`
4. `Request a public certificate`
5. 도메인 입력

예:

```text
petjari.example.com
```

검증 방식:

```text
DNS validation
```

Route 53을 쓰면 ACM이 DNS 레코드 생성을 도와준다. 외부 DNS를 쓰면 ACM이 보여주는 CNAME 레코드를 직접 등록한다.

상태가 `Issued`가 될 때까지 기다린다.

### 24.2 CloudFront에 도메인 연결

1. CloudFront distribution 클릭
2. `Settings` 또는 `General` 편집
3. Alternate domain names(CNAMEs)에 도메인 추가

```text
petjari.example.com
```

4. Custom SSL certificate에서 ACM 인증서 선택
5. 저장

### 24.3 DNS 연결

Route 53을 쓰는 경우:

1. Route 53
2. Hosted zones
3. 내 도메인 선택
4. `Create record`
5. Record name: `petjari`
6. Record type: `A`
7. Alias: Yes
8. Alias target: CloudFront distribution 선택
9. 저장

외부 DNS를 쓰는 경우:

```text
petjari.example.com CNAME dxxxxxxxxxxxxx.cloudfront.net
```

단, apex/root 도메인(`example.com`)은 DNS 제공자에 따라 CNAME이 안 될 수 있다. 그때는 Route 53 Alias를 쓰는 것이 편하다.

### 24.4 Kakao 도메인 갱신

Kakao Developers에서 Web 플랫폼 도메인에 최종 주소를 추가한다.

```text
https://petjari.example.com
```

CloudFront 기본 주소를 지우지는 않아도 되지만, 운영에서는 실제 도메인만 남기는 것이 깔끔하다.

## 25. 보안 정리

배포 후 반드시 확인한다.

RDS:

- RDS inbound에 `0.0.0.0/0:3306`이 없어야 한다.
- 가능하면 source를 Elastic Beanstalk security group으로 제한한다.
- 로컬 접속용 `My IP` 규칙은 필요할 때만 켠다.

S3:

- `Block all public access`를 유지한다.
- CloudFront OAC로만 접근하게 한다.

Elastic Beanstalk:

- DB 비밀번호를 코드나 문서에 적지 않는다.
- `backend/.env`를 업로드하지 않는다.
- `frontend/.env.local`을 업로드하지 않는다. 프론트 `VITE_` 값은 빌드 시점에만 주입한다.
- 환경 변수 또는 Secrets Manager/Parameter Store로 관리한다.
- AI 서버 환경에도 `.env`를 그대로 업로드하지 않는다.
- 모델 파일은 비밀키는 아니지만 용량이 크고 배포 산출물이므로 Git에 커밋하지 않는다.
- AI 서버의 `/detect`와 `/distortion/detect`는 백엔드가 호출하는 경로다. CloudFront에 `/ai/*` 전체 behavior를 만들면 이 경로도 브라우저에 노출될 수 있으므로, 처음에는 `/ai/health`, `/ai/crawl-news`, `/ai/news-price-signal`만 연다.

CloudFront:

- Viewer protocol policy는 `Redirect HTTP to HTTPS`로 둔다.
- API behavior(`/petjari/*`)와 AI behavior(`/ai/...`)는 캐시하지 않는다.
- `/ai/...` behavior에는 `petjari-ai-prefix-rewrite` Function만 연결한다.
- Default behavior에 붙인 SPA rewrite Function이 `/petjari/`, `/ai/` 요청을 건드리지 않는지 확인한다.

## 26. 비용 정리

아래 리소스는 비용이 계속 발생할 수 있다.

- RDS 인스턴스
- Elastic Beanstalk가 만든 백엔드 EC2
- Elastic Beanstalk가 만든 AI 서버 EC2
- Elastic Beanstalk가 만든 Load Balancer
- CloudFront 트래픽
- S3 저장 용량과 요청
- Route 53 hosted zone

학습 후 안 쓸 때는 삭제한다.

삭제 순서:

1. CloudFront distribution 비활성화 후 삭제
2. S3 버킷 비우고 삭제
3. Elastic Beanstalk 백엔드 environment 종료
4. Elastic Beanstalk AI 서버 environment 종료
5. Elastic Beanstalk application 삭제
6. RDS snapshot 필요 여부 결정 후 DB 삭제
7. Route 53 record 또는 hosted zone 정리
8. ACM 인증서 삭제

## 27. 자주 나는 오류

| 증상 | 원인 | 해결 |
|---|---|---|
| `/petjari/api/...`가 403/404 | CloudFront `/petjari/*` behavior가 없음 | `/petjari/*` behavior를 backend origin으로 추가 |
| `/ai/health`가 403/404 | CloudFront AI behavior가 없거나 origin이 S3로 감 | `/ai/health` behavior를 `ai-eb` origin으로 추가 |
| `/ai/news-price-signal`이 404 | `/ai` prefix가 AI 서버로 그대로 전달됨 | `petjari-ai-prefix-rewrite` Function을 AI behavior의 viewer request에 연결 |
| AI Elastic Beanstalk 502 | Docker 컨테이너가 안 뜸 | `Dockerfile`, `EXPOSE 8001`, `/health`, EB logs 확인 |
| AI 서버 로그에 `ModuleNotFoundError: distortion_detector` | Docker 이미지에 `distortion_detector/`가 복사되지 않음 | Dockerfile에 `COPY distortion_detector ./distortion_detector` 추가 후 재배포 |
| `modelsLoaded=false` | `models/best.pt` 누락 또는 경로 오류 | `YOLO_MODEL=models/best.pt`, 모델 파일 포함 여부 확인 |
| `distortionReady=false` | 왜곡 탐지 checkpoint 누락 | `distortion_detector/checkpoints/distortion.pt`, `meta.json` 포함 여부 확인 |
| 매물 사진 옵션 자동 체크 실패 | 백엔드가 AI 서버 주소를 모름 | 백엔드 EB 환경 변수 `PETJARI_AI_SERVICE_BASE_URL` 확인 |
| `/map` 새로고침 403/404 | Vue Router 경로를 S3가 파일로 찾음 | CloudFront Function으로 `/index.html` rewrite |
| Elastic Beanstalk 502 | 앱이 5000 포트에서 안 뜸 | `SERVER_PORT=5000`, `Procfile` 확인 |
| DB 연결 실패 | RDS SG, endpoint, 계정 오류 | RDS inbound source를 EB SG로 열고 환경 변수 확인 |
| 지도 안 나옴 | Kakao JS 키 또는 도메인 누락 | `VITE_KAKAO_MAP_APP_KEY`, Kakao Web 플랫폼 도메인 확인 |
| 로그인 유지 안 됨 | CloudFront가 쿠키를 백엔드로 전달하지 않음 | `/petjari/*` behavior에서 cookies forwarding 확인 |
| 프론트 수정이 반영 안 됨 | CloudFront 캐시 | invalidation 실행 |
| S3 파일 직접 접근 안 됨 | 정상일 수 있음 | OAC를 쓰면 S3 직접 접근은 막히고 CloudFront로만 접근 |

## 28. 최종 체크리스트

배포 완료 조건:

- `https://<도메인>/` 접속 가능
- `https://<도메인>/map` 직접 접속 가능
- `https://<도메인>/login` 직접 접속 가능
- `https://<도메인>/petjari/api/regions` JSON 응답
- `https://<도메인>/ai/health` JSON 응답
- `https://<도메인>/ai/crawl-news` POST 응답
- `https://<도메인>/ai/news-price-signal` POST 응답
- 백엔드 환경 변수 `PETJARI_AI_SERVICE_BASE_URL`이 AI 서버 Elastic Beanstalk 주소를 가리킴
- 회원가입 가능
- 로그인 가능
- 새로고침 후 로그인 유지
- 매물 지도 화면 로딩
- 관심 지역 저장 가능
- 매물 등록에서 사진 업로드 시 옵션 자동 체크 또는 실패 시 수동 선택 fallback 확인
- RDS Security Group에 `0.0.0.0/0:3306` 없음
- S3 public access 차단 유지
- CloudFront `/petjari/*` 캐시 비활성화
- CloudFront `/ai/...` 캐시 비활성화

## 29. 운영 방식

실무에서는 보통 아래 흐름으로 배포한다.

```text
GitLab MR
  -> CI 테스트
  -> 백엔드 jar 빌드
  -> Elastic Beanstalk 배포
  -> AI 서버 Docker zip 빌드
  -> AI Elastic Beanstalk 배포
  -> 프론트 dist 빌드
  -> S3 sync
  -> CloudFront invalidation
```

지금 문서는 콘솔 수동 배포 기준이다. 팀 배포가 반복되면 GitLab CI로 자동화한다.

## 30. 참고 문서

- [AWS RDS DB instance 생성](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_CreateDBInstance.html)
- [RDS MySQL connection security](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/securing-mysql-connections.html)
- [Elastic Beanstalk Java SE platform](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/java-se-platform.html)
- [Elastic Beanstalk Docker deployments](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/create_deploy_docker.html)
- [Elastic Beanstalk Dockerfile 배포 준비](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/single-container-docker-configuration.html)
- [Elastic Beanstalk environment properties](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/environments-cfg-softwaresettings.html)
- [CloudFront origin settings](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/DownloadDistValuesOrigin.html)
- [CloudFront cache behavior settings](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/DownloadDistValuesCacheBehavior.html)
- [CloudFront Functions tutorial](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/functions-tutorial.html)
- [CloudFront S3 Origin Access Control](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html)
- [CloudFront certificate requirements](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/cnames-and-https-requirements.html)
- [Amplify Hosting Vue 지원](https://docs.aws.amazon.com/amplify/latest/userguide/welcome.html)
