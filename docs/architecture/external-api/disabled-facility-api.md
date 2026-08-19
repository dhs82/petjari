# 한국사회보장정보원 장애인편의시설 API

> `장애인편의시설 API문서.pdf`를 기존 배치 호환을 위해 정리한 역사적 API 요약이다. 펫 시설 또는 펫 적합도 원천이 아니다.

## 1. 서비스 요약

| 항목 | 내용 |
|---|---|
| 원본 PDF | `장애인편의시설 API문서.pdf` |
| API 명 | `DisabledPersonConvenientFacility` |
| 국문명 | 장애인 편의시설 |
| Base URL | `http://apis.data.go.kr/B554287/DisabledPersonConvenientFacility` |
| 프로젝트 환경변수 | `DISABLED_FACILITY_API_BASE_URL` |
| 인증 | `serviceKey` |
| 방식 | REST GET |
| 응답 | XML |
| 데이터 갱신 | 일 1회 |
| 평균 응답 | 500ms |
| 초당 최대 트랜잭션 | 30tps |

## 2. 인증

- `apis.data.go.kr` 일반 인증키는 `DATA_GO_KR_SERVICE_KEY_ENCODED` / `DATA_GO_KR_SERVICE_KEY_DECODED` 한 쌍을 공통으로 사용한다.
- 직접 URL 문자열을 조립해 호출하면 인코딩 키를 사용한다.
- HTTP 클라이언트가 query parameter를 자동 인코딩하면 디코딩 키를 사용한다.
- 문서 샘플의 `serviceKey=인증키`에는 실제 키 값을 문서에 적지 않는다.

## 3. 상세기능 목록

| 오퍼레이션 | Callback URL | 설명 | 펫자리 활용 |
|---|---|---|---|
| `getDisConvFaclList` | `/getDisConvFaclList` | 시설명, 시도, 시군구, 도로명, 시설유형으로 장애인편의시설 목록 조회 | 기존 일반 생활정보 배치 호환 |
| `getFacInfoOpenApiJpEvalInfoList` | `/getFacInfoOpenApiJpEvalInfoList` | 시설 ID로 특정 장애인편의시설의 기구표 목록 조회 | 승강기, 장애인화장실, 주출입구 접근로 등 상세 편의시설 확인 |

## 4. `getDisConvFaclList`

### 요청

| 파라미터 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `serviceKey` | 예 | 인증키 | 공공데이터포털 인증키. URL Encode 형태. |
| `pageNo` | 아니오 | `1` | 페이지 번호. 미입력 시 1. |
| `numOfRows` | 아니오 | `20` | 시설 목록 최대 수. 기본 20, 최대 1000. |
| `faclNm` | 아니오 | `서산제일교회` | 시설명. |
| `siDoNm` | 아니오 | `충청남도` | 시도명. |
| `cggNm` | 아니오 | `서산시` | 시군구명. |
| `roadNm` | 아니오 | `남부순환로 968` | 도로명. |
| `faclTyCd` | 아니오 | `노인복지시설` | 장애인편의시설 용도 구분 코드표 참조. 다건 검색은 쉼표 구분. |

### 응답

| 필드 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `totalCount` | 예 | `1` | 총 건수. |
| `resultCode` | 예 | `0` | 결과코드. |
| `resultMessage` | 예 | `SUCCESS` | 결과메시지. |
| `estbDate` | 아니오 | `20050517` | 설립일자. |
| `faclInfId` | 예 | `20155780338` | 관리순번. |
| `faclLat` | 아니오 | `36.76287194` | 시설 위도. |
| `faclLng` | 아니오 | `126.4538349` | 시설 경도. |
| `faclNm` | 예 | `서산제일교회` | 시설명. |
| `faclTyCd` | 예 | `노인복지시설` | 시설유형. |
| `lcMnad` | 아니오 | `충청남도 서산시 남부순환로 968` | 시설 기본주소. |
| `salStaDivCd` | 예 | `Y` | 영업상태 구분코드. `Y` 영업, `N` 폐업. |
| `salStaNm` | 예 | `영업` | 영업상태명. |
| `wfcltDivCd` | 예 | `017` | 복지로 관리 시설 구분코드. 문서상 017 고정. |
| `wfcltId` | 예 | `4421010800-1-01490001` | 시설 ID. 상세 조회 키. |

## 5. `getFacInfoOpenApiJpEvalInfoList`

### 요청

| 파라미터 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `serviceKey` | 예 | 인증키 | 공공데이터포털 인증키. URL Encode 형태. |
| `wfcltId` | 예 | `4421010800-1-01490001` | 목록 조회 응답의 시설 ID. |

### 응답

| 필드 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `resultCode` | 예 | `0` | 결과코드. |
| `resultMessage` | 예 | `SUCCESS` | 결과메시지. |
| `evalInfo` | 아니오 | `승강기, 장애인사용가능화장실, ...` | 해당 시설의 기구표 목록. |
| `faclNm` | 예 | `서산제일교회` | 시설명. |
| `wfcltId` | 예 | `4421010800-1-01490001` | 시설 ID. |

## 6. 기구표 목록 코드

| 항목 | 의미 |
|---|---|
| 주출입구 접근로 | 주출입구까지 접근 가능한 경로 정보. |
| 주출입구 높이차이 제거 | 단차 제거 또는 경사로 관련 정보. |
| 주출입구(문) | 출입문 접근성 정보. |
| 승강기 | 엘리베이터 보유 여부. |
| 장애인전용주차구역 | 장애인 전용 주차구역 여부. |
| 장애인사용가능화장실 | 장애인 사용 가능 화장실 여부. |

## 7. 펫자리 구현 메모

- 목록 조회로 `wfcltId`, 좌표, 주소를 수집한 뒤 상세 조회로 `evalInfo`를 보강한다.
- `faclLat`, `faclLng`가 누락될 수 있으므로 주소 기반 지오코딩 fallback을 둔다.
- `salStaDivCd=N` 또는 `salStaNm=폐업` 데이터는 사용자 노출 대상에서 제외한다.
- `evalInfo`는 쉼표 구분 문자열로 오므로 내부 저장 시 별도 편의시설 타입 테이블 또는 JSON 배열로 정규화한다.

## 8. 에러 코드

| 코드 | 메시지 | 의미 |
|---|---|---|
| `0` | `SUCCESS` | 정상 조회. |
| `04` | `HTTP_ERROR` | HTTP_ERROR. |
| `10` | `INVALID_REQUEST_PARAMETER_ERROR` | 잘못된 요청 파라미터. |
| `12` | `NO_OPENAPI_SERVICE_ERROR` | 해당 OpenAPI 서비스 없음 또는 폐기. |
| `20` | `SERVICE_ACCESS_DENIED_ERROR` | 서비스 접근 거부. |
| `22` | `LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR` | 요청 제한 초과. |
| `30` | `SERVICE_KEY_IS_NOT_REGISTERED_ERROR` | 등록되지 않은 서비스키. |
| `31` | `DEADLINE_HAS_EXPIRED_ERROR` | 활용기간 만료. |
| `99` | `UNKNOWN_ERROR` | 기타 오류. |
