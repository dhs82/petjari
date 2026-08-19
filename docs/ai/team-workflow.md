# 팀 협업 워크플로우 (Claude Code 기준)

> Claude Code를 펫자리 팀의 일상 작업에 어떻게 끼워 넣을지. 표준 흐름.

## 1. 작업의 큰 그림

```text
[1. 이슈/작업] → [2. 브랜치] → [3. 작업 (사람 + Claude)] → [4. MR] → [5. 리뷰] → [6. 머지]
```

각 단계에서 Claude Code를 어떻게 쓰는지 아래.

## 2. 단계별 흐름

### 2-1. 이슈/작업 확인
- GitLab Issue 또는 [`docs/planning/wbs.md`](../planning/wbs.md)에서 작업 항목 확인
- 관련 FR ID 파악 ([`docs/requirements/requirements-definition.md`](../requirements/requirements-definition.md))
- Claude에 시작 프롬프트:
  ```text
  FR-028 펫 적합도 산정 기능을 구현하려고 한다.
  관련 정본 문서들 읽고 작업 계획을 세워줘.
  ```

### 2-2. 브랜치 생성
- 보통: `feat/pet-fit-score-api`
- Claude가 직접 `git checkout -b`를 제안하기도 함 — 위험 작업 아니므로 OK
- [`../conventions/git.md`](../conventions/git.md) §1 참조

### 2-3. 작업
1. **계획** — Claude에 `/plan-feature` 또는 직접 요청
   - 영향 받는 파일·계층 확인
   - 컨벤션 위반 위험 사전 점검
2. **구현** — 사람이 주도하며 Claude를 활용
   - 반복 코드 생성 (DTO, Controller boilerplate)
   - 테스트 작성
   - 리팩터링
3. **셀프 리뷰** — `/review-self` 또는 웹 접근성 reviewer 호출

### 2-4. MR 생성
- 변경이 합리적 단위면 `/ship` 슬래시 커맨드
- 또는 수동:
  ```powershell
  git add ...
  git commit -m "feat(pet-fit): 점수 산정 API 추가"
  git push -u origin HEAD
  glab mr create --fill
  ```

### 2-5. 리뷰
- 리뷰어는 코드를 직접 읽음 — Claude가 작성한 코드라도 사람이 이해 가능해야
- Claude를 보조로 사용 가능: "이 함수의 문제점 찾아줘" — 단 최종 판단은 사람
- 리뷰 반영도 사람이 주도, Claude 보조

### 2-6. 머지
- 머지 후 브랜치 삭제
- 정본 문서가 갱신되어야 하면 즉시 후속 MR

## 3. 자주 있는 시나리오

### 3-1. "이 코드 무슨 의미인지 모르겠다"

```text
backend/src/.../PetFitScoreService.java의 recalculate 메서드 설명해줘.
```

Claude가 도메인 맥락(`docs/`)을 읽고 설명. 그래도 모르면 작성자에게 문의.

### 3-2. "새 API 추가"

```text
FR-030에 맞게 매물 펫 적합도 조회 API를 추가하려고 한다.
1. 영향 받는 파일 찾고
2. 컨벤션에 맞는 클래스/메서드 시그니처 제안하고
3. 합의되면 코드를 작성한다
4. 단위 테스트도 함께
```

Plan mode로 시작해 합의 후 구현이 좋다.

### 3-3. "버그 재현"

```text
이 매물 검색이 가끔 빈 결과를 반환하는 버그를 재현해줘.
먼저 실패하는 테스트를 작성하고, 그 다음 원인 찾기.
```

TDD 패턴. AI에게 맡기기 좋은 작업.

### 3-4. "리팩터링"

```text
PropertyService가 300줄 넘어가서 분해하고 싶다.
현재 메서드 그룹화해서 어떻게 나눌지 제안해줘.
```

큰 변경이라 Plan mode 권장. 합의 후 단계별 실행.

### 3-5. "문서 갱신"

```text
방금 추가한 점수 산정 로직에 맞춰 docs를 갱신해줘.
영향 받는 정본 문서가 어디인지 먼저 찾고.
```

## 4. AI에게 맡기기 좋은 작업 vs 나쁜 작업

### 좋음
- 반복적인 boilerplate (DTO, Controller, Test)
- 표 정리·문서 작성
- 큰 코드베이스 검색 ("로그인 관련 코드 다 찾아줘")
- 컨벤션·스타일 점검
- 마이그레이션 ("Java 17 → 21로 올리려면?")

### 나쁨 (사람 주도, AI 보조)
- 비즈니스 가치 판단 (어떤 기능을 만들지)
- 보안 결정 (인증/인가 정책)
- 펫 적합도 산식과 `null`/`false` 의미 (도메인 합의 필요)
- 외부 API 키 발급/관리
- 머지 의사결정

## 5. Claude Code 사용의 팀 약속

### 5-1. 항상 지킬 것
- AI가 생성한 코드라도 본인이 **설명 가능**해야 한다 ([`usage-rules.md`](usage-rules.md) §2.2)
- 비밀(API Key, 비밀번호, 실사용자 데이터)을 AI에 입력하지 않는다
- 위험 작업(force push, main 직접 푸시 등)은 사용자 명시 승인
- 컨벤션 충돌 시 컨벤션 우선

### 5-2. 권장
- 매 작업 끝에 메모리 갱신을 Claude에게 요청 — 다음 세션이 더 잘 동작
- 슬래시 커맨드를 적극 만들어 팀이 공유
- 큰 변경 전 Plan mode → 합의 후 실행
- 본인이 못 해본 작업은 Claude에 학습 자료 요청 ("YOLO PoC 어떻게 시작하나")

### 5-3. 금지
- Claude 답변을 검증 없이 그대로 커밋
- 사용자 ID/주소 등 개인정보를 AI에 입력
- 라이선스 불명 코드 사용
- 회의록·결정 사항을 AI 대화에만 남기고 문서화하지 않기

## 6. 페어 프로그래밍 (사람 + Claude)

펫자리 팀의 표준 패턴:

```text
1. 사람이 의도/목표를 명확히 한다
2. Claude에게 단계별 계획을 받는다
3. 함께 수정·합의한다
4. Claude가 구현, 사람이 검토
5. 사람이 테스트 실행/리뷰
6. 합의된 변경만 커밋
```

## 7. 새 팀원의 Claude Code 적응

1주차: Default 권한 모드 + 짧은 작업 위주
2주차: 권한 화이트리스트 추가, 슬래시 커맨드 사용 시작
3주차+: 서브에이전트 활용, 큰 변경에 Plan mode

## 8. 정기 회고에서 점검

- 어떤 슬래시 커맨드가 유용했나
- 어떤 서브에이전트가 부족했나
- AI 사용에서 위험한 일이 있었나
- 컨벤션이 깨졌다면 어디서

격주 회고에 의제로 포함 권장.

## 9. 참고

- [`usage-rules.md`](usage-rules.md) — AI 활용 12장 규칙 (상위 규약)
- [`claude-code-setup.md`](claude-code-setup.md) — 셋업
- [`slash-commands.md`](slash-commands.md) — 커맨드 작성
- [`subagents.md`](subagents.md) — 서브에이전트 작성
