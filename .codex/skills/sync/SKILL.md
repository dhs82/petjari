---
name: sync
description: 원격에서 최신 변경 가져와 rebase. 충돌 시 자동 처리하지 않고 사용자 안내.
---

# /sync — 원격 최신 상태 동기화

## 1. 현재 상태 확인

- `git status` — uncommitted 변경 있는지
- 현재 브랜치 확인

## 2. 사전 검사

uncommitted 변경이 있으면:
- 사용자에게 알리고 다음 중 선택 받기:
  - (a) 먼저 `/ship`으로 커밋
  - (b) `git stash` 로 임시 보관
  - (c) 변경 폐기 (위험 — 명시 승인 필요)

## 3. fetch 및 rebase

```bash
git fetch origin
git pull --rebase
```

`main` 통합 브랜치는 단순 pull, feature 브랜치는 rebase 우선.

## 4. 충돌 발생 시

자동으로 해결하지 말 것.
- 충돌 파일 목록 보고
- 각 파일의 충돌 위치 요약
- 사용자에게 어떻게 해결할지 질문 (어느 쪽 우선, 수동 편집 등)
- `--abort` 옵션도 안내

## 5. 결과 보고

- 적용된 커밋 수
- 변경된 파일 카운트
- 다음 권장 동작 (테스트 / 빌드 / 추가 작업)
