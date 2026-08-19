> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# 실거래가 단지 조회 성능 개선 — 복합 인덱스

> 국토부 실거래가 **142만 행**을 적재하자 매물탐색의 시세추이·거래내역 조회가 매 호출마다 느려졌다. 원인은 "콜드스타트"가 아니라 **인덱스 부재로 인한 풀스캔**이었고, 등호 4컬럼 + 정렬키 복합 인덱스 하나로 *수십만~백만 행 스캔 → 수십 행 탐색*으로 줄였다.

## 1. 한 줄 요약

| | 값 |
|---|---|
| 문제 | 실거래가 단지 상세(시세추이·거래내역)·단지 목록 조회가 느림 |
| 진짜 원인 | `apt_name` 인덱스 부재 → `deal_date` 인덱스 **풀스캔(142만 행)** |
| 해결 | 복합 인덱스 `(deal_type, sigungu_cd, umd_name, apt_name, deal_date)` |
| 효과 | 쿼리 플랜 `index`(전체 스캔) → `ref`(해당 단지 **~70행만**) |
| 재현성 | Flyway `V19` 마이그레이션(멱등 가드)로 신규 DB에도 자동 적용 |

## 2. 배경

- `transaction_deals` 테이블에 국토부 RTMS 실거래가 덤프를 적재: **1,427,565행**.
- 거래유형 8종(APT/RH/SH/OFFI × TRADE/RENT), 기간 2025-02 ~ 2026-05.
- 매물탐색 지도의 **실거래가 모드**가 이 테이블을 읽는다.
  - 단지 목록: `GET /deal-complexes` → `listComplexes`
  - 단지 상세(거래내역·시세추이): `GET /deal-complexes/detail` → `complexDeals`, `monthlyTrend`

적재 직후, 단지를 클릭하면 시세추이·거래내역이 **눈에 띄게 느리게** 떴다.

## 3. 증상과 첫 가설

- 가설 A: "서버를 막 켜서(콜드스타트) 버퍼풀이 비어서 느린 것" → 한 번 데우면 빨라질 것.
- 가설 B: "데이터가 100만+로 커졌는데 인덱스가 안 맞아 매번 느린 것".

추측 대신 **EXPLAIN + 실측**으로 확인했다.

## 4. 원인 분석 (EXPLAIN, 개선 전)

거래내역 쿼리:

```sql
SELECT deal_date, deal_amount, monthly_rent, exclusive_area_m2, floor, total_score, grade
  FROM transaction_deals
 WHERE deal_type = ? AND apt_name = ? AND umd_name = ? AND sigungu_cd = ?
 ORDER BY deal_date DESC
 LIMIT 100;
```

개선 전 실행 계획:

```text
type : index
key  : idx_transaction_deals_date
Extra: Using where; Backward index scan
```

해석:
- `WHERE`는 4개 컬럼을 **등호**로 거르는데, 기존 인덱스에 `apt_name`이 없었다.
  (기존 인덱스: `region(sigungu_cd, umd_cd)`, `type(deal_type)`, `date(deal_date)`, `location(lat,lng)`)
- `ORDER BY deal_date DESC` 때문에 옵티마이저가 정렬을 피하려고 **`deal_date` 인덱스를 역방향으로 전부 스캔**하며 행마다 `apt_name=?`를 검사.
- 단지 하나의 거래는 **~70건뿐**인데, 그 70건을 찾으려고 **142만 행을 끝까지** 훑었다(LIMIT 100을 못 채우니 조기 종료도 없음).

> 결론: **콜드스타트가 아니라 매번 느린 구조**였다. 워밍업은 디스크 I/O만 줄일 뿐 142만 행 스캔 자체는 그대로다. → 가설 B.

## 5. 해결 — 복합 인덱스

```sql
CREATE INDEX idx_transaction_deals_complex
    ON transaction_deals (deal_type, sigungu_cd, umd_name, apt_name, deal_date);
```

컬럼 순서 설계 근거:

| 순서 | 컬럼 | 이유 |
|---|---|---|
| 1~4 | `deal_type, sigungu_cd, umd_name, apt_name` | 상세 쿼리의 **등호 4개**를 인덱스 prefix로 그대로 매칭 → 해당 단지 행만 탐색 |
| 5 | `deal_date` | 등호 매칭 뒤 정렬키. `ORDER BY deal_date DESC`를 **인덱스 역스캔**으로 처리(filesort 제거), `monthlyTrend`의 월 집계도 정렬된 소량 행에서 수행 |

세 쿼리를 모두 한 인덱스로 커버:
- `complexDeals` / `monthlyTrend`: 4등호 prefix → 단지 행만.
- `listComplexes`: `deal_type`(+선택 `sigungu_cd`,`umd_name`) prefix → 동 단위만 스캔 후 GROUP BY.

생성 시간: **약 9초**(142만 행).

## 6. 결과 (EXPLAIN, 개선 후)

```text
거래내역  : type=ref  key=idx_transaction_deals_complex  ref=const,const,const,const  rows=70   (Backward index scan, filesort 없음)
시세추이  : type=ref  key=idx_transaction_deals_complex  ref=const,const,const,const  rows=70
단지목록  : type=ref  key=idx_transaction_deals_complex  ref=const,const,const        rows=148
```

| 쿼리 | 개선 전 | 개선 후 |
|---|---|---|
| 거래내역(`complexDeals`) | `deal_date` 인덱스 **풀스캔 142만행**, 역방향 | `ref`로 **해당 단지 ~70행**만, filesort 제거 |
| 시세추이(`monthlyTrend`) | 동일 대량 스캔 | `ref` ~70행 → GROUP BY |
| 단지목록(`listComplexes`) | type/region 인덱스로 대량 스캔 | `ref` **해당 동 ~148행**만 |

인덱스 카디널리티(선택도 검증):

```text
deal_type 1,387 → sigungu_cd 5,831 → umd_name 36,378 → apt_name 237,433 → deal_date 1,124,129
```

`apt_name`까지 타면 후보가 23만 그룹 수준으로 좁혀져, 단지 하나는 사실상 수십 행만 읽는다.

## 7. 재현성 (Flyway 마이그레이션)

운영 DB엔 수동 생성했지만, 신규/팀원/CI DB에도 적용되도록 마이그레이션을 추가했다.

- 파일: `backend/src/main/resources/db/migration/V19__transaction_deals_complex_index.sql`
- **멱등 가드**: `information_schema.statistics`로 인덱스 존재 여부를 확인하고 없을 때만 `CREATE INDEX`(있으면 `DO 0`). MySQL `CREATE INDEX`는 `IF NOT EXISTS`가 없어 PREPARE/EXECUTE로 우회.
- 이미 인덱스가 있는 운영 DB에서 다음 재시작 시 Flyway가 V19를 실행해도 **에러 없이 no-op** 처리되는 것을 확인.

## 8. 발표 포인트

1. **"느리다"를 추측으로 끝내지 않고 EXPLAIN으로 원인을 특정**했다(콜드스타트 가설 기각).
2. 증상(시세추이 느림) ≠ 원인(`ORDER BY`가 엉뚱한 인덱스를 선택). **실행 계획을 봐야 보였다.**
3. **하나의 복합 인덱스가 세 쿼리를 모두 커버** — 컬럼 순서(등호 → 정렬키)가 핵심.
4. 측정 수치로 효과 입증: 플랜 `index→ref`, 스캔 행 142만 → 70.
5. 인덱스를 **Flyway 멱등 마이그레이션**으로 코드화해 재현성·협업 안전성 확보.

### 예상 질문 대비

- **Q. 인덱스가 쓰기를 느리게 하지 않나?** 적재는 배치(비실시간)고 빈도가 낮다. 조회가 압도적으로 잦아 트레이드오프가 명확. 인덱스 1개 추가는 적재 시간에 미미한 영향.
- **Q. 더 키우면?** 데이터가 더 커져 단지목록 GROUP BY가 부담되면 **단지 단위 집계 캐시 테이블/머티리얼라이즈드 뷰**를 둘 수 있다. 현재 142만 규모에선 이 인덱스로 충분.
- **Q. 왜 `deal_type`을 맨 앞에?** 세 쿼리가 공통으로 `deal_type`을 등호로 걸고, 단지목록은 `deal_type`만 줄 때도 있어 prefix 활용도가 가장 높다.

## 9. 관련 파일

- 쿼리: `backend/src/main/resources/mapper/DealComplexMapper.xml`
- 테이블 정의: `backend/src/main/resources/db/migration/V6__transaction_deals.sql`
- 성능 인덱스: `backend/src/main/resources/db/migration/V19__transaction_deals_complex_index.sql`
- 화면: 매물탐색 실거래가 모드(`frontend/src/pages/PropertyMapPage.vue`의 `loadComplexDetail`)
