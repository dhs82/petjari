# speak

> 발표와 Q&A를 앞두고 마루의 구조, 기능, AWS 배포, ML, GPT 흐름을 초보자 기준으로 설명하기 위한 발표 준비 자료.

## 1. 이 폴더에 있는 것

- 발표자가 그대로 읽거나 말로 바꿔 설명할 수 있는 쉬운 설명 자료
- 실행 흐름, 요청 처리 순서, 주요 흐름도
- 예상 질문과 답변
- 시연 중 막혔을 때 쓸 수 있는 보조 설명

## 2. 이 폴더에 있지 않은 것

- 실제 운영 절차의 정본: [`../runbook/`](../runbook/)
- 기술 선택의 정본: [`../architecture/tech-stack.md`](../architecture/tech-stack.md)
- 기능 요구사항 정본: [`../requirements/requirements-definition.md`](../requirements/requirements-definition.md)
- DB 스키마 정본: [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md)

## 3. 파일

| 파일 | 내용 |
|---|---|
| [`project-structure-presentation.md`](project-structure-presentation.md) | 프로젝트 전체 폴더 구조, 프론트엔드-백엔드-DB-AI 연결 구조, 실행 순서, 예상 Q&A |
| [`project-features-presentation.md`](project-features-presentation.md) | 마루 기능 전체 지도와 기능별 상세 문서로 들어가는 허브 |
| [`feature-auth-permissions.md`](feature-auth-permissions.md) | 회원가입, 로그인, JWT, 사용자 역할과 권한 검증 |
| [`feature-property-search-map.md`](feature-property-search-map.md) | 지도 기반 매물 탐색, 검색 조건, 상세 조회, 최근 본 매물 |
| [`feature-property-registration-ai.md`](feature-property-registration-ai.md) | 매물 등록, 이미지 업로드, S3 저장, AI 옵션 인식, 주소 좌표 변환 |
| [`feature-accessibility-score.md`](feature-accessibility-score.md) | 접근성 정보, 항목별 점수, 사용자 가중치, 접근성 검색 |
| [`feature-favorites-recommendations.md`](feature-favorites-recommendations.md) | 관심 매물, 최근 본 매물, 추천 프로필과 추천 점수 |
| [`feature-reverse-auction-offers.md`](feature-reverse-auction-offers.md) | 개인 매도자 매물, 중개사 제안, 제안 비교와 선택 |
| [`feature-chat-notifications.md`](feature-chat-notifications.md) | 채팅방, 메시지, 알림, 읽음 처리 |
| [`feature-reviews-reports-admin.md`](feature-reviews-reports-admin.md) | 리뷰, 신고, 관리자 회원/매물/신고/통계 관리 |
| [`feature-data-ai-analysis.md`](feature-data-ai-analysis.md) | 공공데이터, 주변 시설, 가격 예측, 뉴스 분석, GPT 상권 분석 |
| [`aws-deployment-presentation.md`](aws-deployment-presentation.md) | AWS 배포 구조, 요청 흐름, S3 이미지 업로드, 예상 Q&A |
| [`ml-presentation.md`](ml-presentation.md) | YOLO 옵션 인식, 뉴스 가격 방향성 모델, 비교거래 기반 가격 예측, 예상 Q&A |
| [`gpt-presentation.md`](gpt-presentation.md) | GPT/OpenAI 연동 API, SQL 기반 RAG 상권 분석 채팅, LangGraph 뉴스 분석, 프롬프트와 fallback, 예상 Q&A |

## 4. 발표 때 읽는 순서

1. [`project-structure-presentation.md`](project-structure-presentation.md)로 프로젝트가 어떤 덩어리로 나뉘는지 설명한다.
2. [`project-features-presentation.md`](project-features-presentation.md)로 기능 전체 지도를 설명한다.
3. 질문이 나온 기능은 `feature-*.md` 상세 문서로 들어가 API, 실행 흐름, Q&A를 설명한다.
4. [`aws-deployment-presentation.md`](aws-deployment-presentation.md)로 서비스가 AWS 위에서 어떻게 열리는지 설명한다.
5. [`ml-presentation.md`](ml-presentation.md)로 이미지 인식과 가격 예측 관련 ML 흐름을 설명한다.
6. [`gpt-presentation.md`](gpt-presentation.md)로 GPT가 DB를 직접 바꾸지 않고, 백엔드가 만든 근거를 자연어로 설명한다는 점을 설명한다.

## 5. 발표 때 지켜야 할 표현

- "마루는 접근성이 필요한 사용자와 그 가족이 건물 접근성을 기준으로 매물을 찾는 서비스다."
- "마루는 프론트엔드, 백엔드, DB, AI 서비스가 역할을 나누어 동작한다."
- "AI와 GPT는 최종 결정을 대신하는 기능이 아니라, 사용자의 입력 부담을 줄이고 정보를 쉽게 이해하게 돕는 보조 기능이다."
- "중요한 데이터 변경은 백엔드 검증과 DB 저장 흐름을 거친다."
- "비밀값은 코드에 넣지 않고 환경변수로 주입한다."
