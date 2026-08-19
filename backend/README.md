# PETJARI Backend — Spring Boot REST API

PETJARI 백엔드는 반려동물과 함께 살 집을 찾는 사용자를 위한 Spring Boot 3.4 REST API입니다. 부동산 가격·위치·이미지 흐름은 유지하면서, 매물의 반려동물 허용 정책과 주변 반려생활 인프라를 일관된 계약으로 제공합니다.

전체 문서는 [`../docs/`](../docs/)를, 실행 절차는 [`../docs/runbook/onboarding.md`](../docs/runbook/onboarding.md)를 기준으로 합니다.

## 현재 역할

| 영역 | 내용 |
|---|---|
| 인증·회원 | JWT Bearer 인증, Kakao OAuth, 공개 USER 가입과 관리자 역할 변경 기반 USER/AGENT/ADMIN 권한, 내 반려동물 프로필 |
| 매물 | 매물 CRUD, 이미지·옵션·가격·위치, 반려동물 허용 정책, 최근 본 매물 |
| 펫 적합도 | 7개 범주 점수, 사용자별 가중치, 펫 적합 조건 검색, 정책 호환성 |
| 지도·데이터 | 지역·실거래가, 동물병원, 산책 공간, 펫서비스, 생활편의·대중교통 |
| 추천·분석 | 반려동물 프로필과 매물 정책 호환성 기반 추천, 가격 예측, 주거 뉴스 RSS |
| 거래·운영 | 중개사 제안, 채팅, 반려생활 후기, 신고, 알림, 공지, 관리자 통계 |
| AI 연동 | 기존 가전·가구 탐지와 사진 왜곡 판정 유지, 반려생활 주변시설 챗 |
| 배치 | 실거래가·건축물·일반 지역정보 적재, 좌표 보강, Spring Batch 메타 관리 |

## 기술 스택

Java 21, Spring Boot 3.4, Spring Security, MyBatis, MySQL/Flyway, Spring Batch, WebSocket/STOMP, AWS S3, JUnit 5/H2를 사용합니다. Maven artifact와 실행 JAR 이름은 모두 `petjari`입니다.

## 주요 API

서버 context path는 `/petjari`이므로 로컬의 `/api/**` 경로 앞에는 `/petjari`가 붙습니다.

| 묶음 | 경로 |
|---|---|
| 인증·회원 | `/api/auth/**`, `/api/member/**` |
| 매물 | `/api/properties/**` |
| 펫 적합도 | `/api/properties/{id}/pet-fit-score`, `/api/properties/{id}/pet-fit-score/recalculate`, `/api/pet-fit-score/recalculate-all`, `/api/pet-fit-search` |
| 사용자 맞춤 | `/api/me/pet-fit-weights`, `/api/me/pet-profile`, `/api/me/recommendations` |
| 반려생활 지도 | `/api/veterinary-clinics`, `/api/walking-spaces`, `/api/pet-services` |
| 가격·뉴스·챗 | `/api/price-prediction`, `/api/news`, `/api/nearby-facilities/chat` |
| 관심·거래 | `/api/favorites/**`, `/api/offers/**`, `/api/chats/**` |
| 커뮤니티·운영 | `/api/reviews/**`, `/api/reports/**`, `/api/notices/**`, `/api/notifications/**`, `/api/admin/**` |
| 운영 적재 | `/api/batch/**`, `/api/ingest/**` (ADMIN 전용) |

### 인증·공개 경계

- 공개 `/api/auth/signup`은 `role=USER`만 받습니다. `AGENT`와 `ADMIN` 요청은 400이며, 중개사 권한은 기존 관리자가 회원 역할 관리 API로 승격할 때만 부여합니다.
- 가입·회원정보 변경 비밀번호는 영문과 숫자를 모두 포함한 8자 이상이어야 합니다.
- 비밀번호 로그인은 같은 식별자의 연속 실패가 5회에 도달하면 기본 5분 동안 429와 `Retry-After`를 반환합니다. 성공하면 실패 횟수를 초기화하고, 원문 식별자 대신 SHA-256 키만 최대 10,000개·기본 30분간 메모리에 보관합니다. 이 제한은 단일 인스턴스 경계이므로 다중 인스턴스 배포에서는 Redis/DB 기반 공용 저장소로 교체해야 합니다.
- `ACTIVE` 계정만 비밀번호 로그인, 기존 JWT 요청, OAuth 로그인, WebSocket CONNECT를 사용할 수 있습니다.
- 인증된 요청은 JWT principal의 정본 `users.id`만 FK에 사용하며, 누락된 사용자를 임시 비밀번호로 자동 생성하지 않습니다. 탈퇴 이메일의 자동 재가입·OAuth 복구도 허용하지 않습니다.
- 본인 탈퇴와 관리자 강제 탈퇴는 같은 트랜잭션 경계를 사용합니다. 소유 매물을 soft-delete하고 제안 수신을 중단하며, 탈퇴자와 관련된 `PENDING` 제안을 `CLOSED`로 바꿉니다. 펫 프로필·펫 적합도 가중치·관심 매물·매물 열람 이력·알림·관심 지역처럼 계정에만 귀속되는 비거래 개인화 데이터는 삭제합니다. 반면 FK와 감사 가능성을 위해 익명화된 `users.id`, soft-delete된 매물, 제안·채팅·메시지·후기·신고 이력은 보존합니다. 원문 이메일·이름·전화번호, 중개사 사업자·연락·주소 정보, 소셜 계정의 복제 이메일은 제거하고, 정규화 이메일 SHA-256과 소셜 제공자 식별자만 재가입·재연결 방지 tombstone으로 보존합니다. 닫힌 매물 또는 탈퇴 당사자가 있는 기존 채팅은 목록·조회·전송·STOMP 구독 대상에서 제외됩니다.
- 검증된 이메일/SMS 전달 채널이 아직 없으므로 `/api/auth/find-password`는 계정을 조회하거나 변경하지 않고 입력과 무관한 501 응답만 반환합니다.
- Kakao OAuth 성공 토큰과 실패 사유는 URL query가 아니라 callback fragment(`#accessToken=...`, `#error=...`)로 전달합니다.
- Kakao 이메일은 provider가 `is_email_valid=true`와 `is_email_verified=true`를 모두 보장할 때만 사용합니다. provider identity가 이미 연결된 계정만 기존 계정으로 로그인하며, 명시적 연결 절차 없이 같은 이메일의 로컬 계정에 자동 병합하지 않습니다.
- 공개 매물 상세·이미지·옵션·등록자·후기·펫 적합도 조회와 신규 채팅 개설은 `ACTIVE` 매물에만 허용됩니다. 소유자의 `/api/properties/mine/**`와 관리자 API에서는 운영 상태와 무관하게 관리할 수 있습니다.
- 집주인 직접 등록자의 이름과 공개 후기 작성자 이름은 서버가 마스킹합니다. 중개사 등록자는 영업용 사무소·대표자 공개 정보를 그대로 제공합니다.
- 매물 후기는 거래 완료로 표시된 채팅의 구매자만 매물별 한 번 작성할 수 있으며, DB 제약도 동시 중복 작성을 차단합니다.
- 신고 사유·신고자 이름·처리 결과가 포함된 `/api/reports` 목록은 관리자만 조회할 수 있습니다. 신고 접수는 로그인 회원만 가능하며 정식 운영 조회·처리는 `/api/admin/reports`를 사용합니다.
- 신규 매물은 현재 즉시 `ACTIVE`로 등록되며 관리자는 사후에 `PENDING|REJECTED|ACTIVE` 상태를 관리합니다. `REJECTED` 전환에는 공백이 아닌 반려 사유가 필수입니다.
- 펫 적합도 단건 수동 재계산은 매물 소유자 또는 관리자만, 전체 일괄 재계산은 관리자만 실행할 수 있습니다.

### 실시간 채팅·알림

STOMP 연결은 `/ws`(네이티브 WebSocket) 또는 `/ws-sockjs`(SockJS)를 사용하며, CONNECT 헤더에 REST API와 같은 `Authorization: Bearer <access-token>`을 보내야 합니다. `/topic/notify.{memberId}`는 본인만, `/topic/chat.{roomId}`는 해당 채팅방의 매수자·판매자만 구독할 수 있습니다. WebSocket Origin도 `PETJARI_CORS_ALLOWED_ORIGINS`의 허용 목록을 따릅니다.

거래 완료 알림과 당사자별 매너 평가는 상태가 처음 전환된 한 번만 반영됩니다. 집주인 제안 선택·거절도 `PENDING` 상태와 매물의 제안 수신 상태를 원자적으로 확인하므로 이미 선택·거절·마감된 제안은 다시 변경할 수 없습니다.

### 매물 사진 입력

등록·수정 JSON의 `images`는 최대 5장이고 `imageType=GENERAL`, `sortOrder=0..4`, 2048자 이하 HTTPS URL만 허용합니다. 호스트는 S3 공개 URL, `PETJARI_S3_PUBLIC_BASE_URL`, 또는 운영자가 `PETJARI_ALLOWED_IMAGE_HOSTS`에 정확히 지정한 호스트여야 합니다. `demo` 프로파일에서만 데모 seed용 `images.unsplash.com`을 추가 허용합니다.

### 매물 반려동물 정책

매물 등록·수정의 `petPolicy`는 다음 필드를 사용합니다.

```json
{
  "petAllowed": true,
  "allowedPetTypes": ["DOG", "CAT"],
  "maxPetSize": "MEDIUM",
  "maxPetCount": 2,
  "extraDeposit": 500000,
  "hasElevator": true,
  "hasSafetyGate": true,
  "hasNonSlipFloor": false,
  "hasBalconySafety": true,
  "hasPetWashStation": false,
  "hasSoundproofing": true,
  "note": "공용부에서는 이동장 또는 리드줄이 필요합니다."
}
```

`allowedPetTypes`는 `DOG|CAT|OTHER`, `maxPetSize`는 `ANY|SMALL|MEDIUM|LARGE`입니다. `petAllowed=true`이면 허용 종류·최대 크기·1 이상의 마릿수가 필수입니다. `false`이면 종속 정책 값은 저장 전에 비허용 상태로 정규화합니다. `depositAmount`, `monthlyRent`, `saleAmount`, `maintenanceFee`, `extraDeposit`과 중개사 제안 금액은 모두 원(KRW)입니다.

### 펫 적합도 계약

점수와 가중치의 키는 `access`, `petMobilitySafety`, `veterinary`, `walkingParks`, `dailyConvenience`, `petServices`, `transit`입니다. 명시적으로 `petAllowed=false`인 매물은 주변 시설이 좋아도 총점 `0`, 등급 `F`, 호환성 `INCOMPATIBLE`로 강제됩니다. 정책이 없는 매물은 `UNKNOWN`으로 표시하여 허용 매물처럼 단정하지 않습니다.

## 실행

```powershell
cd backend
Copy-Item .env.example .env
# .env의 DB 계정, JWT 비밀값과 필요한 외부 API 키를 로컬 값으로 교체
mvn spring-boot:run
```

기본 주소는 `http://localhost:8080/petjari`입니다. `PETJARI_JWT_SECRET`에는 24자 이상의 비공개 값을 반드시 설정해야 하며, 저장소에는 실행 가능한 기본 계정이나 실제 비밀번호를 넣지 않습니다.

시연 데이터가 필요할 때만 `demo` 프로파일과 8자 이상의 `PETJARI_DEMO_PASSWORD`를 함께 설정하세요. 비밀번호가 없으면 데모 계정은 생성되지 않고 애플리케이션이 명확한 설정 오류로 종료됩니다.

## DB와 외부 데이터 경계

- `src/main/resources/db/migration/V*.sql`이 신규 PETJARI 스키마의 정본입니다.
- `petjari` DB 하나가 서비스·배치의 정본입니다. 원본 프로젝트의 보조 데이터소스 설정은 새 프로젝트에 남기지 않았습니다.
- HIRA 일반 병원과 장애인편의시설 배치는 일반 지역정보 보존용입니다. 이를 동물병원으로 재표기하거나 펫 적합도에 사용하지 않습니다.
- 펫 적합도는 `VETERINARY`, `WALKING_PARK`, `PET_SERVICE`, `CONVENIENCE`, `SUBWAY` 시설 계약만 사용합니다.

## 환경변수

안전한 템플릿은 [`.env.example`](./.env.example)에 있습니다. 주요 키는 `PETJARI_BATCH_DB_*`, `PETJARI_JWT_*`, `PETJARI_LOGIN_*`, `PETJARI_AI_SERVICE_*`, `OPENAI_*`, `KAKAO_*`, `DATA_GO_KR_*`, `PETJARI_S3_*`, `PETJARI_ALLOWED_IMAGE_HOSTS`입니다.

## 검증

```powershell
mvn spotless:check
mvn test
mvn package
```

자동 포맷은 `mvn spotless:apply`를 사용합니다.

## 구조

```text
backend/
├── src/main/java/org/example/petjari/
│   ├── controller/   REST API
│   ├── service/      비즈니스 규칙·트랜잭션
│   ├── repository/   MyBatis 결과 매핑
│   ├── mapper/       MyBatis 인터페이스
│   ├── model/        도메인·DTO
│   ├── security/     JWT·인가
│   └── batch/        외부 데이터 배치
├── src/main/resources/
│   ├── db/migration/ Flyway 정본
│   └── mapper/       MyBatis XML
└── src/test/         JUnit·MockMvc·H2 테스트
```
