# 펫자리 외부 API 정리

이 문서는 펫자리 프로젝트에서 사용하는 외부 API와 필요한 환경변수 키 이름을 정리한다.
실제 API Key 값은 이 문서에 적지 않고, 실행용 `.env` 파일에만 보관한다.

> **펫 데이터 경계:** 현재 인벤토리의 사람 대상 병원과 장애인 편의시설은 기존 호환 데이터다. 동물병원, 반려동물 출입 가능 공원, 펫 서비스 전용 connector가 실제 구현되기 전에는 펫 적합도 원천으로 표시하지 않는다.

## 1. 지도 API

### 1.1 Kakao 지도 Web API

| 항목 | 내용 |
|---|---|
| 서비스 | Kakao 지도 JavaScript SDK |
| 환경변수 | `VITE_KAKAO_MAP_APP_KEY` |
| 사용 위치 | `frontend/.env.local`, `frontend/src/utils/kakaoMap.js` |
| 노출 여부 | 프론트엔드 지도 SDK 로딩에 사용되므로 브라우저에 노출될 수 있음 |
| 용도 | 지도 렌더링, 지도 타입 전환, Places 카테고리 검색 |

설명:

- Kakao 지도 JavaScript 키는 Vite 프론트엔드에서 읽어야 하므로 `VITE_` 접두사를 붙인다.
- 현재 지도 페이지는 Kakao Places `categorySearch`로 사람 대상 병원(`HP8`), 약국(`PM9`), 지하철역(`SW8`)을 조회할 수 있다. `HP8`을 동물병원으로 간주하지 않는다.
- 프론트엔드에 노출되는 키이므로 Kakao Developers에서 Web 플랫폼 도메인을 반드시 등록한다.
- 실제 키 값은 `frontend/.env.local`에만 둔다.

## 2. 주소 API

### 2.1 Kakao Local REST API

| 항목 | 내용 |
|---|---|
| 서비스 | Kakao Local REST API |
| 환경변수 | `KAKAO_REST_API_KEY` |
| 사용 위치 | `backend/.env` |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 주소 검색, 주소-좌표 변환, 좌표-주소 변환, 장소 검색 |

설명:

- 매물 주소를 위도/경도로 변환하거나, 좌표를 주소/행정구역으로 변환할 때 사용한다.
- REST API 키는 서버에서만 호출해야 한다.
- 프론트엔드에서 직접 Kakao Local API를 호출하지 않는다.

### 2.2 도로명주소 검색 API

| 항목 | 내용 |
|---|---|
| 서비스 | 도로명주소 검색 API |
| 환경변수 | `JUSO_CONFIRM_KEY` |
| 사용 위치 | `backend/.env` |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하지 않는 편이 안전함 |
| 용도 | 매물 등록 주소 검색, 도로명주소 정규화, 법정동/행정구역 매핑 보조 |

설명:

- 사용자가 입력한 주소를 표준 도로명주소로 정규화하는 데 사용한다.
- 주소 데이터는 개인정보와 연결될 수 있으므로 백엔드에서 호출하고 필요한 값만 프론트엔드로 내려준다.

## 3. 공공데이터 API

### 3.1 한국사회보장정보원 장애인편의시설 현황

| 항목 | 내용 |
|---|---|
| 서비스 | 한국사회보장정보원 장애인편의시설 현황 |
| Base URL | `DISABLED_FACILITY_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 기존 일반 생활정보 호환 수집. 펫 적합도에는 사용하지 않음 |

설명:

- 이전 기준선 호환을 위해 배치·테이블을 보존한 공공데이터다. 펫 시설 또는 펫 적합도 핵심 데이터가 아니다.
- API 호출 방식에 따라 인코딩 키 또는 디코딩 키 중 하나를 사용한다.
- `apis.data.go.kr` 일반 인증키는 활용신청한 API가 같은 키 쌍을 공유하므로 서비스별 키 변수를 만들지 않는다.
- 수집한 시설명, 주소, 좌표는 원천 유형을 보존하며 `VETERINARY`, `WALKING_PARK`, `PET_SERVICE`로 재분류하지 않는다.
- 상세 요약은 [`disabled-facility-api.md`](disabled-facility-api.md), 원본 PDF는 [`장애인편의시설 API문서.pdf`](장애인편의시설%20API문서.pdf)를 참조한다.

### 3.2 건강보험심사평가원 병원정보서비스 v2

| 항목 | 내용 |
|---|---|
| 서비스 | 건강보험심사평가원 병원정보서비스 v2 |
| End Point | `https://apis.data.go.kr/B551182/hospInfoServicev2` |
| Base URL | `HIRA_HOSP_INFO_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML 중심 |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 사람 대상 병원 목록·상세 정보 조회. 동물병원 점수에는 사용하지 않음 |

설명:

- Kakao Places의 `HP8`은 지도 화면에서 가까운 병원을 빠르게 표시하는 용도다.
- 병원정보서비스 v2는 사람 대상 병원 정보를 수집·검증하거나 내부 DB에 정규화해 저장할 때 사용한다. 수의 의료기관 데이터가 아니다.
- 직접 URL을 조립해 호출할 때는 인코딩 인증키를 사용하고, HTTP 클라이언트가 query parameter를 자동 인코딩할 때는 디코딩 인증키를 사용한다.
- `apis.data.go.kr` 일반 인증키는 활용신청한 API가 같은 키 쌍을 공유하므로 서비스별 키 변수를 만들지 않는다.
- 상세 요약은 [`hospital-info-api.md`](hospital-info-api.md), 원본 PDF는 [`병원정보서비스 API문서.pdf`](병원정보서비스%20API문서.pdf)를 참조한다.

### 3.3 국토교통부 건축HUB 건축물대장정보 서비스

| 항목 | 내용 |
|---|---|
| 서비스 | 국토교통부 건축HUB 건축물대장정보 서비스 |
| End Point | `https://apis.data.go.kr/1613000/BldRgstHubService` |
| Base URL | `MOLIT_BLD_RGST_HUB_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML 중심 |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 건축물대장 기반 면적 정보, 엘리베이터 유무 확인 |

설명:

- 매물 주소 또는 법정동/지번 정보를 기준으로 건축물대장 정보를 조회할 때 사용한다.
- 펫자리에서는 전용면적·연면적과 엘리베이터 수를 매물 정보와 `access` category 보강에 활용한다. 건축물대장만으로 펫 정책·안전문·바닥·방음을 추정하지 않는다.
- 호출 파라미터는 API 세부 오퍼레이션에 따라 달라질 수 있으므로, 구현 시 원본 문서의 건축물대장 조회 항목과 시군구코드/통합분류코드 매핑을 함께 확인한다.
- 직접 URL을 조립해 호출할 때는 인코딩 인증키를 사용하고, HTTP 클라이언트가 query parameter를 자동 인코딩할 때는 디코딩 인증키를 사용한다.
- `apis.data.go.kr` 일반 인증키는 활용신청한 API가 같은 키 쌍을 공유하므로 서비스별 키 변수를 만들지 않는다.
- 상세 요약은 [`국토교통부_면적 API문서/building-register-api.md`](국토교통부_면적%20API문서/building-register-api.md), 코드표는 [`국토교통부_면적 API문서/sigungu-integrated-category-codes.md`](국토교통부_면적%20API문서/sigungu-integrated-category-codes.md)를 참조한다.
- 원본 PDF는 [`국토교통부_면적 API문서/국토교통부_면적 API문서.pdf`](국토교통부_면적%20API문서/국토교통부_면적%20API문서.pdf)와 [`국토교통부_면적 API문서/시군구코드에 따른 통합분류코드 목록.pdf`](국토교통부_면적%20API문서/시군구코드에%20따른%20통합분류코드%20목록.pdf)를 참조한다.

### 3.4 국토교통부 버스정류소정보조회 서비스

| 항목 | 내용 |
|---|---|
| 서비스 | 국토교통부 버스정류소정보조회 서비스 |
| End Point | `https://apis.data.go.kr/1613000/BusSttnInfoInqireService` |
| Base URL | `MOLIT_BUS_STATION_INFO_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML 중심 |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 버스정류장 위치·식별 정보 조회, 매물 주변 대중교통 접근성 데이터 구축 |

설명:

- 매물 주변의 버스정류장 위치와 정류장 식별 정보를 수집할 때 사용한다.
- 펫자리에서는 지도 표시와 대중교통 접근성 판단 보조 데이터로 활용한다.
- 호출 파라미터와 세부 오퍼레이션은 API 원본 문서를 기준으로 구현한다.
- 직접 URL을 조립해 호출할 때는 인코딩 인증키를 사용하고, HTTP 클라이언트가 query parameter를 자동 인코딩할 때는 디코딩 인증키를 사용한다.
- `getCtyCodeList`, `getSttnNoList`, `getCrdntPrxmtSttnList` 계열 조회를 우선 사용한다.
- `apis.data.go.kr` 일반 인증키는 활용신청한 API가 같은 키 쌍을 공유하므로 서비스별 키 변수를 만들지 않는다.
- 상세 요약은 [`bus-station-api.md`](bus-station-api.md), 원본 PDF는 [`버스정류장 API문서.pdf`](버스정류장%20API문서.pdf)를 참조한다.

### 3.5 국토교통부 아파트 매매 실거래가 상세 자료

| 항목 | 내용 |
|---|---|
| 서비스 | 국토교통부 아파트 매매 실거래가 상세 자료 |
| End Point | `https://apis.data.go.kr/1613000/RTMSDataSvcAptTradeDev` |
| Base URL | `MOLIT_APT_TRADE_DEV_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 주요 오퍼레이션 | `getRTMSDataSvcAptTradeDev` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 법정동 코드와 계약년월 기준 아파트 매매 실거래가 상세 조회 |

설명:

- 저장 지역 검색과 매물 시세 비교 기능의 공식 거래 데이터 원천으로 사용한다.
- 요청은 법정동 코드 앞 5자리와 계약년월 6자리를 기준으로 구성한다.
- 개인정보 보호 정책상 공개 필드가 제한될 수 있으므로 내부 저장 시 원본 응답 필드를 그대로 도메인 필드로 확정하지 않는다.
- 상세 요약은 [`apt-trade-dev-api.md`](apt-trade-dev-api.md), 원본 PDF는 [`아파트 매매 실거래가 상세자료 기술문서.pdf`](아파트%20매매%20실거래가%20상세자료%20기술문서.pdf)를 참조한다.

### 3.6 국토교통부 아파트 전월세 실거래가 자료

| 항목 | 내용 |
|---|---|
| 서비스 | 국토교통부 아파트 전월세 실거래가 자료 |
| End Point | `https://apis.data.go.kr/1613000/RTMSDataSvcAptRent` |
| Base URL | `MOLIT_APT_RENT_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 주요 오퍼레이션 | `getRTMSDataSvcAptRent` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 법정동 코드와 계약년월 기준 아파트 전월세 실거래가 조회 |

설명:

- 월세·전세 조건을 함께 비교해야 하므로 매매 데이터와 별도 원천으로 관리한다.
- `dealAmount`, `deposit`, `monthlyRent`처럼 거래 유형에 따라 의미가 다른 필드는 정규화 단계에서 명확히 분리한다. 원문의 만원 단위 문자열은 `× 10,000`하여 `transaction_deals`에 원(KRW) 단위로 저장한다.
- 상세 요약은 [`apt-rent-api.md`](apt-rent-api.md), 원본 PDF는 [`아파트 전월세 실거래가 자료 기술문서.pdf`](아파트%20전월세%20실거래가%20자료%20기술문서.pdf)를 참조한다.

### 3.7 국토교통부 연립다세대 매매 실거래가 자료

| 항목 | 내용 |
|---|---|
| 서비스 | 국토교통부 연립다세대 매매 실거래가 자료 |
| End Point | `https://apis.data.go.kr/1613000/RTMSDataSvcRHTrade` |
| Base URL | `MOLIT_ROW_HOUSE_TRADE_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 주요 오퍼레이션 | `getRTMSDataSvcRHTrade` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 법정동 코드와 계약년월 기준 연립다세대 매매 실거래가 조회 |

설명:

- 펫자리의 대상 매물은 아파트 외 주거 유형을 포함하므로 연립다세대 매매 데이터도 별도 수집 대상으로 둔다.
- 아파트 데이터와 건물 유형, 면적, 층, 주소 필드 정규화 규칙을 공유하되 원본 서비스명은 보존한다.
- 상세 요약은 [`row-house-trade-api.md`](row-house-trade-api.md), 원본 PDF는 [`연립다세대 매매 실거래가 자료 기술문서.pdf`](연립다세대%20매매%20실거래가%20자료%20기술문서.pdf)를 참조한다.

### 3.8 국토교통부 연립다세대 전월세 실거래가 자료

| 항목 | 내용 |
|---|---|
| 서비스 | 국토교통부 연립다세대 전월세 실거래가 자료 |
| End Point | `https://apis.data.go.kr/1613000/RTMSDataSvcRHRent` |
| Base URL | `MOLIT_ROW_HOUSE_RENT_API_BASE_URL` |
| 인코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_ENCODED` |
| 디코딩 인증키 | `DATA_GO_KR_SERVICE_KEY_DECODED` |
| 주요 오퍼레이션 | `getRTMSDataSvcRHRent` |
| 사용 위치 | `backend/.env` |
| 응답 형식 | REST, XML |
| 노출 여부 | 백엔드 전용. 브라우저에 노출하면 안 됨 |
| 용도 | 법정동 코드와 계약년월 기준 연립다세대 전월세 실거래가 조회 |

설명:

- 전월세 실거래가는 보증금과 월세를 분리해 저장한다.
- 연립다세대 전월세의 동/호 정보는 제공되지 않을 수 있으므로 주소 매칭 정확도를 과신하지 않는다.
- 상세 요약은 [`row-house-rent-api.md`](row-house-rent-api.md), 원본 PDF는 [`연립다세대 전월세 실거래가 자료 기술문서.pdf`](연립다세대%20전월세%20실거래가%20자료%20기술문서.pdf)를 참조한다.

## 4. Key 관리 원칙

- 실제 API Key 값은 이 문서에 적지 않는다.
- 프론트엔드에서 필요한 공개형 키는 `frontend/.env.local`에 둔다.
- 백엔드 전용 키는 `backend/.env`에 둔다.
- `apis.data.go.kr` 서비스는 `DATA_GO_KR_SERVICE_KEY_ENCODED` / `DATA_GO_KR_SERVICE_KEY_DECODED` 한 쌍만 둔다.
- 직접 URL 문자열을 조립하면 인코딩 키를 쓰고, HTTP 클라이언트가 쿼리 파라미터를 자동 인코딩하면 디코딩 키를 쓴다.
- `.env`, `.env.*` 파일은 Git에 커밋하지 않는다.
- 프론트엔드 키는 도메인 제한을 걸고, 백엔드 키는 서버 환경변수 또는 배포 Secret으로 관리한다.
