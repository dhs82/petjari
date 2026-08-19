# CMD/PowerShell 실행 방법

이 문서는 IntelliJ 없이 터미널에서 펫자리를 실행하는 절차를 정리한다. 처음 세팅은 [`onboarding.md`](onboarding.md)를 먼저 따른다.

## 실행 구조

| 모듈 | 포트 | 설명 |
|---|---|---|
| backend | 8080 | Spring Boot REST API, context path `/petjari` |
| frontend | 5173 | Vue 3 + Vite SPA |
| ai-service | 8001 | FastAPI AI 추론 서비스(선택) |

브라우저 접속 주소:

```text
http://localhost:5173
```

## 1. 실행 전 확인

```powershell
java -version
mvn -version
node -v
npm -v
python --version
```

필수 버전은 JDK 21, Node.js 20+, MySQL 8.0.16+다. Python은 ai-service를 실행할 때만 필요하다.

## 2. DB 준비

MySQL에 빈 `petjari` DB와 로컬 전용 계정을 만든다. placeholder를 실제 로컬 값으로 바꾼다.

```sql
CREATE DATABASE petjari CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER '<local_app_user>'@'localhost' IDENTIFIED BY '<strong_local_password>';
GRANT ALL PRIVILEGES ON petjari.* TO '<local_app_user>'@'localhost';
FLUSH PRIVILEGES;
```

백엔드를 처음 켜면 Flyway가 `backend/src/main/resources/db/migration/V*.sql`을 순서대로 적용한다. `docs/database/*.sql`을 먼저 수동 적용하지 않는다.

## 3. 환경변수 준비

```powershell
Copy-Item backend\.env.example backend\.env
Copy-Item frontend\.env.example frontend\.env
```

지도, 공공데이터, S3, ai-service, OpenAI 챗 키는 필요 기능에 따라 채운다. 전체 키 목록은 [`../architecture/environment-keys.md`](../architecture/environment-keys.md)를 본다.

## 4. 백엔드 실행

```powershell
cd backend
mvn spring-boot:run
```

정상 실행 주소:

```text
http://localhost:8080/petjari
```

확인:

```powershell
Invoke-WebRequest -UseBasicParsing "http://localhost:8080/petjari/api/health"
Invoke-WebRequest -UseBasicParsing "http://localhost:8080/petjari/api/regions?level=sido"
```

## 5. 프론트엔드 실행

다른 터미널에서 실행한다.

```powershell
cd frontend
npm install
npm run dev
```

정상 실행 주소:

```text
http://localhost:5173
```

## 6. ai-service 실행(선택)

옵션 AI 인식, 사진 왜곡 감지, 뉴스 가격 방향성 분석을 확인하려면 별도 터미널에서 실행한다.

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\activate
pip install -r requirements.txt
Copy-Item .env.example .env
uvicorn app.main:app --env-file .env --host 0.0.0.0 --port 8001
```

설정 모듈은 `.env`를 자체 로드하지 않으므로 파일 값을 적용하려면 `--env-file .env`가 필요하다. `ai-service/models/best.pt`가 있으면 옵션 인식이 동작한다. 모델이 없거나 서비스가 꺼져 있어도 백엔드 매물 등록은 수동 입력으로 진행된다.

## 7. 한 번에 실행하기

PowerShell에서 백엔드와 프론트엔드를 새 프로세스로 실행한다.

```powershell
Start-Process -FilePath "mvn.cmd" `
  -ArgumentList "spring-boot:run" `
  -WorkingDirectory "$PWD\backend"

Start-Process -FilePath "npm.cmd" `
  -ArgumentList "run dev" `
  -WorkingDirectory "$PWD\frontend"
```

## 8. 종료

```powershell
Get-NetTCPConnection -LocalPort 8080,5173,8001 -State Listen |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

## 9. 자주 보는 문제

| 증상 | 원인·해결 |
|---|---|
| 백엔드 부팅 실패 | JDK 21, MySQL 실행 여부, `petjari` DB와 계정 권한 확인 |
| Flyway 테이블 충돌 | `docs/database/*.sql`을 먼저 넣었을 가능성. 실제 데이터가 없다면 `reset-petjari.sql`로 비우고 재부팅 |
| 지도 안 뜸 | `frontend/.env`의 `VITE_KAKAO_MAP_APP_KEY`와 Kakao Web 도메인 등록 확인 |
| 데이터가 비어 있음 | Flyway는 테이블만 만든다. 덤프 import 또는 배치 적재 필요 |
| 이미지 업로드 실패 | S3 키와 버킷 설정 확인. 옵션 인식은 S3와 별개 |
| ai-service 포트 바인딩 실패 | Windows 예약 포트 범위 확인 후 다른 포트를 쓰고 `PETJARI_AI_SERVICE_BASE_URL` 수정 |
