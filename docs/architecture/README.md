# architecture/

> 펫자리를 어떻게 구성하는지 설명하는 기술 문서 모음이다.

## 범위

- 기술 스택과 시스템 경계
- MySQL ERD와 데이터 관계
- 외부 데이터·배치 설계
- 외부 API 기록과 환경 변수 키

제품 기능은 [`../product/`](../product/), 상태·요구사항은 [`../requirements/`](../requirements/), 실행 절차는 [`../runbook/`](../runbook/), SQL snapshot은 [`../database/`](../database/)에 둔다.

## 파일

| 파일 | 내용 |
|---|---|
| [`tech-stack.md`](tech-stack.md) | 현재 기술과 선택적 외부 연동 경계 |
| [`erd-mysql.md`](erd-mysql.md) | 펫자리 핵심·거래·운영·외부 데이터 관계 정본 |
| [`environment-keys.md`](environment-keys.md) | 환경 변수 이름과 용도 |
| [`external-data-batch-design.md`](external-data-batch-design.md) | 외부 데이터 수집·정규화·재시작 설계 |
| [`erd-external-data.md`](erd-external-data.md) | 외부 데이터 ERD 기록 |
| [`erd-design-guide.md`](erd-design-guide.md) | ERD 설계 학습 가이드 |
| [`batch-tables-guide.md`](batch-tables-guide.md) | Flyway·Spring Batch 테이블 가이드 |
| [`external-api/`](external-api/) | API별 계약과 원본 참고 문서 |

실제 schema 적용은 `backend/src/main/resources/db/migration/V*.sql`이 정본이다. 문서가 코드와 충돌하면 migration과 mapper를 확인하고 문서를 갱신한다.
