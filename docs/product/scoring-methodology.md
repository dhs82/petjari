# 펫 적합도 점수 산정 방법론

> 이 문서는 펫 적합도의 계약, 산식, 결측 처리와 사용자 노출 원칙의 정본이다. 데이터가 준비되지 않은 카테고리를 그럴듯한 숫자로 채우지 않는다.

## 1. 목적과 비목적

### 목적

- 여러 매물을 보호자의 우선순위로 일관되게 비교한다.
- 매물 자체 시설과 주변 생활 환경을 카테고리별로 설명한다.
- 데이터 출처와 미확인 상태를 드러낸다.

### 비목적

- 임대차 계약상 반려동물 허용 여부를 점수로 대체하지 않는다.
- 안전, 수의 진료 품질, 민원 가능성을 보증하지 않는다.
- 이미지 AI로 펫 시설을 추정하지 않는다.

## 2. 정책 하드 조건

다음 `petPolicy` 값은 점수와 별도로 먼저 확인한다.

| 필드 | 의미 |
|---|---|
| `petAllowed` | 반려동물 허용 여부. `null`은 미확인 |
| `allowedPetTypes` | 허용 동물 종류 |
| `maxPetSize` | 허용 크기 또는 체급 |
| `maxPetCount` | 최대 마릿수 |
| `extraDeposit` | 추가 보증금. API·DB는 원(KRW) 단위 |
| `note` | 품종 제한, 공용부 규칙 등 보충 조건 |

보호자의 필수 조건과 명시적으로 충돌하면 총점이 높아도 적합 후보로 표시하지 않는다. 미확인은 “가능”으로 간주하지 않고 확인 필요 배지를 표시한다.

## 3. 카테고리 계약

API와 저장 계층은 아래 7개 키를 사용한다.

| 키 | 사용자 표시명 | 매물 측 입력 | 주변 데이터 입력 |
|---|---|---|---|
| `access` | 출입 편의 | 현재는 유효 엘리베이터 여부만 사용 | 건축물대장 `elevator_count`가 있으면 등록 `hasElevator`보다 우선 |
| `petMobilitySafety` | 이동·안전 | 허용 여부, 안전문, 미끄럼 방지 바닥, 발코니 안전, 펫 세척 시설, 방음 | 현재는 매물 입력 중심 |
| `veterinary` | 동물병원 | 해당 없음 | 2km 내 검증된 동물병원 수 |
| `walkingParks` | 산책·공원 | 해당 없음 | 2km 내 공원·산책 공간 수 |
| `dailyConvenience` | 생활 편의 | 해당 없음 | 현재 2km 내 `CONVENIENCE` 분류 수 |
| `petServices` | 펫 서비스 | 해당 없음 | 2km 내 미용·호텔·돌봄 등 검증된 시설 수 |
| `transit` | 교통 | 해당 없음 | 현재 2km 내 `SUBWAY` 분류 수 |

일반 병원 데이터를 동물병원으로, 일반 상가를 펫 서비스로 치환하지 않는다. 현재 구현은 주변 시설 count가 0일 때 “검증된 시설이 없음”과 “원천 데이터가 없음”을 구분하지 못하고 0점으로 저장하는 한계가 있다. 이 값만 보고 실제 시설 부재를 단정하지 않는다.

## 4. 값과 상태

현재 상세 API의 카테고리 한 건은 다음 형태다.

```json
{
  "key": "access",
  "label": "엘리베이터·출입 편의",
  "score": 100.0,
  "weight": 15,
  "available": true
}
```

응답 최상위에는 `calculated`, `total`, `grade`, `policyCompatibility`, `weights`, `calculatedAt`이 있다. 현재 `available=false`는 주로 nullable 정책 입력에서 계산 불가를 뜻한다. 주변 시설 카테고리는 count 0도 `score=0`, `available=true`가 되어 데이터 부재를 표현하지 못한다.

다음 상태와 `evidence`, `source`, 데이터 충족률은 목표 계약이며 아직 API에 구현되지 않았다.

| 상태 | 의미 |
|---|---|
| `AVAILABLE` | 계산에 필요한 데이터가 있고 점수를 제시할 수 있음 |
| `PARTIAL` | 일부 입력만 있어 제한된 근거로 계산됨 |
| `UNKNOWN` | 데이터가 없어 점수를 확정할 수 없음 |
| `STALE` | 갱신 주기를 지나 재확인이 필요함 |

후속 구현에서는 0점과 `UNKNOWN`을 분리하고 UI도 낮은 점수와 데이터 미확인을 다르게 표시해야 한다.

## 5. 원점수

### 5.1 불리언 시설

확인된 `true`는 해당 항목 점수를 부여하고, 확인된 `false`는 0점으로 처리할 수 있다. `null`은 결측이며 `false`가 아니다.

### 5.2 현재 주변 시설 계산

현재 서버는 위경도 bounding box로 후보를 줄인 뒤 MySQL `ST_Distance_Sphere`로 매물 좌표에서 실제 2km 원형 반경 안의 유형별 시설 개수를 센다. 최근접 거리 감쇠는 사용하지 않는다. 좌표가 없을 때도 count 0으로 계산되는 한계가 있다. 반경과 유형별 포화 개수의 정본은 `PetFitScoreCalculator` 상수다.

### 5.3 개수 기반 시설

반경 내 시설 수는 상한을 두어 특정 도심 지역이 점수를 과도하게 지배하지 않도록 한다.

```text
countScore = min(100, nearbyCount / saturationCount × 100)
```

후속으로 거리나 운영 상태를 결합한다면 가중치와 상한을 코드·테스트·문서에서 동일하게 유지한다.

### 5.4 이동·안전

현재 계산기는 `petAllowed`, `hasSafetyGate`, `hasNonSlipFloor`, `hasBalconySafety`, `hasPetWashStation`, `hasSoundproofing` 중 확인된 불리언의 단순 평균을 `petMobilitySafety`로 사용한다. `petAllowed=false`이면 모든 카테고리를 0으로 반환한다. 서로 다른 위험과 편의가 한 점수에 섞이는 현재 기준선의 한계이며, 하나의 값으로 다른 시설을 추정해서는 안 된다.

## 6. 개인화 총점

카테고리 점수 `sᵢ`와 사용자 가중치 `wᵢ`로 계산한다.

```text
total = Σ(sᵢ × wᵢ) / Σ(wᵢ)
```

규칙:

1. 각 저장 가중치는 서버에서 0~100으로 clamp하며, 저장 합계가 꼭 100일 필요는 없다. 계산 시 양수 가중치 합으로 나눈다.
2. 저장된 가중치가 없으면 서버 기본값을 사용한다.
3. 현재 모든 가중치가 0인 요청도 저장되며 총점은 0이 된다. 거부 또는 기본값 복구는 후속 validation 항목이다.
4. nullable 카테고리는 가중 평균에서 제외되지만, 주변 시설 count 0의 데이터 상태는 아직 응답에서 구분되지 않는다.
5. 같은 입력·가중치는 프론트와 백엔드에서 같은 결과를 내야 한다.

### 결측 카테고리 처리

현재 계산은 `available=true`인 카테고리의 양수 가중치만 분모에 넣어 다시 정규화한다. 여기서 분모는 계산용 가중치 합이며 데이터 충족률 API가 아니다.

```text
availableWeightSum = Σ(weight where category available=true and weight>0)
normalizedTotal = Σ(availableScore × weight) / availableWeightSum
```

별도의 데이터 충족률을 계산·노출하고 기준보다 낮을 때 “정보 부족”을 우선 표시하는 동작은 후속 개선 항목이다.

## 7. 기본 가중치

기본값은 코드의 `PetFitWeights.DEFAULT`가 정본이다. 문서에 같은 숫자를 중복해 고정하지 않는다. 기본값의 API 키 순서, 각 값의 0~100 clamp, 양수 가중치 합에 따른 정규화와 all-zero 총점 0을 테스트한다.

사용자가 저장할 수 있는 키:

```json
{
  "access": 15,
  "petMobilitySafety": 20,
  "veterinary": 15,
  "walkingParks": 15,
  "dailyConvenience": 10,
  "petServices": 10,
  "transit": 15
}
```

위 값은 요청 형식 예시이며 운영 기본값을 선언하는 표가 아니다.

## 8. API

| 목적 | 경로 |
|---|---|
| 조건과 가중치로 검색 | `GET /api/pet-fit-search` |
| 매물 점수 조회 | `GET /api/properties/{id}/pet-fit-score` |
| 매물 점수 재계산 | `POST /api/properties/{id}/pet-fit-score/recalculate` |
| 전체 점수 재계산 | `POST /api/pet-fit-score/recalculate-all` |
| 내 가중치 조회 | `GET /api/me/pet-fit-weights` |
| 내 가중치 저장 | `PUT /api/me/pet-fit-weights` |

단건 재계산은 해당 매물 등록자 또는 `ADMIN`, 전체 재계산은 `ADMIN`만 호출한다. 운영 API는 일반 사용자에게 노출하지 않고 서버에서 권한을 검증한다.

## 9. 검색·추천 결합

현재 `/api/pet-fit-search`는 지역 코드·읍면동, 결과 수와 `properties`/`deals` 포함 범위를 받아 저장된 카테고리 점수를 조회한다. 로그인 가중치 적용과 정렬 일부는 프론트에서 수행한다. 일반 검색에서는 `petAllowed=null`인 매물을 “정책 확인 필요” 상태로 유지한다. 보호자의 종류·크기·마릿수 하드 필터, 데이터 충족률, 상세 제외 근거까지 서버 검색 계약에 결합하는 것은 부분 구현이다.

목표 흐름은 거래·가격·지역과 정책 하드 조건을 먼저 적용하고, 사용 가능한 점수를 가중 정렬한 뒤 정책 충돌·미확인·낮은 충족률과 상위 기여 카테고리를 함께 설명하는 것이다.

개인 추천 후보는 일반 검색보다 보수적으로 거른다. `petAllowed=true`가 확인된 매물만 허용하고 `false`·`null`은 제외한다. 허용 정책이더라도 `allowedPetTypes`가 비어 있거나 `DOG`·`CAT`·`OTHER` 밖의 코드를 포함한 경우, `maxPetSize`가 없거나 `ANY`·`SMALL`·`MEDIUM`·`LARGE` 밖인 경우, `maxPetCount`가 비어 있거나 1~20 밖인 경우를 제외한다. 유효한 정책도 프로필의 동물 종류·크기·마릿수와 충돌하면 제외한다. 관심·최근 본 이력은 이 하드 필터를 통과한 후보의 순위와 근거를 보강할 뿐 정책 충돌을 되살리지 않는다.

## 10. 검증

### 단위 테스트

- 모든 카테고리 0/100 경계
- 가중치 정규화와 합계 0 처리
- `null`, `false`, `true` 구분
- 거리 경계와 반경 밖 시설
- nullable 카테고리 제외와 남은 가중치 재정규화
- 같은 입력의 결정적 결과

### 계약 테스트

- category key 철자와 JSON 형태
- `/api/pet-fit-*` 경로
- 저장 후 가중치 재조회
- 비로그인/타인 매물/관리 API 권한
- 프론트 계산과 백엔드 결과 일치

### 데이터 품질

- 시설 분류가 실제 동물병원·펫 서비스인지 검증
- 좌표 누락·중복·폐업·오래된 갱신일 탐지
- 표본 지역에서 거리 계산과 지도 표시 대조

## 11. 이미지 AI 경계

현재 모델의 검출 클래스는 다음 6개뿐이다.

- 냉장고
- 전자레인지
- TV
- 침대
- 세탁기
- 에어컨

별도 엔드포인트는 이미지 종횡비 왜곡을 검사한다. 안전문, 미끄럼 방지 바닥, 발코니, 방음, 펫 세척 시설 또는 반려동물을 검출하지 않는다. 따라서 AI 결과를 펫 적합도 입력으로 사용하지 않는다.

## 12. 사용자 고지

- 점수와 정책은 등록·갱신 시점 이후 달라질 수 있다.
- 계약 전 집주인·중개사에게 허용 조건과 특약을 다시 확인해야 한다.
- 주변 시설 존재는 이용 가능성·품질·반려동물 출입 허용을 보증하지 않는다.
- 펫 적합도는 정보 비교 도구이며 법률·수의학·안전 자문이 아니다.

## 13. 관련 문서

- [핵심 기능](core-features.md)
- [요구사항 정의](../requirements/requirements-definition.md)
- [소프트웨어 명세](../requirements/software-specification.md)
- [ERD](../architecture/erd-mysql.md)
