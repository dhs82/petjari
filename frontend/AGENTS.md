# frontend/AGENTS.md — 프론트엔드 작업 자동 컨텍스트

> 프론트엔드(Vue 3 + Vite) 디렉터리에 진입한 AI 세션이 자동 로드하는 컨텍스트.
> 루트 [`../CLAUDE.md`](../CLAUDE.md) / [`../AGENTS.md`](../AGENTS.md)는 이미 로드되어 있다고 가정.

## 자동 로드 컨벤션

@../docs/conventions/code-frontend.md
@../docs/conventions/naming.md
@../docs/conventions/testing.md
@../docs/architecture/tech-stack.md

## 프론트엔드 작업 시 절대 약속

1. **Composition API + `<script setup>`** — Options API 신규 작성 금지
2. **컴포넌트 250줄 이내** — 넘으면 분해
3. **Props/Emits 명시적 선언** — `defineProps`, `defineEmits` 필수
4. **API 호출은 `src/api.js` 경유** — 컴포넌트 안에서 `fetch` 직접 호출 금지
5. **`<style scoped>` 기본** — 전역 스타일 자제
6. **접근성 필수** — `aria-label`, `alt`, `<label for>`, 키보드 접근, 색만으로 정보 전달 금지
7. **`<button>` vs `<a>` 의미적 사용** — 액션은 button, 이동은 a
8. **import 경로**: 외부는 alias `@/...`, 같은 폴더만 상대 경로

## 파일 위치

```text
frontend/src/
├── pages/         <Name>Page.vue (PascalCase)
├── components/    <Name>.vue (PascalCase)
├── composables/   use<Name>.js (camelCase, 선택)
├── stores/        <domainName>.js (camelCase)
├── utils/         <kebab-case>.js
├── api.js         백엔드 호출 (또는 api/ 디렉터리로 분리)
└── router.js
```

## 빌드·테스트 (npm)

| 명령               | 효과                                |
| ------------------ | ----------------------------------- |
| `npm run dev`      | 개발 서버 (`http://localhost:5173`) |
| `npm run lint`     | ESLint 검사                         |
| `npm run lint:fix` | 자동 수정                           |
| `npm run format`   | Prettier 적용                       |
| `npm test`         | Vitest                              |
| `npm run build`    | 빌드 (lint 자동 실행)               |

**`npm run build`는 ESLint 위반 시 실패**. 푸시 전 로컬 빌드 확인.

## 커밋 시 자동

- `husky` pre-commit → 변경된 `.vue/.js` 파일에 ESLint+Prettier 자동 실행
- `husky` commit-msg → Conventional Commits 형식 강제. 어기면 커밋 거부

## 웹 접근성 필수 체크 (펫자리 기본 품질)

펫자리 사이트는 모든 사용자가 탐색할 수 있도록 웹 접근성을 지켜야 한다.

- [ ] 모든 인터랙티브 요소에 키보드 접근 가능
- [ ] 이미지 `alt` 속성
- [ ] 아이콘 버튼 `aria-label`
- [ ] 폼 인풋 `<label for>` 연결
- [ ] 색만으로 정보 전달 X (텍스트·아이콘 병기)
- [ ] 슬라이더 `aria-valuenow`/`aria-valuemin`/`aria-valuemax`
- [ ] 모달 포커스 트랩 + Esc 닫기
- [ ] 본문 색 대비 4.5:1 이상

## 자주 묻는 결정 (Vue)

| 상황                   | 답                                                                       |
| ---------------------- | ------------------------------------------------------------------------ |
| `ref` vs `reactive`    | 단일 값은 `ref`, 객체 묶음은 `reactive` — 한 컴포넌트 일관성             |
| 컴포넌트 vs composable | UI 있으면 컴포넌트, 로직만이면 composable                                |
| store는 언제           | 2개 이상 컴포넌트가 공유하는 상태                                        |
| async setup            | `<script setup>` 안 `async` 사용은 Suspense 필요 — 일반 `onMounted` 권장 |

## 안티패턴

- props 직접 수정
- 컴포넌트에서 fetch 직접
- 거대 페이지 컴포넌트 (500줄+)
- 전역 변수로 상태 관리
- 인라인 스타일 남발
- 키보드 접근 없는 `<div @click>`
- `console.log` 커밋
