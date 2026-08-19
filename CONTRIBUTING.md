# 펫자리 기여 가이드

펫자리(PETJARI)에 기여할 때는 먼저 [`AGENTS.md`](AGENTS.md)와 관련 하위 디렉터리의 `AGENTS.md`를 읽습니다.

## 개발 환경

- Java 21, Maven 3.6+
- Node.js 20+, npm
- Python 3.10+
- MySQL 8.0+

초기 설정과 환경 변수는 [`docs/runbook/onboarding.md`](docs/runbook/onboarding.md), [`docs/architecture/environment-keys.md`](docs/architecture/environment-keys.md)를 따릅니다. 실제 비밀 값은 `.env`에만 두고 저장소에 커밋하지 않습니다.

## 작업 흐름

1. 관련 제품·요구사항 문서와 기존 코드를 확인합니다.
2. `feat/`, `fix/`, `docs/`, `refactor/`, `test/`, `chore/` 중 목적에 맞는 브랜치를 사용합니다.
3. 작은 단위로 구현하고 관련 테스트를 먼저 통과시킵니다.
4. 프론트·API·DB·문서 계약이 함께 바뀌었는지 확인합니다.
5. Conventional Commits 형식으로 커밋하고 MR에서 검증 결과와 위험을 설명합니다.

```text
feat(pet-policy): add property pet policy form
fix(pet-fit): preserve unknown facility values
docs(requirements): clarify image AI boundary
```

## 도메인 규칙

- 사용자 역할은 `USER`, `AGENT`, `ADMIN`입니다. `USER`는 집을 찾는 보호자이면서 본인 소유 매물을 등록할 수도 있습니다.
- 반려동물 허용 여부, 종류·크기·마릿수 제한, 추가 보증금은 서로 다른 필드로 보존합니다.
- 확인하지 않은 정책·시설 값은 `false`로 추정하지 않습니다.
- 펫 적합도 category key는 `access`, `petMobilitySafety`, `veterinary`, `walkingParks`, `dailyConvenience`, `petServices`, `transit`입니다.
- 이미지 AI는 6종 가전 옵션과 왜곡만 검사합니다. 펫 시설 자동 판별 기능을 구현된 기능으로 표시하지 않습니다.

## 품질 게이트

### Backend

```powershell
cd backend
mvn spotless:check
mvn test
mvn package
```

### Frontend

```powershell
cd frontend
npm test -- --run
npm run lint
npm run build
```

### AI service

```powershell
cd ai-service
python -m compileall app tests
python -m unittest discover -s tests -v
```

## 리뷰 체크리스트

- 요구사항과 실제 동작이 일치하는가
- 권한 검사와 입력 검증이 서버에도 있는가
- `null`/미확인을 거짓 값으로 바꾸지 않는가
- 이미지, 폼, 모달, 지도 조작에 웹 접근성이 유지되는가
- 로그와 fixture에 비밀 값·개인정보가 없는가
- 새 Flyway migration이 기존 이력을 수정하지 않는가
- 문서가 구현·부분 구현·계획 범위를 과장하지 않는가

## MR에 포함할 정보

- 변경 목적과 사용자 영향
- 주요 계약 또는 migration 변경
- 실행한 테스트·린트·빌드와 결과
- 미검증 항목, 알려진 한계와 후속 작업

상세 Git 규칙은 [`docs/conventions/git.md`](docs/conventions/git.md), 테스트 규칙은 [`docs/conventions/testing.md`](docs/conventions/testing.md)를 기준으로 합니다.
