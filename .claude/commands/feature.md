---
description: 새 기능 작업 시작 — FR ID 확인 + 영향 분석 + 브랜치 생성 + 단계 계획.
argument-hint: "<FR ID 또는 기능명>"
---

# /feature — 새 기능 작업 시작

작업 대상: $ARGUMENTS

## 1. 관련 FR ID 확인

- `docs/requirements/requirements-definition.md` 에서 매칭 FR 검색
- 없으면 사용자에게 어떤 FR에 해당하는지 질문 또는 새 FR 추가 검토

## 2. 정본 문서 검토

- `docs/product/core-features.md` — 핵심 기능 분류
- `docs/architecture/tech-stack.md` — 기술 베이스
- `docs/architecture/erd-mysql.md` — DB 영향 시
- 관련 유스케이스 `docs/requirements/use-cases.md`

## 3. 영향 범위 분석

다음 표로 정리:

| 영역 | 영향 | 비고 |
|---|---|---|
| backend | … | 신규/수정 컨트롤러·서비스·DTO 등 |
| frontend | … | 신규 페이지·컴포넌트·api.js 추가 |
| DB | … | 마이그레이션 필요 여부 |
| 문서 | … | 갱신 필요한 정본 |
| 테스트 | … | 단위·통합 |

## 4. 브랜치 명 제안

`feat/<scope>-<요약>` 형식. 예:
- `feat/pet-fit-score-api`
- `feat/pet-profile`
- `feat/property-detail-page`

## 5. 작업 계획 (3~5 단계)

사용자에게 다음 안 제시:

```text
1. <단계 1 — DB 마이그/모델 정의 등>
2. <단계 2 — Service/Repository>
3. <단계 3 — Controller/API>
4. <단계 4 — Frontend 페이지/컴포넌트>
5. <단계 5 — 테스트 + 문서 갱신>
```

각 단계별 예상 커밋 개수 + 의존성 표시.

## 6. 사용자 OK 후

```bash
git checkout -b <제안 브랜치명>
```

실행 후 첫 단계 작업 가이드. 컨벤션 위반 위험 있는 부분 사전 안내.

## 7. 위험 사전 보고

- 정본 변경 필요한지 (예: tech-stack 수정)
- 외부 API 키 필요한지
- 웹 접근성 영향 (UI 변경 시 ARIA 등)
- 펫 정책의 미확인(`null`)·불가(`false`) 구분 영향
- 이미지 AI 경계(6종 가전·왜곡 검사) 영향
- 보안 영향 (인증·권한 변경 시)
