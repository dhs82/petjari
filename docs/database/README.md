# database/

> 펫자리 DB의 schema snapshot, 시드와 복원 참고 자료다. 관계 설명은 [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md), 실제 적용은 backend Flyway migration이 정본이다.

## 적용 원칙

- 실제 DDL: `backend/src/main/resources/db/migration/V*.sql`
- 대상 DB: `petjari`
- 새 환경: 빈 DB 생성 → 백엔드 실행 → Flyway 자동 적용
- 신규 변경: 이미 적용된 파일 수정 금지, 다음 버전 migration 추가
- 이 디렉터리의 SQL: 리뷰·ERD import·로컬 보조용 snapshot이며 Flyway를 대신하지 않음
- 매물의 보증금·월세·매매가·관리비·추가 보증금과 제안 거래가·월세는 원(KRW) 단위. 프론트의 만원 입력값은 API 전송 전에 `× 10,000`
- 국토부 실거래가 원문의 만원 단위 문자열도 정규화 배치에서 원 단위로 바꿔 `transaction_deals`에 저장

## 파일

| 파일 | 상태·용도 |
|---|---|
| [`petjari-schema.sql`](petjari-schema.sql) | 핵심 기준선 schema snapshot |
| [`petjari-batch-ingestion-schema.sql`](petjari-batch-ingestion-schema.sql) | V2 외부 데이터·배치 중간 schema snapshot. V7이 타입별 시설 데이터를 `facilities`로 옮기고 옛 테이블을 삭제하므로 단독 적용 금지 |
| [`petjari-pet-fit-score-schema.sql`](petjari-pet-fit-score-schema.sql) | 사용자 펫 적합도 가중치 snapshot |
| [`petjari-current-schema.sql`](petjari-current-schema.sql) | 단일 전체 schema 파일을 사용하지 않는다는 안내용 파일. 전체 구조는 Flyway를 적용 |
| [`reset-petjari.sql`](reset-petjari.sql) | 로컬 개발 DB 데이터 초기화. 파괴적이므로 대상 확인 필수 |
| [`demo-data.md`](demo-data.md) | `demo` profile 시연 데이터와 정리 방법 |

폐기된 17개 raw-table 외부 schema, 이전 지도·후기 seed와 Java 코드에서 사용하지 않는 `ssafy_home` 교육 schema는 [`../archive/pre-petjari/database/`](../archive/pre-petjari/database/)에 역사 자료로만 보존하며 적용하지 않는다.

## 로컬 적용

```sql
CREATE DATABASE petjari CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```powershell
cd backend
mvn spring-boot:run
```

Flyway 적용 뒤 시드가 필요할 때만 목적과 대상 DB를 확인하고 별도 SQL 또는 `demo` profile을 사용한다.

## 주의

- snapshot을 먼저 수동 적용한 뒤 Flyway를 실행하면 동일 테이블 충돌이 날 수 있다.
- `reset-petjari.sql`은 데이터 삭제를 포함한다. 운영·공유 DB에서 실행하지 않는다.
- 외부 시설 표본이 있다고 해서 동물병원·공원·펫 서비스 데이터 품질이 검증된 것은 아니다.
- demo·seed의 반려동물 정책은 가상 데이터이며 실제 임대 조건으로 재사용하지 않는다.
