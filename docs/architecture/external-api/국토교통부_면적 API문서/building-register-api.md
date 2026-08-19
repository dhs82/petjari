# 건축물대장정보 서비스 API

> 건축HUB 건축물대장정보 서비스 PDF를 Markdown으로 정리한 문서다. 펫자리에서는 주소 기반 건물 식별, 면적, 층수, 세대수, 주차와 승강기 정보를 보강한다. 이 데이터만으로 반려동물 허용 정책이나 펫 안전 시설을 추정하지 않는다.

## 1. 원본 문서

| 항목 | 내용 |
|---|---|
| 원본 PDF | [국토교통부_면적 API문서.pdf](국토교통부_면적%20API문서.pdf) |
| 제공기관 | 국토교통부 |
| 서비스명 | 건축HUB 건축물대장정보 서비스 |
| 서비스 ID | `BldRgstHubService` |
| 문서 버전 | `1.0`, 2024-10-01 최초 작성 |
| 현재 문서화 기준 | PDF 추출본 기준 |

## 2. 엔드포인트

| 구분 | 값 |
|---|---|
| Base URL | `https://apis.data.go.kr/1613000/BldRgstHubService` |
| 호출 방식 | `GET` |
| 응답 형식 | XML 기본, `_type=json` 지정 시 JSON |
| 환경변수 | `MOLIT_BLD_RGST_HUB_API_BASE_URL` |

```text
https://apis.data.go.kr/1613000/BldRgstHubService/getBrTitleInfo?sigunguCd=11680&bjdongCd=10300&platGbCd=0&bun=0012&ji=0000&numOfRows=10&pageNo=1&_type=json&serviceKey={serviceKey}
```

## 3. 인증 키 규칙

| 항목 | 정리 |
|---|---|
| 키 파라미터 | `serviceKey` |
| 키 종류 | 공공데이터포털 일반 인증키 |
| 인코딩 규칙 | 브라우저나 완성 URL에 직접 붙일 때는 encoded key를 쓸 수 있다. HTTP 클라이언트가 query encoding을 수행하면 decoded key를 넣어야 중복 인코딩을 피한다. |
| 프로젝트 규칙 | `http://apis.data.go.kr/` 계열의 encoded key와 decoded key 값은 현재 동일한 값으로 취급한다. 그래도 코드에서는 한 곳의 환경변수만 참조해 중복 설정을 피한다. |

## 4. 공통 요청 파라미터

| 이름 | 필수 | 예시 | 설명 |
|---|---|---|---|
| `serviceKey` | Y | `...` | 공공데이터포털 인증키 |
| `sigunguCd` | Y | `11680` | 시군구 코드. 법정동코드 10자리 중 앞 5자리 |
| `bjdongCd` | Y | `10300` | 법정동 코드. 법정동코드 10자리 중 뒤 5자리 |
| `platGbCd` | N | `0` | 대지 구분 코드. 일반 대지, 산 등 구분 |
| `bun` | N | `0012` | 본번. 4자리 zero padding 필요 |
| `ji` | N | `0000` | 부번. 4자리 zero padding 필요 |
| `startDate` | N | `20240101` | 변경일 또는 생성일 범위 시작일. operation별 의미 확인 필요 |
| `endDate` | N | `20241231` | 변경일 또는 생성일 범위 종료일. operation별 의미 확인 필요 |
| `numOfRows` | N | `10` | 한 페이지 결과 수. PDF는 최대 100건 기준으로 설명 |
| `pageNo` | N | `1` | 페이지 번호 |
| `_type` | N | `json` | 응답 형식. 생략 시 XML 가능성이 높으므로 프로젝트에서는 `json` 명시 권장 |

## 5. Operation 목록

| Operation | 문서상 기능 | 펫자리 우선순위 |
|---|---|---|
| `getBrBasisOulnInfo` | 건축물대장 기본개요 조회 | 낮음. 기본 식별 정보 보조 |
| `getBrRecapTitleInfo` | 건축물대장 총괄표제부 조회 | 높음. 세대수, 총괄 면적, 주차 정보 후보 |
| `getBrTitleInfo` | 건축물대장 표제부 조회 | 최우선. 건물명, 층수, 승강기, 주용도, 구조, 사용승인일 후보 |
| `getBrFlrOulnInfo` | 건축물대장 층별개요 조회 | 중간. 층별 면적과 용도 확인 |
| `getBrAtchJibunInfo` | 건축물대장 부속지번 조회 | 낮음. 주소 매칭 예외 처리용 |
| `getBrExposPubuseAreaInfo` | 건축물대장 전유공용면적 조회 | 높음. 공동주택 전용/공용 면적 확인 |
| `getBrWclfInfo` | 건축물대장 오수정화시설 조회 | 낮음. 펫 주거 핵심 필드 아님 |
| `getBrHsprcInfo` | 건축물대장 주택가격 조회 | 낮음. 가격 보조 데이터로만 사용 |
| `getBrExposInfo` | 건축물대장 전유부 조회 | 중간. 호 단위 매칭 보조 |
| `getBrJijiguInfo` | 건축물대장 지역지구구역 조회 | 낮음. 규제/지역 정보 보조 |

## 6. 펫자리 우선 조회 순서

| 순서 | Operation | 이유 |
|---|---|---|
| 1 | `getBrTitleInfo` | 단일 건물 표제부에서 주소, 건물명, 주용도, 층수, 승강기 수를 가장 먼저 확보한다 |
| 2 | `getBrRecapTitleInfo` | 공동주택 단지나 집합건물의 총괄 면적, 세대수, 주차 정보를 보강한다 |
| 3 | `getBrExposPubuseAreaInfo` | 전유/공용 면적을 확인해 실거래 전용면적과 비교한다 |
| 4 | `getBrFlrOulnInfo` | 지하층, 지상층, 층별 용도를 확인해야 할 때 사용한다 |
| 5 | `getBrExposInfo` | 호 단위 매칭이 필요한 경우 보조로 사용한다 |

## 7. 주요 응답 필드 그룹

| 그룹 | 필드 | 설명 |
|---|---|---|
| 식별자 | `mgmBldrgstPk` | 건축물대장 관리번호. 가능하면 외부 건물 식별자로 저장 |
| 주소 | `platPlc`, `newPlatPlc` | 대지 위치, 도로명 대지 위치 |
| 주소 코드 | `sigunguCd`, `bjdongCd`, `platGbCd`, `bun`, `ji` | 법정동/지번 기반 재조회 키 |
| 건물명 | `bldNm` | 건물명 또는 단지명 매칭 |
| 면적 | `platArea`, `archArea`, `totArea`, `vlRatEstmTotArea` | 대지면적, 건축면적, 연면적, 용적률 산정 연면적 |
| 전유/공용 | `exposArea`, `pubuseArea` | 집합건물 전유면적과 공용면적 |
| 용도 | `mainPurpsCd`, `mainPurpsCdNm`, `etcPurps` | 주용도 코드, 주용도명, 기타 용도 |
| 구조 | `strctCd`, `strctCdNm`, `etcStrct` | 구조 코드와 구조명 |
| 지붕 | `roofCd`, `roofCdNm`, `etcRoof` | 지붕 구조 참고 정보 |
| 층수 | `grndFlrCnt`, `ugrndFlrCnt` | 지상층수, 지하층수 |
| 세대/호 | `hhldCnt`, `fmlyCnt`, `hoCnt` | 세대수, 가구수, 호수 |
| 주차 | `totPkngCnt`, `indrAutoUtcnt`, `oudrAutoUtcnt`, `indrMechUtcnt`, `oudrMechUtcnt` | 총 주차수, 옥내/옥외 자주식·기계식 주차수 |
| 승강기 | `rideUseElvtCnt`, `emgenUseElvtCnt` | 승용 승강기 수, 비상용 승강기 수 |
| 날짜 | `pmsDay`, `stcnsDay`, `useAprDay`, `crtnDay` | 허가일, 착공일, 사용승인일, 생성일 |
| 가격 | `hsprc`, `pblntfPclnd` | 주택가격, 공시지가 후보. 가격 기능에서는 별도 검증 필요 |

## 8. 펫 동반 주거 관점 해석

| 데이터 | 펫 동반 주거에서의 의미 | 주의점 |
|---|---|---|
| `rideUseElvtCnt`, `emgenUseElvtCnt` | 노령·대형·이동 지원 반려동물의 층간 이동 보조 신호 | 운행 상태, 공용부 반려동물 규칙과 실제 이용 가능성은 현장 확인 필요 |
| `grndFlrCnt`, `ugrndFlrCnt` | 지하/지상층 구조 파악 | 계단·공용부 동선·출입구 안전은 별도 현장 정보 필요 |
| `mainPurpsCdNm`, `etcPurps` | 주거/근린생활 등 건물 용도 판별 | 반려동물 허용 여부나 관리규약을 뜻하지 않음 |
| `totPkngCnt` | 주차 가능성의 보조 지표 | 장애인전용주차구역 여부는 장애인편의시설 API나 현장 데이터로 별도 확인해야 한다 |
| `exposArea`, `pubuseArea` | 실거래 면적과 건축물대장 면적 비교 | 반려동물 이동 안전은 바닥·안전문·발코니 등 추가 정보 필요 |

## 9. 구현 메모

| 주제 | 처리 |
|---|---|
| 법정동 분해 | `LAWD_CD` 5자리와 나머지 5자리를 각각 `sigunguCd`, `bjdongCd`로 넘긴다 |
| 지번 padding | `bun`, `ji`는 4자리 문자열로 zero padding한다 |
| 페이징 | `numOfRows` 최대값을 100으로 보고 `totalCount` 기준으로 `pageNo` 반복 조회한다 |
| 응답 형식 | 프로젝트에서는 `_type=json`을 명시해 파싱 분기를 줄인다 |
| 원문 필드 | PDF가 56쪽이고 필드가 매우 많으므로 이 문서 요약은 펫자리 우선 필드만 선별했다. 전체 필드 확인은 아래 원문 검색으로 처리한다 |
