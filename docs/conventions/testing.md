# 테스트 컨벤션

> 백엔드(JUnit 5), 프론트엔드(Vitest) 작성 규칙.

## 1. 원칙

1. **새 기능은 새 테스트와 함께.** PR에 테스트가 없으면 사유 명시
2. **느린 테스트는 분리.** 단위 1초 이내, 통합 5초 이내가 목표
3. **테스트도 코드.** 컨벤션 동일하게 적용 (네이밍, 크기 제한)
4. **AI가 생성한 테스트도 직접 검토.** 의미 없는 테스트 자동 생성 금지 ([`../ai/usage-rules.md`](../ai/usage-rules.md))

## 2. 백엔드 (Java + JUnit 5 + Spring Boot Test)

### 2-1. 파일 위치
```text
backend/src/test/java/org/example/petjari/
├── service/      단위 테스트 (Mockito)
├── controller/   웹 계층 테스트 (@WebMvcTest)
├── repository/   DB 계층 테스트 (@DataJpaTest 또는 @JdbcTest)
└── integration/  통합 테스트 (@SpringBootTest)
```

### 2-2. 명명

- 단위 테스트: `<클래스명>Test.java`
- 통합 테스트: `<클래스명>IT.java`
- 메서드 명: 한국어 또는 `should_<예상>_when_<조건>`

```java
@Test
@DisplayName("반려동물 정책이 불가이면 적합 후보로 표시하지 않는다")
void shouldMarkIncompatible_whenPetNotAllowed() { ... }
```

### 2-3. 구조 — Given/When/Then

```java
@Test
void categoryScores_returnsUnknownAccess_whenElevatorUnknown() {
    // given
    PropertyForm.PetPolicyInput policy = emptyPetPolicy();
    PetFitScoreCalculator calculator = new PetFitScoreCalculator();

    // when
    CategoryScores scores = calculator.categoryScores(policy, emptyFacilityCounts());

    // then
    assertThat(scores.access()).isNull();
}
```

### 2-4. 어서션
- AssertJ 권장: `assertThat(...).isEqualTo(...)`
- JUnit 기본 `assertEquals`도 허용 단 한 파일 안에서 한쪽으로 일관

### 2-5. Mockito
- 외부 의존성(Repository, 외부 API)은 mock
- 같은 도메인 내부 헬퍼는 mock하지 말고 실제 호출
- `@MockBean` (Spring) vs `@Mock` (순수 단위) 구분

### 2-6. Spring 통합 테스트
- `@SpringBootTest`는 비용이 큼. 필요한 부분만 (`@WebMvcTest`, `@DataJpaTest`)
- 통합 테스트는 **실제 DB**에 대해 (모킹된 DB는 운영 마이그레이션 격차를 가림)
- Testcontainers로 MySQL 띄우는 패턴 권장 (PoC 가치 있을 때 도입)

### 2-7. 커버리지
- 목표: Service 80%+, Controller 70%+
- 도구: JaCoCo (`mvn jacoco:report`)
- 100% 강요 안 함 — 의미 없는 테스트가 더 나쁘다

## 3. 프론트엔드 (Vitest + Vue Test Utils)

### 3-1. 파일 위치
```text
frontend/src/
├── components/PropertyCard.vue
├── components/PropertyCard.test.js     ← 같은 폴더에 .test.js
├── utils/format-currency.js
└── utils/format-currency.test.js
```

또는 별도 `__tests__/` 디렉터리. 한쪽으로 일관.

### 3-2. 명명
- 파일: `<원본>.test.js` 또는 `<원본>.spec.js` (한쪽으로 일관, 펫자리는 `.test.js`)
- describe/it 한국어 권장

```js
describe('PropertyCard', () => {
  it('펫 적합도와 정책 확인 상태가 표시된다', async () => { ... });
  it('관심 매물 버튼을 누르면 emit 한다', async () => { ... });
});
```

### 3-3. 컴포넌트 테스트 예시

```js
import { mount } from '@vue/test-utils';
import PropertyCard from './PropertyCard.vue';

describe('PropertyCard', () => {
  it('펫 적합도가 표시된다', () => {
    const wrapper = mount(PropertyCard, {
      props: { property: { id: '1', title: '집', score: 85 } }
    });
    expect(wrapper.text()).toContain('85');
  });
});
```

### 3-4. 모킹
- API 호출은 `vi.mock('@/api')`로 모킹
- 시간/랜덤은 `vi.useFakeTimers()`/고정 seed

### 3-5. E2E
- Playwright 검토 (선택)
- 핵심 사용자 시나리오 1~3개만 (전수 시도 금지 — 유지 비용 큼)

## 4. 테스트 작성 우선순위

1. **버그 재현 테스트** — 버그 수정 전 실패하는 테스트 먼저
2. **핵심 비즈니스 로직** — 펫 적합도 산식, nullable 정책, 권한 검사 등
3. **공개 API 컨트롤러** — `@WebMvcTest`
4. **유틸리티 함수** — `PasswordGenerator`, 점수 산식 헬퍼
5. **UI 컴포넌트** — 핵심 페이지

## 5. AI가 테스트 작성 시 주의

- 의미 없는 테스트(단순 getter/setter 호출) 생성 금지
- 실제 사용자 시나리오 기반 테스트
- 어서션 없는 테스트 금지 (`assertThat`이 반드시 있어야)
- 모킹된 값이 실제 데이터와 형식이 다른 케이스 주의 — 격리되어 거짓 통과 가능

## 6. 자동 검증

- 로컬 기본 검증은 `cd backend && mvn test`, `cd frontend && npm run test`
- 빌드 검증은 `cd backend && mvn package`, `cd frontend && npm run build`
- 커밋 전에는 Husky/lint-staged가 변경 파일 포맷·린트를 검사한다.
- GitLab CI/CD를 적용한 환경에서는 위 명령을 job으로 묶고 실패 시 MR 머지를 막는다.

## 7. 안티패턴

- 외부 네트워크에 의존하는 단위 테스트
- 테스트끼리 상태를 공유 (실행 순서에 의존)
- 100줄 넘는 단일 테스트
- 무엇을 검증하는지 모호한 어서션 (`assertNotNull(result)` 만 있는 등)
- `Thread.sleep`/`setTimeout` 기반 동기화 (Awaitility 또는 fake timer)
