# CLAUDE.md

> Claude Code에서 자동 로드되는 펫자리(PETJARI) 프로젝트 컨텍스트다. 공통 규칙은 [`AGENTS.md`](AGENTS.md)가 정본이다.

## 프로젝트 요약

펫자리는 반려동물 보호자가 반려동물 허용 조건, 추가 보증금, 크기·마릿수 제한, 주거 안전과 주변 동물병원·산책 환경을 함께 비교하는 주거 플랫폼이다. 집주인은 매물을 직접 등록할 수 있고, 중개사는 반려동물 정책 확인·현장 방문·계약 특약 제안을 보낸다. 집주인의 제안 선택과 매물 buyer·seller 채팅은 각각 제공되지만, 선택이 채팅방을 자동 생성하거나 직접 연결하지는 않는다.

- Backend: Spring Boot 3.4, Java 21, MyBatis, MySQL, Flyway
- Frontend: Vue 3, Vite, Vue Router, Vitest
- AI service: FastAPI. 현재 6종 가전 옵션 탐지와 이미지 왜곡 검사만 지원
- context path: `/petjari`
- DB: `petjari`
- Java package: `org.example.petjari`
- 환경 변수 접두사: `PETJARI_`

## 자동 컨텍스트

@AGENTS.md
@docs/product/core-features.md
@docs/requirements/software-specification.md
@docs/conventions/quick-reference.md
@docs/ai/usage-rules.md

## 자주 쓰는 명령

| 작업 | 명령 |
|---|---|
| 백엔드 실행 | `cd backend && mvn spring-boot:run` |
| 백엔드 검증 | `cd backend && mvn spotless:check && mvn test && mvn package` |
| 프론트 실행 | `cd frontend && npm run dev` |
| 프론트 검증 | `cd frontend && npm test -- --run && npm run lint && npm run build` |
| AI compile | `cd ai-service && python -m compileall app tests` |
| AI 테스트 | `cd ai-service && python -m unittest discover -s tests -v` |
| 프롬프트 동기화 | `powershell -ExecutionPolicy Bypass -File scripts/sync-prompts.ps1` |

기본 API 주소는 `http://localhost:8080/petjari/api`, 프론트 개발 주소는 `http://localhost:5173`, AI 서비스 기본 주소는 `http://localhost:8001`이다.

## 작업 우선순위

1. 요청과 관련된 정본 문서를 먼저 읽는다.
2. 기존 계층과 공통 유틸리티를 재사용한다.
3. 프론트·API·DB 계약을 같은 단위로 갱신한다.
4. 웹 접근성과 보안 경계를 확인한다.
5. 관련 테스트부터 실행한 뒤 전체 검증으로 넓힌다.

## 현재 인증·운영 경계

- 공개 회원가입은 `USER`만 허용하고 `AGENT`는 `ADMIN`의 회원 역할 변경으로 부여한다. `agent_profiles`를 작성·검증하는 운영용 온보딩 API는 아직 없다.
- 검증된 전달 채널이 없어 비밀번호 복구는 제공하지 않으며 `/api/auth/find-password`는 입력과 무관한 `501` 응답을 반환한다.
- 매물 등록 기본 상태는 `ACTIVE`다. 관리자는 상태 변경·반려 사유·삭제를 관리하지만 등록 전 의무 승인 게이트는 아니다.

## 펫 적합도 계약

- API: `/api/pet-fit-search`, `/api/properties/{id}/pet-fit-score`, `/api/me/pet-fit-weights`
- category keys: `access`, `petMobilitySafety`, `veterinary`, `walkingParks`, `dailyConvenience`, `petServices`, `transit`
- 정책 객체: `petPolicy`
- 제안 현장 확인: `petPolicyVisit`
- 후기 평점: `petLivingRating`
- 허위 정책 신고: `WRONG_PET_POLICY`

리팩터링 이전 도메인 점수 이름은 호환 또는 migration 설명이 아닌 새 코드에 사용하지 않는다. 단, ARIA·키보드·색 대비 같은 **웹 접근성**은 반드시 유지한다.

## AI 설명 원칙

현재 YOLO 모델이 탐지하는 것은 냉장고, 전자레인지, TV, 침대, 세탁기, 에어컨뿐이다. 이미지 비율 왜곡 검사도 제공한다. 반려동물이나 펫 주거 시설을 탐지한다고 설명하지 않는다. 펫 정책은 등록자 입력과 중개사 확인 정보이며, 향후 전용 모델은 계획 범위다.

## Git과 안전

- 브랜치 생성, commit, push, MR은 사용자 요청 범위 안에서만 수행한다.
- `main` 직접 push와 비밀 값 커밋을 금지한다.
- force push, `reset --hard`, 운영 데이터 삭제는 명시적 확인 없이는 실행하지 않는다.
- 완료 보고에는 실제로 실행한 검증만 적는다.
