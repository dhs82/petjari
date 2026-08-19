# 펫자리 Flyway·배치 테이블 가이드

> schema 적용, 외부 데이터 적재와 펫 적합도 재계산이 서로 다른 단계임을 설명한다.

## 1. 세 종류의 테이블

| 종류 | 예시 | 생성·갱신 주체 |
|---|---|---|
| 제품 도메인 | `users`, `user_pet_profiles`, `properties`, `property_pet_policies`, offers/chats/reviews | 애플리케이션 API |
| 외부·분석 | `facilities`, `transaction_deals`, `buildings`, `commercial_stores` | batch/import |
| 실행 메타 | `sync_jobs`, `sync_dead_letters`, `BATCH_*` | 배치 framework/listener |

`property_pet_fit_scores`는 외부 데이터와 매물 정책을 읽어 만든 파생 도메인 테이블이고 `user_pet_fit_weights`는 사용자 설정이다.

## 2. Flyway

Backend 시작 시 `flyway_schema_history`를 확인하고 적용되지 않은 `V*.sql`을 버전 순서로 실행한다. migration 파일은 테이블, 제약, 인덱스의 생성 이력이다.

```text
빈 petjari DB
  → V1 핵심 사용자·매물·펫 정책·점수
  → V2 외부 데이터·배치 기반
  → V3 사용자 펫 적합도 가중치
  → 후속 거래·채팅·알림·인덱스 migration
```

정확한 파일 목록은 `backend/src/main/resources/db/migration/`을 확인한다. 문서에 버전 상한을 하드코딩하지 않는다.

## 3. Spring Batch 메타

`BATCH_JOB_INSTANCE`, `BATCH_JOB_EXECUTION`, `BATCH_STEP_EXECUTION`과 context/sequence 테이블은 재시작과 실행 상태를 위한 framework 소유 테이블이다. 제품 화면에서 직접 수정하지 않는다.

`sync_jobs`는 외부 원천별 읽기·쓰기·건너뜀·실패를 운영자가 이해하기 위한 도메인 실행 요약이고, `sync_dead_letters`는 변환하지 못한 원본과 오류를 재처리하기 위해 보존한다.

## 4. 외부 데이터 흐름

```text
외부 API/파일
  → staging 또는 chunk reader
  → validation·분류·좌표 정규화
  → 원천 자연키 UPSERT
  → sync 상태/실패 기록
  → 필요한 매물 펫 적합도 재계산
```

같은 자연키를 다시 적재해도 중복 행이 늘지 않아야 한다. HTTP 성공과 데이터 성공을 구분하고 quota/timeout을 0건 정상으로 기록하지 않는다.

## 5. 펫 데이터의 특별한 경계

통합 `facilities`에는 사람 대상 `HOSPITAL`과 `DISABLED_FACILITY` 데이터가 남아 있다. 이는 일반 생활 정보 또는 호환 데이터이지 동물병원·펫 서비스가 아니다.

펫 적합도에 사용하는 시설 유형은 실제 원천과 분류 테스트가 필요하다.

| 유형 | 최소 확인 |
|---|---|
| `VETERINARY` | 동물병원/동물의료기관인지, 운영 상태, 좌표 |
| `WALKING_PARK` | 공원 위치와 반려동물 출입 정책의 구분 |
| `PET_SERVICE` | 미용·호텔·돌봄 분류, 폐업·중복 |
| `CONVENIENCE` | 보호자 생활 편의로만 설명 |
| `SUBWAY` | 교통 category 입력 |

## 6. 점수 재계산

매물 정책 변경 시 해당 매물, 시설·건축물 데이터 대량 변경 시 영향 매물을 재계산한다. 단건 재계산은 해당 매물 등록자 또는 `ADMIN`, 전체 재계산과 `/api/batch/**` trigger는 `ADMIN`만 호출할 수 있다.

재계산 성공은 다음을 함께 확인한다.

- 7개 category column과 JSON key
- `null` category의 결측 처리
- 일반 병원 오분류 방지
- `calculated_at` 갱신
- 동일 입력의 결정적 결과

## 7. 운영 점검 SQL

```sql
SELECT job_name, status, read_count, write_count, skip_count, started_at, finished_at
FROM sync_jobs
ORDER BY id DESC
LIMIT 20;

SELECT facility_type, COUNT(*)
FROM facilities
GROUP BY facility_type;
```

DB에서 수동으로 score를 고치지 않는다. 원천·정책·계산 코드를 수정하고 서비스를 통해 재계산한다.

## 8. 관련 문서

- [외부 데이터 배치 실행](../runbook/external-data-batch.md)
- [외부 데이터 설계](external-data-batch-design.md)
- [ERD](erd-mysql.md)
- [펫 적합도 방법론](../product/scoring-methodology.md)
