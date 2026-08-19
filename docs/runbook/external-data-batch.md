# 외부 데이터 배치와 펫 적합도 재계산

> 기존 실거래가·건축물·일반 생활 데이터 배치를 실행하고 결과를 확인하는 절차다. 현재 배치가 동물병원·공원·펫 서비스를 자동 수집한다고 가정하지 않는다.

## 1. 데이터 경계

| 데이터 | 현재 배치/저장 | 펫 적합도 사용 |
|---|---|---|
| 실거래가 | `transaction_deals` | 가격·지역 탐색 보조 |
| 건축물대장 | `buildings`, 매물 보강 | 공식 엘리베이터 값에 사용 가능 |
| 일반 병원 | `facilities`의 `HOSPITAL` | 동물병원 점수에 사용 금지 |
| 장애인 편의시설 | `facilities`의 `DISABLED_FACILITY` | 펫 적합도에 사용 금지 |
| 편의점·교통 | `facilities` | 생활 편의·교통에 사용 가능 |
| 동물병원 | 검증된 `facility_type=VETERINARY` 필요 | 데이터가 있을 때만 사용 |
| 산책·공원 | 검증된 `facility_type=WALKING_PARK` 필요 | 반려동물 출입 허용은 별도 확인 |
| 펫 서비스 | 검증된 `facility_type=PET_SERVICE` 필요 | 폐업·분류 품질 확인 후 사용 |

펫 전용 세 유형을 적재하는 공식 connector가 실제 코드에 추가되기 전에는 수동 fixture나 일반 시설을 자동 수집 기능으로 설명하지 않는다.

## 2. 사전 조건

- 로컬 또는 격리된 개발용 `petjari` DB
- Flyway migration 적용 완료
- Backend 실행
- 필요한 API 키를 `backend/.env`에 설정
- `ADMIN` JWT
- batch endpoint를 운영상 필요한 범위에만 노출한 환경

`SecurityConfig`는 `/api/batch/**`를 `ADMIN`으로 제한한다. 다만 현재 trigger는 장시간 동기 요청이므로 공개 인터넷에 불필요하게 노출하지 말고 작은 범위부터 실행한다.

## 3. 자동 테스트

관련 클래스명은 실제 소스를 확인한다. 전체 기준선은 다음으로 검증한다.

```powershell
cd backend
mvn test
```

특히 확인할 항목:

- API client의 페이지·타임아웃·오류 처리
- 같은 외부 자연키를 다시 적재했을 때 UPSERT 멱등성
- `sync_jobs`, dead-letter와 Spring Batch 메타 상태
- `PetFitScoreCalculator`의 7개 category와 결측 재정규화
- 일반 병원·장애인 시설이 `VETERINARY`/`PET_SERVICE`로 분류되지 않는지

## 4. 제한된 실행

처음에는 page와 지역을 작게 제한한다. context path를 포함한다.

### 일반 병원 호환 배치

```powershell
$adminHeaders = @{ Authorization = 'Bearer <admin-token>' }
Invoke-RestMethod -Method Post -Headers $adminHeaders `
  -Uri 'http://localhost:8080/petjari/api/batch/hospitals/sync?sidoCd=110000&numOfRows=100&maxPages=1'
```

이 데이터는 사람 대상 병원이며 `veterinary` 점수의 근거가 아니다.

### 실거래가

```powershell
Invoke-RestMethod -Method Post -Headers $adminHeaders `
  -Uri 'http://localhost:8080/petjari/api/batch/deals/sync?dealType=APT_TRADE&lawdCd=11680&dealYmd=202502&numOfRows=100&maxPages=1'
```

### 건축물 보강

```powershell
Invoke-RestMethod -Method Post -Headers $adminHeaders `
  -Uri 'http://localhost:8080/petjari/api/batch/buildings/enrich?propertyId=<id>&bun=<mainNo>&ji=<subNo>'
```

실제 매물·필지 ID로 바꾸고 외부 API 호출량을 확인한다.

## 5. 결과 확인

API 응답의 job 이름·status·read/write/filter/skip을 확인한 뒤 DB에서 실행 상태와 표본을 조회한다.

```sql
SELECT id, job_name, status, read_count, write_count, skip_count, started_at, finished_at
FROM sync_jobs
ORDER BY id DESC
LIMIT 10;

SELECT facility_type, COUNT(*) AS count
FROM facilities
GROUP BY facility_type
ORDER BY facility_type;
```

펫 전용 유형은 이름 표본, 원천 식별자, 좌표, 폐업 여부와 분류 근거를 함께 확인한다. count만으로 데이터 품질을 통과 처리하지 않는다.

## 6. 점수 재계산

시설·건축물 데이터가 실제로 바뀐 뒤 `ADMIN` JWT로 호출한다.

```powershell
$adminHeaders = @{ Authorization = 'Bearer <admin-token>' }
Invoke-RestMethod -Method Post -Headers $adminHeaders `
  -Uri 'http://localhost:8080/petjari/api/pet-fit-score/recalculate-all'
```

표본 매물 응답도 확인한다.

```powershell
Invoke-RestMethod `
  -Uri 'http://localhost:8080/petjari/api/properties/<id>/pet-fit-score'
```

검증 포인트:

- `access`, `petMobilitySafety`, `veterinary`, `walkingParks`, `dailyConvenience`, `petServices`, `transit` 키
- 일반 병원만 적재했을 때 `veterinary`가 부당하게 증가하지 않는지
- `petAllowed=false`의 정책 충돌 표시
- `null` category가 가중치 계산에서 미확인으로 유지되는지
- `calculatedAt`과 데이터 갱신 시점

## 7. 멱등성과 실패 재현

같은 제한 파라미터로 다시 실행하여 행 수가 무제한 증가하지 않는지 확인한다. 실패하면 다음을 기록한다.

- endpoint와 비밀 값을 제거한 요청 파라미터
- job execution/status와 실패 step
- 외부 HTTP status, quota/timeout 여부
- dead-letter 건수와 재시작 결과

HTTP 429는 0건 성공으로 처리하지 않는다. 원천별 quota reset 시간을 확인한 뒤 같은 자연키로 재실행한다.

## 8. 팀 공유용 dump

대용량 데이터는 git에 커밋하지 않는다.

```powershell
$env:PETJARI_BATCH_DB_USERNAME = '<local-db-user>'
$env:PETJARI_BATCH_DB_PASSWORD = '<local-db-password>'
.\scripts\dump-data.ps1
```

두 값은 현재 세션이나 커밋되지 않는 로컬 환경 파일에서만 관리한다. 다른 DB나 사용자를 쓰면 `-DbName`, `-User` 등 스크립트 인자를 명시한다.

dump를 공유할 때는 다음 metadata를 별도로 전달한다.

- 생성 시점과 schema/Flyway 버전
- 포함 테이블과 행 수
- 원천·기준월·지역 범위
- 실제 사용자·개인정보가 없다는 확인
- pet 전용 분류의 검증 상태

import는 빈 개발 DB에 Flyway를 먼저 적용한 뒤 data-only dump에만 수행한다.

## 9. 운영 전 필수 개선

- 실행 승인·감사 로그와 중복 실행 제어
- 장시간 동기 HTTP trigger를 scheduler/비동기 job으로 분리
- 데이터 원천별 rate limit·재시도·circuit breaker
- 동물병원·공원·펫 서비스의 공식 connector와 분류 테스트
- 데이터 충족률·갱신일을 펫 적합도 응답에 노출

설계 배경은 [`../architecture/external-data-batch-design.md`](../architecture/external-data-batch-design.md), DB 관계는 [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md)를 참고한다.
