# 펫자리 로컬 온보딩

> 빈 MySQL schema에서 Backend, Frontend와 선택적 AI service를 실행하는 절차다. 비밀 값과 실데이터는 저장소에 넣지 않는다.

## 1. 프로젝트 이해

펫자리는 반려동물 보호자가 대표 펫 프로필과 주거 요구를 저장하고, 매물의 반려동물 정책과 7개 펫 적합도를 비교하는 서비스다. 집주인 매물 등록, 중개사 정책 확인 제안, 채팅·후기·신고·관리자 흐름을 연결한다.

현재 이미지 AI는 냉장고·전자레인지·TV·침대·세탁기·에어컨 6종 옵션과 이미지 왜곡만 검사한다. 펫 시설을 판별하지 않는다.

## 2. 준비

| 도구 | 요구 버전/용도 |
|---|---|
| JDK | 21 |
| Maven | 3.6+ 또는 프로젝트 wrapper가 있으면 wrapper |
| Node.js | 20.19+ 또는 22.12+와 npm |
| MySQL | 8.0.16+ |
| Python | 3.10+, AI service를 실행할 때 |

선택 연동에는 Kakao, 공공 API, S3, OpenAI 키가 필요하다. 키가 없을 때의 기능 경계는 [`../architecture/environment-keys.md`](../architecture/environment-keys.md)를 확인한다.

## 3. 저장소와 환경 파일

```powershell
git clone <repository-url> petjari
cd petjari
Copy-Item backend/.env.example backend/.env
Copy-Item frontend/.env.example frontend/.env
Copy-Item ai-service/.env.example ai-service/.env
```

각 `.env`는 커밋하지 않는다.
`backend/.env`의 `PETJARI_JWT_SECRET` placeholder는 24자 이상의 예측하기 어려운 로컬 전용 값으로 바꾼다. 코드에는 JWT secret 기본값이 없다.

## 4. MySQL

관리 권한 계정으로 접속해 UTF-8 schema와 로컬 전용 애플리케이션 계정을 만든다. 아래 placeholder를 실제 로컬 값으로 바꾼다.

```sql
CREATE DATABASE petjari CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER '<local_app_user>'@'localhost' IDENTIFIED BY '<strong_local_password>';
GRANT ALL PRIVILEGES ON petjari.* TO '<local_app_user>'@'localhost';
FLUSH PRIVILEGES;
```

`backend/.env`의 `PETJARI_BATCH_DB_URL`, `PETJARI_BATCH_DB_USERNAME`, `PETJARI_BATCH_DB_PASSWORD`를 같은 값으로 설정한다. 테이블 SQL을 먼저 수동 실행하지 않는다. Backend 시작 시 Flyway가 `V*.sql`을 순서대로 적용한다.

## 5. Backend

```powershell
cd backend
mvn spring-boot:run
```

기본 주소:

- application: `http://localhost:8080/petjari`
- REST API: `http://localhost:8080/petjari/api`
- WebSocket: `ws://localhost:8080/petjari/ws`

WebSocket 연결은 STOMP `CONNECT` native header에 `Authorization: Bearer <JWT>`가 필요하다. 로그인 사용자는 본인 `/topic/notify.{userId}`와 자신이 참여한 `/topic/chat.{roomId}`만 구독할 수 있다. handshake Origin은 `PETJARI_CORS_ALLOWED_ORIGINS`에 포함되어야 한다.

첫 실행에서는 Flyway 성공 로그와 application context 시작을 확인한다. 실패하면 migration 파일을 임의 수정하거나 `flyway repair`부터 실행하지 말고 오류가 난 버전과 빈 DB 여부를 확인한다.

## 6. Frontend

새 터미널에서 실행한다.

```powershell
cd frontend
npm install
npm run dev
```

기본 주소는 `http://localhost:5173`이다. 지도는 `VITE_KAKAO_MAP_APP_KEY`와 Kakao Web 플랫폼의 localhost 도메인 등록이 필요하다. 지도 키가 없어도 가능한 화면과 불가능한 화면을 구분해 확인한다.

## 7. AI service

AI 기능을 확인할 때만 실행한다.

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --env-file .env --host 0.0.0.0 --port 8001
```

AI 설정 모듈은 `.env`를 자체 로드하지 않으므로 로컬 파일 값을 적용하려면 `--env-file .env`가 필요하다. 선택적 `models/best.pt`는 git에 포함하지 않는다. 모델이 없거나 AI service가 꺼져 있으면 매물 일반 옵션과 펫 정책을 수동 입력한다.

## 8. 외부·demo 데이터

Flyway는 구조만 만든다. 실거래가·건축물·시설 대량 데이터는 저장소에 포함하지 않으며 다음 중 하나로 준비한다.

1. 출처·기준일·schema 버전이 확인된 data-only dump import
2. [`external-data-batch.md`](external-data-batch.md)의 배치 실행
3. `demo` Spring profile의 가상 시연 데이터

기존 사람 대상 병원과 장애인 편의시설 데이터는 동물병원·펫 서비스 데이터가 아니다. `VETERINARY`, `WALKING_PARK`, `PET_SERVICE`로 검증된 시설이 없으면 펫 적합도의 해당 카테고리는 데이터 부족으로 다룬다.

data-only dump 예시:

```powershell
mysql --user=<local_app_user> --password --default-character-set=utf8mb4 petjari `
  < <verified-data-only-dump.sql>
```

`<verified-data-only-dump.sql>`은 저장소가 제공하는 파일명이 아니라 운영자가 출처·기준일·schema 호환성을 확인한 로컬 파일 placeholder다. dump의 출처와 내용이 불명확하면 import하지 않는다.

## 9. 첫 확인 흐름

1. 공개 가입으로 `USER` 회원을 만들고 대표 펫 프로필을 저장한다. 공개 가입 요청으로 `AGENT`를 만들 수 없다.
2. 펫 적합도 가중치를 수정하고 다시 조회한다.
3. 지도·목록에서 매물 정책의 허용/불가/미확인을 구분한다.
4. 집주인으로 매물과 `petPolicy`를 등록한다.
5. 별도 테스트 회원은 관리자 UI/API로 `AGENT` 역할을 부여한다. 구조화된 중개사 프로필 작성·`verified` 심사 흐름은 현재 없으므로 이를 검증 완료로 간주하지 않는다.
6. `AGENT` 계정으로 정책 현장 확인 상태를 포함한 제안을 보낸다.
7. 집주인이 제안을 비교·선택한다. 채팅은 제안에서 자동 생성되지 않으므로 매물 buyer·seller 채팅을 별도로 연다.
8. 거래 후 `petLivingRating` 후기와 `WRONG_PET_POLICY` 신고 흐름을 확인한다.

테스트 계정 권한은 공식 seed 또는 관리자 UI/API로 준비한다. 운영·공유 DB에서 직접 SQL로 임의 승격하지 않는다.

## 10. 자동 검증

```powershell
cd backend
mvn spotless:check
mvn test
mvn package
```

```powershell
cd frontend
npm test -- --run
npm run lint
npm run build
```

```powershell
cd ai-service
python -m compileall app tests
python -m unittest discover -s tests -v
```

외부 키가 없어서 실행하지 못한 연동은 실패를 숨기지 말고 미검증으로 기록한다.

## 11. 자주 발생하는 문제

| 증상 | 확인 |
|---|---|
| Backend DB 연결 실패 | MySQL 실행, `petjari` schema, `PETJARI_BATCH_DB_*` 값 |
| Flyway 테이블 중복 | snapshot SQL을 먼저 적용했는지. 데이터가 있으면 삭제하지 말고 상태부터 보존 |
| 지도 미표시 | Kakao JavaScript 키와 `http://localhost:5173` Web 도메인 |
| 시설 점수가 모두 0 | 실제 펫 분류 시설 데이터 유무, 좌표, 배치 상태. 일반 병원으로 대신하지 않음 |
| 이미지 분석 실패 | AI service, `PETJARI_AI_SERVICE_*`, 선택 모델. 수동 입력 fallback 확인 |
| 프론트 API 404 | API base `/petjari/api`와 Vite proxy |
| WebSocket 연결 실패 | `/petjari/ws`, `PETJARI_CORS_ALLOWED_ORIGINS`, STOMP `CONNECT`의 Bearer JWT |
| WebSocket topic 구독 거부 | 알림 topic의 사용자 ID가 본인인지, 채팅방 참여자인지, destination이 허용 형식인지 확인 |
| commit 전 검사 실패 | Backend Spotless 또는 Frontend lint/format 오류를 먼저 해결 |

## 12. 다음 문서

- [핵심 기능](../product/core-features.md)
- [구현 경계](../requirements/software-specification.md)
- [환경 변수](../architecture/environment-keys.md)
- [DB 관계](../architecture/erd-mysql.md)
- [명령줄 명령](command-line.md)
