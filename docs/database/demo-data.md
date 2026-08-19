# 펫자리 demo 데이터

> `DemoDataSeeder`는 로컬 시연용 가상 계정·매물·펫 정책·시설·제안·채팅을 `demo` Spring profile에서만 만든다. 운영·공유 DB에 사용하지 않는다.

정본: [`DemoDataSeeder.java`](../../backend/src/main/java/org/example/petjari/config/DemoDataSeeder.java)

## 1. 구성 원칙

- `@Profile("demo")`로 기본·운영 profile과 분리
- `@petjari.local` 가상 계정으로 소유 범위 식별
- 기존 대표 demo 계정이 있으면 중복 seed를 건너뜀
- `PropertyService` 흐름으로 매물·`petPolicy`·펫 적합도 저장
- 외부 API 없이 지도 표본을 볼 수 있도록 가상 좌표 사용
- `VETERINARY`, `WALKING_PARK`, `PET_SERVICE` 가상 시설은 실제 업체·공공데이터가 아님

시드의 정책·시설명·가격·좌표를 운영 정보나 데이터 정확성 증거로 사용하지 않는다.

## 2. 실행

```powershell
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

또는 현재 PowerShell 세션에서만 profile을 지정한다.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'demo'
mvn spring-boot:run
```

실행 뒤 로그의 seed 성공·건너뜀 상태를 확인한다. demo 계정 정보는 소스 또는 별도 로컬 개발 안내에서 확인하고 실제 서비스 비밀번호를 재사용하지 않는다.

## 3. 확인 항목

- 반려동물 허용·불가·미확인 정책이 서로 다른 UI로 표시되는가
- 허용 동물 배열, 크기·마릿수와 추가 보증금이 저장·재조회되는가
- 엘리베이터·안전문·바닥·발코니·세척·방음의 nullable 상태가 보존되는가
- 7개 펫 적합도와 가상 시설 count가 예상대로 연결되는가
- 집주인 매물에 여러 중개사 제안과 `petPolicyVisit`가 보이는가
- 제안 선택과 별도의 매물 buyer·seller 채팅, 후기·신고 흐름이 각각 권한을 지키는가

가상 펫 시설이 있기 때문에 demo에서 점수가 보인다는 사실은 실제 외부 펫 데이터 connector가 구현됐다는 증거가 아니다.

## 4. 정리

가장 안전한 방법은 demo 전용 disposable DB를 사용하고 전체 DB를 폐기하는 것이다. 공유 DB에서 이메일 패턴만 믿고 부분 삭제하면 채팅·알림·신고·감사 FK나 실제 데이터가 함께 영향을 받을 수 있다.

로컬 전용 `petjari` DB 전체 데이터를 초기화해야 하고 대상이 정확함을 확인했다면 [`reset-petjari.sql`](reset-petjari.sql)을 검토한 뒤 사용한다. 이 스크립트는 파괴적이며 Flyway table 정의·history만 보존한다.

부분 purge가 꼭 필요하면 먼저 다음으로 대상 수와 관련 FK를 조회하고, 트랜잭션·백업·검증 절차를 별도 작성한다.

```sql
SELECT id, email, role
FROM users
WHERE email LIKE '%@petjari.local';

SELECT p.id, p.title, u.email
FROM properties p
JOIN users u ON u.id = p.agent_user_id
WHERE u.email LIKE '%@petjari.local';
```

확인 없이 삭제 SQL을 바로 실행하지 않는다.
