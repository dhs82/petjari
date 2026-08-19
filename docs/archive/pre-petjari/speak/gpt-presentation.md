> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# GPT 발표/Q&A 가이드

> 마루에서 OpenAI API와 LangGraph 뉴스 분석이 어디에 쓰이고, SQL 기반 RAG 상권 분석 채팅과 뉴스 가격 방향성 분석이 요청부터 응답까지 어떻게 실행되는지 초보자 기준으로 설명한다.

## 1. 한 줄 요약

마루의 GPT 기능은 DB를 마음대로 조회하거나 사실을 만들어내는 기능이 아니라, 백엔드가 조회한 상권·인구·시설 근거를 자연어로 설명해 주는 채팅 보조 기능이다.

현재 GPT 관련 핵심 기능은 `/api/nearby-facilities/chat`이다.

```text
사용자 질문
  -> 백엔드가 지역/업종 의도 추출
  -> MySQL에서 상가·인구·시설 데이터 집계
  -> 점수와 후보 동 계산
  -> 그 근거를 GPT 프롬프트에 넣음
  -> GPT 답변 + 구조화된 후보 카드 반환
```

중요한 구분:

- `ChatApiController`는 사용자 간 1:1 채팅이다. GPT 기능이 아니다.
- `NearbyFacilityChatApiController`와 `NearbyFacilityChatService`가 GPT 기반 상권/주변 시설 채팅이다.

## 2. GPT를 어디에 쓰나

마루의 GPT는 크게 두 역할을 한다.

| 역할 | 코드 | 설명 |
|---|---|---|
| 일반 답변 생성 | `NearbyFacilityChatService` | DB 근거와 사용자의 질문을 받아 한국어 답변을 생성한다. |
| 상권 분석 의도 추출 | `CommercialIntentExtractor` | "강남구에서 삼겹살집" 같은 자유 문장을 JSON 구조로 바꾼다. 실패하면 결정론 파서로 fallback한다. |

사용하는 라이브러리:

| 구성 | 기술 |
|---|---|
| Spring 연동 | Spring AI |
| 모델 호출 객체 | `OpenAiChatModel` |
| API 형태 | OpenAI Chat Completions API |
| 기본 모델명 | `gpt-5.4-mini` |
| 토큰 환경변수 | `OPENAI_API_KEY` |

현재 설정은 `OPENAI_BASE_URL` 기본값으로 OpenAI Chat Completions API를 향한다. 발표에서는 "OpenAI Chat Completions API를 Spring AI로 호출한다"라고 말하면 정확하다.

## 3. 초보자용 용어 풀이

| 용어 | 쉬운 설명 | 마루에서의 예 |
|---|---|---|
| GPT | 자연어 질문에 답하는 큰 언어 모델 | 상권 후보지를 문장으로 설명 |
| LLM | GPT 같은 대규모 언어 모델의 일반 명칭 | `gpt-5.4-mini` |
| Prompt | 모델에게 주는 지시와 입력 | "근거 없는 무장애 여부를 말하지 말라" |
| System prompt | 모델의 역할과 금지사항 | "한국어로 답하고 접근성을 고려하라" |
| User message | 사용자가 입력한 질문 | "강남구에서 카페 열기 좋은 동은?" |
| History | 이전 대화 일부 | 최근 8개 메시지만 전달 |
| Token | 모델이 읽고 쓰는 텍스트 조각 단위 | 응답 최대 토큰 1200 |
| RAG | 검색/조회한 근거를 모델 입력에 넣어 답하게 하는 방식 | DB 집계 결과를 프롬프트에 넣음 |

## 4. 마루의 RAG는 무엇이 다른가

일반적으로 RAG라고 하면 문서를 벡터 DB에 넣고 유사 문서를 검색하는 방식을 떠올린다. 마루의 상권 분석은 현재 벡터 DB 기반이 아니다.

마루 방식은 SQL 기반 실시간 RAG다.

```text
벡터 RAG:
문서 -> 임베딩 -> 벡터 검색 -> LLM

마루 SQL RAG:
사용자 질문 -> 지역/업종 추출 -> MySQL 집계 -> 점수 계산 -> LLM
```

이 방식의 장점:

- DB 숫자를 근거로 답변할 수 있다.
- 어떤 행정동이 왜 추천됐는지 카드로 보여줄 수 있다.
- LLM이 임대료, 매출, 유동인구처럼 없는 데이터를 지어내지 않도록 제어할 수 있다.

한계:

- 현재 DB에 없는 임대료, 실제 매출, 실제 유동인구는 확정 답변할 수 없다.
- 주소 매칭이 문자열 기반이면 시설 수가 실제보다 적게 잡힐 수 있다.
- 질문 문구에 따라 점수 가중치가 동적으로 바뀌지는 않는다.

## 5. 전체 실행 흐름도

```mermaid
sequenceDiagram
    participant User as 사용자
    participant Front as Vue
    participant API as NearbyFacilityChatApiController
    participant Chat as NearbyFacilityChatService
    participant Intent as CommercialIntentExtractor
    participant Analysis as CommercialAnalysisService
    participant DB as MySQL
    participant GPT as OpenAI API

    User->>Front: "강남구에서 카페 열기 좋은 동은?"
    Front->>API: POST /maru/api/nearby-facilities/chat
    API->>API: 로그인 세션 확인
    API->>Chat: chat(request, user)
    Chat->>Analysis: commercialAnalysis(request)
    Analysis->>Intent: LLM으로 지역/업종 JSON 추출 시도
    Intent-->>Analysis: 성공 시 draft, 실패 시 empty
    Analysis->>Analysis: 실패하면 결정론 파서 fallback
    Analysis->>DB: 상가·인구·시설 집계
    DB-->>Analysis: 행정동별 지표
    Analysis->>Analysis: opportunityScore 계산
    Analysis-->>Chat: CommercialAnalysis
    Chat->>GPT: system prompt + DB 근거 + history + user message
    GPT-->>Chat: 한국어 답변
    Chat-->>API: answer, model, analysis
    API-->>Front: JSON 응답
    Front->>User: 답변과 후보 카드 표시
```

## 6. 사용자가 질문하면 실제로 전개되는 순서

예시 질문:

```text
서울 강남구에서 카페를 열기 좋은 동을 경쟁 점포와 배후수요 기준으로 비교해줘
```

### 6.1 프론트엔드

`useNearbyFacilitiesChat.js` 또는 `useFloatingAiChat.js`가 최근 대화 8개와 사용자의 질문을 보낸다.

```json
{
  "message": "서울 강남구에서 카페를 열기 좋은 동을 경쟁 점포와 배후수요 기준으로 비교해줘",
  "history": []
}
```

요청 경로:

```text
POST /maru/api/nearby-facilities/chat
```

### 6.2 로그인 확인

`NearbyFacilityChatApiController`는 먼저 로그인 세션을 확인한다.

```text
로그인 없음 -> 401, "로그인이 필요한 서비스입니다."
로그인 있음 -> NearbyFacilityChatService 호출
```

GPT 호출은 비용과 개인정보 이슈가 있으므로 인증된 사용자 흐름으로 제한한다.

### 6.3 입력 정리

`NearbyFacilityChatService`는 사용자 메시지를 검증한다.

| 제한 | 값 |
|---|---|
| 사용자 메시지 최대 길이 | 1200자 |
| 전달하는 대화 이력 | 최근 8개 |
| 최대 응답 토큰 | 기본 1200 |

길이가 너무 길면 잘라내거나 오류를 반환해 프롬프트 비용과 위험을 줄인다.

### 6.4 상권 분석 의도 추출

먼저 `CommercialIntentExtractor`가 GPT를 사용해 사용자의 문장을 JSON으로 바꾸려고 한다.

목표 JSON:

```json
{
  "commercial": true,
  "sido": "서울특별시",
  "sigungu": "강남구",
  "businessType": "카페",
  "targetKeywords": ["카페", "커피"],
  "relatedKeywords": ["카페", "커피", "디저트"]
}
```

이 단계의 목적:

- "서울"을 "서울특별시"로 정규화한다.
- "강남구"를 시군구로 뽑는다.
- "삼겹살집", "필라테스" 같은 자유 업종을 검색 키워드로 바꾼다.
- GPT가 실패하면 Optional empty를 반환해 다음 단계가 fallback하게 한다.

### 6.5 결정론 파서 fallback

GPT 의도 추출이 실패하면 `CommercialAnalysisService`가 하드코딩된 업종 프로필과 정규식으로 다시 시도한다.

지원 업종 예:

| 업종 | 대표 키워드 |
|---|---|
| 카페 | `카페`, `커피` |
| 약국 | `약국` |
| 베이커리 | `빵`, `베이커리`, `제과` |
| 편의점 | `편의점`, `CU`, `GS25`, `세븐일레븐` |
| 분식 | `분식`, `김밥`, `떡볶` |

이 fallback이 있으므로 GPT 의도 추출이 실패해도 일부 대표 업종은 계속 분석할 수 있다.

### 6.6 DB 집계

지역과 업종이 확정되면 MySQL을 조회한다.

조회하는 데이터:

| 테이블 성격 | 쓰는 값 | 의미 |
|---|---|---|
| 상가 데이터 | 전체 점포 수, 음식점 수, 목표 업종 점포 수, 관련 업종 점포 수 | 상권 활성도와 경쟁 강도 |
| 인구 데이터 | 전체 인구, 10~30대, 65세 이상 | 배후수요와 고령층 맥락 |
| 시설 데이터 | 학교, 병원, 편의시설, 장애인시설 | 생활권과 접근성 보조 근거 |

LLM이 DB에 직접 SQL을 날리는 것이 아니다. 백엔드 Repository가 정해진 SQL로 집계한다.

### 6.7 점수 계산

`CommercialAnalysisService`는 행정동별 `opportunityScore`를 만든다.

| 요소 | 가중치 | 높아지는 조건 |
|---|---:|---|
| 수요층 | 35% | 10~30대 인구가 많을수록 |
| 상권 활성도 | 25% | 음식점 수가 많을수록 |
| 낮은 경쟁 | 25% | 같은 업종 점포가 적을수록 |
| 주변 시설 | 15% | 학교·병원·편의시설·장애인시설이 많을수록 |

상위 5개 행정동만 후보로 반환한다.

### 6.8 프롬프트 구성

`NearbyFacilityChatService`는 GPT에게 다음 메시지들을 순서대로 보낸다.

```text
1. system prompt: 역할, 한국어, 접근성 고려, 금지사항
2. DB-backed commercial district analysis: 백엔드가 계산한 후보와 지표
3. history: 최근 대화 일부
4. user message: 이번 질문
```

DB 근거 컨텍스트에는 이런 문장이 들어간다.

```text
Use only this retrieved data as evidence.
Do not invent rent, revenue, foot traffic, or barrier-free status.
```

즉 GPT는 "없는 데이터를 만들어내는 역할"이 아니라 "백엔드가 만든 근거를 사람이 읽기 좋게 설명하는 역할"이다.

### 6.9 응답과 화면 표시

응답은 두 덩어리다.

```json
{
  "answer": "강남구에서는 ...",
  "model": "gpt-5.4-mini",
  "analysis": {
    "sido": "서울특별시",
    "sigungu": "강남구",
    "businessType": "카페",
    "districts": [
      {
        "dongName": "역삼동",
        "opportunityScore": 82.3,
        "targetStores": 12,
        "targetPopulation": 12345,
        "reasons": []
      }
    ]
  }
}
```

프론트는 `answer`를 채팅 말풍선으로 보여주고, `analysis.districts`는 후보 카드로 보여준다.

## 7. GPT 프롬프트의 안전 장치

마루의 시스템 프롬프트는 다음 원칙을 둔다.

- 한국어로 답한다.
- 접근성 관점을 고려한다.
- 병원, 약국, 복지시설, 교통, 경사, 휠체어 이동성 같은 맥락을 다룬다.
- DB 지표가 있으면 근거로 사용한다.
- 정확한 지역 데이터가 없으면 주소나 지역을 다시 물어본다.
- 사용자가 제공하지 않은 무장애 여부를 확정하지 않는다.
- 비밀번호, 토큰, 주민등록번호 같은 비밀 정보를 요구하지 않는다.

발표에서 강조할 점:

```text
"GPT에게 모든 판단을 맡긴 것이 아니라, 시스템 프롬프트와 DB 근거를 통해 말할 수 있는 범위를 제한했습니다."
```

## 8. API 토큰과 환경변수

GPT 호출에는 토큰이 필요하다. 코드에는 토큰 값을 넣지 않는다.

| 설정 | 설명 |
|---|---|
| `OPENAI_API_KEY` | OpenAI API 인증 키 |
| `OPENAI_BASE_URL` | OpenAI API base URL |
| `OPENAI_COMPLETIONS_PATH` | Chat completions path |
| `OPENAI_MODEL` | 기본 모델명 |
| `OPENAI_INTENT_MODEL` | 상권 의도 추출 모델명 |
| `OPENAI_MAX_COMPLETION_TOKENS` | 최대 응답 토큰 |

OpenAI로 직접 호출하므로 운영 환경에는 `OPENAI_API_KEY`와 필요한 `OPENAI_*` 설정만 넣는다.

토큰이 없으면:

```text
1. GPT 모델 객체를 만들 수 없다.
2. 서비스는 "AI 응답을 사용할 수 없음" 형태의 오류를 반환한다.
3. 일반 매물 조회, 이미지 업로드, 사용자 간 채팅은 영향을 받지 않는다.
```

## 9. 실행 중 장애와 fallback

| 상황 | 처리 | 발표 설명 |
|---|---|---|
| GPT 토큰 없음 | `IllegalStateException`으로 서비스 불가 응답 | 비밀키가 없으면 GPT 기능만 비활성화된다. |
| 의도 추출 GPT 실패 | 결정론 파서 fallback | 대표 업종은 정규식과 키워드로 계속 처리한다. |
| DB에 지역 데이터 없음 | 빈 후보와 데이터 없음 안내 | LLM이 지어내지 않고 데이터 부족을 안내한다. |
| 응답이 비어 있음 | 오류 처리 | 빈 답변을 그대로 사용자에게 보여주지 않는다. |
| 사용자 질문이 너무 김 | 1200자 제한 | 비용과 프롬프트 오염 위험을 줄인다. |
| 이전 대화가 많음 | 최근 8개만 전달 | 비용과 문맥 과부하를 줄인다. |

## 10. 예상 질문과 답변

### Q1. GPT가 DB를 직접 조회하나요?

아니다. GPT는 DB 계정이나 SQL 실행 권한이 없다. 백엔드가 정해진 Repository SQL로 DB를 조회하고, 그 결과를 프롬프트에 넣어 GPT가 설명하도록 한다.

### Q2. 이게 RAG인가요?

넓은 의미에서는 RAG다. 외부 근거를 가져와 모델에게 넣고 답하게 하기 때문이다. 다만 벡터 DB 기반 문서 검색 RAG가 아니라 MySQL 집계 결과를 넣는 SQL 기반 실시간 RAG다.

### Q3. GPT가 거짓말을 하면 어떻게 막나요?

완전히 0으로 만들 수는 없다. 대신 시스템 프롬프트에서 "제공된 DB 근거만 사용하라", "임대료·매출·유동인구·무장애 여부를 지어내지 말라"고 제한하고, 응답에는 구조화된 후보 카드도 같이 보여줘 사용자가 숫자 근거를 확인할 수 있게 한다.

### Q4. 왜 의도 추출에도 GPT를 쓰나요?

사용자는 "삼겹살집", "필라테스", "소아과 근처 약국"처럼 자유롭게 말한다. GPT는 이런 자연어를 지역, 업종, 검색 키워드 JSON으로 바꾸는 데 유리하다. 다만 실패할 수 있으므로 대표 업종은 결정론 파서로 fallback한다.

### Q5. GPT 없이도 상권 분석이 가능한가요?

부분적으로 가능하다. DB 집계와 점수 계산은 백엔드가 수행한다. GPT가 없으면 자연어 설명 생성과 자유 업종 의도 추출이 제한되지만, 정해진 지역/업종 입력을 구조화해서 주면 후보 계산 자체는 백엔드 로직으로 가능하다.

### Q6. 왜 최근 대화 8개만 보내나요?

모든 대화를 보내면 토큰 비용이 커지고, 오래된 내용이 현재 질문을 방해할 수 있다. 최근 문맥만 유지해도 채팅 UX에는 충분하고, 비용과 응답 안정성을 관리할 수 있다.

### Q7. 개인정보는 GPT로 넘어가나요?

질문 내용과 표시 이름 정도가 프롬프트에 들어갈 수 있다. 시스템 프롬프트는 비밀번호, 토큰, 주민등록번호 같은 민감 정보를 요구하지 않도록 제한한다. 운영에서는 사용자가 민감 정보를 입력하지 않도록 UI와 정책도 함께 필요하다.

### Q8. 모델을 `gpt-5.4-mini`로 둔 이유는 무엇인가요?

상권 분석 답변은 복잡한 장문 추론보다 빠르고 비용 효율적인 한국어 요약과 근거 설명이 중요하다. 그래서 기본 모델은 `gpt-5.4-mini`로 두고, 환경변수로 바꿀 수 있게 했다.

### Q9. GPT 답변과 후보 카드가 다르면 무엇을 믿어야 하나요?

후보 카드의 숫자와 근거가 백엔드 계산 결과이므로 더 직접적인 근거다. GPT 답변은 그 숫자를 사람이 이해하기 쉽게 풀어쓴 설명이다. 충돌하면 백엔드 계산 결과를 우선 확인해야 한다.

### Q10. "무장애 상권"이라고 추천할 수 있나요?

현재 DB에 실제 무장애 인증, 경사로, 출입문 폭, 내부 동선 같은 확정 데이터가 충분히 없으면 그렇게 말하면 안 된다. GPT 프롬프트도 "사용자가 증거를 제공하지 않으면 barrier-free라고 단정하지 말라"고 제한한다.

## 11. 발표 순서 예시

1. "마루의 GPT 기능은 사용자 간 채팅이 아니라 주변 시설/상권 분석 채팅입니다."
2. "사용자가 자연어로 질문하면 백엔드가 지역과 업종을 뽑습니다."
3. "그 다음 MySQL에서 상가, 인구, 시설 데이터를 집계합니다."
4. "백엔드는 행정동별 점수를 계산하고, 상위 후보를 구조화된 데이터로 만듭니다."
5. "GPT에는 이 DB 근거를 넣어 답변을 생성하게 합니다."
6. "GPT가 실패하거나 토큰이 없으면 대표 업종은 fallback 파서로 일부 처리하고, 없는 데이터는 지어내지 않도록 제한했습니다."

## 12. 30초 요약 멘트

```text
마루의 GPT 기능은 OpenAI Chat Completions API를 Spring AI로 호출하는 구조입니다. 사용자가 "강남구에서 카페 열기 좋은 동"처럼 질문하면 백엔드가 지역과 업종을 추출하고, MySQL에서 상가·인구·시설 데이터를 집계한 뒤 행정동별 기회점수를 계산합니다. GPT는 DB를 직접 조회하지 않고, 백엔드가 만든 근거를 프롬프트로 받아 한국어 답변을 생성합니다. 그래서 이 기능은 벡터 DB 기반 RAG가 아니라 SQL 기반 실시간 RAG이며, 없는 임대료·매출·무장애 여부를 지어내지 않도록 프롬프트와 fallback으로 제한했습니다.
```

## 13. LangGraph 뉴스 분석은 어떻게 작동하나

발표에서는 `langraph`가 아니라 **LangGraph**로 표기한다. LangGraph는 GPT 모델 이름이 아니라, 여러 분석 단계를 그래프로 연결해 실행하는 Python 워크플로우 프레임워크다.

공식 문서 기준으로 LangGraph의 핵심은 세 가지다.

| 개념 | 쉬운 설명 | 마루에서의 예 |
|---|---|---|
| `State` | 그래프 실행 중 계속 들고 다니는 작업 상태 | `NewsPriceState` |
| `Node` | 현재 상태를 받아 일부 값을 계산하고 갱신하는 함수 | `classify_sentiment`, `predict_direction` |
| `Edge` | 어떤 노드 다음에 어떤 노드를 실행할지 정하는 연결 | `score_articles` 다음 `aggregate_region_signal` |

마루에서 LangGraph가 쓰이는 곳은 GPT 상권 채팅이 아니라 `ai-service`의 뉴스 가격 방향성 분석이다. API는 FastAPI `POST /news-price-signal`이고, 구현은 `ai-service/app/news_signal/workflow.py`의 `NewsPriceSignalWorkflow`다.

GPT 상권 분석과 LangGraph 뉴스 분석의 차이는 다음과 같다.

| 항목 | GPT 상권 분석 | LangGraph 뉴스 분석 |
|---|---|---|
| 주요 API | Spring Boot `/api/nearby-facilities/chat` | FastAPI `/news-price-signal` |
| 핵심 역할 | DB 근거를 자연어 답변으로 설명 | 뉴스 목록을 단계별로 분석해 가격 방향성 신호 산출 |
| 주요 기술 | Spring AI, OpenAI Chat Completions | LangGraph, 감성 분석, 카테고리 분류, LightGBM/CatBoost 또는 rule fallback |
| 출력 | 채팅 답변, 후보 행정동 카드 | `UP`/`DOWN`/`NEUTRAL`, 확률, 예상 영향률, 기사별 신호 |

### 13.1 왜 LangGraph를 쓰나

뉴스 가격 신호는 한 번의 모델 호출로 끝나는 작업이 아니다. 뉴스 제목과 요약을 정리하고, 의미 feature를 만들고, 감성과 카테고리를 분류하고, 기사별 점수를 낸 뒤, 지역 단위 신호와 방향성 확률을 만든다.

LangGraph를 쓰면 이 단계를 노드 단위로 나눌 수 있다. 각 노드는 같은 `NewsPriceState`를 입력으로 받고, 자신이 계산한 일부 필드만 반환한다. LangGraph는 그 반환값을 상태에 합치고 다음 노드로 넘긴다.

### 13.2 마루의 State

`NewsPriceState`는 `TypedDict`로 정의된 공유 상태다. 처음에는 요청과 경고만 들어 있고, 노드를 지나면서 값이 채워진다.

주요 필드는 다음과 같다.

| 필드 | 의미 |
|---|---|
| `request` | 지역, 뉴스 목록, 시장 지표, 분석일, 예측 기간 |
| `region` | 화면에 보여줄 지역 문자열 |
| `normalized_texts` | 제목·요약·본문을 합친 기사 텍스트 |
| `semantic_features` | 뉴스 의미 임베딩 기반 feature |
| `market_features` | 가격 모멘텀, 거래량 변화 등 시장 지표 feature |
| `article_signals` | 기사별 감성, 카테고리, 최신성, 영향 점수 |
| `signal_score` | 기사 신호를 지역 단위로 합친 점수 |
| `direction` | `UP`, `DOWN`, `NEUTRAL` 중 하나 |
| `model_info` | 사용한 워크플로우와 모델 정보 |
| `warnings` | 뉴스 없음, 최대 기사 수 초과 같은 안내 |

### 13.3 마루의 Node

마루의 LangGraph는 다음 노드를 순서대로 실행한다.

| 순서 | 노드 | 하는 일 |
|---:|---|---|
| 1 | `normalize_articles` | 분석일, 지역명, 기사 텍스트, 시장 feature를 만든다. |
| 2 | `extract_semantic_features` | 뉴스 텍스트에서 의미 feature를 추출한다. |
| 3 | `classify_sentiment` | 기사별 감성을 `POSITIVE`, `NEGATIVE`, `NEUTRAL`로 분류한다. |
| 4 | `classify_category` | 기사를 `TRANSPORT`, `DEVELOPMENT`, `RISK`, `SUPPLY`, `MARKET` 등으로 분류한다. |
| 5 | `score_articles` | 감성, 카테고리, 신뢰도, 최신성을 합쳐 기사별 영향 점수를 계산한다. |
| 6 | `aggregate_region_signal` | 기사 점수를 지역 단위 `signal_score`와 `confidence`로 집계한다. |
| 7 | `predict_direction` | 방향성, 상승/하락/중립 확률, 예상 영향률을 예측한다. |
| 8 | `build_explanation` | 발표와 화면에 보여줄 한국어 설명문을 만든다. |

각 노드는 전체 응답을 한 번에 만들지 않는다. 예를 들어 `classify_sentiment`는 `article_signals`에 감성 정보만 채우고, `score_articles`는 이미 만들어진 `article_signals`에 영향 점수와 이유를 덧붙인다.

### 13.4 마루의 Edge

현재 마루의 그래프는 조건 분기 없이 직선형 파이프라인이다.

```text
START
  -> normalize_articles
  -> extract_semantic_features
  -> classify_sentiment
  -> classify_category
  -> score_articles
  -> aggregate_region_signal
  -> predict_direction
  -> build_explanation
  -> END
```

`START`와 `END`는 실제 업무 노드가 아니라 시작과 종료를 표시하는 LangGraph 상수다. `graph.compile()`은 노드와 엣지 연결을 검사하고 실행 가능한 그래프로 만든다. 이후 `graph.invoke(state)`를 호출하면 초기 상태가 `START`에서 들어가고, 각 노드를 지나며 최종 상태가 만들어진다.

### 13.5 실행 흐름도

```mermaid
flowchart TD
    A[POST /news-price-signal] --> B[초기 NewsPriceState 생성]
    B --> C[normalize_articles]
    C --> D[extract_semantic_features]
    D --> E[classify_sentiment]
    E --> F[classify_category]
    F --> G[score_articles]
    G --> H[aggregate_region_signal]
    H --> I[predict_direction]
    I --> J[build_explanation]
    J --> K[NewsPriceSignalResponse 반환]
```

응답에는 다음 값이 들어간다.

```json
{
  "direction": "UP",
  "signalScore": 47.2,
  "upProbability": 0.61,
  "downProbability": 0.09,
  "neutralProbability": 0.3,
  "expectedImpactPct": 1.89,
  "confidence": 0.71,
  "modelInfo": {
    "workflow": "langgraph"
  }
}
```

### 13.6 fallback은 어떻게 되나

코드는 `langgraph.graph` import에 실패해도 서비스가 바로 죽지 않도록 작성되어 있다. `StateGraph`가 없으면 `_compile_graph()`가 `None`을 반환하고, `_invoke()`가 같은 노드 함수들을 Python 반복문으로 순서대로 실행한다.

```text
LangGraph 사용 가능 -> graph.compile() -> compiled.invoke(state)
LangGraph 사용 불가 -> normalize_articles부터 build_explanation까지 직접 순차 실행
```

이때 `modelInfo.workflow`는 `langgraph`가 아니라 `sequential-fallback`으로 내려간다. 즉 정상 환경에서는 LangGraph가 실행 흐름을 관리하고, 라이브러리 문제가 있는 환경에서는 같은 계산을 순차 실행해 최소 기능을 유지한다.

### 13.7 발표 때 한 문장으로 설명하기

```text
LangGraph는 GPT처럼 답변을 생성하는 모델이 아니라, 뉴스 분석 단계를 State, Node, Edge로 묶어서 순서대로 실행하게 해 주는 워크플로우 도구입니다. 마루에서는 뉴스 목록을 입력받으면 기사 정규화, 감성 분류, 카테고리 분류, 점수 집계, 방향성 예측, 설명 생성 노드를 차례로 실행해 UP/DOWN/NEUTRAL 가격 신호를 만듭니다.
```

참고 공식 문서:

- [LangGraph Graph API overview](https://docs.langchain.com/oss/python/langgraph/graph-api)
- [LangGraph StateGraph reference](https://reference.langchain.com/python/langgraph/graph/state/StateGraph)
