# PETJARI Frontend — Vue 3 + Vite

펫자리 프론트엔드는 반려동물 동반 가능 주택을 찾고 비교하는 Vue SPA입니다. 매물별 반려 정책,
7개 항목의 펫핏 점수, 동물병원·산책 공간·펫 서비스 생활권, 중개사 제안을 한 흐름으로 제공합니다.
백엔드 REST API와 WebSocket/STOMP를 사용하며 지도는 Kakao Maps JavaScript SDK를 사용합니다.

전체 문서는 [`../docs/`](../docs/), 프론트엔드 컨벤션은
[`../docs/conventions/code-frontend.md`](../docs/conventions/code-frontend.md)를 기준으로 합니다.

## 빠른 실행

```powershell
cd frontend
Copy-Item .env.example .env
npm install
npm run dev
```

- 기본 주소: `http://localhost:5173`
- 백엔드 프록시: `/petjari` 요청 → `http://localhost:8080`

## 주요 화면

| 영역        | 라우트                                                                                                       |
| ----------- | ------------------------------------------------------------------------------------------------------------ |
| 홈·계정     | `/`, `/login`, `/oauth/callback`, `/signup`, `/find-password`, `/member`                                     |
| 매물        | `/map`, `/properties/new`, `/properties/:id/edit`, `/properties/manage`, `/favorites`, `/properties/compare` |
| 펫핏        | `/pet-fit/scores`, `/pet-fit/checklist`, `/properties/option-image-analysis`, `/pet-fit/reports`             |
| 생활권·추천 | `/nearby-facilities`, `/recommendations`, `/price-prediction`, `/my-analysis`, `/press`                      |
| 중개 제안   | `/offers`, `/offers/received`, `/chats`                                                                      |
| 커뮤니티    | `/reviews`, `/reports/new`, `/notices`                                                                       |
| 관리자      | `/admin/users`, `/admin/agents`, `/admin/properties`, `/admin/reports`, `/admin/statistics`                  |

`/pet-fit/checklist`, `/properties/option-image-analysis`, `/pet-fit/reports`는 준비 중 안내 화면입니다.
현재 사진 AI는 옵션 가전·가구 탐지용이며 반려동물 시설이나 안전 설비를 판별하지 않습니다.

## 핵심 계약

- `petPolicy.petAllowed`는 `true`일 때만 동반 가능으로 표시합니다. `false`는 동반 불가,
  `null`은 정책 확인 필요입니다.
- 펫핏 점수 항목은 `access`, `petMobilitySafety`, `veterinary`, `walkingParks`,
  `dailyConvenience`, `petServices`, `transit`입니다.
- 반려 정책과 점수는 집 선택을 돕는 정보이며, 계약 전 임대인·관리규약·중개사를 통해 다시
  확인해야 합니다.

## 환경 변수

템플릿은 [`.env.example`](./.env.example)입니다.

```env
VITE_KAKAO_MAP_APP_KEY=
```

Kakao Developers에서 JavaScript 키를 발급하고 Web 플랫폼에 `http://localhost:5173`을 등록해야
지도 타일이 정상 표시됩니다.

## 명령

| 작업           | 명령               |
| -------------- | ------------------ |
| 개발 서버      | `npm run dev`      |
| 테스트         | `npm test`         |
| 린트           | `npm run lint`     |
| 린트 자동 수정 | `npm run lint:fix` |
| 포맷           | `npm run format`   |
| 프로덕션 빌드  | `npm run build`    |

`src/api.js`가 JWT를 `Authorization: Bearer` 헤더에 붙이고 401 응답 시 저장된 인증 상태를
정리합니다. API 기본 경로는 `/petjari/api`, WebSocket 경로는 `/petjari/ws`입니다.
