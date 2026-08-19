# 펫자리 문서

> 펫자리(PETJARI)의 제품, 요구사항, 아키텍처, 데이터와 운영 문서의 진입점이다.

## 처음 읽는 순서

1. [`product/core-features.md`](product/core-features.md) — 무엇을 만들고 어떤 원칙을 지키는가
2. [`requirements/software-specification.md`](requirements/software-specification.md) — 구현·부분 구현·계획·제외 경계
3. [`requirements/requirements-definition.md`](requirements/requirements-definition.md) — 기능/비기능 요구사항 ID와 상태
4. [`product/scoring-methodology.md`](product/scoring-methodology.md) — 펫 적합도 계약과 산식
5. [`architecture/tech-stack.md`](architecture/tech-stack.md) · [`architecture/erd-mysql.md`](architecture/erd-mysql.md) — 기술과 DB 구조
6. [`runbook/onboarding.md`](runbook/onboarding.md) — 로컬 환경 설정과 실행
7. [`conventions/repo-structure.md`](conventions/repo-structure.md) · [`ai/usage-rules.md`](ai/usage-rules.md) — 작업 규칙

## 디렉터리

| 디렉터리 | 책임 |
|---|---|
| [`product/`](product/) | 제품 비전, 핵심 기능, 펫 적합도 정책 |
| [`requirements/`](requirements/) | 시스템 범위, FR/NFR, 유스케이스와 상태 |
| [`architecture/`](architecture/) | 기술 스택, ERD, 외부 API와 환경 키 |
| [`database/`](database/) | schema snapshot, demo·seed·복원 참고 |
| [`runbook/`](runbook/) | 온보딩, 로컬 실행, 배치, 배포·장애 대응 |
| [`conventions/`](conventions/) | 코드, Git, 문서, 이름과 테스트 규칙 |
| [`ai/`](ai/) | AI 협업·슬래시 커맨드 규칙 |
| [`planning/`](planning/) | 일정과 로드맵 |
| [`explain/`](explain/) | 코드·화면 데이터 흐름 해설 |
| [`presentation/`](presentation/) | 새 발표 자료의 작성 기준과 진입점 |
| [`speak/`](speak/) | 새 발표·Q&A 원고의 작성 기준과 진입점 |
| [`assets/`](assets/) | 현재 문서에서 검증해 사용하는 ERD·이미지 |
| [`archive/`](archive/) | 리팩터링 전 참고 자료. 현재 제품 계약으로 사용 금지 |

## 정본과 역사 자료

- 제품: [`product/core-features.md`](product/core-features.md)
- 구현 경계: [`requirements/software-specification.md`](requirements/software-specification.md)
- 점수: [`product/scoring-methodology.md`](product/scoring-methodology.md)
- DB 적용: `backend/src/main/resources/db/migration/V*.sql`
- DB 설명: [`architecture/erd-mysql.md`](architecture/erd-mysql.md)

리팩터링 전 발표 자료·화면 캡처·스키마는 [`archive/`](archive/)에 격리되어 있다. 현재 제품 계약이나 실행 절차로 사용하지 않으며, archive 내부 링크는 보존 기록일 뿐 유지보수 대상이 아니다.

## 문서 작성 규칙

새 문서 위치는 [`conventions/repo-structure.md`](conventions/repo-structure.md), 형식은 [`conventions/documentation.md`](conventions/documentation.md)를 따른다. 같은 내용을 여러 문서에 복사하지 말고 정본을 링크한다.

UI 문서와 구현에서도 폼 label, 이미지 alt, 키보드 조작, 포커스, ARIA, 색 대비 등 웹 접근성을 유지한다. 이는 펫 적합도와 별개의 비기능 요구사항이다.
