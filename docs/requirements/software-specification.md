# 펫자리 소프트웨어 명세서

> 이 문서는 펫자리(PETJARI)의 시스템 범위와 구현 경계를 정의한다. 요구사항 ID와 상태는 [`requirements-definition.md`](requirements-definition.md), 사용자 흐름은 [`use-cases.md`](use-cases.md)를 따른다.

## 1. 목적

펫자리는 반려동물 보호자가 매물의 반려동물 허용 정책, 주거 안전과 주변 생활 환경을 비교하고 집주인·중개사와 조건을 확인하도록 지원한다. 서비스는 정보 탐색과 상담을 돕지만 입주 허용, 안전, 계약의 법적 효력을 보증하지 않는다.

## 2. 기술 식별자

| 항목 | 값 |
|---|---|
| 표시명 | 펫자리 |
| 영문 식별자 | PETJARI / `petjari` |
| Java base package | `org.example.petjari` |
| Maven artifact/final name | `petjari` |
| DB/schema | `petjari` |
| Spring context path | `/petjari` |
| 환경 변수 접두사 | `PETJARI_` |
| 프론트 package | `petjari-frontend` |

## 3. 액터

| 액터 | 권한과 책임 |
|---|---|
| 비회원 | 공개 매물·공지 조회와 인증 화면 접근 |
| 보호자/집주인 `USER` | 개인 조건 관리, 관심·비교·추천, 본인 매물 등록, 제안 선택, 채팅·후기·신고 |
| 중개사 `AGENT` | 관리자가 부여한 역할로 매물 관리, 정책 확인·현장 방문을 포함한 제안, 채팅 |
| 운영자 `ADMIN` | 회원 역할, 매물 상태·반려·삭제, 신고·공지·통계 관리 |
| 외부 서비스 | Kakao 지도/OAuth, 공공 부동산·건축·시설 API, 선택적 S3·AI 서비스 |

`USER`의 집 찾기와 집주인 역할은 별도 계정 유형이 아니라 리소스 소유 관계로 구분한다.

## 4. 현재 코드 범위

### 4.1 공통 부동산 기반

- stateless JWT 인증, 영문·숫자 포함 8자 이상 비밀번호, 단일 인스턴스 반복 로그인 실패 제한, 공개 `USER` 회원가입·로그인·로그아웃·회원정보·Kakao OAuth. OAuth 애플리케이션 JWT는 URL fragment로 전달하고 프론트 callback이 즉시 scrub
- `USER`/`AGENT`/`ADMIN` 권한과 관리자 운영 기능
- 지도·목록·상세, 매물 등록·수정·삭제와 관리자 상태 관리, 이미지와 일반 옵션. 신규 매물은 `ACTIVE`로 저장됨
- 관심 매물, 최근 본 매물, 비교, 추천
- 집주인 등록 매물의 중개사 경쟁 제안, 선택·거절, 채팅과 알림
- STOMP `CONNECT`의 JWT 인증, 본인 알림·참여 채팅방 topic 구독 인가와 WebSocket Origin allowlist
- 거래 완료, 후기, 신고, 공지사항과 통계
- 건축물대장·실거래가·지역·일부 생활 시설 데이터 연계

### 4.2 펫자리 도메인

- 내 대표 펫 프로필 조회·저장
- 매물 `petPolicy` 입력·조회
- 반려동물 허용 여부, 허용 종류, 크기·마릿수, 추가 보증금
- 엘리베이터, 안전문, 미끄럼 방지 바닥, 발코니 안전, 펫 세척 시설, 방음과 메모
- 7개 카테고리 펫 적합도와 사용자별 가중치
- `/api/pet-fit-search`, `/api/properties/{id}/pet-fit-score`, `/api/me/pet-fit-weights`
- 제안의 `petPolicyVisit`, 후기의 `petLivingRating`, 신고 유형 `WRONG_PET_POLICY`

이 목록은 소스 계약 범위를 뜻한다. 배포·외부 API 데이터 적재·운영 데이터 품질까지 검증됐다는 뜻은 아니다.

## 5. 부분 구현과 placeholder

| 영역 | 현재 경계 |
|---|---|
| 비밀번호 복구 | 검증된 이메일·SMS 전달 채널이 없어 미제공. `/api/auth/find-password`는 PII 조회·비밀번호 변경·평문 비밀 값 반환 없이 계정 존재 여부를 숨기는 동일한 `501 Not Implemented` 응답을 반환 |
| 중개사 권한·프로필 | 공개 가입은 `USER`만 허용하고 `ADMIN` 역할 변경으로 `AGENT`를 부여. `agent_profiles` 운영용 작성·심사 API와 `verified` 승인 워크플로는 미구현 |
| OAuth 계정 연결 | Kakao 신규·기연결 provider 로그인은 구현. 같은 이메일의 기존 로컬 계정을 재인증해 명시적으로 연결하는 흐름은 미구현이며 자동 병합하지 않음 |
| 매물 운영 | 등록 시 `ACTIVE`로 즉시 저장. 공개 상세·부가 조회와 새 채팅 등 소비 흐름은 `ACTIVE` 매물만 사용. 관리자는 `PENDING`·`ACTIVE`·`REJECTED` 상태와 삭제를 관리하고 `REJECTED`에는 사유가 필요하지만 등록 전 의무 승인 게이트는 아님 |
| 신고 | 로그인 사용자의 매물 신고와 `WRONG_PET_POLICY`는 구현. DB의 `review_id`와 관리자 조회는 존재하지만 후기 신고 write endpoint는 미구현. `GET /api/reports`는 `ADMIN` 전용이며 공개 `/reports/new`는 목록이 아닌 대상별 신고 안내 화면 |
| 반려동물 프로필 | 대표 유형·크기·마릿수·생활 요구는 저장. 이름·품종·생년월일을 가진 개체별 다중 프로필은 미구현 |
| 동물병원 | 전용 데이터셋의 지역별 적재·분류 정확도를 별도 검증해야 함. 일반 병원 데이터를 동물병원으로 간주하지 않음 |
| 산책·공원 | 공원 존재와 반려동물 출입 허용·목줄 규칙은 별개. 정책 데이터가 없으면 미확인 |
| 펫 서비스 | 미용·호텔·돌봄의 전용 분류와 폐업·갱신 품질 검증 필요 |
| 점수 데이터 상태 | nullable 정책 점수는 `available`로 구분하지만 주변 시설 0건과 원천 미수집은 현재 모두 0점. source·evidence·충족률은 미구현 |
| 추천 | `petAllowed=true`, 유효한 허용 동물 코드·최대 크기·최대 마릿수와 프로필의 종류·크기·마릿수 호환을 하드 필터로 적용. 관심·최근·조건 신호와 설명 근거의 품질은 지속 검증 대상 |
| 계약 특약 | 제안 메시지·채팅으로 협의 가능. 구조화된 특약 템플릿·법률 검토·전자서명은 없음 |
| 제안·채팅 연결 | 제안 선택과 매물 buyer·seller 채팅은 각각 구현. 제안이 채팅방을 자동 생성하거나 `offer_id`로 직접 연결되는 계약은 없음 |
| AI 챗·뉴스 분석 | 기존 보조 분석 기반. 펫 정책의 사실 확인이나 법률 자문을 제공하지 않음 |
| 외부 인프라 | S3, Kakao, 공공 API, OpenAI는 키와 환경 설정에 따라 제한되거나 비활성화 가능 |

## 6. 이미지 AI 범위

FastAPI 이미지 서비스는 다음 기능만 제공한다.

- 냉장고, 전자레인지, TV, 침대, 세탁기, 에어컨 6종 탐지
- 이미지 종횡비 왜곡 검사

반려동물, 안전문, 미끄럼 방지 바닥, 발코니 안전, 방음과 펫 세척 시설을 판별하지 않는다. AI 결과는 `petPolicy`나 펫 적합도 점수의 자동 근거가 아니다. 전용 모델과 학습 데이터는 계획 범위이며 저장소에 포함하지 않는다.

## 7. 핵심 데이터 계약

### 7.1 내 펫 프로필

`GET/PUT /api/me/pet-profile`은 다음 계약을 사용한다.

- `primaryPetType`: `DOG`, `CAT`, `BOTH`, `OTHER`
- `petSize`: `SMALL`, `MEDIUM`, `LARGE`, `MIXED`
- `petCount`: 1~20
- `hasMobilityNeeds`, `needsQuietHome`, `needsNearbyVet`, `needsWalkingSpace`: boolean
- `note`: 최대 500자

이 프로필은 한 사용자의 대표 생활 조건이며 개체별 의료 기록이 아니다.

### 7.2 매물 정책

```json
{
  "petPolicy": {
    "petAllowed": true,
    "allowedPetTypes": ["DOG", "CAT"],
    "maxPetSize": "MEDIUM",
    "maxPetCount": 2,
    "extraDeposit": 1000000,
    "hasElevator": true,
    "hasSafetyGate": null,
    "hasNonSlipFloor": false,
    "hasBalconySafety": null,
    "hasPetWashStation": false,
    "hasSoundproofing": null,
    "note": "계약 전 품종과 공용부 이동 규칙 확인"
  }
}
```

`null`은 미확인이다. 예시 값은 계약 정책이나 기본값이 아니다.

`allowedPetTypes` 원소는 `DOG`, `CAT`, `OTHER`, `maxPetSize`는 `ANY`, `SMALL`, `MEDIUM`, `LARGE`를 사용한다. `extraDeposit`의 단위는 원(KRW)이다.

### 7.3 금액 단위

- 매물의 `depositAmount`, `monthlyRent`, `saleAmount`, `maintenanceFee`와 정책의 `extraDeposit`은 API·DB에서 모두 원(KRW) 단위다.
- 제안의 `offerAmount`와 선택적으로 전달하는 `monthlyRent`도 원(KRW) 단위다. `brokerageFeeRate`는 금액이 아니라 퍼센트다.
- 프론트 입력란은 사용 편의를 위해 만원 단위를 사용할 수 있지만, 요청을 만들 때 `× 10,000`으로 변환한다. 응답을 편집 폼에 채울 때는 반대로 변환하며 서버 계약 자체를 만원 단위로 바꾸지 않는다.
- 국토부 실거래가 원문 금액은 만원 단위 문자열이지만 정규화 배치가 `transaction_deals`에 원 단위로 저장한다.

### 7.4 펫 적합도 가중치

키는 `access`, `petMobilitySafety`, `veterinary`, `walkingParks`, `dailyConvenience`, `petServices`, `transit`으로 고정한다. 현재 서버는 각 값을 0~100으로 clamp하며 합계 100을 요구하지 않는다. 모든 값이 0인 요청도 저장되고 총점은 0이 된다.

### 7.5 제안·후기·신고

- 제안 현장 확인: `petPolicyVisit`
- 펫 동반 거주 후기 평점: `petLivingRating`
- 허위 정책 신고: `WRONG_PET_POLICY`

## 8. 제외 범위

- 실제 계약 체결, 전자서명, 결제, 대출·보험 심사
- 임대인 동의나 법률 효력에 대한 자동 보증
- 수의학적 진단, 반려동물 행동·소음 예측
- 시설 이미지 기반 펫 안전 자동 판정
- 실시간 산책 혼잡도·소음·민원 데이터
- 외부 시설 업체나 중개사의 품질 보증

## 9. 비기능 요구사항

- 인증·인가: 서버에서 소유권과 역할을 검증하고 토큰·비밀 값을 노출하지 않는다.
- 데이터 무결성: 미확인과 거짓을 구분하고 금액·마릿수·가중치 범위를 검증한다.
- 성능: 지도 조회는 영역·페이지 제한과 인덱스를 사용하며 대량 외부 데이터는 배치 처리한다.
- 장애 격리: AI·외부 API 장애가 매물 수동 등록과 핵심 조회를 막지 않게 한다.
- 관측성: 외부 호출 실패와 배치 결과를 구조화 로그로 남기되 비밀 값은 마스킹한다.
- 웹 접근성: 키보드, 포커스, label, alt, ARIA, 색 대비를 준수한다.
- 설명 가능성: 현재 총점·카테고리 점수·`available`을 제공한다. source·상세 근거·데이터 충족률은 계약을 구현한 뒤 추가한다.

## 10. 시스템 구성

```text
Vue 3 SPA
  ├─ Spring Boot REST API (/petjari/api)
  │    ├─ MySQL petjari + Flyway
  │    ├─ Kakao/OAuth/공공데이터/S3 (선택 연동)
  │    └─ FastAPI 이미지 서비스 호출 (선택)
  └─ WebSocket/STOMP (/petjari/ws)

FastAPI
  ├─ 6종 가전 옵션 탐지
  └─ 이미지 종횡비 왜곡 검사
```

## 11. 완료 판정

기능은 코드 존재만으로 완료 처리하지 않는다. 관련 단위·통합 테스트, 프론트 빌드, schema migration, 핵심 사용자 흐름과 문서 계약을 함께 검증해야 한다. 외부 키가 없어 검증하지 못한 연동은 미검증으로 보고한다.
