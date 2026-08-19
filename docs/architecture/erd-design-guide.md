# 펫자리 ERD 설계 가이드

> 현재 DDL과 관계는 [`erd-mysql.md`](erd-mysql.md)가 정본이다. 이 문서는 주요 설계 결정의 이유를 설명한다.

## 1. 사용자와 역할

`users` 하나에 `USER`, `AGENT`, `ADMIN`을 두고 역할별 부가 정보만 분리한다. 보호자와 집주인은 별도 계정 역할이 아니다. 같은 `USER`가 집을 찾고 본인 매물을 등록할 수 있으며 소유권은 매물 등록자 관계로 판정한다.

공개 회원가입은 `USER`만 생성하고 관리자가 `users.role`을 바꿔 `AGENT`를 부여한다. `agent_profiles`는 사무소·자격·검증 상태를 담을 수 있지만 현재는 demo seed와 조회에만 사용되며, 운영자가 프로필을 작성·심사하거나 `verified`를 권한 전제 조건으로 강제하는 온보딩 API는 없다.

대표 펫 프로필은 `user_pet_profiles` 1:0..1이다. 현재 요구가 “가구의 대표 조건”이므로 단순하고 조회가 빠르다. 이름·품종·생년월일을 가진 개체별 프로필이 필요해지면 자식 테이블을 새 migration으로 추가한다.

## 2. 정책과 점수 분리

`property_pet_policies`는 등록·확인된 사실, `property_pet_fit_scores`는 파생 값이다.

- 정책: 허용 동물, 크기·마릿수, 추가 보증금, 시설과 메모
- 점수: 7개 category, 기본 총점, 계산 상세·시점
- 가중치: `user_pet_fit_weights`에 사용자별 저장

정책과 점수를 한 테이블에 합치면 사실 수정과 재계산 이력이 섞이고 개인화 때문에 중복이 늘어난다. 객관 category를 한 번 저장하고 요청자의 가중치로 총점을 계산한다.

## 3. nullable boolean

펫 정책 시설은 삼상태다.

```text
TRUE  = 확인된 허용/설치
FALSE = 확인된 불가/미설치
NULL  = 아직 확인하지 않음
```

DB default를 무조건 `FALSE`로 두거나 DTO 변환에서 null을 false로 바꾸면 정보 부족을 부정 정보로 왜곡한다. 검색·점수·UI·seed 모두 같은 의미를 유지한다.

## 4. 정형 컬럼과 JSON

자주 검색하고 validation이 필요한 정책은 정형 컬럼을 사용한다.

- `pet_allowed`, `max_pet_size`, `max_pet_count`, `extra_deposit`
- `has_elevator`, `has_safety_gate`, `has_non_slip_floor`, `has_balcony_safety`, `has_pet_wash_station`, `has_soundproofing`

`calculation_detail`처럼 계산 근거가 버전별로 확장되고 직접 필터링하지 않는 값은 JSON이 적합하다. 핵심 검색 조건을 JSON에만 넣지 않는다.

허용 동물은 API에서 `string[]`, 현재 DB에서는 검증된 코드의 쉼표 직렬화다. 복잡한 종별 규칙이나 개별 보증금이 필요해지면 `property_allowed_pet_types` 자식 테이블로 정규화한다.

## 5. 외부 시설 분류

통합 `facilities`는 좌표 조회를 단순화하지만 유형 오분류 위험이 있다.

- `VETERINARY`: 실제 동물병원 원천만
- `WALKING_PARK`: 공원 존재와 반려동물 출입 규칙을 구분
- `PET_SERVICE`: 미용·호텔·돌봄 등 분류 근거 보존
- 일반 `HOSPITAL`과 장애인 편의시설은 펫 유형으로 치환 금지

원천 자연키, source, attributes, synced_at을 보존하고 폐업·중복·좌표 누락을 점수 계산 전에 걸러낸다.

## 6. 호환 컬럼

`properties.agent_user_id`는 원본 구조에서 유지한 이름이지만 현재는 `USER` 집주인 또는 `AGENT` 등록자를 가리킬 수 있다. 의미가 어색해도 mapper·SQL·DTO 전체를 동시에 바꾸지 않는 부분 rename은 더 위험하다. 별도 migration과 호환 기간을 설계할 때만 `registrant_user_id` 같은 이름으로 변경한다.

## 7. 무결성과 삭제

- 금액은 0 이상, 마릿수와 평점은 범위를 CHECK한다.
- `pet_allowed=TRUE`일 때 허용 종류·크기·마릿수 validation을 서버와 DB에서 맞춘다.
- 관심 매물은 `(user_id, property_id)` 복합 PK로 중복을 막는다.
- 신고 대상은 매물 또는 후기 중 정확히 하나다.
- 매물의 이미지·옵션·정책·점수는 cascade 가능하지만 거래·감사 데이터는 보존을 우선한다.

## 8. 인덱스 결정

인덱스는 실제 조회 패턴과 `EXPLAIN`을 근거로 추가한다.

- 공개 목록: 상태·지역·거래/매물 유형·가격
- 지도: 위경도 + bounding box/limit
- 펫 정책: 자주 쓰는 허용 조건
- 점수: total/grade 정렬
- 최근·알림·메시지: 소유자/방 + 최신순
- 외부 시설: 유형·좌표·원천 unique

쓰기 비용과 cardinality가 낮은 boolean 단독 인덱스를 함께 고려한다.

## 9. Migration

빈 `petjari` DB에서 모든 `V*.sql`이 순서대로 적용되는 것을 테스트한다. 적용된 migration을 고쳐 쓰지 않고 새 버전을 추가한다. snapshot SQL은 설명·리뷰용이며 Flyway history를 대체하지 않는다.
