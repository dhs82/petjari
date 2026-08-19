> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# ML 발표/Q&A 가이드

> 마루의 ML 기능을 YOLO 옵션 인식, 사진 왜곡 탐지, 뉴스 가격 방향성 신호, 비교사례 기반 가격 예측으로 나눠 초보자 기준으로 설명한다.

## 1. 한 줄 요약

마루의 ML은 사용자를 대신해 최종 결정을 내리는 기능이 아니라, 사진과 뉴스 데이터를 분석해서 사용자의 입력과 판단을 도와주는 보조 기능이다.

현재 설명해야 할 기능은 네 가지다.

| 기능 | 위치 | 기술 | 목적 |
|---|---|---|---|
| 가전/가구 옵션 인식 | `ai-service` | YOLO | 매물 사진에서 냉장고, 세탁기, 에어컨 등을 찾아 체크박스를 자동으로 켠다. |
| 사진 비율 왜곡 탐지 | `ai-service` | 이미지 포렌식 모델 | 가로로 늘린 사진처럼 왜곡 의심 이미지를 표시한다. |
| 뉴스 가격 방향성 신호 | `ai-service` | LangGraph, 감성 분석, LightGBM, CatBoost, rule fallback | 지역 뉴스가 가격에 긍정/부정/중립 신호인지 계산한다. |
| 매물 적정가 예측 | `backend` | 비교사례 통계, 헤도닉 보정 | 유사 실거래가를 기준으로 적정 가격 범위를 설명 가능한 방식으로 추정한다. |

발표에서 "가격 예측은 전부 ML"이라고 말하면 부정확하다. 현재 `PricePredictionService`의 적정가는 ML 모델이 아니라 비교사례 기반 통계 보정이고, 뉴스 가격 방향성은 AI 서버의 ML 확장 기능이다.

## 2. 초보자용 용어 풀이

| 용어 | 쉬운 설명 | 마루에서의 예 |
|---|---|---|
| 모델 | 입력을 보고 결과를 예측하는 프로그램 | 사진을 보고 "세탁기 있음"을 예측하는 YOLO |
| 학습 | 정답이 있는 데이터를 반복해서 보여주며 규칙을 익히게 하는 과정 | 뉴스와 가격 변화를 묶어 LightGBM/CatBoost를 학습 |
| 추론 | 학습된 모델을 실제 입력에 적용해 결과를 내는 과정 | 사용자가 올린 사진을 `/detect`로 분석 |
| confidence | 모델이 자기 예측을 얼마나 확신하는지 나타내는 값 | 세탁기 `0.67`, 냉장고 `0.91` |
| fallback | 모델이 없거나 실패했을 때 대체로 동작하는 안전 흐름 | 뉴스 모델 파일이 없으면 rule 기반 점수 사용 |
| feature | 모델이 판단에 쓰는 숫자 입력 | 뉴스 개수, 긍정 기사 수, 최근성, 시장 모멘텀 |
| ensemble | 여러 모델 결과를 섞는 방식 | LightGBM과 CatBoost 방향성 결과를 평균 |

## 3. ML 서버를 분리한 이유

Spring Boot 백엔드는 Java 서버다. YOLO, PyTorch, Ultralytics, Hugging Face, LightGBM, CatBoost는 Python 생태계 의존성이 많다.

한 서버에 모두 넣으면 다음 문제가 생긴다.

- Java 빌드와 Python 모델 의존성이 섞인다.
- 모델 파일이 커서 백엔드 배포가 무거워진다.
- GPU/CPU 환경 차이를 백엔드가 그대로 떠안는다.
- 모델 추론 실패가 핵심 API 전체 장애로 번질 수 있다.

그래서 마루는 역할을 분리했다.

```text
Spring Boot: 인증, 매물 저장, DB, S3, API 계약
FastAPI ai-service: 모델 로딩, 사진 추론, 뉴스 신호 분석
```

## 4. 전체 ML 흐름도

```mermaid
flowchart TD
    Browser["사용자 브라우저"] --> Backend["Spring Boot Backend"]
    Browser -->|"/ai/crawl-news, /ai/news-price-signal"| AI["FastAPI ai-service"]
    Backend -->|"/detect"| AI
    Backend -->|"/distortion/detect"| AI
    AI --> YOLO["YOLO best.pt"]
    AI --> Distortion["distortion.pt"]
    AI --> Sentiment["뉴스 감성 모델 또는 rule"]
    AI --> LGBM["LightGBM/CatBoost 또는 rule fallback"]
    Backend --> DB["RDS MySQL"]
    Backend --> PriceStats["비교사례 가격 보정"]
```

이 구조에서 백엔드는 모델을 직접 실행하지 않고, HTTP로 AI 서버를 호출한다.

## 5. YOLO 옵션 인식

### 5.1 무엇을 해결하나

매물 등록자는 냉장고, 세탁기, 에어컨 같은 옵션을 직접 체크해야 한다. 사진을 이미 올렸는데 옵션까지 다시 기억해서 체크하는 것은 번거롭다.

YOLO 옵션 인식은 사진에서 가전/가구를 찾아 체크박스를 자동으로 켜준다. 단, 최종 저장 전 사용자가 수정할 수 있다.

지원 옵션:

| 옵션 코드 | 한국어 | 모델 클래스 |
|---|---|---|
| `REFRIGERATOR` | 냉장고 | `refrigerator` |
| `MICROWAVE` | 전자레인지 | `microwave` |
| `TV` | TV | `tv` |
| `BED` | 침대 | `bed` |
| `WASHER` | 세탁기 | `washing_machine` |
| `AIR_CONDITIONER` | 에어컨 | `air_conditioner` |

### 5.2 실행 흐름

```mermaid
sequenceDiagram
    participant User as 사용자
    participant Front as Vue
    participant Back as Spring Boot
    participant AI as FastAPI ai-service
    participant Model as YOLO best.pt

    User->>Front: 매물 사진 선택
    Front->>Back: POST /maru/api/properties/detect-options
    Back->>Back: 빈 파일 제거, 최대 10장 제한
    Back->>AI: POST /detect multipart files
    AI->>Model: 이미지별 객체 탐지
    Model-->>AI: 클래스와 confidence
    AI->>AI: 옵션별 최고 confidence 병합
    AI-->>Back: options, detections
    Back-->>Front: 인식 결과 반환
    Front->>Front: 체크박스 자동 선택
    User->>Front: 결과 확인 후 수정 가능
```

### 5.3 코드 기준 흐름

| 단계 | 파일 | 역할 |
|---|---|---|
| 프론트 요청 | `frontend/src/api.js` | `detectPropertyOptions(files)`가 `/properties/detect-options` 호출 |
| 백엔드 검증 | `PropertyOptionDetectionService.java` | 빈 파일 제거, 최대 10장 제한 |
| AI 호출 | `YoloDetectionClient.java` | FastAPI `/detect`에 multipart 전송 |
| 모델 추론 | `ai-service/app/detector.py` | `YOLO(settings.appliance_model_path)`로 추론 |
| API 응답 | `ai-service/app/main.py` | `options`, `detections` 반환 |

### 5.4 중요한 설계 포인트

YOLO는 최종 판정자가 아니다.

```text
AI 결과 -> 체크박스 자동 선택 -> 사용자가 확인 -> 최종 저장
```

이렇게 둔 이유:

- 모델은 오탐과 미탐이 있을 수 있다.
- 매물 등록은 사용자 책임이 있는 데이터다.
- AI가 실패해도 수동 체크로 등록을 계속할 수 있어야 한다.
- `source=AI_DETECTED`, `confidence`를 남기면 나중에 오탐 분석이 가능하다.

### 5.5 발표 멘트

```text
"YOLO 기능은 매물 등록자의 반복 입력을 줄이는 보조 기능입니다. 사진을 올리면 FastAPI ai-service가 6개 옵션 클래스를 탐지하고, 백엔드는 그 결과를 프론트에 전달해 체크박스를 자동으로 켭니다. 다만 AI가 최종 판정하는 구조가 아니라 사용자가 수정할 수 있고, 저장 시 AI가 찾은 값과 수동 선택 값을 구분할 수 있게 설계했습니다."
```

## 6. 사진 비율 왜곡 탐지

### 6.1 무엇을 해결하나

부동산 사진은 가로로 늘리거나 왜곡하면 방이 더 넓어 보일 수 있다. 마루는 사진 업로드 시 비율 왜곡이 의심되는지 AI 서버에 물어보고, 의심되면 사용자에게 표시한다.

### 6.2 실행 흐름

```text
1. 사용자가 사진을 업로드한다.
2. 백엔드가 S3 저장 흐름과 별도로 ai-service /distortion/detect를 호출한다.
3. AI 서버가 왜곡 여부를 판단한다.
4. 실패하면 null로 두고 업로드 자체는 막지 않는다.
5. 프론트는 distorted=true일 때 "비율 왜곡 의심" 배지를 표시한다.
```

이 기능은 부가 검증이다. AI 서버 통신 실패 때문에 매물 등록 전체를 막지 않는다.

발표 멘트:

```text
"왜곡 탐지는 사용자를 제재하는 기능이라기보다 투명성을 높이는 보조 신호입니다. AI가 의심한다고 바로 차단하지 않고, 업로드 흐름은 유지하면서 화면에 의심 배지를 표시합니다."
```

## 7. 뉴스 가격 방향성 신호

### 7.1 무엇을 해결하나

부동산 가격은 거래 데이터뿐 아니라 교통, 개발, 규제, 공급, 위험 뉴스에도 영향을 받는다. 뉴스 가격 방향성 신호는 특정 지역의 최근 뉴스가 상승 신호인지, 하락 신호인지, 중립인지 보조적으로 보여준다.

주의:

- 이 기능은 실제 가격을 확정 예측하는 기능이 아니다.
- "뉴스 기반 방향성 신호"다.
- 모델이 없으면 rule fallback으로 동작한다.

### 7.2 요청과 응답

요청은 지역, 분석일, 기사 목록, 시장 지표를 받는다.

```json
{
  "region": {
    "sido": "서울특별시",
    "sigungu": "강남구",
    "dong": "역삼동"
  },
  "analysisDate": "2026-06-18",
  "horizonDays": 90,
  "articles": [
    {
      "title": "강남권 교통 개발 기대감 확대",
      "summary": "교통 개선 기대감으로 부동산 시장 관심이 커지고 있다.",
      "publishedAt": "2026-06-15",
      "source": "테스트"
    }
  ]
}
```

응답은 방향, 확률, 예상 영향률, 설명, 기사별 신호를 준다.

```json
{
  "direction": "UP",
  "signalScore": 47.2,
  "upProbability": 0.61,
  "downProbability": 0.09,
  "neutralProbability": 0.30,
  "expectedImpactPct": 1.89,
  "confidence": 0.71
}
```

### 7.3 실행 흐름도

```mermaid
flowchart TD
    A["지역과 키워드 입력"] --> B["/ai/crawl-news"]
    B --> C["Google News RSS 후보 수집"]
    C --> D["기사 목록 반환"]
    D --> E["/ai/news-price-signal"]
    E --> F["기사 텍스트 정규화"]
    F --> G["감성 분석: POSITIVE / NEGATIVE / NEUTRAL"]
    F --> H["카테고리 분류: 교통, 개발, 규제, 위험, 공급, 시장"]
    F --> I["최근성 가중치 계산"]
    G --> J["기사별 impactScore"]
    H --> J
    I --> J
    J --> K["뉴스 집계 feature 생성"]
    K --> L["시장 지표 feature 결합"]
    L --> M{"모델 파일 있음?"}
    M -->|있음| N["LightGBM/CatBoost 앙상블"]
    M -->|없음| O["Rule fallback"]
    N --> P["UP/DOWN/NEUTRAL 확률과 설명"]
    O --> P
```

### 7.4 feature는 무엇인가

모델은 기사 원문을 그대로 가격으로 바꾸지 않는다. 중간에 숫자 feature를 만든다.

예시 feature:

| feature | 의미 |
|---|---|
| `signal_score` | 기사별 영향 점수를 합친 값 |
| `positive_count` | 긍정 기사 수 |
| `negative_count` | 부정 기사 수 |
| `category_transport_count` | 교통 관련 기사 수 |
| `category_supply_count` | 공급 관련 기사 수 |
| `price_momentum_90d` | 최근 90일 가격 흐름 |
| `deal_count_change_pct` | 거래량 변화율 |
| `jeonse_ratio` | 전세가율 |

이 feature들을 LightGBM/CatBoost에 넣어 방향 확률을 계산한다.

### 7.5 모델이 없을 때도 동작하는 이유

`ai-service/app/news_signal/predictor.py`에는 rule 기반 fallback이 있다. 모델 파일이 없거나 로딩 실패하면 규칙 기반으로 방향을 계산한다.

발표에서 이렇게 말하면 된다.

```text
"모델 산출물이 있으면 LightGBM과 CatBoost 앙상블을 사용하고, 모델 파일이 없는 환경에서도 서비스가 완전히 죽지 않도록 rule 기반 fallback을 둔 구조입니다."
```

### 7.6 학습 흐름

학습은 서버 시작 시 자동으로 하지 않는다. 별도 CLI나 노트북으로 실행한다.

```mermaid
flowchart TD
    A["transaction_deals 실거래가"] --> B["지역별 월 가격 CSV 생성"]
    C["뉴스 RSS 크롤링 CSV"] --> D["뉴스+가격 학습 데이터 생성"]
    B --> D
    D --> E["감성/임베딩 feature 생성"]
    E --> F["LightGBM 방향성 분류 학습"]
    E --> G["CatBoost 방향성 분류 학습"]
    E --> H["영향률 회귀 모델 학습"]
    F --> I["models/news_direction_lgbm.pkl"]
    G --> J["models/news_direction_catboost.pkl"]
    H --> K["models/news_impact_*.pkl"]
    I --> L["ai-service 추론 시 로딩"]
    J --> L
    K --> L
```

학습 결과 파일은 git에 커밋하지 않는다. 배포 환경에는 모델 레지스트리나 스토리지에서 주입하는 것이 운영 방향이다.

## 8. 비교사례 기반 가격 예측

### 8.1 왜 별도로 설명해야 하나

백엔드의 `PricePredictionService`는 ML 모델이 아니다. 현업의 비교사례 방식에 가깝다.

흐름:

```text
1. 같은 시군구, 거래유형, 유사 면적의 최근 실거래가를 찾는다.
2. 표본이 부족하면 기간과 면적 범위를 넓힌다.
3. 원/㎡ 단가의 중앙값과 사분위 범위를 구한다.
4. 층, 연식, 접근성 요소로 보정한다.
5. 예상가, 낮은 값, 높은 값, 근거 거래를 반환한다.
```

### 8.2 실행 흐름도

```mermaid
flowchart TD
    A["사용자 입력: 지역, 거래유형, 면적, 층, 연식, 접근성"] --> B["PricePredictionService"]
    B --> C["최근 12개월, 면적 ±20% 비교 거래 조회"]
    C --> D{"표본 5건 이상?"}
    D -->|아니오| E["24개월, 면적 ±35%, 동 조건 완화"]
    D -->|예| F["단가 분포 계산"]
    E --> F
    F --> G["중앙값, P25, P75 계산"]
    G --> H["층, 연식, 접근성 보정"]
    H --> I["예상가, 범위, confidence"]
    I --> J["근거 비교 거래와 시세 추이 반환"]
```

### 8.3 발표 표현

```text
"현재 매물 적정가 산정은 블랙박스 ML이 아니라 유사 실거래가 기반입니다. 같은 지역과 비슷한 면적의 최근 거래를 모아 단가 분포를 만들고, 층·연식·접근성 요소로 보정합니다. 그래서 왜 그런 가격이 나왔는지 근거 거래를 같이 보여줄 수 있습니다."
```

## 9. 실행 중 실제로 벌어지는 일

### 9.1 사진 옵션 인식 시나리오

```text
사용자 행동: 매물 등록 화면에서 사진 3장을 선택한다.

1. 프론트는 원본 파일을 상위 컴포넌트로 전달한다.
2. 옵션 인식 요청이 백엔드로 간다.
3. 백엔드는 빈 파일을 제거하고 최대 10장만 AI 서버로 보낸다.
4. ai-service는 시작 시 로드한 YOLO 모델을 재사용한다.
5. 각 사진에서 탐지한 옵션을 옵션 코드별 최고 confidence로 합친다.
6. 프론트는 냉장고, 세탁기 등 체크박스를 자동으로 켠다.
7. 사용자는 틀린 결과를 해제하거나 빠진 옵션을 직접 체크한다.
8. 저장 시 AI 감지 결과와 수동 선택 결과를 구분할 수 있다.
```

### 9.2 뉴스 가격 신호 시나리오

```text
사용자 행동: "서울 강남구 역삼동의 최근 뉴스 가격 신호를 분석"한다.

1. 프론트가 지역과 키워드로 뉴스 크롤링 API를 호출한다.
2. ai-service가 RSS에서 뉴스 후보를 모은다.
3. 프론트가 기사 목록을 분석 API에 보낸다.
4. ai-service가 기사별 감성, 카테고리, 최신성 가중치를 계산한다.
5. 기사 신호와 시장 지표를 feature vector로 만든다.
6. 모델 파일이 있으면 LightGBM/CatBoost 앙상블로 방향을 예측한다.
7. 모델 파일이 없으면 rule fallback으로 방향을 계산한다.
8. 프론트는 UP/DOWN/NEUTRAL, 확률, 설명, 기사별 근거를 보여준다.
```

## 10. 예상 질문과 답변

### Q1. YOLO는 왜 사용했나요?

YOLO는 이미지 안에서 객체의 위치와 종류를 빠르게 찾는 객체 탐지 모델이다. 마루에서는 사진 전체가 아니라 사진 안의 냉장고, 세탁기, 에어컨 같은 옵션 객체를 찾아야 하므로 분류 모델보다 객체 탐지 모델이 적합하다.

### Q2. YOLO가 틀리면 어떻게 하나요?

최종 저장 전에 사용자가 체크박스를 수정할 수 있다. AI 결과는 자동 입력 후보일 뿐이다. AI 실패 때문에 등록을 막지 않는 것이 핵심 설계다.

### Q3. confidence 0.40은 무슨 뜻인가요?

모델이 "이 객체가 맞다"고 보는 확신 값이 0.40 이상일 때만 옵션으로 인정한다는 뜻이다. 너무 낮추면 오탐이 늘고, 너무 높이면 실제 옵션을 놓칠 수 있다.

### Q4. 여러 사진에서 같은 옵션이 나오면 어떻게 하나요?

옵션별로 가장 높은 confidence만 유지한다. 예를 들어 3장의 사진에서 세탁기가 각각 0.55, 0.72, 0.61로 나오면 세탁기 confidence는 0.72로 합친다.

### Q5. AI 서버가 꺼지면 매물 등록이 불가능한가요?

아니다. 옵션 자동 인식은 실패할 수 있지만 사용자가 직접 옵션을 선택할 수 있다. 사진 업로드와 매물 저장의 핵심 흐름은 AI 서버 장애와 분리하는 것이 목표다.

### Q6. 뉴스 가격 모델은 실제 가격을 맞히나요?

정확한 가격을 확정하는 기능이 아니라 뉴스 기반 상승/하락/중립 방향성 신호를 보조적으로 제공한다. 실제 매물 적정가는 백엔드의 비교사례 기반 통계 보정으로 따로 계산한다.

### Q7. LightGBM과 CatBoost를 왜 같이 쓰나요?

두 모델은 트리 기반 모델이라는 공통점이 있지만 데이터를 나누고 판단하는 방식이 다르다. 둘 다 있을 때 결과를 섞으면 한 모델의 편향을 줄이는 효과를 기대할 수 있다. 마루는 두 모델 파일이 모두 있으면 앙상블하고, 없으면 가능한 모델 또는 rule fallback을 쓴다.

### Q8. 모델 학습은 서비스 실행 중에 하나요?

아니다. 학습은 노트북이나 CLI로 별도로 실행한다. 서비스는 이미 만들어진 모델 파일을 로딩해서 추론만 한다. 서버 시작 때마다 학습하면 부팅이 느리고 운영이 불안정해진다.

### Q9. 뉴스 데이터가 부족하면 어떻게 되나요?

뉴스가 부족하면 신뢰도가 낮아지고, 모델 입력 feature도 제한된다. 이 경우 응답의 confidence와 warnings를 함께 봐야 한다. 발표에서는 "보조 신호"라고 설명해야 한다.

### Q10. 왜 가격 예측을 전부 ML로 하지 않았나요?

부동산 가격은 사용자에게 설명 가능성이 중요하다. 비교사례 기반 방식은 어떤 거래를 근거로 얼마가 나왔는지 보여줄 수 있다. 짧은 프로젝트에서는 블랙박스 ML보다 투명한 통계 보정이 더 안전하다.

## 11. 발표 순서 예시

1. "마루의 ML은 자동 판단이 아니라 사용자 입력을 줄이고 근거를 보조하는 기능입니다."
2. "사진 영역에서는 YOLO가 가전/가구 옵션을 찾아 체크박스를 자동으로 켭니다."
3. "AI 서버는 Python 모델 의존성 때문에 Spring Boot와 분리했습니다."
4. "AI 결과는 사용자가 수정할 수 있고, 실패해도 수동 입력으로 계속됩니다."
5. "뉴스 가격 신호는 RSS 뉴스, 감성, 카테고리, 시장 지표를 feature로 만들어 방향성을 계산합니다."
6. "현재 적정가 예측은 ML이 아니라 비교사례 기반이라 근거 거래를 함께 제시할 수 있습니다."

## 12. 30초 요약 멘트

```text
마루의 ML은 크게 사진 분석과 뉴스 가격 신호로 나뉩니다. 사진 분석은 FastAPI ai-service에서 YOLO 모델을 실행해 냉장고, 세탁기, 에어컨 같은 옵션을 찾고 프론트 체크박스를 자동으로 켭니다. 이 결과는 최종 판정이 아니라 사용자가 수정할 수 있는 후보입니다. 뉴스 가격 신호는 기사 감성, 카테고리, 최신성, 시장 지표를 feature로 만들어 LightGBM과 CatBoost가 있으면 앙상블하고, 없으면 rule fallback으로 방향성을 계산합니다. 별도로 현재 매물 적정가는 유사 실거래가 기반 통계 보정이라 설명 가능한 가격 근거를 제공합니다.
```
