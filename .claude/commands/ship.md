---
description: 변경 분석 → 의미 단위 분할 → Conventional Commits 메시지 작성 → 커밋. push는 묻기.
argument-hint: "(선택) 추가 컨텍스트 또는 의도 설명"
---

# /ship — 안전한 커밋 흐름

다음 순서로 수행한다. 추측 금지, 위반 시 사용자에게 질문.

## 1. 변경 분석

- `git status --short` 와 `git diff --stat` 로 변경 전수 확인
- 민감 파일(`.env`, secrets, API key) 포함 여부 자동 검사
- node_modules 등 ignore 자동 검증

## 2. 분할 판단 (`docs/conventions/git.md` §4)

| 변경 라인 | 처리 |
|---|---|
| ~ 400 | 한 커밋 OK |
| 400 ~ 1000 | 분할 검토 |
| 1000+ | 분할 강력 권장. 예외(셋업·마이그)는 사유 명시 |

분할 우선순위: **도메인 > 변경 종류 > 의존성 > 시간 순서**

## 3. 브랜치 확인

- 현재 브랜치가 `main`이면 → 새 브랜치로 분기 제안 (`<type>/<scope>-<요약>`)
- `feat/...`, `fix/...`, `docs/...` 등 작업 브랜치이면 그대로 진행

## 4. 메시지 초안 (Conventional Commits)

```text
<type>(<scope>): <50자 이내 요약>

<왜 이 변경이 필요했는지, 무엇이 바뀌었는지 — 한국어 OK>

<Refs FR-xxx | Closes #이슈 (선택)>
```

- type: `feat`, `fix`, `chore`, `docs`, `refactor`, `test`, `perf`, `style`, `ci`, `build`, `revert`
- scope: 작업 영역 (예: `auth`, `pet-policy`, `pet-fit`, `db`, `frontend`)

## 5. 사용자 확인

분할 안 + 메시지 초안 전부를 한 번에 보여준 뒤 OK를 받는다. 100+ 파일 변경 시 한 번 더 확인.

## 6. 실행

- `git add <명시 파일들>` (한 번에 모두 `.` 금지 — 의도된 것만)
- `git commit -m "..."` — 메시지는 heredoc 사용 권장
- husky pre-commit / commit-msg가 실행됨 → 위반 시 자동 거부

## 7. push 여부

- **자동으로 push 하지 말 것**. 사용자에게 명시 질문.
- `main`에 직접 push는 위험 작업으로 한 번 더 확인.
- force push는 금지 (deny 정책).

## 8. 위험 작업

다음은 자동 수행 금지, 사용자 명시 승인 필수:
- `git push --force`, `git reset --hard`, `git rebase` (다른 사람 푸시된 후)
- `main` 직접 push
- 브랜치 삭제

---

**입력 컨텍스트**: $ARGUMENTS (있으면 메시지·분할 판단에 반영)
