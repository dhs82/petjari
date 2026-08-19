# conventions/

> 펫자리의 **규칙**. 폴더 구조·코드 스타일·git·문서 작성. 팀원과 AI가 동일하게 따른다.

## 가장 먼저 읽을 것

**[`repo-structure.md`](repo-structure.md)** — 이 리포가 왜 이렇게 생겼고 새 파일을 어디에 둘지. 다른 컨벤션의 전제.

## 파일

| 파일 | 내용 |
|---|---|
| `repo-structure.md` | 폴더 구조와 파일 배치 규칙 (정본) |
| `git.md` | 브랜치·커밋·MR 규칙 (GitLab Flow 기반) |
| `naming.md` | DB·API·Java·JS 네이밍 |
| `code-backend.md` | Java/Spring Boot 스타일 |
| `code-frontend.md` | Vue/JavaScript 스타일 |
| `testing.md` | JUnit/Vitest 작성 규칙 |
| `documentation.md` | md 문서 작성 규칙 |

## 변경 정책

컨벤션 수정은 작은 변화도 MR을 통해 합의 후 머지. 직접 master에 푸시 금지.

AI(Claude Code 등)는 본 디렉터리의 규칙을 **반드시** 따른다. 충돌하는 코드를 생성하면 사용자에게 묻고 컨벤션을 우선한다.
