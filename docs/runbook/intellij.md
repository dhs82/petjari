# IntelliJ Run Configuration 설정

펫자리 프로젝트를 IntelliJ IDEA에서 백엔드와 프론트엔드를 함께 실행하는 방법이다. 처음 세팅은 [`onboarding.md`](onboarding.md)를 먼저 따른다.

## 실행 구조

| 모듈 | IntelliJ 설정 | 포트 |
|---|---|---|
| backend | Maven 또는 Spring Boot run | 8080 |
| frontend | npm run dev | 5173 |
| ai-service | 별도 터미널 또는 Python configuration | 8001 |

프론트엔드는 Vite proxy로 `/petjari` 요청을 백엔드 `http://localhost:8080`으로 전달한다.

## 사전 확인

```powershell
java -version
mvn -version
node -v
npm -v
```

JDK는 21을 사용한다.

## 1. 프로젝트 열기

IntelliJ에서 `Open`으로 클론한 리포 루트를 연다.

자동 인식이 안 되면:

- `backend/pom.xml` 우클릭 → `Add as Maven Project`
- `frontend/package.json` 확인

## 2. 백엔드 Run Configuration

`Run -> Edit Configurations... -> + -> Maven`

| 항목 | 값 |
|---|---|
| Name | `Backend - Spring Boot` |
| Working directory | `<repo>\backend` |
| Run | `spring-boot:run` |
| JRE | Java 21 |

대안: `backend/src/main/java/org/example/petjari/PetjariApplication.java`의 `main()` 옆 실행 버튼을 사용한다.

백엔드 주소:

```text
http://localhost:8080/petjari
```

## 3. 프론트엔드 Run Configuration

`Run -> Edit Configurations... -> + -> npm`

| 항목 | 값 |
|---|---|
| Name | `Frontend - Vite` |
| package.json | `<repo>\frontend\package.json` |
| Command | `run` |
| Scripts | `dev` |
| Node interpreter | 설치된 Node.js |
| Package manager | npm |

최초 한 번:

```powershell
cd frontend
npm install
```

프론트 주소:

```text
http://localhost:5173
```

## 4. Compound 실행

`Run -> Edit Configurations... -> + -> Compound`

| 항목 | 값 |
|---|---|
| Name | `Petjari - Full Stack` |
| Run configurations | `Backend - Spring Boot`, `Frontend - Vite` |

상단 실행 선택 박스에서 `Petjari - Full Stack`을 선택하고 실행한다.

## 5. DB 설정

MySQL에 빈 `petjari` DB와 로컬 전용 앱 계정이 있어야 한다. 백엔드를 켜면 Flyway가 `backend/src/main/resources/db/migration/V*.sql`을 순서대로 적용한다.

```sql
CREATE DATABASE petjari CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER '<local_app_user>'@'localhost' IDENTIFIED BY '<strong_local_password>';
GRANT ALL PRIVILEGES ON petjari.* TO '<local_app_user>'@'localhost';
FLUSH PRIVILEGES;
```

환경이 다르면 `backend/.env`의 `PETJARI_BATCH_DB_URL`, `PETJARI_BATCH_DB_USERNAME`, `PETJARI_BATCH_DB_PASSWORD`를 수정한다.

## 6. 환경변수

```powershell
Copy-Item backend\.env.example backend\.env
Copy-Item frontend\.env.example frontend\.env
```

지도 확인에는 `frontend/.env`의 `VITE_KAKAO_MAP_APP_KEY`가 필요하다. 이미지 업로드, 공공데이터, AI 챗, ai-service는 필요한 기능에 따라 키를 채운다.

## 7. 로컬 로그인 계정

회원가입으로 테스트 계정을 만들거나 `demo` profile의 가상 데이터를 사용한다. demo 계정·정책을 운영 환경에 복제하지 않는다. [`../database/demo-data.md`](../database/demo-data.md)를 참고한다.

## 8. 트러블슈팅

| 증상 | 원인 / 해결 |
|---|---|
| 백엔드 8080 포트 충돌 | 다른 프로세스 종료 또는 포트 변경 |
| 프론트 5173 포트 충돌 | Vite가 5174 등으로 이동할 수 있으니 콘솔 확인 |
| `/petjari/api/...` 404 | 백엔드가 안 떴거나 Vite proxy가 다른 포트를 보고 있음 |
| Flyway 충돌 | `petjari` DB에 수동 SQL을 먼저 넣었을 수 있음. 실제 데이터 없으면 초기화 후 재부팅 |
| 지도 안 뜸 | Kakao JavaScript 키와 Web 도메인 등록 확인 |
| 한글 깨짐 | IntelliJ VM 옵션에 `-Dfile.encoding=UTF-8` 추가 |
| 백엔드 빌드 시 Spotless 실패 | `cd backend && mvn spotless:apply` |
| 프론트 빌드 시 ESLint 실패 | `cd frontend && npm run lint:fix` |
