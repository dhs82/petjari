# 펫자리 컨벤션 치트시트

> 한 페이지에 핵심 전부. 모호하면 이 파일을 먼저 본다.
> 상세는 [`repo-structure.md`](repo-structure.md), [`git.md`](git.md), [`naming.md`](naming.md), [`code-backend.md`](code-backend.md), [`code-frontend.md`](code-frontend.md).

## 1. 새 파일 어디에?

```text
코드?
├── Java                 → backend/src/main/java/org/example/petjari/<계층>/
├── Java 테스트          → backend/src/test/java/...
├── Spring 리소스        → backend/src/main/resources/
├── Vue 페이지           → frontend/src/pages/<Name>Page.vue
├── Vue 컴포넌트         → frontend/src/components/<Name>.vue
├── Vue composable      → frontend/src/composables/use<Name>.js
├── Vue store           → frontend/src/stores/<domain>.js
├── JS 유틸             → frontend/src/utils/<kebab>.js
├── Flyway migration    → backend/src/main/resources/db/migration/
├── .sql 스냅샷/시드     → docs/database/
└── 환경 변수            → .env (커밋 금지)

문서?
├── 제품 정의 (정체성)   → docs/product/
├── 요구사항 (FR/UC)    → docs/requirements/
├── 기술 구조·ERD       → docs/architecture/
├── 규칙 (코드/git)      → docs/conventions/
├── AI 가이드           → docs/ai/
├── 실행 절차           → docs/runbook/
├── 일정·WBS           → docs/planning/
└── 이미지·ERD 그림     → docs/assets/

설정?
├── Claude Code 설정     → .claude/
├── GitLab 이슈/MR 템플릿 → .gitlab/
├── 에디터 표준          → .editorconfig
└── git 메타            → .gitattributes
```

## 2. 이름 규칙 한 표

| 대상 | 규칙 | 예 |
|---|---|---|
| 문서 (.md) | `kebab-case.md` | `tech-stack.md` |
| 루트 메타 | 관습 대문자 | `README.md`, `CLAUDE.md` |
| Java 클래스 | `PascalCase` | `PropertyService` |
| Java 메서드/변수 | `camelCase` | `findById`, `propertyId` |
| Java 상수 | `UPPER_SNAKE` | `MAX_PAGE_SIZE` |
| Java 패키지 | `lowercase` | `org.example.petjari.service` |
| Vue 페이지 | `<Name>Page.vue` | `SearchPage.vue` |
| Vue 컴포넌트 | `<Name>.vue` (PascalCase) | `PropertyCard.vue` |
| JS 함수/변수 | `camelCase` | `fetchProperties` |
| JS 유틸 파일 | `kebab-case.js` | `format-currency.js` |
| CSS 클래스 | `kebab-case` | `.property-card` |
| DB 테이블 | `snake_case` 복수 | `properties`, `property_pet_policies` |
| DB 컬럼 | `snake_case` | `created_at`, `has_elevator` |
| DB FK | `<참조단수>_id` | `user_id`, `property_id` |
| API URL | `/api/<kebab>` 복수 | `/api/properties` |
| API JSON 키 | `snake_case` | `entrance_door_width_cm` |
| Boolean | `is_/has_` 접두사 | `is_active`, `has_ramp` |

## 3. 브랜치 / 커밋 / MR

```text
브랜치:  <type>/<scope>-<요약>
타입:    feat | fix | chore | docs | refactor | test | perf
예시:    feat/pet-fit-score-api
         fix/login-session-timeout
         chore/upgrade-spring-boot
         docs/update-readme
```

```text
커밋:    <type>(<scope>): <50자 이내 요약>

         (빈 줄)
         왜 이 변경이 필요했는지 1~5줄
         (빈 줄)
         Refs FR-xxx | Closes #이슈

예시:    feat(pet-fit): 점수 산정 API 추가
         fix(auth): 비밀번호 변경 시 세션 무효화
         docs(conventions): naming.md 추가
```

MR 제목: 대표 커밋 메시지 첫 줄과 동일. 본문은 [`.gitlab/merge_request_templates/Default.md`](../../.gitlab/merge_request_templates/Default.md) 사용.

## 4. 절대 하지 말 것

| ❌ | ✅ |
|---|---|
| `main` 직접 push | 브랜치 → MR |
| `git push --force` | 사용자 명시 승인 시만 |
| `git reset --hard` | 사용자 명시 승인 시만 |
| 같은 정보 두 문서에 작성 | 정본 + 링크 |
| Controller에서 Repository 호출 | Controller → Service → Repository |
| 컴포넌트에서 `fetch()` 직접 | `src/api.js` 경유 |
| UI에 ARIA/alt/label 누락 | 모든 인터랙티브 요소에 의미적 속성 |
| API Key/비밀번호 코드/문서에 작성 | `.env` 외부화 |
| `System.out.println` | SLF4J `log.info/warn/error` |
| `console.log` 커밋 | 개발 중만, 커밋 전 제거 |
| 테스트 없는 새 Service 메서드 | 단위 테스트 동반 |
| `@Data` Entity | `@Getter` + 명시 생성자 |

## 5. 자동 검증 — 어기면 자동 차단

| 단계 | 차단하는 도구 |
|---|---|
| 커밋 (포맷/린트) | husky pre-commit + lint-staged + ESLint/Prettier |
| 커밋 메시지 | husky commit-msg + commitlint (Conventional Commits) |
| Java 빌드 | Maven Spotless plugin — `mvn package` 실패 |
| Vue/JS 빌드 | npm script — `npm run build`가 ESLint 자동 실행 |
| Push (브랜치 보호) | GitLab protected branch — `main` 직접 push 거부 |
| MR (CI) | CI가 설정된 프로젝트에서는 빨간 CI 머지 차단 |
| MR (룰) | GitLab push rule — 메시지/파일/크기 정책 |

**컨벤션을 지키는 게 가장 빠른 길.** 어기면 위 게이트가 막는다.

## 6. 새 기능 만들기 (표준 흐름)

```text
0. 현재 브랜치와 작업 트리를 확인하고 사용자 변경을 보존
1. FR ID 확인 (docs/requirements/requirements-definition.md)
2. 브랜치 작업이 요청된 경우 `feat/<scope>-<요약>` 생성
3. 코드 작성 (이 치트시트 + 영역별 AGENTS.md)
4. 테스트 작성 (docs/conventions/testing.md)
5. mvn package 또는 npm run build로 로컬 검증
6. git commit -m "feat(scope): 요약"  (Conventional Commits)
7. 요청·승인을 확인한 경우에만 push
8. 요청된 경우 MR 생성
9. CI 통과 + 리뷰 1+ → 머지
```

> 코드 변경 요청은 commit·push·MR 권한까지 자동으로 포함하지 않는다. Git 상태 변경은 요청 범위와 [`git.md`](git.md)를 따른다.

## 7. 모호하면

1. 이 치트시트 → 2. `docs/conventions/<주제>.md` 정본 → 3. 사용자에게 짧게 질문. **추측 금지**.
