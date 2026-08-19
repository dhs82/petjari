# prompts/ — 슬래시 커맨드 진실 위치

> 펫자리 프로젝트의 슬래시 커맨드 정본. **이 디렉터리가 진실**이고, `.claude/commands/`와 `.codex/skills/`는 sync 스크립트가 만들어내는 카피(양식이 도구별로 다름).

## 호환 도구

| 도구 | 자동 로드 위치 | 호출 방식 |
|---|---|---|
| Claude Code | `.claude/commands/<name>.md` | `/이름` + 탭 자동완성 |
| OpenAI Codex CLI (`@openai/codex`) | `.codex/skills/<name>/SKILL.md` | `/skills` 목록 · `$이름` 멘션 · description 자동 트리거 |

> Codex의 구 Custom Prompts(`.codex/prompts/`) 는 2026 deprecated. sync 스크립트가 자동 제거한다.

## 새 커맨드 추가 방법

1. 본 디렉터리에 `<이름>.md` 작성 (frontmatter + 본문)
2. 동기화:
   ```powershell
   # Windows
   powershell.exe -ExecutionPolicy Bypass -File scripts/sync-prompts.ps1
   ```
   ```bash
   # Mac/Linux/Git Bash
   bash scripts/sync-prompts.sh
   ```
3. 본 README의 "현재 커맨드" 표에 추가
4. `docs/ai/slash-commands.md` 의 시드 목록 갱신
5. 커밋 — `feat(commands): /<이름> 슬래시 커맨드 추가`

## 파일 양식

```markdown
---
description: 한 줄 설명 (사람이 보고 의도를 알 수 있어야 함)
argument-hint: "(선택) 인자 힌트"
---

# /<이름> — 한 줄 정의

본문에 단계별 지시. 본문이 그대로 AI 컨텍스트에 들어가
slash 호출 시 실행됨.

사용자 인자: $ARGUMENTS  (자연어로 받음)
```

## 현재 커맨드

| 커맨드 | 동작 |
|---|---|
| `/ship` | 변경 분석 → 분할 → Conventional Commits → 커밋 (push는 묻기) |
| `/sync` | git fetch + pull --rebase. 충돌 시 사용자 안내 |
| `/clean` | mvn spotless:apply + npm run lint:fix + npm run format |
| `/review-self` | 셀프 코드 리뷰 (컨벤션·테스트·웹 접근성·펫 계약·보안) |
| `/feature <name>` | 새 기능 작업 시작 — FR 확인 + 브랜치 + 계획 |
| `/test` | `mvn test` + `npm test -- --run` (양쪽 단위 테스트) |
| `/explain <대상>` | 파일/함수/개념을 펫자리 도메인과 구현 경계에서 설명 |

## 사용 안 함 표시

특정 커맨드를 일시 비활성화하려면 frontmatter에 `disabled: true` 추가하고 동기화 다시.

## 안티패턴

- 너무 짧은 커맨드 (그냥 입력하는 것과 차이 없음)
- 일회성 작업용 커맨드
- 검증 단계 누락 (잘못된 결과 자동 적용)
- 개인 환경 의존 (절대 경로 등)
- `$ARGUMENTS` 안 쓰면서 인자 받으려 함

## 도구별 미세 차이

| 항목 | Claude Code | Codex Skills |
|---|---|---|
| frontmatter 인식 키 | `description`, `argument-hint`, `model` | `name`, `description` (필수) |
| 호출 트리거 | 명시 `/이름` | description 자동 매칭 + `$이름` 멘션 |
| `$ARGUMENTS` placeholder | 정식 치환 | 미지원, 본문에 두면 모델이 자연어 인자로 매핑 |
| 파일 단위 | 단일 `.md` | 디렉터리 + `SKILL.md` |

sync 스크립트가 위 차이를 자동 처리한다:
- 진실 위치의 `description` 한 줄만 Codex Skills frontmatter로 옮김
- `argument-hint`는 Codex 쪽에서 제거 (본문에 인자 안내가 이미 있으므로 손실 없음)
- 본문은 그대로 — `$ARGUMENTS` 라인은 양쪽 모두에서 자연스럽게 동작

Codex Skills는 description으로 자동 트리거되므로, **description을 구체적으로** 쓰면 자연어 호출 정확도가 올라간다. (예: "변경 분석 → ..." 같은 단계 요약)
