# GitLab Protection — 서버 사이드 강제 설정

> 새 GitLab 프로젝트에서 보호 브랜치·push rule·승인을 설정할 때 쓰는 체크리스트다. 실제 메뉴와 제공 기능은 GitLab edition/권한에 따라 다르므로 적용 뒤 시험 MR로 검증한다.

## 1. Protected Branches

`Settings → Repository → Protected branches`

### `main`
| 설정 | 값 |
|---|---|
| Allowed to merge | Maintainers |
| Allowed to push and merge | **No one** (직접 push 금지, MR만) |
| Allowed to force push | ❌ Off |
| Code owner approval required | ✅ (CODEOWNERS 작성 시) |

## 2. Push Rules

`Settings → Repository → Push Rules`

| 설정 | 값 |
|---|---|
| Reject unverified users | ✅ (선택) |
| Commit message regex | `^(feat|fix|chore|docs|refactor|test|perf|style|ci|build|revert)(\(.+\))?: .{1,72}` |
| Branch name regex | `^(main|(feat|fix|chore|docs|refactor|test|perf|style|ci|build)\/[a-z0-9-]+)$` |
| Prohibited file name regex | 실제 GitLab 규칙이 예외 처리를 지원할 때만 `.env`·로컬 비밀 파일을 차단. `.env.example`은 허용해야 함 |
| Prevent pushing secret files | ✅ |
| Maximum file size | 50 MB |
| Author email regex | (팀 정책에 따라) |

> Commit message regex는 Conventional Commits를 서버에서 검사한다. 로컬 hook 설치 여부와 관계없이 시험 push로 동작을 확인한다.

## 3. Merge Request Settings

`Settings → Merge requests`

| 설정 | 값 |
|---|---|
| Merge method | **Squash and merge** 권장 (또는 Merge commit with semi-linear history) |
| Squash commits when merging | Encourage |
| Pipelines must succeed before merging | CI runner·변수·job 검증과 `.gitlab-ci.yml`의 임시 `workflow: never` 해제 후 ✅ |
| All discussions must be resolved | ✅ |
| Required approvals | 1 (팀 규모에 따라 조정) |
| Prevent approval by author | ✅ |

## 4. Approval Rules

`Settings → Merge requests → Merge request approvals`

권장 룰:
| 룰 이름 | 대상 파일 | 필요 승인자 |
|---|---|---|
| Default | (모든 파일) | 1명 |
| Conventions 변경 | `docs/conventions/**` | Maintainer 1명 |
| CI/툴링 변경 | `.gitlab-ci.yml`, `.gitlab/**`, `.husky/**` | Maintainer 1명 |
| DB 스키마 | `docs/architecture/erd-*.md`, `docs/database/**` | Backend lead 1명 |

## 5. CI/CD Settings

`Settings → CI/CD`

| 설정 | 값 |
|---|---|
| Run pipelines for merge requests | ✅ |
| Pipelines must succeed before merge | CI를 실제 활성화하고 시험 pipeline이 성공한 뒤 ✅ |
| Skip outdated deployment jobs | ✅ |
| Auto-cancel redundant pipelines | ✅ |

## 6. CODEOWNERS (선택)

리포 루트 또는 `.gitlab/CODEOWNERS` 파일을 만들어 자동 리뷰어 지정:

```text
# 기본 — 모든 변경
*  @petjari-maintainers

# 컨벤션은 신중히
docs/conventions/  @petjari-maintainers

# CI/툴링은 maintainer 승인
.gitlab-ci.yml      @petjari-maintainers
.gitlab/            @petjari-maintainers
.husky/             @petjari-maintainers

# DB 스키마는 백엔드 리드
docs/architecture/erd-*.md  @petjari-backend-lead
docs/database/              @petjari-backend-lead

# 펫 정책·적합도 도메인
docs/product/scoring-methodology.md  @petjari-product-lead
```

> `@petjari-maintainers` 등은 실제 GitLab 그룹/사용자명으로 교체.

## 7. 설정 후 검증

다음 시도가 모두 **차단**되어야 정상:

| 시도 | 예상 |
|---|---|
| `git push origin main` (직접) | ❌ 거부 (protected branch) |
| 잘못된 메시지로 commit 후 push (`"임시"` 등) | ❌ 거부 (push rule regex) |
| 잘못된 브랜치명 push (`mybranch`) | ❌ 거부 (branch name regex) |
| `.env` 파일 push | ❌ 거부 (file rule) |
| 빨간 CI에서 머지 버튼 | ⛔ 비활성 |
| 0 approval로 머지 시도 | ⛔ 비활성 |
| 작성자 본인 approval | ❌ 거부 (prevent self-approval) |

## 8. 트러블슈팅

| 증상 | 원인 |
|---|---|
| MR 머지 버튼 회색 | CI 실패 또는 미승인 또는 미해결 토론 |
| `git push` 거부, "remote rejected" | branch protection / push rule 위반 |
| 커밋 메시지 거부 | regex 위반 (Conventional Commits 다시 확인) |
| 큰 파일 거부 | max file size 초과 — `git lfs` 또는 외부 저장소 |
| Approver가 본인밖에 없을 때 | maintainer 1명 추가 또는 임시 룰 완화 |

## 9. 최초 셋업 체크리스트

- [ ] 실제 기본 브랜치 `main` 보호 (allowed to push: No one)
- [ ] Commit message regex 적용
- [ ] Branch name regex 적용
- [ ] Prevent pushing secret files 켬
- [ ] Pipelines must succeed before merging 켬
- [ ] All discussions must be resolved 켬
- [ ] Required approvals ≥ 1
- [ ] Prevent approval by author 켬
- [ ] (선택) CODEOWNERS 작성

체크리스트 설정만으로 완료 처리하지 않는다. 보호 브랜치 직접 push, 규칙 위반 브랜치·커밋, CI 실패 MR이 실제로 차단되는지 권한이 다른 시험 계정 또는 팀원과 검증한다.
