# 발표용/

> 발표·시연에 바로 가져갈 수 있는 통계, 스토리라인, 발표자 노트를 둔다.

## 이 폴더에 두는 것

- 발표용 데이터 요약
- 슬라이드 구성안
- 발표자 스크립트
- 시연 전 재집계 SQL

## 두지 않는 것

- 정본 아키텍처 문서 → [`../architecture/`](../architecture/)
- 실행 가능한 DB 스키마 → [`../database/`](../database/)
- 발표와 무관한 공용 문서 자산 → [`../assets/`](../assets/)

## 파일

| 순서 | 파일 | 내용 |
| --- | --- | --- |
| 1 | [`1. sql-design-evolution.md`](1.%20sql-design-evolution.md) | 마루 SQL 설계 발전 과정, 통계, 발표용 스크립트 |
| 2 | [`2. sql-batch-evolution.md`](2.%20sql-batch-evolution.md) | SQL Batch/Ingest 설계 발전 과정과 운영 지표 |
| 3 | [`3. api-design-evolution.md`](3.%20api-design-evolution.md) | API 설계 발전 과정과 정적 구조·응답 지표 |
| 4 | [`4. ml-design-evolution.md`](4.%20ml-design-evolution.md) | ML 설계 발전 과정과 모델 학습·추론 지표 |
| 5 | [`5. yolo-design-evolution.md`](5.%20yolo-design-evolution.md) | YOLO 옵션 탐지 설계 발전 과정과 응답시간 지표 |
| 6 | [`6. map-overload-design-evolution.md`](6.%20map-overload-design-evolution.md) | 지도 과부하 설계 발전 과정과 렌더링·API 응답 지표 |
| 7 | [`7. homepage-speed-design-evolution.md`](7.%20homepage-speed-design-evolution.md) | 홈페이지 속도 설계 발전 과정과 번들·응답 지표 |
| 8 | [`8. homepage-structure-design-evolution.md`](8.%20homepage-structure-design-evolution.md) | 홈페이지 구조 설계 발전 과정과 App Shell 지표 |
| - | [`presentation-doc-format.md`](presentation-doc-format.md) | 발표용 문서 작성 형식과 재사용 규칙 |


## 추가된 발표 문서

- 9번: [`9. aws-s3-image-compression-upload.md`](9.%20aws-s3-image-compression-upload.md) - AWS S3 이미지 gzip 압축 업로드와 브라우저 자동 해제 흐름

## 추가
- docs/presentation/발표용/presentation-doc-format.md에 포맷 있으니까
: ~에 관한 주제를 docs/presentation/발표용/presentation-doc-format.md를 참고해서 만들어줘
라고 하면 만들어 줍니다


## 코멘트
1. [완벽]
2. batch에 대한 내용이 너무 길음
   => '`3`번 이미지, `6`번'만 사용 권장
3. 내용이 너무 평범함
   => '`3`번 이미지, `6`번'만 사용 권장
4. [완벽]
5. 이 내용보다 왜 이걸 썻는지 스토리 탤링을 하는게 더 좋을듯?
   - ex) 허위매물 때문에 판단하는 이미지를 넣었다
     - 정답률이 ~나오고
     - 혹시 몰라 사용자가 일단은 직접 선택할 수 있도록 했다
     - +) 문 왜곡 탐지 서비스
   - 내용보다 gif처럼 실제로 넣는걸 보여주는게 더 좋을지도(필요시 제가 만들게요)
   => `5`번, `6`번만 사용 권장
6. ~식으로 발전했다는 느낌으로만 사용하는게 좋을듯
   => `6`번만 사용 권장
7. 내용은 좋은데 우리가 안배운 부분
   => 읽어보고, ppt 내용이 모자르다 싶으면 넣을 정도?
8. 프로젝트 전체 구조의 발전과정을 만들어 달라고 했는데 별로인듯
  => 그냥 프로젝트 과정 보여줄때 `3`번 이미지 쓸 정도?
