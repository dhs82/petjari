---
name: test
description: Backend(JUnit) + Frontend(Vitest) 단위 테스트 일괄 실행. 실패 분석.
---

# /test — 양쪽 단위 테스트 실행

## 1. Backend 테스트

```powershell
cd backend
mvn test
```

- JUnit 5 + Spring Boot Test
- `mvn test` 출력에서 통과/실패/스킵 카운트 추출

## 2. Frontend 테스트

```powershell
cd frontend
npm test -- --run
```

- Vitest 단발 실행 (`--run` 으로 watch 모드 아님)
- 통과/실패 카운트 추출

## 3. 결과 보고

```text
Backend:  ✓ 통과 N개  ✗ 실패 M개  ⊘ 스킵 K개
Frontend: ✓ 통과 N개  ✗ 실패 M개  ⊘ 스킵 K개
```

실패 있으면:

| 위치 | 테스트 | 에러 요약 |
|---|---|---|
| ... | ... | ... |

## 4. 실패 분석

각 실패에 대해:
- 원인이 **코드 변경** 때문인지 (회귀 — 코드 수정 필요)
- 원인이 **테스트 자체** 때문인지 (테스트 코드 수정 필요)
- 환경 문제 (DB 미연결 등)인지

분석만 보고. **자동 수정하지 말 것** — 사용자가 선택하게.

## 5. 다음 단계 제안

- 모두 통과 → 다음 단계(예: `/ship` 또는 `/review-self`)
- 실패 있음 → 우선 해결할 테스트 1~2개 지목
