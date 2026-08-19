# PETJARI AI 추론 서비스 (ai-service)

> 반려동물 동반 주거 매물 사진에서 가전/가구 **옵션**을 인식하고, 주거·반려생활 뉴스 기반 **가격 방향성 신호**를 분석하는 FastAPI 마이크로서비스.

매물 등록 시 업로드한 사진을 분석해 옵션 체크박스를 자동으로 채우고, 가격 예측 화면 확장 시 크롤링 뉴스 목록을 받아 지역별 상승/하락 신호를 계산하는 데 사용한다.
Spring Boot 백엔드가 **내부에서 호출**한다 (브라우저 직접 노출 권장 X).

기존의 가전·가구 옵션 인식 및 사진 왜곡 탐지 모델을 그대로 보존한 서비스다. 반려동물 품종·행동·안전 상태를 판별하는 CV 모델은 제공하거나 주장하지 않는다.

## 구조

```text
ai-service/
├── app/
│   ├── main.py              FastAPI 앱 (/detect, /news-price-signal, /health, /options)
│   ├── detector.py          YOLO 단일 best.pt 추론 (6개 옵션 클래스)
│   ├── news_signal/         LangGraph 기반 뉴스 가격 방향성 분석
│   │   ├── crawling/        RSS 기반 뉴스 수집 API/CLI
│   │   └── training/        뉴스+가격 시계열 학습 데이터 생성/학습 CLI
│   └── config.py            환경변수 설정
├── distortion_detector/     사진 비율 왜곡 감지 API·학습 코드
│   └── checkpoints/         런타임 주입 체크포인트 위치 (가중치는 git 미포함)
├── models/            런타임 주입 모델 위치 (가중치는 git 미포함)
│   └── README.md      필요한 산출물과 fallback 설명
├── requirements.txt
├── Dockerfile
└── .env.example
```

## 모델·데이터 주입

대용량이라 git에 커밋하지 않는다. 배포/로컬 실행 시 주입한다.

| 파일 | 출처 |
|---|---|
| `best.pt` | 냉장고·전자레인지·TV·침대·세탁기·에어컨 6클래스 통합 학습 산출물 |
| `distortion_detector/checkpoints/distortion.pt` | 기존 방 사진 비율 왜곡 감지 산출물 |

모델과 학습·원천 데이터는 새 저장소에 포함하지 않는다. 로컬에서는 원본 프로젝트의 승인된 산출물을 복사하거나 모델 레지스트리/배포 스토리지에서 내려받아 `.env`의 `YOLO_MODEL`, `DISTORTION_CKPT`, `NEWS_*_MODEL_PATH`로 경로를 지정한다. 가중치가 없더라도 서비스와 테스트는 시작되며 `/health`가 준비 상태를 명시한다. `/detect`와 `/distortion/detect`는 해당 모델이 없을 때 503을 반환하고, 뉴스 모델은 룰 기반 fallback을 사용한다.

## 로컬 실행

```bash
cd ai-service
python -m venv .venv
source .venv/bin/activate                               # PowerShell: .\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
cp .env.example .env                                    # PowerShell: Copy-Item .env.example .env
# .env의 모델 경로, CORS, 뉴스 모델 설정을 로컬 환경에 맞게 수정
uvicorn app.main:app --reload --env-file .env --host 0.0.0.0 --port 8001
```

애플리케이션은 `os.getenv`로 설정을 읽으며 `.env`를 자체적으로 자동 로드하지 않는다. 따라서 로컬 실행에서는 반드시 Uvicorn의 `--env-file .env`를 사용하거나, 같은 변수를 셸·IDE 실행 환경에 직접 주입한다.

### CUDA PyTorch 설정

RTX 4070 같은 NVIDIA GPU가 있는 로컬 환경에서는 기본 의존성 설치 후 CUDA wheel을 한 번 더 설치한다.

```bash
cd ai-service
pip install -r requirements.txt
pip install -r requirements-cuda.txt
```

설치 확인:

```bash
python -c "import torch; print(torch.__version__); print(torch.version.cuda); print(torch.cuda.is_available()); print(torch.cuda.get_device_name(0) if torch.cuda.is_available() else 'cpu')"
```

`NEWS_SENTIMENT_DEVICE=auto`이면 CUDA가 가능할 때 Hugging Face 감성 모델을 GPU에서 실행하고, 불가능하면 CPU로 fallback한다. CPU로 강제하려면 `NEWS_SENTIMENT_DEVICE=cpu`, GPU로 강제하려면 `NEWS_SENTIMENT_DEVICE=cuda`를 사용한다.

뉴스 임베딩 feature도 같은 방식으로 GPU를 사용한다. RTX 4070 12GB 기준 기본 임베딩 모델은 `nlpai-lab/KURE-v1`이고, RSS 후보 뉴스 관련도 재정렬은 `dragonkue/bge-reranker-v2-m3-ko`를 사용한다. 둘 다 실패하면 서비스는 자동으로 경량 fallback으로 내려간다.

> ⚠️ Windows에서 `[Errno 13] error while attempting to bind` 가 나면 그 포트가 OS 예약(제외) 범위에 걸린 것이다.
> `netsh interface ipv4 show excludedportrange protocol=tcp` 로 확인하고 비어있는 포트(예: 8300)로 띄운 뒤,
> 백엔드의 `PETJARI_AI_SERVICE_BASE_URL` 을 그 포트로 맞춘다.

또는 Docker:
```bash
docker build -t petjari-ai-service .
docker run --env-file .env -p 8001:8001 -v $(pwd)/models:/app/models petjari-ai-service
```

## API

### `POST /detect`
매물 사진 1~N장(multipart `files`)을 받아 인식된 옵션의 합집합을 반환.

```bash
curl -X POST http://localhost:8001/detect \
  -F "files=@room1.jpg" -F "files=@room2.jpg"
```

응답:
```json
{
  "options": ["REFRIGERATOR", "WASHER", "AIR_CONDITIONER"],
  "detections": [
    { "option": "REFRIGERATOR", "labelKo": "냉장고", "confidence": 0.91 },
    { "option": "WASHER", "labelKo": "세탁기", "confidence": 0.67 }
  ]
}
```

### `GET /health`
모델 로드 상태 확인.

### `GET /options`
지원 옵션 코드 ↔ 한국어 라벨 (백엔드/프론트와 동기화 확인용).

### `POST /distortion/detect`
매물 사진 1장을 받아 가로/세로 비율 왜곡 가능성을 반환한다. 백엔드는 이미지 업로드 시점에 이 값을 이미지 메타로 저장한다.

### `POST /crawl-news`
지역과 키워드 기준으로 RSS 뉴스를 수집한다. 기본 제공자는 Google News RSS이며, `NEWS_CRAWL_FEED_URL_TEMPLATE` 환경변수로 다른 RSS 검색 엔드포인트를 연결할 수 있다.

```bash
curl -X POST http://localhost:8001/crawl-news \
  -H "Content-Type: application/json" \
  -d '{
    "region": {"sido": "서울특별시", "sigungu": "강남구", "dong": "역삼동"},
    "keywords": ["반려동물 동반 주거", "반려동물 허용 주택", "펫세권", "동물병원"],
    "maxArticles": 50,
    "daysBack": 30
  }'
```

응답의 `articles` 배열은 그대로 `POST /news-price-signal`의 `articles`에 넣을 수 있다.

### `POST /news-price-signal`
크롤링한 주거·반려생활 뉴스 목록을 받아 지역 주거 가격 방향성 신호를 반환한다.

서버 시작 시에는 **학습을 수행하지 않는다.** Hugging Face 감성 모델, LoRA adapter, LightGBM/CatBoost 산출물이 있으면 추론에 사용하고, 없으면 룰 기반 fallback으로 동작한다. 학습은 아래 CLI로 별도 실행한다.

```bash
curl -X POST http://localhost:8001/news-price-signal \
  -H "Content-Type: application/json" \
  -d '{
    "region": {"sido": "서울특별시", "sigungu": "강남구", "dong": "역삼동"},
    "analysisDate": "2026-06-18",
    "horizonDays": 90,
    "marketMetrics": {
      "priceMomentum30d": 1.4,
      "priceMomentum90d": 3.2,
      "volumeChangePct": 8.5,
      "jeonseRatio": 63.0,
      "supplyIndex": 94.0
    },
    "articles": [
      {
        "title": "강남권 GTX 연장 기대감 확대",
        "summary": "교통 개발 기대감으로 인근 부동산 시장 관심이 커지고 있다.",
        "publishedAt": "2026-06-15",
        "source": "뉴스사"
      }
    ]
  }'
```

응답:

```json
{
  "region": "서울특별시 강남구 역삼동",
  "direction": "UP",
  "signalScore": 47.2,
  "upProbability": 0.61,
  "downProbability": 0.09,
  "neutralProbability": 0.3,
  "expectedImpactPct": 1.89,
  "confidence": 0.71,
  "explanation": "서울특별시 강남구 역삼동의 뉴스 영향 점수는 +47.2점입니다...",
  "articleSignals": [
    {
      "title": "강남권 GTX 연장 기대감 확대",
      "sentiment": "POSITIVE",
      "category": "TRANSPORT",
      "impactScore": 47.2,
      "reason": "TRANSPORT 카테고리의 POSITIVE 뉴스로 분류되어 호재 점수에 반영되었습니다."
    }
  ],
  "modelInfo": {
    "workflow": "langgraph",
    "sentimentBackend": "huggingface",
    "sentimentModel": "FISA-conclave/klue-roberta-news-sentiment",
    "embeddingBackend": "huggingface",
    "embeddingModel": "nlpai-lab/KURE-v1",
    "directionModel": "rule",
    "impactModel": "rule"
  },
  "warnings": []
}
```

## 뉴스 가격 모델 학습

### 브라우저에서 노트북으로 재학습

`ai-service/notebooks/news-price-model-training.ipynb`는 DB에 있는 거래 날짜 전체의 가격 데이터 추출, 학습 데이터 생성, LightGBM/CatBoost 재학습, metric 확인을 순서대로 실행하는 노트북이다. 아래 명령을 실행하면 기본 브라우저에서 노트북이 열린다.

```powershell
cd ai-service
.\.venv\Scripts\python.exe -m pip install notebook
.\.venv\Scripts\python.exe -m notebook notebooks\news-price-model-training.ipynb
```

브라우저가 자동으로 열리지 않으면 터미널에 출력되는 `http://localhost:8888/...` 주소를 브라우저에 붙여 넣는다. 노트북 상단의 옵션 셀에서 `RUN_DB_EXPORT`, `RUN_BUILD_DATASET`, `RUN_TRAIN_MODELS`, `USE_HF_MODELS`, `USE_CUDA` 값을 조정한 뒤 위에서부터 실행한다.

학습은 세 단계다.

1. 선택 사항: 주거·반려생활 뉴스 감성 라벨 CSV로 LoRA adapter 학습
2. 크롤링 뉴스 CSV와 지역 가격 시계열 CSV를 지도학습용 CSV로 변환
3. 변환된 CSV로 LightGBM + CatBoost 방향성 분류 모델과 영향률 회귀 모델 저장

### 0) 감성 LoRA adapter 학습

LoRA는 가격 예측 LightGBM이 아니라 Hugging Face 감성 분류 모델에 붙는다. 즉 뉴스 문장을 `POSITIVE/NEGATIVE/NEUTRAL`로 더 잘 분류하게 만든 뒤, 그 결과가 가격 예측 feature로 들어간다.

입력 CSV 권장 컬럼:

| 컬럼 | 설명 |
|---|---|
| `text` | 라벨링한 뉴스 문장. 없으면 `title`, `summary`, `content`를 합쳐 사용 |
| `title` | 뉴스 제목 |
| `summary` | 요약 |
| `content` | 본문 |
| `label` | `POSITIVE`, `NEGATIVE`, `NEUTRAL` 또는 `호재`, `악재`, `중립` |

```bash
cd ai-service
python -m app.news_signal.training.train_sentiment_lora \
  --dataset-csv data/training/news_sentiment_labeled.csv \
  --output-dir models/news_sentiment_lora \
  --base-model klue/roberta-large \
  --epochs 3 \
  --batch-size 8 \
  --learning-rate 2e-4 \
  --lora-r 16 \
  --lora-alpha 32 \
  --target-modules query,value \
  --fp16
```

학습이 끝나면 `models/news_sentiment_lora/adapter_config.json`이 생긴다. `NEWS_SENTIMENT_LORA_ADAPTER_PATH=models/news_sentiment_lora` 경로에 해당 파일이 있으면 `/news-price-signal` 추론 시 감성 모델에 자동으로 LoRA adapter가 붙는다. adapter가 없을 때는 기존 `NEWS_SENTIMENT_MODEL`을 쓰고, adapter가 있으면 adapter 설정의 base model 또는 `NEWS_SENTIMENT_LORA_BASE_MODEL=klue/roberta-large`를 사용한다. 학습 산출물은 git에 커밋하지 않는다.

### 1) 학습 데이터 만들기

입력 뉴스 CSV 권장 컬럼:

| 컬럼 | 설명 |
|---|---|
| `sido` | 시/도 |
| `sigungu` | 시/군/구 |
| `dong` | 읍/면/동. 없으면 시군구 단위 뉴스로 매칭 |
| `title` | 뉴스 제목 |
| `summary` | 요약 |
| `content` | 본문 |
| `published_at` | 발행일 (`YYYY-MM-DD`) |
| `source` | 언론사 |
| `url` | 기사 URL |

뉴스 CSV는 RSS 크롤러 CLI로 만들 수 있다.

```bash
cd ai-service
python -m app.news_signal.crawling.rss \
  --sido 서울특별시 \
  --sigungu 강남구 \
  --dong 역삼동 \
  --keyword "반려동물 동반 주거" \
  --keyword "반려동물 허용 주택" \
  --keyword 펫세권 \
  --max-articles 80 \
  --days-back 90 \
  --output-csv data/raw/news.csv
```

입력 가격 CSV 권장 컬럼:

| 컬럼 | 설명 |
|---|---|
| `sido` | 시/도 |
| `sigungu` | 시/군/구 |
| `dong` | 읍/면/동 |
| `observed_at` | 가격 관측일 (`YYYY-MM-DD`) |
| `price` | 평균/중위 매매가 등 학습 기준 가격 |

가격 CSV는 백엔드 배치가 쌓은 `transaction_deals`에서 바로 만들 수 있다. 기본값은 `APT_TRADE`, `RH_TRADE` 매매 거래만 읽고, 월별 `deal_amount / exclusive_area_m2` 중앙값을 `price`로 저장한다. `deal_amount`는 DB 기준 원 단위이므로 결과 `price`는 원/m² 단위다.

```bash
cd ai-service
python -m app.news_signal.training.export_region_prices \
  --output-csv data/raw/region_prices.csv \
  --db-host localhost \
  --db-port 3306 \
  --db-name petjari \
  --db-user petjari \
  --db-password change-me \
  --start-date 2024-01-01 \
  --end-date 2026-12-31 \
  --min-deals-per-month 3 \
  --price-metric unit_m2_median
```

위 `change-me`는 로컬 예시일 뿐이며 실제 DB 비밀번호로 교체해야 한다. DB 접속값은 `PETJARI_DB_HOST`, `PETJARI_DB_PORT`, `PETJARI_DB_NAME`, `PETJARI_DB_USER`, `PETJARI_DB_PASSWORD` 환경변수로도 줄 수 있다. 로컬 데이터가 적으면 `--min-deals-per-month 1`로 낮춰 smoke test를 먼저 하고, 실제 학습에서는 3건 이상으로 올리는 편이 안정적이다.

기본 설정은 기준일 이전 90일 뉴스 중 최신 80건을 묶고, 90일 뒤 가격 변화율로 라벨을 만든다. 변화율이 `+1%` 이상이면 `UP`, `-1%` 이하면 `DOWN`, 그 사이는 `NEUTRAL`이다. 학습 feature는 뉴스 집계 14개, 의미 임베딩 7개, 가격/시장 모멘텀 5개로 총 26개다.

```bash
cd ai-service
python -m app.news_signal.training.build_dataset \
  --news-csv data/raw/news.csv \
  --prices-csv data/raw/region_prices.csv \
  --output-csv data/training/news_price_training.csv \
  --lookback-days 90 \
  --horizon-days 90 \
  --max-articles-per-sample 80 \
  --label-threshold-pct 1.0 \
  --sentiment-backend hf \
  --embedding-backend hf
```

Hugging Face 감성/임베딩 모델까지 반영해 학습 데이터를 만들려면 `--sentiment-backend hf --embedding-backend hf`를 사용한다. 빠른 smoke test만 할 때는 `--sentiment-backend rule --embedding-backend none`을 쓰면 모델 다운로드 없이 실행된다.

### 2) LightGBM + CatBoost 앙상블 모델 학습

```bash
cd ai-service
python -m app.news_signal.training.train_models \
  --dataset-csv data/training/news_price_training.csv \
  --direction-output models/news_direction_lgbm.pkl \
  --impact-output models/news_impact_lgbm.pkl \
  --catboost-direction-output models/news_direction_catboost.pkl \
  --catboost-impact-output models/news_impact_catboost.pkl \
  --metrics-output models/news_price_training_metrics.json \
  --device-type cpu
```

기본값은 LightGBM과 CatBoost를 모두 학습한다. 추론 시 두 모델 파일이 모두 있으면 `UP/DOWN/NEUTRAL` 확률과 예상 변화율을 평균해 앙상블 결과를 만든다. CatBoost를 제외하고 LightGBM만 학습하려면 `--skip-catboost`를 붙인다. LightGBM GPU 빌드가 가능한 환경이면 `--device-type gpu`를 실험할 수 있지만, 일반 pip wheel에서는 GPU 지원이 환경에 따라 실패할 수 있으므로 기본값은 CPU 전체 코어 사용이다. 이번 26개 feature 스키마로 바뀐 뒤에는 이전 모델 산출물을 그대로 쓰지 말고 재학습해야 한다.

학습 결과:

| 파일 | 역할 |
|---|---|
| `models/news_direction_lgbm.pkl` | `DOWN/NEUTRAL/UP` 확률을 반환하는 방향성 분류 모델 |
| `models/news_impact_lgbm.pkl` | 예상 가격 변화율(%)을 반환하는 회귀 모델 |
| `models/news_direction_catboost.pkl` | LightGBM과 앙상블되는 CatBoost 방향성 분류 모델 |
| `models/news_impact_catboost.pkl` | LightGBM과 앙상블되는 CatBoost 영향률 회귀 모델 |
| `models/news_price_training_metrics.json` | 학습 시점, feature 목록, 검증 성능 |

`models/*.pkl`과 metrics JSON은 학습 산출물이므로 git에 커밋하지 않는다. 배포 환경에서는 모델 레지스트리나 스토리지에서 주입한다.

## 옵션 코드 (백엔드 PropertyOption ENUM 과 동일)

| 코드 | 한국어 | 담당 모델 |
|---|---|---|
| `REFRIGERATOR` | 냉장고 | 통합 `best.pt` |
| `MICROWAVE` | 전자레인지 | 통합 `best.pt` |
| `TV` | TV | 통합 `best.pt` |
| `BED` | 침대 | 통합 `best.pt` |
| `WASHER` | 세탁기 | 통합 `best.pt` |
| `AIR_CONDITIONER` | 에어컨 | 통합 `best.pt` |

## 환경변수

[`.env.example`](.env.example) 참조. 모델 경로·신뢰도 임계값·CORS 오리진을 외부화.

뉴스 가격 신호 관련 주요 값:

| 변수 | 기본값 | 설명 |
|---|---|---|
| `NEWS_SENTIMENT_BACKEND` | `auto` | `auto`, `rule`, `hf`. 모델이 없으면 `rule` fallback |
| `NEWS_SENTIMENT_MODEL` | `FISA-conclave/klue-roberta-news-sentiment` | Hugging Face 감성 분류 모델 |
| `NEWS_SENTIMENT_DEVICE` | `auto` | `auto`, `cpu`, `cuda`, 또는 GPU 번호 |
| `NEWS_SENTIMENT_MAX_LENGTH` | `512` | 감성 분류 입력 최대 토큰 길이 |
| `NEWS_SENTIMENT_LORA_ADAPTER_PATH` | `models/news_sentiment_lora` | 감성 모델 LoRA adapter 경로. `adapter_config.json`이 있으면 자동 로딩 |
| `NEWS_SENTIMENT_LORA_BASE_MODEL` | `klue/roberta-large` | LoRA adapter 학습용 기본 베이스 모델 |
| `NEWS_EMBEDDING_BACKEND` | `auto` | `auto`, `hf`, `none`. 뉴스 의미 feature 생성 |
| `NEWS_EMBEDDING_MODEL` | `nlpai-lab/KURE-v1` | Hugging Face 임베딩 모델 |
| `NEWS_EMBEDDING_DEVICE` | `auto` | `auto`, `cpu`, `cuda`, 또는 GPU 번호 |
| `NEWS_EMBEDDING_MAX_LENGTH` | `256` | 임베딩 입력 최대 토큰 길이 |
| `NEWS_RERANK_BACKEND` | `auto` | `auto`, `hf`, `keyword`. RSS 후보 뉴스 관련도 재정렬 |
| `NEWS_RERANK_MODEL` | `dragonkue/bge-reranker-v2-m3-ko` | Hugging Face cross-encoder 리랭커 모델 |
| `NEWS_RERANK_DEVICE` | `auto` | `auto`, `cpu`, `cuda`, 또는 GPU 번호 |
| `NEWS_RERANK_MAX_LENGTH` | `512` | 리랭커 입력 최대 토큰 길이 |
| `NEWS_DIRECTION_MODEL_PATH` | `models/news_direction_lgbm.pkl` | LightGBM 방향성 분류 모델 경로 |
| `NEWS_IMPACT_MODEL_PATH` | `models/news_impact_lgbm.pkl` | LightGBM 영향률 회귀 모델 경로 |
| `NEWS_CATBOOST_DIRECTION_MODEL_PATH` | `models/news_direction_catboost.pkl` | CatBoost 방향성 분류 모델 경로 |
| `NEWS_CATBOOST_IMPACT_MODEL_PATH` | `models/news_impact_catboost.pkl` | CatBoost 영향률 회귀 모델 경로 |
| `NEWS_ENSEMBLE_CATBOOST_WEIGHT` | `0.50` | LightGBM+CatBoost 앙상블에서 CatBoost 가중치 |
| `NEWS_SIGNAL_MAX_ARTICLES` | `80` | 요청당 분석할 최대 뉴스 수 |
| `NEWS_CRAWL_PROVIDER` | `google-news-rss` | 뉴스 수집 제공자 이름 |
| `NEWS_CRAWL_FEED_URL_TEMPLATE` | Google News RSS | `{query}` 치환형 RSS 검색 URL |
| `NEWS_CRAWL_TIMEOUT_SECONDS` | `8` | RSS 요청 timeout |
| `NEWS_CRAWL_USER_AGENT` | `PETJARI-ai-service/1.0` | RSS 요청 User-Agent |
