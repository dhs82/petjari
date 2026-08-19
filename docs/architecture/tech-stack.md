# 펫자리 기술 스택

> 기존 부동산 플랫폼의 검증된 구조를 유지하면서 펫자리 도메인 계약으로 리팩터링한다. 버전의 최종 정본은 각 빌드 파일이다.

## 1. 전체 구조

```text
Browser
  → Vue 3 SPA
  → /petjari REST API + /petjari/ws
  → Spring Boot backend
  → MySQL 8 + Flyway
  → 선택적 FastAPI / Kakao / 공공데이터 / S3 / OpenAI
```

## 2. Frontend

| 항목 | 기술 | 용도 |
|---|---|---|
| Framework | Vue 3 Composition API | SPA 화면 |
| Build | Vite 8 | 개발 서버·번들 |
| Routing | Vue Router 4 | 라우팅·가드 |
| UI | Bootstrap 5 + project CSS | 반응형 UI |
| Map | Kakao Maps JavaScript SDK | 매물·주변 데이터 지도 |
| Realtime | STOMP, SockJS | 채팅·알림 |
| Test | Vitest 4, Vue Test Utils, jsdom | 단위·컴포넌트 테스트 |
| Quality | ESLint, Prettier, Husky, lint-staged | 품질 게이트 |

프론트 API base는 `/petjari/api`, 기본 WebSocket은 `/petjari/ws`를 사용한다. HTTP 호출은 공통 API 모듈을 거친다. STOMP `CONNECT`에는 HTTP 로그인으로 받은 JWT를 `Authorization: Bearer <token>` native header로 전달한다. 서버는 본인 `/topic/notify.{userId}`와 참여 중인 `/topic/chat.{roomId}`만 구독하도록 인가하며, 그 밖의 destination은 거부한다. 네이티브 WebSocket과 `/petjari/ws-sockjs` fallback의 Origin은 `PETJARI_CORS_ALLOWED_ORIGINS` allowlist를 함께 사용한다.

## 3. Backend

| 항목 | 기술 | 용도 |
|---|---|---|
| Language | Java 21 | 서버 구현 |
| Framework | Spring Boot 3.4 | REST API·구성 |
| Security | Spring Security, JWT, BCrypt | 인증·인가 |
| DB access | MyBatis | SQL 중심 저장·조회 |
| Migration | Flyway | 순방향 schema 변경 |
| Batch | Spring Batch | 외부 데이터 적재·재시작 |
| Realtime | WebSocket/STOMP | 채팅·알림 |
| Storage | 선택적 AWS S3 | 매물 이미지 |
| AI client | Spring HTTP/OpenAI 연동 | 선택적 이미지·보조 설명 |
| Test | JUnit 5, MockMvc, H2, Spring Batch Test | 자동 검증 |

Java base package는 `org.example.petjari`, context path는 `/petjari`, DB는 `petjari`다.

## 4. Database

| 항목 | 값 |
|---|---|
| DBMS | MySQL 8.0.16+ |
| 적용 정본 | `backend/src/main/resources/db/migration/V*.sql` |
| schema | `petjari` |
| 핵심 도메인 | 사용자·펫 프로필, 매물·펫 정책·펫 적합도, 관심·최근, 제안·채팅, 후기·신고·운영 |
| 외부 데이터 | 지역, 거래, 건축물, 시설, 상가·인구와 배치 메타 |

`docs/database/*.sql`은 스냅샷·복원·시드 참고다. 신규 변경은 이미 적용된 migration 수정이 아니라 새 버전 추가로 수행한다.

## 5. AI service

| 기능 | 상태 |
|---|---|
| FastAPI/Uvicorn 추론 서버 | 제공 |
| 냉장고·전자레인지·TV·침대·세탁기·에어컨 6종 탐지 | 선택 모델이 있을 때 제공 |
| 이미지 종횡비 왜곡 검사 | 제공 |
| 뉴스 기반 부동산 신호 | 선택 모델·fallback 기반 보조 기능 |
| 펫 시설·반려동물 자동 탐지 | 미구현 |

AI 서비스가 없거나 모델 파일이 없어도 매물 옵션과 펫 정책을 수동 입력할 수 있어야 한다.

## 6. 외부 연동

| 제공자/종류 | 사용처 | 경계 |
|---|---|---|
| Kakao Maps/Local/OAuth | 지도, 좌표 변환, 로그인 | API 키 필요 |
| 주소·건축물·실거래가·교통 공공 API | 매물 등록·분석 보조 | 제공 범위·호출 제한 존재 |
| 기존 일반 병원·편의시설 데이터 | 생활권 보조 | 동물병원·펫 서비스로 간주하지 않음 |
| 동물병원·공원·펫 서비스 데이터 | 펫 적합도 입력 | 데이터셋별 연동·품질 검증 필요 |
| AWS S3 | 이미지 저장 | 자격 증명 없으면 제한 |
| OpenAI API | 주변 정보 보조 설명 | 사실·법률 보증 아님 |

키 목록은 [`environment-keys.md`](environment-keys.md), 외부 API 기록은 [`external-api/`](external-api/)를 참고한다.

## 7. 선택 기준

1. 기존 인증·거래·운영 흐름을 안정적으로 재사용한다.
2. 펫 정책의 미확인과 거짓을 구분한다.
3. 점수 총합보다 카테고리 근거와 데이터 상태를 설명한다.
4. 외부 API·AI 장애에서도 핵심 수동 흐름을 유지한다.
5. 비밀 값과 개인 정보를 코드·문서·로그에 남기지 않는다.
6. 웹 접근성과 자동 테스트·포맷 게이트를 보존한다.
