> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# 프로젝트 기능 발표 자료

> 마루의 기능 전체 지도를 먼저 잡고, 중요한 기능은 별도 상세 문서로 들어가 설명하기 위한 발표용 허브 문서.

## 1. 한 문장 요약

마루의 기능은 크게 **접근성 좋은 매물을 찾는 기능**과 **개인 매도자가 중개사 제안을 비교하는 기능**으로 나뉜다.

초보자에게는 다음 문장으로 시작하면 이해가 쉽다.

```text
마루는 집을 그냥 가격과 위치로만 찾는 서비스가 아니라,
엘리베이터, 휠체어 이동성, 주변 병원 같은 접근성 정보를 기준으로 매물을 찾고,
개인 집주인이 여러 중개사의 제안을 비교할 수 있게 돕는 서비스입니다.
```

## 2. 기능 전체 지도

```mermaid
mindmap
  root((MARU 기능))
    회원과 권한
      회원가입
      로그인
      JWT
      사용자 역할
    매물 탐색
      지도
      검색 조건
      상세 조회
      최근 본 매물
    매물 등록
      기본 정보
      이미지 업로드
      AI 옵션 인식
      주소 좌표 변환
    접근성
      접근성 정보
      항목별 점수
      사용자 가중치
      접근성 검색
    개인화
      관심 매물
      추천 매물
      조회 이력
    역경매
      개인 매도자 등록
      중개사 제안
      제안 비교
      선택과 거절
    소통
      채팅
      알림
    신뢰와 운영
      리뷰
      신고
      관리자
      통계
    데이터와 AI
      공공데이터
      가격 예측
      GPT 상권 분석
```

## 3. 상세 문서 목록

기존 문서는 기능을 한 파일 안에 요약해서 설명했기 때문에 깊이가 부족했다. 이제 발표 중 질문이 나오면 아래 문서를 바로 열어 설명한다.

| 상세 문서 | 설명 |
|---|---|
| [`feature-auth-permissions.md`](feature-auth-permissions.md) | 회원가입, 로그인, JWT, 역할별 권한, 화면 접근 제한 |
| [`feature-property-search-map.md`](feature-property-search-map.md) | 지도 기반 매물 탐색, 검색 조건, 상세 조회, 최근 본 매물 |
| [`feature-property-registration-ai.md`](feature-property-registration-ai.md) | 매물 등록, 이미지 업로드, S3 저장, AI 옵션 인식, 주소 좌표 변환 |
| [`feature-accessibility-score.md`](feature-accessibility-score.md) | 접근성 정보, 항목별 점수, 사용자 가중치, 접근성 검색 |
| [`feature-favorites-recommendations.md`](feature-favorites-recommendations.md) | 관심 매물, 최근 본 매물, 추천 프로필, 추천 점수 계산 |
| [`feature-reverse-auction-offers.md`](feature-reverse-auction-offers.md) | 개인 매도자 매물, 중개사 제안, 제안 선택/거절, 알림 |
| [`feature-chat-notifications.md`](feature-chat-notifications.md) | 채팅방, 메시지, 알림, 읽음 처리 |
| [`feature-reviews-reports-admin.md`](feature-reviews-reports-admin.md) | 리뷰, 신고, 관리자 매물/회원/신고/통계 관리 |
| [`feature-data-ai-analysis.md`](feature-data-ai-analysis.md) | 공공데이터, 주변 시설, 가격 예측, 뉴스 분석, GPT 상권 분석 |

## 4. 발표 추천 순서

1. 먼저 `회원과 권한`을 설명한다. 누가 어떤 기능을 쓸 수 있는지 알아야 뒤 기능이 이해된다.
2. 다음으로 `매물 탐색`을 설명한다. 사용자가 가장 먼저 보는 기능이다.
3. 그 다음 `매물 등록`과 `접근성 점수`를 설명한다. 마루의 데이터가 만들어지고 차별점이 생기는 부분이다.
4. 이후 `관심 매물과 추천`으로 개인화 흐름을 설명한다.
5. `역경매 제안`으로 마루의 거래 연결 구조를 설명한다.
6. 마지막으로 `채팅/알림`, `리뷰/신고/관리자`, `데이터/AI`를 보조 기능과 운영 기능으로 묶어 설명한다.

## 5. 사용자 행동 기준 전체 흐름

```mermaid
flowchart TD
    A[방문자] --> B{로그인 여부}
    B -->|비로그인| C[지도와 매물 일부 탐색]
    B -->|로그인| D[관심 매물, 추천, 채팅, 신고 사용]
    C --> E[매물 상세 조회]
    D --> E
    E --> F[접근성 점수와 주변 시설 확인]
    F --> G{사용자 목적}
    G -->|매물 찾기| H[관심 등록 또는 문의]
    G -->|내 매물 판매| I[개인 매도자 매물 등록]
    I --> J[중개사 제안 수신]
    J --> K[제안 비교와 선택]
    H --> L[채팅과 알림]
    K --> L
    L --> M[리뷰 또는 신고]
```

## 6. 발표자가 외우면 좋은 핵심 문장

- "프론트엔드는 사용자가 기능을 실행하는 화면이고, 백엔드는 권한 확인과 업무 규칙을 처리한다."
- "마루의 핵심 차별점은 접근성 정보를 매물 판단의 중심에 둔다는 점이다."
- "AI는 자동 결정자가 아니라 입력과 이해를 돕는 보조 기능이다."
- "추천은 관심 매물과 최근 본 매물 같은 서비스 안 행동 신호를 사용한다."
- "역경매는 개인 매도자가 여러 중개사의 제안을 비교하도록 돕는 구조다."
- "중요한 데이터 변경은 항상 백엔드 검증과 DB 저장 흐름을 거친다."

## 7. 예상 질문 빠른 답변

| 질문 | 빠른 답변 |
|---|---|
| 가장 중요한 기능은 무엇인가요? | 접근성 기반 매물 탐색과 개인 매도자 대상 중개사 역경매 제안이다. |
| 기존 부동산 서비스와 차이는 무엇인가요? | 가격과 위치 중심이 아니라 엘리베이터, 휠체어 이동성, 주변 병원 같은 접근성 조건을 핵심 판단 기준으로 둔다. |
| AI가 매물 정보를 자동으로 확정하나요? | 아니다. AI는 후보를 제안하고, 사용자가 확인한 값이 백엔드 검증 후 저장된다. |
| 접근성 점수는 절대적인 인증인가요? | 아니다. 매물 선택을 돕는 서비스 내 보조 지표다. |
| 역경매는 실제 계약까지 처리하나요? | 마루는 제안 비교와 연결을 돕고, 실제 거래와 계약은 선택된 중개사와 진행한다. |

## 8. 관련 문서

- 프로젝트 구조 발표 자료: [`project-structure-presentation.md`](project-structure-presentation.md)
- 핵심 기능 정본: [`../product/core-features.md`](../product/core-features.md)
- 요구사항 정의: [`../requirements/requirements-definition.md`](../requirements/requirements-definition.md)
- 유스케이스: [`../requirements/use-cases.md`](../requirements/use-cases.md)
- AWS 발표 자료: [`aws-deployment-presentation.md`](aws-deployment-presentation.md)
- ML 발표 자료: [`ml-presentation.md`](ml-presentation.md)
- GPT 발표 자료: [`gpt-presentation.md`](gpt-presentation.md)
