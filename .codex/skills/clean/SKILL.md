---
name: clean
description: 로컬 코드를 컨벤션에 맞게 자동 정리 (Spotless + ESLint + Prettier).
---

# /clean — 자동 코드 정리

## 1. 사전 확인

- 현재 uncommitted 변경 상태 확인
- 정리 후 어떤 파일이 바뀔지 예고

## 2. Backend Java 자동 포맷팅

```powershell
cd backend
mvn spotless:apply
```

- Google Java Format 적용
- 사용 안 한 import 제거
- 줄 끝 공백 정리

## 3. Frontend ESLint 자동 수정

```powershell
cd frontend
npm run lint:fix
```

- Vue/JS 룰 위반 자동 수정 가능한 것 적용
- 수정 불가 항목은 워닝/에러 로그에 표시

## 4. Frontend Prettier 적용

```powershell
cd frontend
npm run format
```

- 들여쓰기·따옴표·줄 길이 등 일관성 적용

## 5. 결과 보고

- `git status --short` 로 변경된 파일 카운트
- 카테고리별 정리:
  - Java 포맷 변경 N개
  - Vue/JS 자동 수정 M개
  - 그 외 K개
- 자동 수정 안 된 lint/test 오류가 있으면 명시

## 6. 다음 단계

변경이 있으면 **자동 커밋 금지**. 사용자에게 다음 선택지:
- (a) `/ship` 으로 커밋 (분할 가능)
- (b) 변경 확인 후 추가 수정
- (c) 그대로 두기
