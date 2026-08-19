# 건강보험심사평가원 병원정보서비스 API

> `병원정보서비스 API문서.pdf`를 기존 일반 병원 배치 호환을 위해 정리한 문서다. 사람 대상 의료기관 API이며 동물병원(`VETERINARY`) 데이터가 아니다. 원본 PDF와 현재 v2 설정의 operation 차이를 구현 전에 확인한다.

## 1. 서비스 요약

| 항목 | 내용 |
|---|---|
| 원본 PDF | `병원정보서비스 API문서.pdf` |
| PDF 기준 Base URL | `http://apis.data.go.kr/B551182/hospInfoService1` |
| PDF 기준 오퍼레이션 | `getHospBasisList1` |
| 프로젝트 기준 Base URL | `https://apis.data.go.kr/B551182/hospInfoServicev2` |
| 프로젝트 기준 오퍼레이션 | `getHospBasisList` |
| 프로젝트 환경변수 | `HIRA_HOSP_INFO_API_BASE_URL`, `HIRA_HOSP_INFO_OPERATION` |
| 인증 | `ServiceKey` 또는 `serviceKey` |
| 방식 | REST GET |
| 응답 | XML. JSON 요청 시 `_type=json` 추가 가능 |
| 평균 응답 | 500ms |
| 초당 최대 트랜잭션 | 30tps |

## 2. 인증

- `apis.data.go.kr` 일반 인증키는 `DATA_GO_KR_SERVICE_KEY_ENCODED` / `DATA_GO_KR_SERVICE_KEY_DECODED` 한 쌍을 공통으로 사용한다.
- 직접 URL 문자열을 조립해 호출하면 인코딩 키를 사용한다.
- HTTP 클라이언트가 query parameter를 자동 인코딩하면 디코딩 키를 사용한다.
- PDF는 `ServiceKey` 대문자 표기를 사용하지만, 프로젝트 구현은 실제 호출 대상 문서와 샘플 응답을 확인해 `serviceKey` 허용 여부를 검증한다.

## 3. 오퍼레이션

| 오퍼레이션 | 문서명 | 설명 | 펫자리 활용 |
|---|---|---|---|
| `getHospBasisList1` | 병원기본목록 | 병원 기본정보 제공 | PDF 원본 기준 |
| `getHospBasisList` | 병원기본목록 | 병원 기본정보 제공 | 현재 프로젝트 v2 설정 기준 |

## 4. 요청 파라미터

| 파라미터 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `ServiceKey` | 예 | 인증키 | 공공데이터포털 인증키. PDF는 대문자 `S` 표기. |
| `pageNo` | 아니오 | `1` | 페이지 번호. |
| `numOfRows` | 아니오 | `10` | 한 페이지 결과 수. |
| `sidoCd` | 아니오 | `110000` | 시도코드. |
| `sgguCd` | 아니오 | `110019` | 시군구코드. |
| `emdongNm` | 아니오 | `신내동` | 읍면동명. |
| `yadmNm` | 아니오 | `서울의료원` | 병원명. UTF-8 인코딩 필요. |
| `zipCd` | 아니오 | `2010` | 분류코드. 예: 2010 종합병원, 2030 병원, 2040 요양병원. |
| `clCd` | 아니오 | `11` | 종별코드. 예: 01 상급종합병원, 11 종합병원, 21 병원. |
| `dgsbjtCd` | 아니오 | `01` | 진료과목코드. 예: 01 내과, 11 소아청소년과, 21 재활의학과. |
| `xPos` | 아니오 | `127.09854004628151` | 경도. 반경 검색 기준 좌표. |
| `yPos` | 아니오 | `37.6132113197367` | 위도. 반경 검색 기준 좌표. |
| `radius` | 아니오 | `3000` | 반경, 미터 단위. |

## 5. 응답 필드

| 필드 | 필수 | 샘플 | 설명 |
|---|---:|---|---|
| `resultCode` | 예 | `00` | 결과코드. |
| `resultMsg` | 예 | `NORMAL SERVICE.` | 결과메시지. |
| `numOfRows` | 아니오 | `10` | 한 페이지 결과 수. |
| `pageNo` | 아니오 | `1` | 페이지 번호. |
| `totalCount` | 아니오 | `2` | 조회 데이터 총 건수. |
| `ykiho` | 예 | 생략 | 암호화된 요양기호. 원천 키 후보. |
| `yadmNm` | 아니오 | `서울특별시서울의료원` | 병원명. |
| `clCd` | 아니오 | `11` | 종별코드. |
| `clCdNm` | 아니오 | `종합병원` | 종별코드명. |
| `sidoCd` | 아니오 | `110000` | 시도코드. |
| `sidoCdNm` | 아니오 | `서울` | 시도명. |
| `sgguCd` | 아니오 | `110019` | 시군구코드. |
| `sgguCdNm` | 아니오 | `중랑구` | 시군구명. |
| `emdongNm` | 아니오 | `신내동` | 읍면동명. |
| `postNo` | 아니오 | `02053` | 우편번호. |
| `addr` | 아니오 | `서울특별시 중랑구 신내로 156` | 주소. |
| `telno` | 아니오 | `02-2276-7000` | 전화번호. |
| `hospUrl` | 아니오 | URL | 홈페이지. |
| `estbDd` | 아니오 | `20110309` | 개설일자. |
| `drTotCnt` | 아니오 | `227` | 의사 총수. |
| `XPos` | 아니오 | `127.09854004628151` | 경도. 응답은 대문자 `XPos`. |
| `YPos` | 아니오 | `37.6132113197367` | 위도. 응답은 대문자 `YPos`. |
| `distance` | 아니오 | `0` | 검색 기준 좌표와의 거리, 미터 단위. |

## 6. 주요 코드

| 코드 | 의미 |
|---|---|
| `zipCd=2010` | 종합병원 |
| `zipCd=2030` | 병원 |
| `zipCd=2040` | 요양병원 |
| `zipCd=2050` | 치과 |
| `zipCd=2060` | 한방 |
| `zipCd=2070` | 의원 |
| `zipCd=2080` | 보건기관 |
| `clCd=01` | 상급종합병원 |
| `clCd=11` | 종합병원 |
| `clCd=21` | 병원 |
| `dgsbjtCd=21` | 재활의학과 |
| `dgsbjtCd=24` | 응급의학과 |

## 7. 펫자리 구현 메모

- 사람 대상 병원 지도 조회는 좌표 반경 검색(`xPos`, `yPos`, `radius`)을 우선 사용할 수 있다. 펫 적합도에는 사용하지 않는다.
- HIRA 응답은 `XPos=경도`, `YPos=위도`다. 내부 표준 필드는 `longitude`, `latitude`로 저장한다.
- 기존 코드의 `HiraHospitalProperties`는 디코딩 키를 주입받아 HTTP 클라이언트가 query parameter를 인코딩하는 방식을 전제한다.
- PDF가 오래된 `service1` 문서라서 endpoint와 operation suffix `1`이 현재 프로젝트 설정과 다를 수 있다.

## 8. 에러 코드

| 코드 | 메시지 | 의미 |
|---|---|---|
| `00` | `NORMAL SERVICE` | 정상 조회. |
| `04` | `HTTP_ERROR` | HTTP 에러. |
| `10` | `INVALID_REQUEST_PARAMETER_ERROR` | 잘못된 요청 파라미터. |
| `11` | `NO_MANDATORY_REQUEST_PARAMETERS_ERROR` | 필수 요청 파라미터 누락. |
| `12` | `NO_OPENAPI_SERVICE_ERROR` | 서비스 없음 또는 폐기. |
| `20` | `SERVICE_ACCESS_DENIED_ERROR` | 접근 거부. |
| `21` | `TEMPORARILY_DISABLE_THE_SERVICEKEY_ERROR` | 일시적으로 사용할 수 없는 서비스키. |
| `22` | `LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR` | 요청 제한 초과. |
| `30` | `SERVICE_KEY_IS_NOT_REGISTERED_ERROR` | 등록되지 않은 서비스키. |
| `31` | `DEADLINE_HAS_EXPIRED_ERROR` | 활용기간 만료. |
| `32` | `UNREGISTERED_IP_ERROR` | 등록되지 않은 IP. |
| `99` | `UNKNOWN_ERROR` | 기타 오류. |
