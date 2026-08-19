# external-api/

> 펫자리에서 사용하거나 기존 코드 호환을 위해 보존한 외부 API 기록이다. 목록에 있다고 해서 펫 적합도 데이터로 사용된다는 뜻은 아니다.

현재 저장소에는 동물병원·반려동물 출입 가능 공원·펫 서비스 전용 connector가 완성되어 있지 않다. 사람 대상 병원과 장애인 편의시설 API를 펫 데이터로 치환하지 않는다.

## 요약 문서

| 파일 | 내용 |
|---|---|
| [`external-api.md`](external-api.md) | 펫자리 외부 API 전체 인벤토리와 환경변수 매핑 |
| [`bus-station-api.md`](bus-station-api.md) | 국토교통부 TAGO 버스정류소정보조회 서비스 요약 |
| [`disabled-facility-api.md`](disabled-facility-api.md) | 기존 호환용 장애인편의시설 API 요약. 펫 적합도 미사용 |
| [`hospital-info-api.md`](hospital-info-api.md) | 사람 대상 병원정보 API 요약. 동물병원 데이터 아님 |
| [`apt-trade-dev-api.md`](apt-trade-dev-api.md) | 국토교통부 아파트 매매 실거래가 상세 자료 API 요약 |
| [`apt-rent-api.md`](apt-rent-api.md) | 국토교통부 아파트 전월세 실거래가 자료 API 요약 |
| [`row-house-trade-api.md`](row-house-trade-api.md) | 국토교통부 연립다세대 매매 실거래가 자료 API 요약 |
| [`row-house-rent-api.md`](row-house-rent-api.md) | 국토교통부 연립다세대 전월세 실거래가 자료 API 요약 |
| [`국토교통부_면적 API문서/building-register-api.md`](국토교통부_면적%20API문서/building-register-api.md) | 건축HUB 건축물대장정보 서비스 요약 |
| [`국토교통부_면적 API문서/sigungu-integrated-category-codes.md`](국토교통부_면적%20API문서/sigungu-integrated-category-codes.md) | 시군구코드에 따른 통합분류코드 구조화 목록 |

## 원본 PDF

| 파일 | 내용 |
|---|---|
| [`버스정류장 API문서.pdf`](버스정류장%20API문서.pdf) | 국토교통부 TAGO 버스정류소정보조회 서비스 원본 문서 |
| [`병원정보서비스 API문서.pdf`](병원정보서비스%20API문서.pdf) | 건강보험심사평가원 병원정보서비스 API 원본 문서 |
| [`장애인편의시설 API문서.pdf`](장애인편의시설%20API문서.pdf) | 한국사회보장정보원 장애인편의시설 현황 API 원본 문서 |
| [`아파트 매매 실거래가 상세자료 기술문서.pdf`](아파트%20매매%20실거래가%20상세자료%20기술문서.pdf) | 국토교통부 아파트 매매 실거래가 상세 자료 원본 문서 |
| [`아파트 전월세 실거래가 자료 기술문서.pdf`](아파트%20전월세%20실거래가%20자료%20기술문서.pdf) | 국토교통부 아파트 전월세 실거래가 자료 원본 문서 |
| [`연립다세대 매매 실거래가 자료 기술문서.pdf`](연립다세대%20매매%20실거래가%20자료%20기술문서.pdf) | 국토교통부 연립다세대 매매 실거래가 자료 원본 문서 |
| [`연립다세대 전월세 실거래가 자료 기술문서.pdf`](연립다세대%20전월세%20실거래가%20자료%20기술문서.pdf) | 국토교통부 연립다세대 전월세 실거래가 자료 원본 문서 |
| [`국토교통부_면적 API문서/국토교통부_면적 API문서.pdf`](국토교통부_면적%20API문서/국토교통부_면적%20API문서.pdf) | 건축HUB 건축물대장정보 서비스 원본 문서 |
| [`국토교통부_면적 API문서/시군구코드에 따른 통합분류코드 목록.pdf`](국토교통부_면적%20API문서/시군구코드에%20따른%20통합분류코드%20목록.pdf) | 시군구코드에 따른 통합분류코드 원본 문서 |

## 사용 원칙

- API 구현·검토 시 기본적으로 요약 Markdown을 먼저 참고한다.
- 요약 Markdown으로 부족하거나 원문 표·예시·세부 필드 검증이 필요할 때만 PDF 원본을 확인한다.
- 실제 API Key 값은 이 폴더에 기록하지 않는다.
- 실행에 필요한 키 이름은 [`../environment-keys.md`](../environment-keys.md)를 정본으로 둔다.
- 새 외부 API 문서를 추가하면 PDF 원본과 요약 Markdown을 함께 둔다.
- 요약 Markdown에는 구현에 필요한 엔드포인트, 요청/응답 필드, 주의사항만 정리한다.
- API 추가·변경 시 [`external-api.md`](external-api.md)를 먼저 갱신한다.
- 외부 시설을 펫 적합도에 넣기 전 원천·분류·폐업·좌표·갱신일 테스트를 추가한다.
