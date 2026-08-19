# 프론트엔드 코드 컨벤션 (Vue 3 / JavaScript)

> Vue 3, Vite, Vue Router, Bootstrap 5, Kakao Maps 기준. Composition API 우선.

## 1. 컴포넌트 작성 방식

### 1-1. Composition API + `<script setup>` 권장

```vue
<script setup>
import { ref, computed, onMounted } from 'vue';
import { fetchProperties } from '@/api';

const props = defineProps({
  filter: { type: Object, required: true }
});
const emit = defineEmits(['property-selected']);

const properties = ref([]);
const isLoading = ref(false);

const visibleProperties = computed(() =>
  properties.value.filter(p => p.score >= props.filter.minScore)
);

onMounted(async () => {
  isLoading.value = true;
  properties.value = await fetchProperties(props.filter);
  isLoading.value = false;
});
</script>

<template>
  <ul>
    <li v-for="p in visibleProperties" :key="p.id">{{ p.title }}</li>
  </ul>
</template>
```

### 1-2. 크기 제한

- 컴포넌트: **250줄 이내**. 넘으면 분해
- `<script>`: 100줄 넘으면 composable 추출 검토
- `<template>`: 깊이 5 이상 중첩 피함

## 2. 디렉터리

```text
frontend/src/
├── pages/           라우트 페이지 — <DomainName>Page.vue
├── components/      재사용 컴포넌트 — <PascalCase>.vue
├── composables/     재사용 로직 — use<Name>.js (선택)
├── stores/          상태 — <domainName>.js
├── api.js           백엔드 호출 (또는 api/ 디렉터리로 분리)
├── router.js        라우터
├── utils/           유틸 — kebab-case.js
├── assets/          이미지·전역 CSS
└── App.vue
```

## 3. Props / Emits

- 항상 명시적으로 선언 (`defineProps`, `defineEmits`)
- Props 타입과 `required`/`default` 명시
- Props는 변경하지 않음 (`readonly`)
- 부모와의 양방향 바인딩은 `v-model` 또는 `update:<prop>` 이벤트

## 4. 상태 관리

- 컴포넌트 내부 상태: `ref`/`reactive`
- 페이지 간 공유: `stores/`의 plain JS store 모듈
- props drilling 3단계 넘으면 store 도입

## 5. API 호출

- `api.js`(또는 `api/*.js`)에 함수로 분리 — 컴포넌트 안에서 fetch 직접 호출 금지

```js
// api.js
export async function fetchProperties(filter) {
  const res = await fetch(`/petjari/api/properties?${new URLSearchParams(filter)}`);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}
```

- 에러 처리는 컴포넌트에서 try/catch. 사용자에게 적절한 메시지 표시.

## 6. 스타일

- `<style scoped>` 기본
- 전역 스타일은 `assets/styles.css`
- Bootstrap 클래스 우선 활용. 커스텀 CSS는 최소
- 색·간격은 기존 전역 CSS 변수와 컴포넌트 스코프를 우선 사용

## 7. 웹 접근성

제품 주제와 별개로 모든 사용자가 키보드·보조기술로 핵심 흐름을 사용할 수 있어야 한다.

### 7-1. 필수
- 모든 인터랙티브 요소에 키보드 접근 가능
- 이미지 `alt` 속성
- 아이콘 버튼은 `aria-label`
- 폼 인풋에 `<label for>` 연결
- 색만으로 정보 전달 금지 (텍스트·아이콘 병기)
- `<button>` vs `<a>` 의미적 사용 (액션은 button, 이동은 a)

### 7-2. 권장
- `aria-live`로 동적 알림
- 슬라이더는 `aria-valuenow`/`aria-valuemin`/`aria-valuemax`
- 모달은 포커스 트랩 + `Esc`로 닫기
- 대비 4.5:1 이상 (본문)

체크리스트는 [`../requirements/requirements-definition.md`](../requirements/requirements-definition.md) NFR-005.

## 8. 라우팅

- `router.js`에 모든 라우트 등록
- 라우트 이름은 PascalCase (`PropertyDetail`)
- 인증 필요한 라우트는 `meta: { requiresAuth: true }`
- 라우트 가드는 `beforeEach`에서 일괄

## 9. import 경로

- 상대 경로 (`./`, `../`)는 같은 디렉터리 내에서만
- 그 외는 alias 사용: `@/components/...`, `@/stores/...`
- `vite.config.js`에 alias 설정

## 10. 로깅 / 디버깅

- 개발 중 `console.log` 허용. 커밋 전 정리
- 의도적인 진단 로그는 `console.info`/`console.warn`/`console.error`로 의도 명확화
- 프로덕션 빌드에서 `console.log` 제거 검토 (`vite-plugin-remove-console` 등)

## 11. 코드 포맷

- 들여쓰기: 2 spaces
- 세미콜론: 사용
- 따옴표: 작은따옴표 `'` 기본, 템플릿 리터럴 ``` ` ```
- 줄 길이: 100~120자
- ESLint + Prettier 설정을 따른다. `npm run lint`, `npm run format:check`로 확인한다.

## 12. 테스트 (요약, 상세는 [`testing.md`](testing.md))

- Vitest + Vue Test Utils
- 컴포넌트 단위 테스트
- E2E는 Playwright 검토 (선택)

## 13. 자주 묻는 결정

| 상황 | 답 |
|---|---|
| `ref` vs `reactive` | 단일 값은 `ref`, 객체 묶음은 `reactive` (한 컴포넌트에서 일관성) |
| Options API 써도 되나 | 신규는 Composition API. 기존 Options API 코드는 점진 마이그레이션 |
| 컴포넌트 vs composable | UI 있으면 컴포넌트, 로직만이면 composable |
| async setup | `<script setup>` 안에서 `async` 사용은 Suspense 필요. 일반 `onMounted` 권장 |
| store는 언제 | 2개 이상 컴포넌트가 공유하는 상태 |

## 14. 안티패턴

- props 직접 수정 (`props.value = ...`)
- 컴포넌트 안에서 fetch 직접 호출 (api.js 우회)
- 거대한 페이지 컴포넌트 (500줄+)
- 전역 변수에 상태 두기
- 인라인 스타일 남발 (디자인 일관성 깨짐)
- 키보드 접근 없는 클릭 핸들러 (`<div @click>`)
