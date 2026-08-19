# requirements/

> 펫자리의 시스템 범위, 기능 ID, 상태와 사용자 흐름을 관리한다.

| 문서 | 역할 |
|---|---|
| [`software-specification.md`](software-specification.md) | 시스템 범위, 기술 식별자, 구현·부분·계획·제외 경계 |
| [`requirements-definition.md`](requirements-definition.md) | FR/NFR ID, 상태와 데이터 요구사항 |
| [`use-cases.md`](use-cases.md) | 액터별 사용자 흐름, 대체·실패 경로 |

제품 비전은 [`../product/core-features.md`](../product/core-features.md), 펫 적합도 산식은 [`../product/scoring-methodology.md`](../product/scoring-methodology.md), DB 구조는 [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md)를 참조한다.

상태를 `구현`으로 바꿀 때는 실제 코드, 관련 테스트와 계약을 확인한다. 외부 키·운영 데이터가 필요한 범위는 소스 구현과 별도로 검증 결과를 기록한다.
