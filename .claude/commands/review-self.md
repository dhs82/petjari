---
description: 최근 변경을 셀프 리뷰 — 컨벤션·테스트·웹 접근성·펫 계약·보안 누락 검사. 보고만, 수정 X.
argument-hint: "(선택) 비교 대상 ref. 기본 origin/main"
---

# /review-self — 셀프 코드 리뷰

비교 대상: $ARGUMENTS (없으면 `origin/main`)

## 1. diff 확인

- `git diff <ref>` 전수 확인
- 변경 통계 (파일 수, 라인 수)

## 2. 검토 관점

다음 6개 관점 모두 검사:

### 2-1. 컨벤션 (`docs/conventions/`)
- 코드 스타일 — `code-backend.md`, `code-frontend.md`
- 네이밍 — `naming.md`
- 폴더 위치 — `repo-structure.md`

### 2-2. 테스트
- 새 Service 메서드에 단위 테스트가 있는지
- Controller 변경에 통합 테스트가 있는지
- 테스트가 의미 있는 어서션을 갖는지 (`docs/conventions/testing.md`)

### 2-3. 웹 접근성 (UI 변경 시 — `frontend/AGENTS.md`)
- `aria-label`, `alt`, `<label for>` 누락
- 키보드 접근 가능성
- 색만으로 정보 전달 여부
- 색 대비

### 2-4. 보안
- API Key/비밀번호/실데이터 노출
- SQL 인젝션 위험 (`String` 결합 SQL)
- 예외 무시 (`catch (Exception e) {}`)
- 권한 검사 누락

### 2-5. AI 활용 규칙 (`docs/ai/usage-rules.md`)
- 이해할 수 없는 코드 포함 여부
- 출처 불명 라이브러리/스니펫

### 2-6. 펫자리 도메인 계약
- `petPolicy`, 펫 프로필, 펫 적합도 category key의 프론트/API/DB 불일치
- 미확인 `null`을 `false` 또는 0으로 바꾸는지
- 이미지 AI를 펫 시설 탐지로 과장하는지
- 구현되지 않은 외부 데이터·계약 기능을 완료로 표시하는지

## 3. 결과 보고

다음 표로 정리:

| 파일 | 줄 | 카테고리 | 문제 | 권장 |
|---|---|---|---|---|
| ... | ... | ... | ... | ... |

문제 없으면 "모든 항목 통과" + 좋았던 점 한 줄.

## 4. 제약

- **코드를 수정하지 않는다.** 보고만.
- 추측 금지 — 명확한 위반만 보고.
- 의심스러우면 "검토 필요" 카테고리로 분리.
