# 아파트 전월세 실거래가 자료 API

> 국토교통부 아파트 전월세 실거래가 PDF를 Markdown으로 정리한 문서다. 펫자리에서는 아파트 임대 매물의 보증금, 월세, 계약기간, 갱신요구권 사용 여부, 이전 계약 조건을 보강하는 외부 데이터로 사용한다.

## 1. 원본 문서

| 항목 | 내용 |
|---|---|
| 원본 PDF | [아파트 전월세 실거래가 자료 기술문서.pdf](아파트%20전월세%20실거래가%20자료%20기술문서.pdf) |
| 제공기관 | 국토교통부 |
| 서비스명 | 국토교통부 아파트 전월세 실거래가 자료 API |
| 서비스 ID | `RTMSDataSvcAptRent` |
| 현재 문서화 기준 | PDF 추출본 기준 |

## 2. 엔드포인트

| 구분 | 값 |
|---|---|
| Base URL | `https://apis.data.go.kr/1613000/RTMSDataSvcAptRent` |
| Operation | `getRTMSDataSvcAptRent` |
| 호출 방식 | `GET` |
| 응답 형식 | XML 기본, 공공데이터포털 설정에 따라 JSON 가능 여부 확인 필요 |
| 환경변수 | `MOLIT_APT_RENT_API_BASE_URL` |

```text
https://apis.data.go.kr/1613000/RTMSDataSvcAptRent/getRTMSDataSvcAptRent?serviceKey={serviceKey}&LAWD_CD=11110&DEAL_YMD=201512
```

## 3. 인증 키 규칙

| 항목 | 정리 |
|---|---|
| 키 파라미터 | `serviceKey` |
| 키 종류 | 공공데이터포털 일반 인증키 |
| 인코딩 규칙 | 브라우저나 완성 URL에 직접 붙일 때는 encoded key를 쓸 수 있다. HTTP 클라이언트가 query encoding을 수행하면 decoded key를 넣어야 중복 인코딩을 피한다. |
| 프로젝트 규칙 | `http://apis.data.go.kr/` 계열의 encoded key와 decoded key 값은 현재 동일한 값으로 취급한다. 그래도 코드에서는 한 곳의 환경변수만 참조해 중복 설정을 피한다. |

## 4. 요청 파라미터

| 이름 | 필수 | 예시 | 설명 |
|---|---|---|---|
| `serviceKey` | Y | `...` | 공공데이터포털 인증키 |
| `LAWD_CD` | Y | `11110` | 지역코드. 법정동코드 10자리 중 앞 5자리 시군구 코드 |
| `DEAL_YMD` | Y | `201512` | 계약년월. `yyyyMM` 6자리 |
| `pageNo` | N | `1` | 페이지 번호. 대량 조회에서는 명시 권장 |
| `numOfRows` | N | `100` | 한 페이지 결과 수. 대량 조회에서는 명시 권장 |

## 5. 응답 구조

| 경로 | 의미 |
|---|---|
| `response/header/resultCode` | 결과 코드 |
| `response/header/resultMsg` | 결과 메시지 |
| `response/body/items/item` | 전월세 실거래 행 목록 |
| `response/body/numOfRows` | 페이지 크기 |
| `response/body/pageNo` | 현재 페이지 |
| `response/body/totalCount` | 전체 건수 |

## 6. 주요 응답 필드

| 필드 | 설명 | 펫자리 처리 기준 |
|---|---|---|
| `sggCd` | 법정동 시군구 코드 | `LAWD_CD`와 매칭 |
| `umdNm` | 법정동명 | 주소 표시와 매칭 보조 |
| `aptNm` | 아파트명 | 단지명 매칭 |
| `jibun` | 지번 | 매물 주소 매칭 |
| `aptSeq` | 아파트 일련번호 | 가능하면 외부 식별자 후보로 저장 |
| `excluUseAr` | 전용면적 | 숫자형 면적으로 정규화 |
| `dealYear` | 계약 연도 | 거래일 구성 |
| `dealMonth` | 계약 월 | 거래일 구성 |
| `dealDay` | 계약 일 | 거래일 구성 |
| `deposit` | 보증금액 | 만원 단위 문자열. 쉼표 제거 후 숫자 변환 |
| `monthlyRent` | 월세금액 | 만원 단위 문자열. `0`이어도 전세 여부는 계약 유형과 함께 판단 |
| `floor` | 거래 층 | 층수 비교와 표시 |
| `buildYear` | 건축년도 | 건물 노후도 참고 |
| `contractTerm` | 계약기간 | 임대 조건 표시 |
| `contractType` | 계약구분 | 신규/갱신 등 구분 |
| `useRRRight` | 갱신요구권 사용 여부 | 임대 조건 표시 |
| `preDeposit` | 종전계약 보증금 | 갱신 거래 비교 |
| `preMonthlyRent` | 종전계약 월세 | 갱신 거래 비교 |
| `roadnm` | 도로명 | 도로명주소 매칭 |
| `roadnmsggcd` | 도로명 시군구 코드 | 도로명주소 정규화 |
| `roadnmcd` | 도로명 코드 | 도로명주소 정규화 |
| `roadnmseq` | 도로명 일련번호 | 도로명주소 정규화 |
| `roadnmbcd` | 도로명 지상/지하 코드 | 도로명주소 정규화 |
| `roadnmbonbun` | 도로명 건물 본번 | 도로명주소 정규화 |
| `roadnmbubun` | 도로명 건물 부번 | 도로명주소 정규화 |

## 7. 오류 코드

| 코드 | 의미 |
|---|---|
| `000` | 정상 |
| `04` | HTTP Error |
| `10` | 잘못된 요청 파라미터 |
| `11` | 필수 요청 파라미터 누락 |
| `12` | 해당 오픈API 서비스 없음 |
| `20` | 서비스 접근 거부 |
| `22` | 서비스 요청 제한 횟수 초과 |
| `30` | 등록되지 않은 서비스 키 |
| `31` | 기한 만료된 서비스 키 |
| `32` | 등록되지 않은 IP |

## 8. 구현 메모

| 주제 | 처리 |
|---|---|
| 금액 단위 | 원문 `deposit`, `monthlyRent`, `preDeposit`, `preMonthlyRent`는 만원 단위 문자열. 쉼표를 제거한 뒤 실제 저장 필드는 `× 10,000`하여 원(KRW) 단위로 정규화 |
| 전세/월세 구분 | `monthlyRent = 0`만으로 전세를 단정하지 말고 `contractType`, 원문 구분, 표시 정책과 함께 판단 |
| 갱신 정보 | `useRRRight`, `preDeposit`, `preMonthlyRent`는 비어 있을 수 있으므로 nullable 처리 |
| 주소 매칭 | `aptSeq` 우선, 보조로 `sggCd + umdNm + jibun + aptNm + excluUseAr + floor` 조합 사용 |
| PDF 품질 | 일부 표 셀의 줄바꿈과 예시값이 추출 과정에서 어긋나므로 실제 응답 샘플로 필드 의미를 최종 검증해야 한다 |
