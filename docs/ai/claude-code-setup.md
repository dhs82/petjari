# Claude Code 셋업 (IntelliJ)

> 펫자리 팀이 IntelliJ + Claude Code로 작업하기 위한 셋업 가이드.

## 1. 사전 요구사항

- IntelliJ IDEA (Community 또는 Ultimate)
- Anthropic 계정 + Claude 구독 (Pro/Team/Enterprise 중 하나)
- Node.js (Claude Code CLI 백업용)
- Windows/macOS/Linux 모두 지원 (펫자리는 Windows 11 기준 안내)

## 2. 두 가지 사용 방식

### 2-1. JetBrains 플러그인 (GUI)

1. IntelliJ 실행
2. `File → Settings → Plugins → Marketplace`
3. **"Claude Code"** 검색 → Install
4. 재시작
5. 우측 사이드바에 Claude 패널 등장
6. 로그인: 패널 안에서 안내대로 진행

장점: 파일 자동 첨부, diff 미리보기, 인라인 적용

### 2-2. 터미널 (CLI)

```powershell
# 설치
npm install -g @anthropic-ai/claude-code

# 클론한 저장소 루트에서 실행
cd <repo-root>
claude
```

장점: 멀티 워크트리, 백그라운드 작업, 스크립팅

### 추천
둘 다 켜두고 병행. 보통 GUI, 길게 도는 작업이나 git 자동화 점검은 터미널.

## 3. 작업 디렉터리 설정

Claude Code는 실행한 디렉터리를 작업 루트로 인식한다. 펫자리의 경우:

`<repo-root>`처럼 `AGENTS.md`, `CLAUDE.md`, `backend/`, `frontend/`가 함께 보이는 디렉터리에서 시작한다. 개인 PC의 절대 경로를 팀 문서에 고정하지 않는다.

IntelliJ 플러그인은 `Settings → Tools → Claude Code`에서 명시적 지정 가능.

## 4. 첫 대화에서 확인할 것

세션 시작 시 Claude Code는 다음을 자동 로드:

- 루트 `CLAUDE.md` (Claude 특화 컨텍스트)
- 루트 `AGENTS.md` (AI 공통 지침)
- 사용자 프로젝트 메모리 (`~/.claude/projects/<project-hash>/memory/`)

따라서 첫 대화에서 다음을 시도해 정상 동작 확인:

```text
프로젝트 구조 파악해줘
```

Claude가 [`docs/README.md`](../README.md), [`docs/conventions/repo-structure.md`](../conventions/repo-structure.md)를 읽고 요약하면 OK.

## 5. 권한 모드

Claude Code는 도구 실행마다 권한을 묻는다. 모드 종류:

| 모드 | 동작 |
|---|---|
| Default | 매 도구 호출마다 묻기 |
| Auto-accept | 안전 도구만 자동 승인 |
| Plan mode | 코드 변경 전 계획만 수립 |

펫자리 팀 권장:
- **신규 합류자**: Default
- **익숙해진 후**: Auto-accept + 위험 작업만 명시 확인
- **큰 변경 전**: Plan mode → 합의 후 실행

설정: 대화창에서 `/permissions` 또는 `Settings → Permissions`.

## 6. 권한 화이트리스트 (`.claude/settings.json`)

자주 쓰는 안전한 명령은 화이트리스트해두면 권한 프롬프트가 줄어든다.

펫자리의 권장 시드 (`.claude/settings.json`, 팀 공유):

```json
{
  "permissions": {
    "allow": [
      "Bash(git status:*)",
      "Bash(git log:*)",
      "Bash(git diff:*)",
      "Bash(git branch:*)",
      "Bash(mvn:*)",
      "Bash(npm:*)",
      "Bash(node:*)",
      "Bash(glab issue list:*)",
      "Bash(glab mr list:*)"
    ],
    "ask": [
      "Bash(git push:*)",
      "Bash(git reset:*)",
      "Bash(rm:*)"
    ]
  }
}
```

`.claude/settings.local.json`은 개인 설정 (gitignore됨).

## 7. 슬래시 커맨드 / 서브에이전트

상세 가이드:
- [`slash-commands.md`](slash-commands.md) — 슬래시 커맨드
- [`subagents.md`](subagents.md) — 서브에이전트
- [`team-workflow.md`](team-workflow.md) — 팀 표준 흐름

## 8. 문제 해결

| 증상 | 원인 / 해결 |
|---|---|
| 플러그인이 한국어를 깨뜨림 | IntelliJ JVM 옵션 `-Dfile.encoding=UTF-8` 확인 |
| 권한 프롬프트 폭증 | `.claude/settings.json`의 `allow` 보강 |
| `CLAUDE.md`를 안 읽음 | 작업 루트가 잘못 잡힘 — Settings에서 확인 |
| 모델이 오래된 버전 | `/model` 명령으로 최신으로 전환 |
| 답변이 너무 김 | `짧게 답해줘` 또는 `terse` 모드 |
| 도구 호출이 안 됨 | 인터넷 / Anthropic 계정 상태 확인 |

## 9. 펫자리 팀 약속

- 비밀(API Key, 비밀번호, 실사용자 정보)을 Claude에 입력하지 않는다 ([`usage-rules.md`](usage-rules.md) §9)
- Claude가 생성한 코드는 직접 이해한 뒤 커밋
- 중요한 결정(인증/인가, 점수 산식 등)은 팀 리뷰
