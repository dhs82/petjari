# Git 컨벤션

> 새 PETJARI 저장소의 협업 규칙이다. commit, push, MR과 원격 상태 변경은 사용자 또는 작업 절차가 명시한 범위에서만 수행한다.

## 1. 기본 원칙

- `main`에 직접 push하지 않고 작업 브랜치와 MR을 사용한다.
- 작업 요청만으로 commit·push·MR 생성 권한까지 자동 추정하지 않는다.
- force push, `reset --hard`, history rewrite, 원격 브랜치 삭제는 명시적 승인 없이 금지한다.
- `.env`, 키, 인증서, 실사용자·실거래 데이터, 모델·대용량 dump를 commit하지 않는다.
- 생성 파일 전체가 아니라 의도한 경로를 확인해 stage한다.

## 2. 브랜치

```text
<type>/<scope>-<short-summary>
```

| type | 용도 | 예시 |
|---|---|---|
| `feat` | 새 사용자 기능 | `feat/pet-profile` |
| `fix` | 결함 수정 | `fix/pet-policy-null-state` |
| `refactor` | 동작 유지 구조 변경 | `refactor/pet-fit-calculator` |
| `docs` | 문서 | `docs/onboarding` |
| `test` | 테스트 | `test/pet-fit-contract` |
| `chore` | 설정·도구·정리 | `chore/prompt-sync` |
| `ci` | CI | `ci/frontend-build` |

scope와 summary는 영문 kebab-case를 사용한다. 이미 다른 변경이 있는 작업 트리에서는 사용자 변경을 덮지 않고 관련 파일만 다룬다.

## 3. Commit

Conventional Commits를 사용한다.

```text
<type>(<scope>): <요약>

<왜 필요한지와 중요한 계약·영향>

Refs FR-xxx
```

예시:

```text
feat(pet-policy): add nullable property policy fields

Preserve unknown values separately from explicit disallow or missing facilities.

Refs FR-014, FR-017
```

권장 scope: `auth`, `pet-profile`, `property`, `pet-policy`, `pet-fit`, `offer`, `chat`, `review`, `admin`, `db`, `frontend`, `ai`, `docs`, `build`.

## 4. Commit 분리

다음 기준으로 독립적으로 검토·되돌릴 수 있게 나눈다.

1. 도메인 또는 사용자 흐름
2. migration·서버 계약·UI 소비자의 의존 순서
3. 기능, 테스트, 문서의 논리적 연결
4. 관련 없는 포맷·정리 변경 분리

파일 수나 줄 수만으로 기계적으로 나누지 않는다. 하나의 계약 변경을 프론트와 백엔드로 찢어 각각 깨진 commit을 만들지 않는다.

## 5. Stage 전 확인

```powershell
git status --short
git diff --check
git diff --stat
git diff -- <intended-paths>
```

다음을 확인한다.

- 비밀·개인정보·대용량 산출물 없음
- 원본 ref 저장소나 다른 사람의 변경 포함 없음
- package/context/DB/env 식별자 일치
- `petPolicy`/프로필/펫 적합도 계약 일치
- 이미지 AI 범위 과장 없음
- 실행한 테스트 결과와 미검증 사항 정리

## 6. MR

MR에는 다음을 포함한다.

- 변경 목적과 사용자 영향
- API·DB·migration·환경 변수 변경
- 스크린샷 또는 요청·응답 예시(비밀 제거)
- 실행한 테스트·lint·build와 결과
- 외부 키 때문에 미검증인 연동
- 알려진 한계와 후속 작업

UI 변경은 웹 접근성, 펫 정책 변경은 `null`/`false`, 점수 변경은 7개 category와 프론트·서버 계산 일치를 별도로 확인한다.

## 7. 충돌과 이력

- pull/rebase 전 작업 트리를 확인한다.
- 충돌은 양쪽 의도를 읽고 해결하며 자동으로 한쪽 전체를 선택하지 않는다.
- 공유된 commit을 rewrite하지 않는다.
- 잘못된 migration은 이미 적용됐는지 확인한 뒤 새 migration으로 수정한다.
- 긴급 복구도 테스트·리뷰·사후 기록을 생략하지 않는다.
