# 펫자리 외부 데이터 관계

> 외부 데이터는 통합 `facilities`, `transaction_deals`, `buildings` 등 서비스 조회 테이블로 적재한다. 폐기된 raw-table 설계는 [`../archive/pre-petjari/architecture/erd-external-data.md`](../archive/pre-petjari/architecture/erd-external-data.md)에 보존한다.

## 관계 요약

```mermaid
erDiagram
    REGIONS ||--o{ FACILITIES : locates
    REGIONS ||--o{ BUILDINGS : locates
    REGIONS ||--o{ TRANSACTION_DEALS : locates
    REGIONS ||--o{ COMMERCIAL_STORES : locates
    REGIONS ||--o| REGION_POPULATION : summarizes
    SYNC_JOBS ||--o{ SYNC_DEAD_LETTERS : records
```

## 펫 적합도 입력

`facilities.facility_type` 중 실제 검증된 `VETERINARY`, `WALKING_PARK`, `PET_SERVICE`, `CONVENIENCE`, `SUBWAY`만 관련 category 계산에 사용할 수 있다.

- 사람 대상 병원은 `facilities.facility_type=HOSPITAL`이며 `VETERINARY`가 아니다.
- 장애인 편의시설은 펫 시설이 아니다.
- 공원 위치가 반려동물 출입 허용을 뜻하지 않는다.
- 상가 업종 문자열을 근거 없이 `PET_SERVICE`로 분류하지 않는다.

각 원천은 외부 자연키, source, 좌표, 갱신 시점과 분류 근거를 보존한다. 실행·재시작 설계는 [`external-data-batch-design.md`](external-data-batch-design.md), 운영 절차는 [`../runbook/external-data-batch.md`](../runbook/external-data-batch.md)를 따른다.
