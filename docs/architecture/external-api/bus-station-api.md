# 국토교통부 TAGO 버스정류소정보조회 API

> `버스정류장 API문서.pdf`를 펫자리 구현 기준으로 재정리한 문서다. 버스정류장 위치와 정류소별 노선 정보를 수집할 때 사용한다.

## 1. 서비스 요약

| 항목 | 내용 |
|---|---|
| 원본 PDF | `버스정류장 API문서.pdf` |
| API 명 | `BusSttnInfoInqireService` |
| 국문명 | 버스정류소정보조회 서비스 |
| Base URL | `http://apis.data.go.kr/1613000/BusSttnInfoInqireService` |
| 프로젝트 환경변수 | `MOLIT_BUS_STATION_INFO_API_BASE_URL` |
| 인증 | `serviceKey` |
| 방식 | REST GET |
| 응답 | XML 또는 JSON (`_type=xml`, `_type=json`) |
| 데이터 갱신 | 일 1회 |
| 평균 응답 | 500ms |
| 초당 최대 트랜잭션 | 30tps |

## 2. 인증과 공통 파라미터

- `apis.data.go.kr` 일반 인증키는 `DATA_GO_KR_SERVICE_KEY_ENCODED` / `DATA_GO_KR_SERVICE_KEY_DECODED` 한 쌍을 공통으로 사용한다.
- 직접 URL 문자열을 조립해 호출하면 인코딩 키를 사용한다.
- `WebClient`, `RestClient`, `UriComponentsBuilder`처럼 query parameter를 자동 인코딩하는 클라이언트는 디코딩 키를 사용한다.
- 문서 샘플의 `serviceKey=인증키`에는 실제 키 값을 문서에 적지 않는다.

| 파라미터 | 필수 | 설명 |
|---|---:|---|
| `serviceKey` | 예 | 공공데이터포털 인증키. |
| `numOfRows` | 아니오 | 한 페이지 결과 수. |
| `pageNo` | 아니오 | 페이지 번호. |
| `_type` | 아니오 | `xml` 또는 `json`. |

## 3. 상세기능 목록

| 오퍼레이션 | Callback URL | 설명 | 펫자리 활용 |
|---|---|---|---|
| `getSttnNoList` | `/getSttnNoList` | 도시코드, 정류소명, 정류소번호로 정류소를 검색 | 정류소명 기반 검색, 정류소 ID 확보 |
| `getCrdntPrxmtSttnList` | `/getCrdntPrxmtSttnList` | WGS84 좌표 기준 반경 500m 내 정류소 조회 | 매물 주변 정류소 수집의 1순위 |
| `getCtyCodeList` | `/getCtyCodeList` | 서비스 가능 도시코드 조회 | cityCode 매핑 테이블 구축 |
| `getSttnThrghRouteList` | `/getSttnThrghRouteList` | 정류소별 경유 노선 조회 | 대중교통 접근성 보조 점수 계산 |

## 4. `getSttnNoList`

### 요청

| 파라미터 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `serviceKey` | 예 | 인증키 | 공공데이터포털 인증키. URL Encode 형태. |
| `numOfRows` | 아니오 | `10` | 한 페이지 결과 수. |
| `pageNo` | 아니오 | `1` | 페이지 번호. |
| `_type` | 아니오 | `xml` | `xml` 또는 `json`. |
| `cityCode` | 예 | `25` | 도시코드. |
| `nodeNm` | 아니오 | `전통시장` | 정류소명. |
| `nodeNo` | 아니오 | `44810` | 정류소번호. |

### 응답

| 필드 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `resultCode` | 예 | `00` | 결과코드. |
| `resultMsg` | 예 | `NORMAL SERVICE` | 결과메시지. |
| `numOfRows` | 예 | `10` | 페이지당 표출 데이터 수. |
| `pageNo` | 예 | `1` | 페이지 번호. |
| `totalCount` | 예 | `1` | 전체 데이터 수. |
| `gpslati` | 예 | `36.43535` | WGS84 위도. |
| `gpslong` | 예 | `127.3863` | WGS84 경도. |
| `nodeid` | 예 | `DJB8001793` | 정류소 ID. 내부 원천 키 후보. |
| `nodenm` | 예 | `송강전통시장` | 정류소명. |
| `nodeno` | 아니오 | `44810` | 정류소번호. |

## 5. `getCrdntPrxmtSttnList`

### 요청

| 파라미터 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `serviceKey` | 예 | 인증키 | 공공데이터포털 인증키. |
| `numOfRows` | 아니오 | `10` | 한 페이지 결과 수. |
| `pageNo` | 아니오 | `1` | 페이지 번호. |
| `_type` | 아니오 | `xml` | `xml` 또는 `json`. |
| `gpsLati` | 예 | `36.3` | WGS84 위도. |
| `gpsLong` | 예 | `127.3` | WGS84 경도. |

### 응답

| 필드 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `resultCode` | 예 | `00` | 결과코드. |
| `resultMsg` | 예 | `NORMAL SERVICE` | 결과메시지. |
| `numOfRows` | 예 | `10` | 페이지당 표출 데이터 수. |
| `pageNo` | 예 | `1` | 페이지 번호. |
| `totalCount` | 예 | `5` | 전체 데이터 수. |
| `gpslati` | 예 | `36.293125` | 정류소 위도. |
| `gpslong` | 예 | `127.30067` | 정류소 경도. |
| `nodeid` | 예 | `DJB8002011` | 정류소 ID. |
| `nodenm` | 예 | `성북 3 통` | 정류소명. |
| `citycode` | 예 | `25` | 도시코드. |

## 6. `getCtyCodeList`

| 구분 | 필드 | 필수 | 샘플 | 설명 |
|---|---|---:|---|---|
| 요청 | `serviceKey` | 예 | 인증키 | 공공데이터포털 인증키. |
| 요청 | `_type` | 아니오 | `xml` | `xml` 또는 `json`. |
| 응답 | `citycode` | 예 | `22` | 도시코드. |
| 응답 | `cityname` | 예 | `대구광역시` | 도시명. |

## 7. `getSttnThrghRouteList`

### 요청

| 파라미터 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `serviceKey` | 예 | 인증키 | 공공데이터포털 인증키. |
| `numOfRows` | 아니오 | `10` | 한 페이지 결과 수. |
| `pageNo` | 아니오 | `1` | 페이지 번호. |
| `_type` | 아니오 | `xml` | `xml` 또는 `json`. |
| `cityCode` | 예 | `25` | 도시코드. |
| `nodeid` | 예 | `DJB8002536` | 정류소 ID. |

### 응답

| 필드 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `routeid` | 예 | `DJB30300050` | 노선 ID. |
| `routeno` | 예 | `121` | 노선번호. |
| `routetp` | 예 | `간선버스` | 노선유형. |
| `endnodenm` | 예 | `대덕대학` | 종점. |
| `startnodenm` | 예 | `탑립동` | 기점. |
| `totalCount` | 예 | `5` | 전체 데이터 수. |

## 8. 펫자리 구현 메모

- 매물 주변 정류소 수집은 `getCrdntPrxmtSttnList`를 우선 사용한다.
- `nodeid`를 원천 정류소 키로 저장하고, `citycode`와 `nodeno`를 보조 식별자로 둔다.
- 정류소 좌표 필드는 응답에서 소문자 `gpslati`, `gpslong`로 온다.
- `getSttnThrghRouteList`는 교통 category를 계산할 때 노선 수, 노선 유형 다양성과 환승 가능성의 입력값으로 쓸 수 있다.
- 문서 Base URL은 `http`지만 프로젝트 환경변수에는 `https://apis.data.go.kr/1613000/BusSttnInfoInqireService`를 우선 둔다.

## 9. 에러 코드

| 코드 | 메시지 | 의미 |
|---|---|---|
| `00` | 정상 | 정상 조회. |
| `1` | `APPLICATION_ERROR` | 어플리케이션 에러. |
| `4` | `HTTP_ERROR` | HTTP 에러. |
| `12` | `NO_OPENAPI_SERVICE_ERROR` | 해당 OpenAPI 서비스 없음 또는 폐기. |
| `20` | `SERVICE_ACCESS_DENIED_ERROR` | 서비스 접근 거부. |
| `22` | `LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR` | 요청 제한 초과. |
| `30` | `SERVICE_KEY_IS_NOT_REGISTERED_ERROR` | 등록되지 않은 서비스키. |
| `31` | `DEADLINE_HAS_EXPIRED_ERROR` | 활용기간 만료. |
| `32` | `UNREGISTERED_IP_ERROR` | 등록되지 않은 IP. |
| `99` | `UNKNOWN_ERROR` | 기타 오류. |
