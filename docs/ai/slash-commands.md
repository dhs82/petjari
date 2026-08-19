# 슬래시 커맨드

> 자주 쓰는 프롬프트를 한 파일로 저장해 `/<이름>`으로 호출. 팀 공유 가능.

## 1. 개념

슬래시 커맨드는 **재사용 가능한 프롬프트**다.

```text
사용자: /ship
       ↓
Claude가 .claude/commands/ship.md의 내용을 읽고 그대로 실행
```

예를 들어 `/ship` 한 번이면 "변경사항 분석 → Conventional Commit으로 커밋 → MR 생성"의 다단계 작업을 일관되게 처리할 수 있다.

## 2. 저장 위치 — Claude Code + Codex CLI 동시 호환

펫자리는 **두 AI 도구 호환**을 위해 진실 위치를 분리. 두 도구의 양식이 달라서 sync 스크립트가 각각 변환·복사한다:

```text
프로젝트 루트/
├── prompts/                          ← 진실 위치 (사람이 편집)
│   ├── README.md
│   ├── ship.md
│   └── ...
├── .claude/commands/                 ← Claude Code 자동 로드 (단일 파일)
│   ├── ship.md
│   └── ...
└── .codex/skills/                    ← Codex CLI 자동 로드 (디렉터리 단위)
    ├── ship/
    │   └── SKILL.md
    └── ...
```

| 도구 | 자동 로드 위치 | 호출 |
|---|---|---|
| **Claude Code** | `.claude/commands/<name>.md` | `/이름` + 탭 자동완성 |
| **OpenAI Codex CLI** (`@openai/codex`) | `.codex/skills/<name>/SKILL.md` | `/skills` 목록 · `$이름` 멘션 · description 자동 트리거 |

> **Codex Custom Prompts(`~/.codex/prompts/`, `.codex/prompts/`)는 2026 deprecated.** 펫자리는 Codex Skills로만 가져간다. 구 `.codex/prompts/` 디렉터리는 sync 스크립트가 자동 제거.

### 양식 차이 — sync 스크립트가 처리

| 항목 | 진실 위치 `prompts/<name>.md` | Claude 변환 | Codex Skills 변환 |
|---|---|---|---|
| frontmatter | `description`, `argument-hint` (선택) | 그대로 복사 | `name` + `description` 만 추출, `argument-hint` 제거 |
| 파일 구조 | 단일 `.md` | 단일 `.md` | 디렉터리 + `SKILL.md` |
| `$ARGUMENTS` 본문 | 사용 가능 | 그대로 | 그대로 (Codex Skills는 placeholder 미지원이지만 모델이 자연어로 매핑) |

### 동기화 절차

새 커맨드 작성·수정 시:
1. `prompts/<name>.md` 편집
2. 동기화 스크립트 실행:
   ```powershell
   # Windows
   powershell.exe -ExecutionPolicy Bypass -File scripts/sync-prompts.ps1
   ```
   ```bash
   # Mac/Linux/Git Bash
   bash scripts/sync-prompts.sh
   ```
3. `.claude/commands/`와 `.codex/skills/`가 자동으로 갱신 (orphan도 제거)
4. 3개 디렉터리 모두 커밋

### 개인 전역 커맨드

본인만 쓰는 커맨드는 도구별 홈 디렉터리:
- Claude: `~/.claude/commands/<name>.md`
- Codex: `~/.codex/skills/<name>/SKILL.md`

(git 추적 안 됨, 본인 컴퓨터에만)

## 3. 파일 양식

```markdown
---
description: 변경사항을 커밋하고 MR을 생성한다
argument-hint: "(선택) MR 제목"
---

# 작업

다음을 수행하라:

1. `git status`와 `git diff`를 확인해 변경 내용 파악
2. 영향 받는 컨벤션 확인 ([`docs/conventions/`](../conventions/))
3. 변경 의도를 한 줄로 정리
4. Conventional Commits 형식으로 커밋 메시지 작성
5. 현재 브랜치 적합한지 확인 — `main`이면 새 브랜치로 분기
6. 커밋 후 `git push -u origin HEAD`
7. `glab mr create --fill` 로 MR 생성
8. MR URL을 출력

인자: $ARGUMENTS (있으면 MR 제목으로 사용)
```

### 3-1. Frontmatter (선택)

```yaml
---
description: "사람이 보는 한 줄 설명"
argument-hint: "(인자 힌트)"
model: claude-sonnet-4-5
---
```

생략 가능. 본문이 곧 프롬프트.

### 3-2. 인자 사용

본문에서 `$ARGUMENTS`를 쓰면 사용자가 `/foo 자유텍스트`로 호출한 텍스트가 그 자리에 들어간다.

```text
사용자 입력: /plan-feature 펫 적합도 계산기
↓
$ARGUMENTS = "펫 적합도 계산기"
```

## 4. 펫자리 팀 슬래시 커맨드 (현재 7종)

진실 위치: [`prompts/`](../../prompts/) — 변경 후 동기화 스크립트 실행 필수.

| 커맨드 | 역할 | 인자 |
|---|---|---|
| `/ship` | 변경 분석 → 분할 → Conventional Commits → 커밋. push는 묻기 | (선택) 컨텍스트 |
| `/sync` | `git fetch && git pull --rebase`. 충돌 시 사용자 안내 | — |
| `/clean` | `mvn spotless:apply` + `npm run lint:fix` + `npm run format` | — |
| `/review-self` | 셀프 코드 리뷰 (컨벤션·테스트·웹 접근성·펫 계약·보안) | (선택) 비교 ref |
| `/feature <이름>` | 새 기능 작업 시작 — FR 확인 + 브랜치 + 단계 계획 | FR ID 또는 기능명 |
| `/test` | `mvn test` + `npm test -- --run` 양쪽 실행 + 실패 분석 | — |
| `/explain <대상>` | 파일/함수/개념을 펫자리 도메인 맥락에서 설명 | 파일/함수/개념 |

각 커맨드의 상세 동작은 [`prompts/<name>.md`](../../prompts/) 본문 참조.

### 새 커맨드 추가 절차

1. `prompts/<name>.md` 작성 ([`prompts/README.md`](../../prompts/README.md) 양식)
2. 동기화 스크립트 실행
3. 본 문서 §4 표에 한 줄 추가
4. 커밋 — `feat(commands): /<이름> 슬래시 커맨드 추가`

## 5. 작성 가이드

### 5-1. 좋은 슬래시 커맨드의 조건

- **반복적**이고 **다단계**인 작업
- 매번 같은 산출물 형식이 나와야 하는 작업
- 컨벤션을 강제하고 싶은 작업

### 5-2. 본문에 포함할 것

- **목표** — 무엇을 만드는지
- **참고 문서** — `docs/conventions/...` 등 정본 링크
- **순서** — 단계별로 명시 (Claude가 따라가기 좋게)
- **검증 단계** — "X를 확인하라" 포함
- **출력 형식** — Markdown 표/리스트로 강제

### 5-3. 안티패턴

- 너무 짧은 커맨드 (그냥 입력하는 것과 차이 없음)
- 일회성 작업
- 검증 단계 누락 (잘못된 결과를 자동 적용)
- 개인 환경에 의존 (절대 경로 등)

## 6. 호출 방식

### Claude Code
대화창에서 `/`를 치면 자동완성. 인자가 필요한 커맨드는 뒤에 텍스트:

```text
/feature 펫 적합도 가중치 슬라이더 UI
```

### Codex CLI
세 가지 방식이 동작한다:
- `/skills` — 등록된 skill 목록 보기 후 선택
- `$ship`, `$clean` 같이 본문에서 멘션 (skill 이름 prefix `$`)
- description 자동 매칭 — "커밋해줘", "코드 정리해줘" 같은 자연어가 skill의 description과 매칭되면 자동 트리거

Claude Code의 `/이름` 자동완성 형태는 Codex에서 동작하지 않는다.

## 7. 디버깅

커맨드가 의도대로 동작하지 않을 때:
1. 본문이 명확한지 — 단계가 모호하지 않은지
2. 정본 문서 링크가 깨지지 않았는지
3. `$ARGUMENTS` 자리에 실제 인자가 들어가는지 (`/foo` 입력 시 메시지 미리보기 확인)

## 8. 팀 합의

새 슬래시 커맨드 추가 시:
1. `.claude/commands/<name>.md` 작성
2. 본 문서 §4 표에 추가
3. MR로 합의 후 머지
4. 팀 채널 공지

기존 커맨드 변경 시 행동이 바뀜 — 마찬가지로 MR 절차.

## 9. 참고

- [`subagents.md`](subagents.md) — 슬래시 커맨드와 비슷하지만 별도 컨텍스트로 도는 "전문가"
- [`team-workflow.md`](team-workflow.md) — 커맨드를 실제 작업 흐름에서 어떻게 쓰는지
