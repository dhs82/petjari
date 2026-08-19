# 연립다세대 매매 실거래가 자료 API

> 국토교통부 연립다세대 매매 실거래가 PDF를 Markdown으로 정리한 문서다. 펫자리에서는 연립주택과 다세대주택 매매 매물의 실거래 가격, 전용면적, 대지권면적, 층, 건축연도, 거래취소 여부를 보강하는 외부 데이터로 사용한다.

## 1. 원본 문서

| 항목 | 내용 |
|---|---|
| 원본 PDF | [연립다세대 매매 실거래가 자료 기술문서.pdf](연립다세대%20매매%20실거래가%20자료%20기술문서.pdf) |
| 제공기관 | 국토교통부 |
| 서비스명 | 국토교통부 연립다세대 매매 실거래가 자료 API |
| 서비스 ID | `RTMSDataSvcRHTrade` |
| 현재 문서화 기준 | PDF 추출본 기준 |

## 2. 엔드포인트

| 구분 | 값 |
|---|---|
| Base URL | `https://apis.data.go.kr/1613000/RTMSDataSvcRHTrade` |
| Operation | `getRTMSDataSvcRHTrade` |
| 호출 방식 | `GET` |
| 응답 형식 | XML 기본, 공공데이터포털 설정에 따라 JSON 가능 여부 확인 필요 |
| 환경변수 | `MOLIT_ROW_HOUSE_TRADE_API_BASE_URL` |

```text
https://apis.data.go.kr/1613000/RTMSDataSvcRHTrade/getRTMSDataSvcRHTrade?serviceKey={serviceKey}&LAWD_CD=11110&DEAL_YMD=201512
```

## 3. 문서 주의사항

| 항목 | 내용 |
|---|---|
| 기능명 오탈자 | PDF의 상세기능 목록 일부가 `getRTMSDataSvcAptRent`처럼 보인다. 하지만 서비스 URL과 callback URL 기준으로 연립다세대 매매 operation은 `getRTMSDataSvcRHTrade`로 해석해야 한다. |
| 주소 필드 | 아파트 API보다 식별자가 적으므로 주소와 건물명 조합 매칭 정확도를 별도 점검해야 한다. |

## 4. 인증 키 규칙

| 항목 | 정리 |
|---|---|
| 키 파라미터 | `serviceKey` |
| 키 종류 | 공공데이터포털 일반 인증키 |
| 인코딩 규칙 | 브라우저나 완성 URL에 직접 붙일 때는 encoded key를 쓸 수 있다. HTTP 클라이언트가 query encoding을 수행하면 decoded key를 넣어야 중복 인코딩을 피한다. |
| 프로젝트 규칙 | `http://apis.data.go.kr/` 계열의 encoded key와 decoded key 값은 현재 동일한 값으로 취급한다. 그래도 코드에서는 한 곳의 환경변수만 참조해 중복 설정을 피한다. |

## 5. 요청 파라미터

| 이름 | 필수 | 예시 | 설명 |
|---|---|---|---|
| `serviceKey` | Y | `...` | 공공데이터포털 인증키 |
| `LAWD_CD` | Y | `11110` | 지역코드. 법정동코드 10자리 중 앞 5자리 시군구 코드 |
| `DEAL_YMD` | Y | `201512` | 계약년월. `yyyyMM` 6자리 |
| `pageNo` | N | `1` | 페이지 번호. 대량 조회에서는 명시 권장 |
| `numOfRows` | N | `100` | 한 페이지 결과 수. 대량 조회에서는 명시 권장 |

## 6. 주요 응답 필드

| 필드 | 설명 | 펫자리 처리 기준 |
|---|---|---|
| `sggCd` | 법정동 시군구 코드 | `LAWD_CD`와 매칭 |
| `umdNm` | 법정동명 | 주소 표시와 매칭 보조 |
| `houseType` | 주택 유형 | 연립/다세대 구분 보존 |
| `mhouseNm` | 연립다세대 건물명 | 매물 건물명 매칭 |
| `jibun` | 지번 | 주소 매칭 핵심 |
| `buildYear` | 건축년도 | 건물 노후도 참고 |
| `excluUseAr` | 전용면적 | 숫자형 면적으로 정규화 |
| `landAr` | 대지권면적 | 연립다세대 매매에서 보조 지표로 저장 |
| `dealYear` | 계약 연도 | 거래일 구성 |
| `dealMonth` | 계약 월 | 거래일 구성 |
| `dealDay` | 계약 일 | 거래일 구성 |
| `dealAmount` | 거래금액 | 만원 단위 문자열. 쉼표 제거 후 숫자 변환 |
| `floor` | 거래 층 | 층수 비교와 표시 |
| `cdealType` | 해제 여부 | 거래취소 데이터 필터링 또는 별도 표시 |
| `cdealDay` | 해제 사유 발생일 | 취소 거래 이력 표시 |
| `dealingGbn` | 거래 유형 | 중개/직거래 구분 |
| `estateAgentSggNm` | 중개사 소재지 | 참고 정보 |
| `rgstDate` | 등기일자 | 거래 확정성 참고 |
| `slerGbn` | 매도자 구분 | 통계 목적 외 개인정보성 확대 해석 금지 |
| `buyerGbn` | 매수자 구분 | 통계 목적 외 개인정보성 확대 해석 금지 |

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
| 금액 단위 | 원문 `dealAmount`는 만원 단위 문자열. 쉼표를 제거한 뒤 `transaction_deals.deal_amount`에는 `× 10,000`하여 원(KRW) 단위로 저장 |
| 매칭 키 | 아파트의 `aptSeq` 같은 강한 식별자가 없으므로 `sggCd + umdNm + jibun + mhouseNm + excluUseAr + floor` 조합을 사용한다 |
| 취소 거래 | `cdealType` 또는 `cdealDay`가 존재하면 정상 거래와 분리한다 |
| 주택 유형 | `houseType`은 검색 필터와 표시명에 영향을 주므로 원문 값을 보존한다 |
| PDF 품질 | 일부 표 셀의 줄바꿈과 예시값이 추출 과정에서 어긋나므로 실제 응답 샘플로 필드 의미를 최종 검증해야 한다 |
