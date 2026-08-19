> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 ERD 가이드입니다. 현재 스키마 정본은 `docs/architecture/erd-mysql.md`입니다.

# ERD 설계 학습 가이드 — 이전 기준선의 "왜"

> 펫자리 정본 [`erd-mysql.md`](erd-mysql.md)와 짝지어 읽는 학습 자료. **정본이 "무엇"이라면 이 문서는 "왜·원리·대안 비교·실무 함정"**이다. ERD/DB 설계를 처음 다루는 사람이 모범답안을 보면서 실무 수준에 도달하도록 구성.

## 0. 이 가이드를 읽는 법

- **각 절은 독립적**. 관심 있는 결정부터 골라 읽어도 됨.
- 각 절 구조: `결정 → 원리 → 대안 비교 → 펫자리의 선택 이유 → 실무 함정 → 학습 포인트`.
- 모르는 용어는 §6 "용어 사전" 참조.
- 정본 파일을 옆에 띄우고 같이 보길 권장.

## 1. ERD 설계할 때 던지는 질문 (큰 그림)

좋은 ERD는 다음 6가지 질문에 모두 답할 수 있다. 펫자리의 모든 결정은 이 질문 안에 있다.

1. **무엇을 저장할 것인가** — 도메인 모델. 요구사항(FR/UC)에서 명사를 뽑아낸다.
2. **어떻게 식별할 것인가** — PK 전략. 자동증가 정수 vs UUID.
3. **어떻게 연결할 것인가** — FK·관계·정규화 수준. 1:1, 1:M, M:N.
4. **무엇을 보장할 것인가** — 제약(NOT NULL, UNIQUE, CHECK, FK). 잘못된 상태를 DB 단계에서 막는다.
5. **어떻게 빨리 찾을 것인가** — 인덱스. 조회 패턴이 인덱스 설계를 결정한다.
6. **어떻게 변할 것인가** — ON DELETE/UPDATE, 마이그레이션, 확장성.

## 2. 정본을 어떻게 보면 좋은가

[`erd-mysql.md`](erd-mysql.md)의 §5 엔티티 명세를 볼 때:

- **제목 옆 (FR-xxx)** — 근거 요구사항 ID. 클릭해 [`../requirements/requirements-definition.md`](../requirements/requirements-definition.md) 로 가서 원문 확인 가능.
- **컬럼 표** — 타입·제약·기본값. NULL 허용 여부에 항상 의미가 있음.
- **CHECK 제약** — DB가 자동으로 막는 잘못된 상태. 비즈니스 규칙의 DB 레벨 표현.
- **인덱스** — §6 인덱스 전략과 짝지어 봐야 "왜 이 컬럼들에 인덱스를 박았는지" 이해.
- **ON DELETE** — §7 표가 정책 모음.

---

# 3. 우리가 내린 결정 — 원리와 함정

## 3-1. PK 전략 — 왜 `BIGINT UNSIGNED AUTO_INCREMENT`인가

**결정**: 모든 1차 테이블 PK는 `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT`.

### 원리

PK(Primary Key)는 row를 식별하는 단일 값. 세 가지 핵심 요건:

1. **유일성** — 중복 불가
2. **불변성** — 한 번 셋되면 안 바뀜
3. **성능** — 인덱스로 빠르게 찾을 수 있음

PK는 자동으로 클러스터드 인덱스(InnoDB)가 된다. 즉 **PK 순서대로 디스크에 데이터가 정렬되어 저장**됨. PK가 무작위면 INSERT마다 페이지 분할이 일어나 성능 저하.

### 대안 비교

| 방식 | 장점 | 단점 |
|---|---|---|
| **`BIGINT AUTO_INCREMENT`** | 순차 증가 → 페이지 분할 최소, 인덱스 크기 작음(8 bytes), 디버깅 쉬움 | 단일 DB 가정. 다중 DB 합칠 때 충돌 |
| `INT AUTO_INCREMENT` | 4 bytes로 더 작음 | 약 21억 한계. 큰 서비스에선 위험 |
| `UUID v4 (CHAR(36))` | DB 합쳐도 충돌 없음, 추측 불가 (보안) | **무작위 → InnoDB 페이지 분할 비용 큼**, 인덱스 크기 큼(36 bytes), 가독성 나쁨 |
| `UUID v4 (BINARY(16))` | 위 + 인덱스 크기 줄임 | 여전히 무작위. 변환 레이어 필요 |
| `UUID v7 (시간순)` | UUID 장점 + 순차성 | 라이브러리 의존, MySQL 기본 지원 X (8.0 기준) |
| ULID/Snowflake | 분산 환경에서 순차 + 유일 | 자체 발급기 필요 |

### 펫자리가 BIGINT인 이유

- 단일 MySQL 인스턴스. 분산 DB 없음 → UUID의 충돌 회피 이점 무가치.
- 클러스터드 인덱스 성능이 가장 중요한 매물 검색·관심·후기 테이블에서 순차 INSERT 패턴이 최선.
- 한국 부동산 서비스 규모(수십만~수백만 매물) → BIGINT(약 922경) 한계 절대 안 닿음.

### 실무 함정

- **PK가 URL에 노출되면 추측 가능**: `/api/users/123` 다음 `/api/users/124` 가 다른 사용자를 가리킨다. 이걸 막으려면 (a) 권한 체크 철저히, (b) 외부 노출용 별도 UUID/slug 컬럼을 추가하는 방식 검토. 펫자리 1차는 권한 체크로 해결.
- **AUTO_INCREMENT 값은 INSERT 실패해도 소비된다**. 1, 2, 3 INSERT 중 2가 롤백되면 다음 INSERT는 4가 됨. 정상.
- **AUTO_INCREMENT 값을 비즈니스 의미로 쓰지 말 것**. "사용자 번호로 가입 순서 표시" 같은 건 `created_at`을 봐야 함.
- **MySQL 재시작 시** auto_increment 값이 max(id)+1 로 재계산됨(InnoDB 8.0부터는 redo log에 저장되어 보존됨, 그 이전은 재계산).

### 학습 포인트

- 키워드: "clustered index", "page split", "BTree index"
- 추천 자료: MySQL Reference Manual "InnoDB and the ACID Model", Percona Blog "UUIDs are Popular, but Bad for Performance"

---

## 3-2. 정규화 — 왜 `user_profiles`를 `users`에 합쳤나

**결정**: 명세상 1:1로 묶이는 정보는 한 테이블에 둔다. `user_profiles` 같은 별 테이블 안 만든다.

### 원리

정규화는 중복을 줄여 갱신 이상을 막는 과정이다. 보통 3NF까지 학교에서 배운다:

- **1NF**: 컬럼 값이 원자값 (배열·중첩 객체 금지)
- **2NF**: PK 일부에 의존하는 컬럼 분리 (복합 PK일 때만 의미)
- **3NF**: 이행적 종속 제거 ("부서명은 부서ID에 종속" → 부서 테이블로 분리)

**하지만 실무는 3NF가 끝이 아니다.** "성능", "쿼리 단순성", "변경 빈도"를 함께 고려한다. 1:1 분리는 다음 이유 중 하나가 있을 때만:

1. **컬럼 수가 너무 많을 때** (50+ 컬럼)
2. **선택적 데이터가 많을 때** (대부분 NULL)
3. **갱신 주기가 다를 때** (자주 갱신 vs 거의 안 바뀜)
4. **권한·접근 패턴이 다를 때** (민감 정보 분리)
5. **TEXT/BLOB이 거대해서 row 페이징 영향이 클 때**

### 대안 비교

| 방식 | 적용 케이스 |
|---|---|
| **단일 테이블** (펫자리 `users`) | 컬럼 < 30개, 대부분 NOT NULL, 같이 조회 |
| 1:1 분리 (`users` + `user_profiles`) | 위 5가지 사유 중 하나 충족 |
| 수직 파티셔닝 | 한 row 크기가 InnoDB 페이지(16KB) 넘는 경우 |

### 펫자리가 합친 이유

- 펫자리 `users`는 약 12 컬럼. 분리할 만큼 크지 않다.
- 명세 §5 "회원 데이터: 아이디, 이메일, 비밀번호, 이름, 연락처, 권한" — 한 묶음으로 정의.
- 대부분 회원 조회 시 이름·연락처·권한을 같이 본다 → 분리하면 매번 JOIN.
- 분리하면 신규 가입 시 트랜잭션 안에서 2 row INSERT → 무게.

### 실무 함정

- **반대 방향 함정**: 너무 합치면 row가 거대해져 페이지 캐시 효율 떨어짐. `users`에 200 컬럼 박는 건 안티패턴.
- **민감정보** (예: 주민등록번호, 신용카드)는 권한·암호화 분리를 위해 별 테이블로 두는 게 표준. 펫자리엔 해당 없음.
- **자주 갱신되는 컬럼** (예: `last_login_at`, `view_count`)을 다른 컬럼과 같은 테이블에 두면 그 row를 잠그는 부하가 다른 조회에도 영향. 트래픽 큰 서비스에선 분리.

### 학습 포인트

- 키워드: "denormalization", "vertical partitioning", "row size"
- 펫자리에서 의도적으로 안 한 정규화: `regions`는 sido/sigungu/eupmyeondong을 한 테이블에 둠. 엄격한 3NF면 시도/시군구/읍면동 각각 분리가 맞지만, 한국 행정구역은 거의 안 바뀌고 검색 패턴이 "시군구까지"가 표준 → 단일 테이블이 실무 표준.

---

## 3-3. 권한 모델 — 왜 `role` ENUM 단일 컬럼인가

**결정**: `users.role ENUM('USER','AGENT','ADMIN')` 단일 컬럼. RBAC 매핑 테이블 (`roles`, `user_roles`) 안 만든다.

### 원리

권한 모델은 4가지 패턴이 있다 (단순 → 복잡):

1. **단일 role 컬럼** — 한 사람 한 권한. 계층은 코드로.
2. **다중 role 매핑** (M:N `user_roles`) — 한 사람 여러 권한.
3. **RBAC** (Role-Based Access Control) — role에 permissions 묶음, role 갈아끼움.
4. **ABAC** (Attribute-Based) — 동적 조건으로 권한 판정.

뒤로 갈수록 강력하지만 복잡도·성능 비용 큼.

### 펫자리의 권한 사용 케이스 분석

| 요구사항 | 필요한 권한 종류 |
|---|---|
| FR-006 권한 구분 | USER / AGENT / ADMIN 3개 고정 |
| FR-048~050 중개사 매물 등록 | AGENT만 |
| FR-051~056 관리자 기능 | ADMIN만 |
| 일반 매물 검색·관심 | 모두 가능 (비로그인도 일부) |

→ **3개 고정, 동적 부여 없음**. 1번 패턴으로 충분.

### "중개사도 일반 검색하고 싶은데?" 처리

권한 계층(hierarchy) 으로 해결:

```
ADMIN > AGENT > USER
```

Spring Security 설정:

```java
@Bean
public RoleHierarchy roleHierarchy() {
    var hierarchy = new RoleHierarchyImpl();
    hierarchy.setHierarchy("ROLE_ADMIN > ROLE_AGENT \n ROLE_AGENT > ROLE_USER");
    return hierarchy;
}
```

ADMIN이면 AGENT/USER가 할 수 있는 것 다 가능. AGENT면 USER 것 다 가능. **DB에 매핑 테이블 둘 필요 없음**.

### 한 사람이 일반회원 → 중개사 승격?

`UPDATE users SET role = 'AGENT' WHERE id = ?` — 한 컬럼 갱신. 끝.
중개사 부가 정보(`agent_profiles`)는 그때 INSERT.

### 대안: M:N 매핑이 필요한 케이스

- 권한이 5개 이상이고 동적 부여 (예: "메일 발송 권한", "통계 조회 권한")
- 한 사람이 여러 조직·역할 동시 보유 (예: 회사 ↔ 동아리)
- 권한이 자주 추가/변경 (운영팀이 직접 수정)

펫자리는 이 중 어디에도 해당 안 함.

### 실무 함정

- **ENUM 값 추가는 ALTER TABLE 필요**. MySQL에선 메타데이터 변경이라 빠르지만 운영 중에는 신경 써야 함. 값이 자주 추가될 것 같으면 마스터 테이블 검토.
- **권한 체크를 Service 곳곳에 if 문으로 박지 말 것**. Spring Security의 `@PreAuthorize("hasRole('AGENT')")` 또는 `@PostAuthorize` 사용.
- **데이터 권한**과 **기능 권한** 구분: "AGENT는 매물 등록 가능"(기능)과 "AGENT는 자기 매물만 수정 가능"(데이터). 후자는 권한이 아니라 쿼리 조건. `WHERE agent_user_id = currentUser.id` 형태.

### 학습 포인트

- 키워드: "RBAC", "role hierarchy", "Spring Security authorize"

---

## 3-4. 접근성 데이터 — 왜 9개 정형 컬럼인가 (EAV 안티패턴 회피)

**결정**: `property_accessibility`에 접근성 항목을 **9개 고정 컬럼**으로 둔다. "확장형 매핑 테이블"(`accessibility_condition_types` + `property_accessibility_items`) 안 쓴다.

### 원리

요구사항이 "엘리베이터, 경사로, 출입문 폭, 화장실 접근성, 휠체어 이동 가능" 5개를 못박았다 (FR-019, 020, 022~024). 이를 DB에 표현하는 두 방식:

**방식 A: 정형 컬럼 (펫자리 채택)**
```sql
CREATE TABLE property_accessibility (
    property_id BIGINT PK,
    has_elevator BOOLEAN,
    has_ramp BOOLEAN,
    ...
);
```

**방식 B: EAV (Entity-Attribute-Value)**
```sql
CREATE TABLE accessibility_condition_types (
    id, code, name, ...
);
CREATE TABLE property_accessibility_items (
    property_id, condition_type_id, value_boolean, value_numeric, ...
);
```

### EAV의 함정

EAV는 "속성이 동적으로 늘어날 때" 유연하다. 하지만 비용이 크다:

- **타입 안전성 상실** — `value_boolean`, `value_numeric`, `value_text` 컬럼들이 섞임. 값마다 의미 다른데 DB는 모름.
- **쿼리 폭증** — "엘리베이터 있고 경사로 없는 매물" 찾으려면 self-join 두 번:
  ```sql
  SELECT p.* FROM properties p
  JOIN property_accessibility_items i1 ON i1.property_id = p.id
    AND i1.condition_type_id = (SELECT id FROM accessibility_condition_types WHERE code = 'HAS_ELEVATOR')
    AND i1.value_boolean = TRUE
  JOIN property_accessibility_items i2 ON i2.property_id = p.id
    AND i2.condition_type_id = (SELECT id FROM accessibility_condition_types WHERE code = 'HAS_RAMP')
    AND i2.value_boolean = FALSE;
  ```
  vs 정형 컬럼:
  ```sql
  SELECT * FROM property_accessibility WHERE has_elevator = TRUE AND has_ramp = FALSE;
  ```
- **NOT NULL 강제 불가** — "엘리베이터 정보 필수" 같은 제약을 DB로 못 막음.
- **인덱스 비효율** — 9개 컬럼 인덱스 vs items 테이블의 (property_id, condition_type_id) 복합 인덱스 + value 컬럼 분산.

### 펫자리가 정형 컬럼인 이유

- 항목이 **명세에 못박혀 있고 자주 안 늘어남**.
- 점수 산식이 항목별로 다르게 가중치 매김 → 코드에서 컬럼별 명시 접근이 명확.
- 검색 필터의 핵심 쿼리(접근성 조건 필터링)가 한 줄 SQL.
- 향후 항목 추가가 정말 발생하면 `ALTER TABLE ADD COLUMN` 한 번이면 됨 (MySQL 8.0+는 instant ADD 지원).

### EAV가 정당한 케이스

- 사용자가 폼을 동적으로 만들 때 (예: Notion, Airtable 같은 노코드 툴)
- 도메인이 정해지지 않고 운영 중에 확장 (예: 의료 검사 항목 — 1000+ 종류)
- 멀티 테넌시에서 테넌트별 커스텀 필드

펫자리는 이 중 어디에도 해당 안 함.

### 실무 함정

- **"확장성"이라는 미명으로 EAV 채택은 가장 흔한 안티패턴**. 90%는 정형으로 시작해서 나중에 정말 필요할 때 마이그레이션이 옳다.
- **JSON 컬럼**은 EAV의 중간점. MySQL 8.0+ 의 `JSON` 타입에 `{"has_elevator": true, "has_ramp": false}` 저장 가능. 하지만 인덱스·CHECK 어려움. "구조화된 메타데이터지만 검색 안 함" 케이스에만.

### 학습 포인트

- 키워드: "EAV anti-pattern", "schema flexibility vs query simplicity"
- 추천 자료: "SQL Antipatterns" by Bill Karwin — Chapter "Entity-Attribute-Value"

---

## 3-5. 다형성 FK — 왜 두 nullable 컬럼 + XOR CHECK인가

**결정**: `reports`의 신고 대상을 `property_id NULL` + `review_id NULL` 두 컬럼 + `CHECK ((property_id IS NULL) <> (review_id IS NULL))` 로 표현. `target_type` ENUM + `target_id` 단일 컬럼 안 쓴다.

### 원리

"신고는 매물 또는 후기를 대상으로 한다" — 한 row가 둘 중 하나를 참조하는 패턴(polymorphic association).

**방식 A: Polymorphic 단일 컬럼 (Rails 표준)**
```sql
target_type VARCHAR(50),  -- 'PROPERTY' or 'REVIEW'
target_id BIGINT,         -- properties.id or reviews.id
```

**방식 B: 두 nullable FK + XOR CHECK (펫자리 채택)**
```sql
property_id BIGINT NULL FK → properties.id,
review_id   BIGINT NULL FK → reviews.id,
CHECK ((property_id IS NULL) <> (review_id IS NULL))
```

### 두 방식 비교

| 항목 | Polymorphic | 두 FK + XOR |
|---|---|---|
| FK 무결성 | ❌ DB가 강제 못 함 (target_id가 가리키는 테이블을 DB는 모름) | ✅ 강제 |
| 새 타입 추가 | ENUM 값 추가 | 컬럼 추가 + CHECK 갱신 |
| ORM 친화성 | Rails는 표준 지원, JPA는 어색 | JPA에 자연스러움 |
| 인덱스 | (target_type, target_id) | 각 컬럼 개별 |
| 쿼리 | `WHERE target_type='PROPERTY' AND target_id=?` | `WHERE property_id=?` |

핵심 차이: **DB 무결성**. Polymorphic은 target_id가 존재하지 않는 row를 가리켜도 DB가 막지 못함.

### XOR(`<>`) CHECK 해석

```sql
CHECK ((property_id IS NULL) <> (review_id IS NULL))
```

- `property_id IS NULL` 은 BOOLEAN
- `<>` 는 "다르다" 연산
- 두 값이 달라야 통과 → 하나는 NULL, 하나는 NOT NULL → 정확히 하나만 셋

진리표:

| property_id | review_id | property_id IS NULL | review_id IS NULL | XOR | 통과? |
|---|---|---|---|---|---|
| 셋 | 셋 | F | F | F | ❌ |
| 셋 | NULL | F | T | T | ✅ |
| NULL | 셋 | T | F | T | ✅ |
| NULL | NULL | T | T | F | ❌ |

### 펫자리가 XOR인 이유

- 대상이 PROPERTY / REVIEW **2개로 고정**. 새 타입 추가는 매우 드물 것.
- FK 무결성이 더 중요 — 신고 대상이 존재 안 하면 처리 불가.
- ORM(Spring Data JPA) 매핑이 자연스러움 — `@ManyToOne Property property; @ManyToOne Review review;`

### Polymorphic이 정당한 케이스

- 대상 종류가 5개 이상 (예: 댓글이 게시글/사진/영상/문서/이벤트 등에 다 달림)
- 대상이 동적으로 추가 (사용자가 새 타입 정의)
- 정합성 < 유연성 (예: 활동 로그)

### 실무 함정

- **XOR 컬럼이 3개 이상**이면 CHECK가 복잡해짐. 그 시점엔 polymorphic 검토.
- **ON DELETE SET NULL** 일 때 신고 row가 "어디도 가리키지 않는" 상태가 됨. 펫자리는 의도적 — 삭제된 대상에 대한 신고 이력도 보존하기 위함. 단, `result_message`에 "대상 삭제됨" 같은 메타 남기는 게 좋음.
- **인덱스**: 두 컬럼 각각 인덱스가 자연스러움. 펫자리도 그렇게 둠.

### 학습 포인트

- 키워드: "polymorphic association", "exclusive arcs", "MySQL CHECK constraints"

---

## 3-6. 인증 — 왜 JWT인가 (Session과의 비교)

**결정**: JWT (stateless). `user_sessions` 테이블 없음.

### 원리

웹 인증의 두 큰 갈래:

**Session 기반 (stateful)**
1. 로그인 → 서버가 session ID 생성, DB/Redis에 저장
2. 클라이언트는 session ID 쿠키
3. 매 요청 → 서버가 session ID로 저장소 조회, 사용자 확인

**JWT 기반 (stateless)**
1. 로그인 → 서버가 JWT 발급 (사용자 ID·권한·만료 시각 포함, 서버 secret으로 서명)
2. 클라이언트는 JWT를 헤더 또는 쿠키
3. 매 요청 → 서버가 서명 검증만으로 사용자 확인. **DB 조회 불필요**.

### 비교

| 항목 | Session | JWT |
|---|---|---|
| 서버 메모리 | 각 요청마다 저장소 hit | 없음 (검증만) |
| 분산 | 모든 서버가 같은 저장소 참조 (sticky session 또는 Redis) | 어떤 서버든 검증 가능 |
| 무효화 | 저장소에서 삭제 → 즉시 무효 | 만료 전엔 못 막음 (블랙리스트 패턴 필요) |
| 토큰 크기 | 작음 (ID만) | 큼 (서명 + 페이로드) |
| 모바일/SPA | 쿠키 의존 어색 | 헤더 전송 자연스러움 |
| 보안 위협 | 세션 탈취 | XSS·CSRF, 토큰 탈취 시 만료까지 사용 가능 |

### 펫자리가 JWT인 이유

- SPA(Vue) + REST API 구조 → 헤더 인증이 자연스러움.
- 서버 확장 시 sticky session 안 잡아도 됨.
- DB 부하 감소 — 매 요청마다 user_sessions 조회 안 함.
- 명세에 "즉시 강제 로그아웃" 요구사항 없음 → 만료 정책으로 충분.

### 실무 함정

- **JWT에 민감정보 박지 말 것**. 서명은 변조 방지일 뿐 암호화 아님. 누구나 디코드 가능.
- **만료(exp) 너무 길면 위험**. 액세스 토큰 15분~1시간, 리프레시 토큰 1~14일이 표준.
- **로그아웃 처리**: stateless라 서버에서 "이 토큰 죽여" 못 함. 두 가지 대응:
  - (a) 짧은 만료 + refresh token rotation (펫자리 권장)
  - (b) 블랙리스트 Redis (다시 stateful로 회귀)
- **시크릿 키 관리**: 환경변수. 코드에 박지 말 것. 키 노출되면 모든 토큰 위조 가능.
- **알고리즘 함정**: `alg: none` 받지 않도록. RS256 또는 HS256 강제.

### 펫자리 1차에 user_sessions 안 두는 결정의 의미

기존 베이스 코드가 Spring Session 사용한다면 **인증 모듈 재작업이 필요**하다. 이건 ERD 작업과 별개의 후속 MR로 처리.

### 학습 포인트

- 키워드: "JWT", "stateless authentication", "refresh token rotation"
- 추천: jwt.io 디버거로 토큰 구조 직접 보기

---

## 3-7. 소프트 삭제 — `deleted_at` 컬럼 패턴

**결정**: 모든 사용자/매물/후기/이미지 등 본체 테이블에 `deleted_at DATETIME(6) NULL` 추가. 물리 DELETE 거의 안 함.

### 원리

물리 DELETE 의 단점:
- 복구 불가
- 외래키 참조 row가 같이 사라짐 (CASCADE) 또는 막힘 (RESTRICT)
- 통계·감사 깨짐
- "탈퇴한 회원의 후기"가 사라짐 → 다른 사용자에게 영향

소프트 삭제는 row를 남기고 `deleted_at`만 셋:
- 복구 가능
- 외래키 정합성 유지
- 모든 조회에서 `WHERE deleted_at IS NULL` 필터 필요

### 펫자리의 적용 범위

| 테이블 | deleted_at | 사유 |
|---|---|---|
| `users` | ✅ | 탈퇴 후에도 매물 등록자·후기 작성자 추적 필요 |
| `properties` | ✅ | 신고·관심·후기 참조 |
| `reviews` | ✅ | 신고 참조 |
| `agent_profiles` | ❌ | users CASCADE로 따라감 |
| `property_images` | ❌ | properties CASCADE로 따라감 (이력 가치 적음) |
| `property_accessibility(_scores)` | ❌ | properties CASCADE |
| `property_favorites` | ❌ | "관심 해제"는 row 삭제 자연스러움 |
| `reports` | ❌ | 처리 완료된 신고는 status 'RESOLVED' 로 남음. 별 deletion 없음 |
| `admin_audit_logs` | ❌ | 추가만, 절대 삭제 안 함 |

### 실무 함정

- **모든 SELECT에 `WHERE deleted_at IS NULL` 빼먹기 쉬움** — 코드 리뷰 체크 항목. ORM 사용 시 글로벌 필터 (Hibernate `@SQLRestriction`, JPA `@Where`).
- **UNIQUE 제약과 충돌**: `email UNIQUE` 인데 deleted_at된 row가 같은 email 점유 → 신규 가입 막힘. 해결:
  - (a) 탈퇴 시 email 마스킹 (`deleted_2026_xxx@withdrawn.local`)
  - (b) UNIQUE 인덱스를 `(email)` → `(email)` + `WHERE deleted_at IS NULL` partial index (PostgreSQL은 지원, MySQL은 미지원)
  - (c) 펫자리: (a) 채택 권장. 탈퇴 처리 로직에서 email 변형.
- **인덱스에 deleted_at 포함**: 자주 쓰는 검색은 `(status, deleted_at)` 또는 `(region_id, deleted_at)` 복합 인덱스 검토.
- **반대로, 영구 삭제가 정당한 케이스**: GDPR/개인정보보호법 "잊혀질 권리" — 회원이 요청하면 진짜 삭제하거나 식별 불가능하게 익명화.

### 학습 포인트

- 키워드: "soft delete", "tombstone pattern", "GDPR right to be forgotten"

---

## 3-8. ON DELETE 결정 트리

**결정**: 자식 row가 부모 삭제 시 어떻게 될지 4가지 옵션 — `CASCADE` / `SET NULL` / `RESTRICT` / `NO ACTION`. 펫자리는 §7 표로 정리.

### 4가지 옵션

| 옵션 | 동작 |
|---|---|
| `CASCADE` | 부모 삭제 시 자식도 자동 삭제 |
| `SET NULL` | 자식의 FK 컬럼을 NULL로 (FK가 NULL 허용일 때만 가능) |
| `RESTRICT` | 자식이 있으면 부모 삭제 거부 |
| `NO ACTION` | RESTRICT와 비슷 (MySQL InnoDB에선 동일) |

### 결정 트리

```
부모-자식 관계의 의미는?
│
├── 자식이 부모에 "부속" (부모 없으면 의미 없음)
│   예: property_images, property_accessibility, agent_profiles
│   → CASCADE
│
├── 자식이 "이력" (부모 사라져도 보존)
│   예: reports, reviews (after user delete), admin_audit_logs
│   → 자식 FK가 NULL 허용 가능?
│       ├── 예 → SET NULL (참조만 끊고 이력 유지)
│       └── 아니오 → RESTRICT (부모 삭제 자체를 금지)
│
└── 자식이 "별개 도메인" (부모와 약한 관계)
    예: regions ← properties
    → RESTRICT (마스터는 거의 삭제 안 함)
```

### 펫자리 결정 풀이

- `properties` → `property_images`: CASCADE — 매물 사라지면 이미지도 의미 없음
- `properties` → `reviews`: CASCADE — 매물 사라지면 후기 컨텍스트 사라짐
- `properties` → `reports.property_id`: SET NULL — 신고 처리 이력은 보존
- `users` → `properties.agent_user_id`: RESTRICT — 매물 담당자 사라지면 누가 책임? 사용자 물리 삭제 자체를 막음 → 강제로 soft delete 유도
- `users` → `admin_audit_logs.admin_user_id`: SET NULL — 감사 로그는 보존, 누가 했는지만 잃음

### 실무 함정

- **CASCADE 폭주**: A → B → C → D 가 다 CASCADE면 A 한 row 삭제가 수천 row 삭제 트리거. 트랜잭션 길어지고 락 부하 큼. 큰 트리는 배치로 잘라서 삭제.
- **RESTRICT로 막혔는데 삭제하고 싶을 때**: 자식 row를 먼저 정리하거나 옮긴 뒤 부모 삭제. "관리자가 강제 삭제" 시나리오는 별도 트랜잭션·감사 로그 필수.
- **ON UPDATE는?** 펫자리는 모두 default(NO ACTION). PK가 AUTO_INCREMENT라 안 바뀜.
- **테스트 어려움**: ON DELETE 동작은 통합 테스트에서 실제 DELETE 시도해 봐야 검증됨. unit test로 안 잡힘.

### 학습 포인트

- 키워드: "referential actions", "cascade delete", "orphan records"

---

## 3-9. 인덱스 설계 원칙

**결정**: 조회 패턴별 인덱스 설계 (정본 §6).

### 원리

인덱스 = 책의 목차. 없으면 처음부터 다 읽음(full scan), 있으면 점프 가능. **하지만 공짜가 아니다**:

- 디스크 공간
- INSERT/UPDATE/DELETE 시 인덱스도 갱신 (쓰기 비용)
- 너무 많으면 옵티마이저가 어느 거 쓸지 헷갈림

따라서 **조회 빈도 + 카디널리티(고유값 수) + 쓰기 빈도**의 균형.

### 인덱스 종류 (MySQL InnoDB)

| 종류 | 용도 |
|---|---|
| PRIMARY KEY | 클러스터드 인덱스 (자동) |
| UNIQUE | 유일성 + 인덱스 |
| 일반 인덱스 (KEY) | 조회 가속 |
| 복합 인덱스 | 여러 컬럼 묶음 |
| FULLTEXT | 텍스트 검색 |
| SPATIAL | 좌표 (R-tree) |

### 복합 인덱스 컬럼 순서

규칙: **선택성(selectivity) 높은 컬럼이 앞, 또는 WHERE에서 자주 등호로 쓰는 컬럼이 앞**.

펫자리 `idx_properties_status_region (status, region_id)` 풀이:
- `status` 카디널리티 3 (PENDING/ACTIVE/REJECTED), 등호 필터
- `region_id` 카디널리티 수천, 등호 필터
- 쿼리: `WHERE status='ACTIVE' AND region_id=?`
- status로 먼저 좁혀 ACTIVE만 골라낸 뒤 region_id로 인덱스 안에서 점프 → 효율적

**Leftmost prefix rule**: 복합 인덱스 (A,B,C)는 (A), (A,B), (A,B,C) 쿼리에 다 활용. (B), (C), (B,C) 단독엔 안 됨.

### 인덱스를 박지 말아야 할 곳

- 카디널리티 너무 낮음 (`gender` 2~3개 — full scan이 더 빠를 수 있음)
- 자주 갱신되는 컬럼 (`view_count` — 매 조회마다 갱신)
- 매우 큰 컬럼 (TEXT, JSON — prefix 인덱스나 generated column 검토)

### 실무 함정

- **인덱스 풀스캔 vs 무인덱스 풀스캔**: 인덱스가 있어도 row 50%를 조건이 매치하면 옵티마이저가 인덱스 무시. 정상.
- **`EXPLAIN`을 봐야 한다**. "인덱스 만들었는데 안 빨라요"는 보통 옵티마이저가 안 쓰는 경우. `EXPLAIN SELECT ...` 로 `type`, `key`, `rows` 확인.
- **함수 호출은 인덱스 무력화**: `WHERE DATE(created_at) = '2026-05-26'` → 인덱스 안 씀. `WHERE created_at >= '2026-05-26' AND created_at < '2026-05-27'` 로 풀어야 함.
- **OR 조건 함정**: `WHERE a = 1 OR b = 2` 는 인덱스 두 개 따로 쓰기 어려움. UNION 으로 풀거나 복합 인덱스 만들거나.
- **인덱스 너무 많으면**: 일반적 가이드 — 한 테이블에 5~8개 이내. 펫자리 `properties`는 8개로 상한 근처.

### 학습 포인트

- 키워드: "B-tree index", "cardinality", "covering index", "EXPLAIN"
- 추천 자료: "Use The Index, Luke!" (use-the-index-luke.com) — 무료 온라인 책

---

## 3-10. ENUM vs 마스터 테이블

**결정**: 값이 3~10개 고정이면 ENUM, 운영 중 자주 추가되거나 부가 정보(이름·설명·정렬)가 필요하면 마스터 테이블.

### 펫자리 적용

| 컬럼 | 선택 | 이유 |
|---|---|---|
| `users.role` | ENUM(3) | USER/AGENT/ADMIN 영구 고정 |
| `users.status` | ENUM(3) | ACTIVE/SUSPENDED/WITHDRAWN 영구 고정 |
| `properties.property_type` | ENUM(6) | 부동산 유형 거의 안 늘어남 |
| `properties.trade_type` | ENUM(3) | 거래 유형 한국 부동산 표준 |
| `properties.status` | ENUM(3) | 워크플로 단계 |
| `accessibility_condition_types` | (마스터 안 둠) | 9개 컬럼이 항목을 직접 표현 |
| `regions` | **마스터** | 수천 row, 부가 정보(좌표·법정동코드) |

### 비교

| 항목 | ENUM | 마스터 테이블 |
|---|---|---|
| 추가 비용 | `ALTER TABLE` (메타데이터 변경) | INSERT |
| 이름·설명·다국어 | 못 함 (값 자체가 의미) | 컬럼으로 표현 가능 |
| FK 정합성 | 컬럼 값 검증으로 자동 | FK 강제 |
| 조회 성능 | 한 컬럼 비교 | JOIN |
| 정렬·필터 부가 정보 | 없음 | sort_order, is_active 등 |

### 실무 함정

- **ENUM에서 마스터로 마이그레이션은 큰일**: 컬럼 타입 변경 + 모든 row 매핑 + FK 추가. 처음에 잘 결정.
- **ENUM 값 제거**: `ALTER TABLE ... MODIFY COLUMN role ENUM('USER','AGENT')` 같이 줄이면, 제거된 값을 가진 row는 빈 문자열로 변함. 사전 데이터 정리 필수.
- **MySQL ENUM의 함정**: 내부적으로 정수(1, 2, 3)로 저장. 값 순서가 정렬에 영향. 변경 시 주의.
- **다국어**: ENUM은 값 자체가 표시 텍스트가 아님 (서버는 'USER', 화면은 '일반 회원'). i18n은 항상 코드 매핑 필요.

### 학습 포인트

- 키워드: "MySQL ENUM internals", "lookup table vs ENUM"

---

## 3-11. 시간 컬럼 — UTC + DATETIME(6)

**결정**: 모든 시간 컬럼은 `DATETIME(6)`, UTC 저장.

### 원리

**DATETIME vs TIMESTAMP** (MySQL):

| 항목 | DATETIME | TIMESTAMP |
|---|---|---|
| 범위 | 1000~9999 | 1970~2038 (4 byte 한계) |
| 크기 | 8 byte (마이크로초 포함) | 4 byte |
| 타임존 변환 | 안 함 | 세션 타임존에 따라 자동 변환 |
| 2038 문제 | 없음 | 있음 |

펫자리는 `DATETIME(6)` (8 byte, 마이크로초 6자리):
- 2038 문제 회피
- 타임존 자동 변환 안 해서 일관성 (서버 타임존 바꿔도 값 안 바뀜)
- 마이크로초 정밀도 — 동시 INSERT 시간 구분 가능

### 왜 UTC인가

서버는 UTC, **표시 시점에 KST 변환** (Java `ZoneId.of("Asia/Seoul")`).

이유:
- 서버 위치가 바뀌어도 영향 없음
- 글로벌 확장 시 일관됨
- 로그·감사 추적 명확

### 실무 함정

- **`CURRENT_TIMESTAMP` vs `NOW()`**: MySQL에선 동일. `DEFAULT CURRENT_TIMESTAMP(6)` 사용.
- **TIMESTAMP의 자동 변환 함정**: `application.yml`에서 JDBC 타임존 설정 누락 시 KST/UTC 충돌. `jdbc:mysql://...?serverTimezone=UTC` 명시.
- **클라이언트가 timezone 다른 경우**: API는 ISO 8601 (`2026-05-26T14:30:00.000Z`)로 응답. 클라이언트가 자기 로케일로 표시.
- **Java `Date`/`Calendar` 사용 금지**: `LocalDateTime`/`Instant` 사용 (코드 컨벤션 §14).

### 학습 포인트

- 키워드: "DATETIME vs TIMESTAMP", "Y2038 problem", "Instant vs LocalDateTime"

---

## 3-12. utf8mb4 / collation

**결정**: `CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`.

### 원리

- **utf8** (MySQL): 사실 최대 3 byte라 이모지·일부 한자 저장 불가. **잊어라**.
- **utf8mb4**: 진짜 UTF-8 (최대 4 byte). 이모지·확장 한자 OK.
- **Collation** = 비교/정렬 규칙
  - `utf8mb4_bin`: 바이트 단위 비교, 대소문자 구분, 정렬 빠름
  - `utf8mb4_general_ci`: 대소문자 무시, 빠르지만 다국어 정확도 낮음
  - `utf8mb4_unicode_ci`: 유니코드 표준 비교, 다국어 정확, 약간 느림
  - `utf8mb4_0900_ai_ci`: MySQL 8.0 신규, 더 정확 + 빠름. 권장.

펫자리 1차: `utf8mb4_unicode_ci` (호환성 우선). 8.0 안정화 후 `utf8mb4_0900_ai_ci` 검토.

### 실무 함정

- **DB / 테이블 / 컬럼 / 연결의 charset 다르면** 깨짐. 모두 utf8mb4 일관.
- **JDBC URL**: `?useUnicode=true&characterEncoding=utf8`
- **INDEX 길이 제한**: utf8mb4 컬럼 인덱스는 최대 191자 (InnoDB 4byte × 191 = 764 byte ≈ 767 byte 한계). 긴 VARCHAR(255) email 인덱스도 OK (인덱스 prefix 자동).

---

## 3-13. CHECK 제약 / MySQL 버전

**결정**: MySQL 8.0.16+ 강제. CHECK 적극 활용.

### 원리

CHECK = "이 조건을 어기는 row는 INSERT/UPDATE 거부". 비즈니스 규칙의 DB 레벨 표현.

펫자리 예:
- `chk_properties_floor (floor <= total_floors)` — 층이 총 층수 초과 못 함
- `chk_pas_total (total_score BETWEEN 0 AND 100)` — 점수 범위
- `chk_reports_target ((property_id IS NULL) <> (review_id IS NULL))` — XOR

### MySQL 버전 함정

- MySQL 5.7: CHECK 구문은 받지만 **무시함** (NO-OP)
- MySQL 8.0.0~8.0.15: 받지만 무시
- MySQL 8.0.16+: **enforced**

펫자리 운영 환경은 8.0.16+ 강제. CI에서 버전 확인 추가 권장.

### 어플리케이션 validation과의 관계

CHECK는 **마지막 방어선**. 어플리케이션의 `@Valid` 검증을 대체하지 않음.

- @Valid: 입력 시점에서 400 응답 (사용자 친화)
- CHECK: DB가 잘못된 상태에 도달하지 못하게 함 (코드 우회 방어)

두 곳에서 같은 규칙을 표현하면 중복이지만, **DB 무결성을 위한 비용은 정당함**.

### 실무 함정

- **CHECK 위반 시 에러 메시지**: MySQL 메시지는 사용자 친화적이지 않음. 어플리케이션 validation으로 미리 잡고, CHECK는 안전망.
- **NULL과 CHECK**: CHECK가 UNKNOWN 평가되면 통과. `CHECK (price > 0)` 인데 price NULL 가능하면 NULL row 통과함. 의도 확실히.

---

# 4. 자주 만나는 실무 함정 체크리스트

새 테이블·컬럼 만들 때 던지는 자가 점검:

- [ ] 모든 PK는 BIGINT UNSIGNED AUTO_INCREMENT 인가 (마스터 외)
- [ ] `created_at`, `updated_at`, `deleted_at` 있는가 (해당되면)
- [ ] 모든 FK에 ON DELETE 정책이 명시되어 있는가
- [ ] FK 컬럼에 인덱스가 있는가 (MySQL은 FK 만들면 자동 생성하지만 명시)
- [ ] NULL 허용 여부에 의미가 있는가 (NULL = "정보 없음"인지 "해당 없음"인지)
- [ ] UNIQUE는 비즈니스 규칙인가 (예: email)
- [ ] CHECK로 잡을 수 있는 잘못된 상태가 있는가
- [ ] ENUM 값이 자주 안 늘어날 것이라 확신하는가
- [ ] 인덱스가 조회 패턴과 매치하는가 (`EXPLAIN` 확인)
- [ ] 한 테이블 row 크기가 InnoDB 페이지(16KB) 안에 들어가는가
- [ ] 보안 — 민감 정보가 평문 저장되지 않는가 (비밀번호는 hash, 카드번호는 토큰)
- [ ] 정보 분류 — 개인정보 컬럼은 식별되어 있는가 (이름·전화·이메일)

# 5. 학습 로드맵 — "실무 투입 수준" 도달까지

이 가이드를 한 번 읽고 끝이 아니라, 다음 순서로 깊이를 쌓길 권장.

### 단계 1: 펫자리 정본 완전 이해 (1주)

- [`erd-mysql.md`](erd-mysql.md) 의 모든 §를 이 가이드와 짝지어 읽는다
- 각 엔티티를 본인 손으로 다시 그려본다 (종이/Mermaid)
- 다음 질문에 답할 수 있어야 함:
  - "왜 `property_accessibility`는 1:1 NOT NULL인가"
  - "신고 처리 큐 인덱스는 어떻게 설계됐고 왜인가"
  - "user 삭제 시 properties는 어떻게 되나"

### 단계 2: SQL 직접 실행 (1주)

- `docker run mysql:8.0.16` 또는 로컬 MySQL
- `petjari-schema.sql` 적용
- 가짜 데이터 100~1000 row INSERT
- 주요 조회 패턴 (§8) 다 실행 + `EXPLAIN` 분석
- 인덱스 빼고 같은 쿼리 실행해 성능 차이 체감

### 단계 3: 코드와 연결 (2주)

- Spring Data JPA로 엔티티 매핑 (혹은 MyBatis Mapper)
- Controller-Service-Repository 한 흐름 (예: 매물 등록)
- 트랜잭션 경계 의식 — `@Transactional` 어디에 박을지

### 단계 4: 안티패턴 찾기 (계속)

- 다른 오픈소스 프로젝트 ERD 보기 (RealWorld 앱, Sakila 샘플)
- "이건 왜 이렇게 설계됐을까" 추측 → 검증
- "내가 새로 만든다면 다를 게 있나" 질문

### 단계 5: 깊이 학습 (지속)

- 책: "SQL Antipatterns" (Bill Karwin), "Database Internals" (Alex Petrov), "Designing Data-Intensive Applications" (Martin Kleppmann)
- 블로그: Percona, PlanetScale, AWS Database Blog
- 도구 익히기: `EXPLAIN`, `pt-query-digest`, MySQL Workbench EER diagram

# 6. 용어 사전

| 용어 | 뜻 |
|---|---|
| **PK (Primary Key)** | row를 유일하게 식별하는 컬럼 |
| **FK (Foreign Key)** | 다른 테이블 PK를 참조하는 컬럼 |
| **클러스터드 인덱스** | 데이터 자체가 PK 순서로 저장 (InnoDB의 기본) |
| **카디널리티** | 컬럼의 고유값 수. 높을수록 인덱스 효과 좋음 |
| **NULL** | "값 없음/모름". 0이나 빈 문자열과 다름 |
| **정규화** | 중복 제거를 위한 테이블 분리 (1NF, 2NF, 3NF) |
| **역정규화** | 성능을 위해 일부러 중복 둠 |
| **CASCADE** | 부모 삭제 시 자식도 자동 삭제 |
| **소프트 삭제** | row를 남기고 `deleted_at`만 셋 |
| **ON DELETE** | 부모 삭제 시 자식의 동작 정책 |
| **JWT** | JSON Web Token. stateless 인증 표준 |
| **EAV** | Entity-Attribute-Value. 동적 속성 표현 안티패턴 |
| **다형성 FK** | 한 컬럼이 여러 테이블 중 하나를 참조 |
| **Polymorphic association** | 위 다형성 FK의 영문 표현 |
| **utf8mb4** | 진짜 UTF-8. 이모지·확장 한자 저장 가능 |
| **Collation** | 문자 비교/정렬 규칙 |
| **InnoDB** | MySQL 기본 트랜잭션 스토리지 엔진 |
| **CHECK 제약** | DB가 row 저장 시 검증할 조건 |
| **B-tree index** | 일반 인덱스. 균형 트리 구조 |
| **EXPLAIN** | MySQL 쿼리 실행 계획 분석 명령 |
| **Leftmost prefix rule** | 복합 인덱스 (A,B,C)는 (A), (A,B), (A,B,C) 만 활용 |

# 7. 변경 이력

| 일자 | 변경 |
|---|---|
| 2026-05-26 | 최초 작성. 펫자리 정본 백지 재설계와 함께 신설 |
