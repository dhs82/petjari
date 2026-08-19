# 펫자리 코드베이스 둘러보기

> 펫자리의 핵심 계약을 따라 코드를 읽는 최소 경로다. 상세 패키지와 파일명은 실제 소스를 우선한다.

## 1. Backend

1. `backend/src/main/resources/application.yml`에서 `/petjari`, DB와 외부 연동 설정을 확인한다.
2. 인증·인가 controller와 Spring Security 설정에서 `USER`, `AGENT`, `ADMIN` 경계를 확인한다.
3. 펫 프로필은 `/api/me/pet-profile` controller → service → mapper 순서로 읽는다.
4. 매물은 form/DTO의 `petPolicy` → property service → mapper → `property_pet_policies`를 추적한다.
5. 펫 적합도는 controller → `PetFitScoreService` → calculator/repository → `property_pet_fit_scores`와 `user_pet_fit_weights`를 추적한다.
6. 제안의 `petPolicyVisit`, 후기의 `petLivingRating`, 신고의 `WRONG_PET_POLICY`가 mapper까지 일치하는지 확인한다.

## 2. Frontend

1. `frontend/src/router.js`에서 페이지와 권한 meta를 확인한다.
2. `frontend/src/api.js`에서 `/petjari/api` base와 공통 오류 처리를 확인한다.
3. 프로필·매물 폼에서 enum, 배열, nullable boolean이 API 계약과 같은지 확인한다.
4. 펫 적합도 화면에서 7개 category key, 가중치와 미확인 표시를 확인한다.
5. 지도·관심·비교·추천과 제안·채팅 흐름에서 기존 공통 컴포넌트 재사용을 확인한다.

## 3. AI service

`ai-service/app`의 detector와 distortion 경로를 확인한다. 현재 탐지는 냉장고, 전자레인지, TV, 침대, 세탁기, 에어컨 6종뿐이다. 펫 시설이나 반려동물을 탐지하는 코드로 해석하지 않는다.

## 4. Database

적용 순서는 `backend/src/main/resources/db/migration/V*.sql`이 정본이다. 핵심 관계 설명은 [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md), 펫 적합도 산식은 [`../product/scoring-methodology.md`](../product/scoring-methodology.md)를 읽는다.

## 5. 검증 순서

1. 변경된 서비스의 단위·계약 테스트
2. Backend Spotless, test, package
3. Frontend test, lint, build
4. AI compile과 unittest
5. 로그인 → 펫 프로필 → 검색·점수 → 매물 등록 → 제안·채팅 핵심 흐름
