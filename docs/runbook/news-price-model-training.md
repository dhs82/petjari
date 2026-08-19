# 뉴스 가격 예측 모델 크롤링·학습 실행 절차

> `price-prediction` 기능의 뉴스 기반 가격 방향성 모델을 만들기 위해, 실거래가 가격 CSV 생성부터 뉴스 크롤링, 학습 데이터 생성, LightGBM·CatBoost 모델 학습까지 실행하는 순서다.

같은 절차를 직접 셀 단위로 실행하려면 [`../../ai-service/notebooks/news-price-model-training.ipynb`](../../ai-service/notebooks/news-price-model-training.ipynb)를 사용한다. 노트북은 크롤링 뉴스에서 키워드 기반 weak label로 `news_sentiment_labeled.csv`를 만든 뒤 LoRA adapter를 먼저 학습하고, 그 adapter를 가격 모델 학습 feature 생성에 반영한다.

## 1. 전제 조건

- 로컬 MySQL `petjari` DB에 `transaction_deals`가 있어야 한다.
- `ai-service/.venv`가 준비되어 있어야 한다.
- GPU를 쓰려면 NVIDIA 드라이버와 CUDA용 PyTorch wheel이 설치되어 있어야 한다.
- DB 비밀 값은 커밋하지 않고 현재 PowerShell 세션이나 로컬 `.env`에만 둔다. 아래 Python 확인 명령은 `PETJARI_DB_USER`, `PETJARI_DB_PASSWORD`가 없으면 즉시 실패한다.
- 아래 명령은 PowerShell 기준이다.

```powershell
Set-Location <repo-root>\ai-service
.\.venv\Scripts\activate
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
python -m pip install -r requirements.txt
python -m pip install -r requirements-cuda.txt
```

GPU 인식 확인:

```powershell
python -c "import torch; print(torch.__version__); print(torch.version.cuda); print(torch.cuda.is_available()); print(torch.cuda.get_device_name(0) if torch.cuda.is_available() else 'cpu')"
```

학습 중 Hugging Face 모델을 GPU로 쓰려면 같은 PowerShell 세션에서 다음 값을 둔다.

```powershell
$env:NEWS_SENTIMENT_DEVICE = "cuda"
$env:NEWS_EMBEDDING_DEVICE = "cuda"
$env:NEWS_RERANK_DEVICE = "cuda"
```

## 2. 실거래가 DB 확인

이미 DB에 가격 데이터가 있으면 이 단계는 확인만 한다.

```powershell
$env:PETJARI_DB_HOST = "localhost"
$env:PETJARI_DB_PORT = "3306"
$env:PETJARI_DB_NAME = "petjari"
$env:PETJARI_DB_USER = "<local-db-user>"
$env:PETJARI_DB_PASSWORD = "<local-db-password>"
```

```powershell
@'
import pymysql
import os

conn = pymysql.connect(
    host=os.environ.get("PETJARI_DB_HOST", "localhost"),
    port=int(os.environ.get("PETJARI_DB_PORT", "3306")),
    user=os.environ["PETJARI_DB_USER"],
    password=os.environ["PETJARI_DB_PASSWORD"],
    database=os.environ.get("PETJARI_DB_NAME", "petjari"),
    charset="utf8mb4",
)
try:
    with conn.cursor() as cur:
        cur.execute("""
            SELECT deal_type, COUNT(*), MIN(deal_date), MAX(deal_date)
            FROM transaction_deals
            GROUP BY deal_type
            ORDER BY deal_type
        """)
        for row in cur.fetchall():
            print(row)
finally:
    conn.close()
'@ | python -
```

DB가 비어 있으면 백엔드 앱을 먼저 실행한 뒤, 리포 루트에서 실거래가 배치를 실행한다. 전국 16개월은 오래 걸린다.

```powershell
Set-Location <repo-root>
$env:PETJARI_ADMIN_TOKEN = '<admin-jwt>'
.\scripts\seed-data.ps1 `
  -Only deals `
  -Scope all `
  -Months 202502,202503,202504,202505,202506,202507,202508,202509,202510,202511,202512,202601,202602,202603,202604,202605 `
  -Types APT_TRADE,RH_TRADE
```

`/api/batch/**`는 `ADMIN` 전용이다. 토큰은 현재 터미널 세션에만 두고 문서·스크립트·로그에 실제 값을 저장하지 않는다.

## 3. 가격 CSV 생성

`transaction_deals`에서 월별 지역 가격 CSV를 만든다. 기본 가격은 `deal_amount / exclusive_area_m2`의 월별 중앙값이며 단위는 `원/m²`이다.

```powershell
Set-Location <repo-root>\ai-service
.\.venv\Scripts\activate

python -m app.news_signal.training.export_region_prices `
  --output-csv data/raw/region_prices.csv `
  --start-date 2025-02-01 `
  --end-date 2026-05-31 `
  --min-deals-per-month 3 `
  --price-metric unit_m2_median
```

데이터가 적어서 학습 데이터가 거의 안 나오면 smoke test용으로만 `--min-deals-per-month 1`로 낮춘다. 실제 학습은 이상치 영향을 줄이기 위해 3 이상을 권장한다.

## 4. 뉴스 크롤링

현재 RSS 크롤러 CLI는 실행할 때마다 `--output-csv` 파일을 새로 쓴다. 여러 지역을 학습하려면 지역별 CSV를 따로 만들고 마지막에 병합한다.

먼저 크롤링 출력 폴더를 만든다.

```powershell
Set-Location <repo-root>\ai-service
New-Item -ItemType Directory -Force data/raw/news-crawl
```

대표 지역을 크롤링한다. `--days-back 500`은 현재 DB 가격 기간인 2025-02부터 2026-05까지의 일부 학습 구간을 맞추기 위한 초기값이다. RSS 제공자가 과거 전체 기사를 보장하지 않으므로, 실제 row 수는 실행 후 반드시 확인한다.

```powershell
python -m app.news_signal.crawling.rss `
  --sido 서울특별시 `
  --sigungu 강남구 `
  --dong 역삼동 `
  --keyword 부동산 `
  --keyword 재건축 `
  --keyword 교통 `
  --keyword 분양 `
  --max-articles 100 `
  --days-back 500 `
  --output-csv data/raw/news-crawl/seoul-gangnam-yeoksam.csv

python -m app.news_signal.crawling.rss `
  --sido 서울특별시 `
  --sigungu 마포구 `
  --dong 아현동 `
  --keyword 부동산 `
  --keyword 재개발 `
  --keyword 상권 `
  --keyword 교통 `
  --max-articles 100 `
  --days-back 500 `
  --output-csv data/raw/news-crawl/seoul-mapo-ahyeon.csv

python -m app.news_signal.crawling.rss `
  --sido 대전광역시 `
  --sigungu 유성구 `
  --dong 봉명동 `
  --keyword 부동산 `
  --keyword 상권 `
  --keyword 교통 `
  --keyword 개발 `
  --max-articles 100 `
  --days-back 500 `
  --output-csv data/raw/news-crawl/daejeon-yuseong-bongmyeong.csv

python -m app.news_signal.crawling.rss `
  --sido 부산광역시 `
  --sigungu 해운대구 `
  --dong 우동 `
  --keyword 부동산 `
  --keyword 분양 `
  --keyword 교통 `
  --keyword 관광 `
  --max-articles 100 `
  --days-back 500 `
  --output-csv data/raw/news-crawl/busan-haeundae-u.csv
```

지역별 CSV를 하나의 `data/raw/news.csv`로 병합한다.

```powershell
$files = Get-ChildItem data/raw/news-crawl -Filter *.csv | Sort-Object Name
$header = Get-Content $files[0].FullName -TotalCount 1
Set-Content data/raw/news.csv $header -Encoding UTF8

$files | ForEach-Object {
  Get-Content $_.FullName | Select-Object -Skip 1 | Add-Content data/raw/news.csv -Encoding UTF8
}
```

크롤링 결과 수를 확인한다.

```powershell
Import-Csv data/raw/news.csv | Measure-Object
```

뉴스가 너무 적으면 지역을 더 추가하거나 `--keyword`를 넓힌다. 예를 들어 `부동산`, `아파트`, `매매가`, `전세가`, `개발`, `교통`, `분양`을 함께 쓴다.

## 5. 학습 데이터 CSV 생성

뉴스와 가격 시계열을 묶어 지도학습용 CSV를 만든다. 기준일 이전 90일 뉴스를 보고, 90일 뒤 가격 변화율로 `UP`, `DOWN`, `NEUTRAL` 라벨을 만든다.

빠른 검증용:

```powershell
python -m app.news_signal.training.build_dataset `
  --news-csv data/raw/news.csv `
  --prices-csv data/raw/region_prices.csv `
  --output-csv data/training/news_price_training.csv `
  --lookback-days 90 `
  --horizon-days 90 `
  --future-tolerance-days 21 `
  --max-articles-per-sample 80 `
  --min-articles-per-sample 1 `
  --label-threshold-pct 1.0 `
  --sentiment-backend rule `
  --embedding-backend none
```

실제 학습용:

```powershell
python -m app.news_signal.training.build_dataset `
  --news-csv data/raw/news.csv `
  --prices-csv data/raw/region_prices.csv `
  --output-csv data/training/news_price_training.csv `
  --lookback-days 90 `
  --horizon-days 90 `
  --future-tolerance-days 21 `
  --max-articles-per-sample 80 `
  --min-articles-per-sample 1 `
  --label-threshold-pct 1.0 `
  --sentiment-backend hf `
  --embedding-backend hf
```

생성된 학습 row 수와 라벨 분포를 확인한다.

```powershell
@'
import csv
from collections import Counter

path = "data/training/news_price_training.csv"
with open(path, encoding="utf-8-sig", newline="") as file:
    rows = list(csv.DictReader(file))

print("rows =", len(rows))
print("labels =", Counter(row["target_direction"] for row in rows))
'@ | python -
```

`DOWN`, `NEUTRAL`, `UP` 중 하나라도 0건이면 `train_models`가 실패한다. 이때는 뉴스 지역을 늘리거나 `--label-threshold-pct`를 낮춰 라벨 분포를 다시 만든다.

## 6. 선택 사항: 감성 LoRA 학습

LoRA는 가격 변화 라벨로 자동 학습되지 않는다. 별도의 뉴스 감성 라벨 CSV가 있을 때만 실행한다.

입력 파일 예:

```text
data/training/news_sentiment_labeled.csv
```

필수 컬럼은 `label`과 `text` 또는 `title`, `summary`, `content` 조합이다. `label`은 `POSITIVE`, `NEGATIVE`, `NEUTRAL` 또는 `호재`, `악재`, `중립`을 사용한다.

```powershell
python -m app.news_signal.training.train_sentiment_lora `
  --dataset-csv data/training/news_sentiment_labeled.csv `
  --output-dir models/news_sentiment_lora `
  --base-model klue/roberta-large `
  --epochs 3 `
  --batch-size 8 `
  --learning-rate 2e-4 `
  --lora-r 16 `
  --lora-alpha 32 `
  --target-modules query,value `
  --device cuda `
  --fp16
```

라벨 파일이 없으면 이 단계는 건너뛴다. 건너뛰어도 LightGBM·CatBoost 가격 방향성 모델은 학습할 수 있다.

## 7. LightGBM·CatBoost 앙상블 학습

최종 가격 방향성 분류 모델과 영향률 회귀 모델을 학습한다.

```powershell
python -m app.news_signal.training.train_models `
  --dataset-csv data/training/news_price_training.csv `
  --direction-output models/news_direction_lgbm.pkl `
  --impact-output models/news_impact_lgbm.pkl `
  --catboost-direction-output models/news_direction_catboost.pkl `
  --catboost-impact-output models/news_impact_catboost.pkl `
  --metrics-output models/news_price_training_metrics.json `
  --test-size 0.2 `
  --n-estimators 240 `
  --learning-rate 0.045 `
  --num-leaves 15 `
  --catboost-iterations 260 `
  --catboost-learning-rate 0.045 `
  --catboost-depth 6 `
  --device-type cpu
```

`--device-type gpu`는 LightGBM GPU 빌드가 가능한 환경에서만 성공한다. 일반 pip wheel에서는 실패할 수 있으므로 기본은 `cpu`로 둔다. 이 학습은 feature 수가 작아서 CPU 전체 코어만으로도 충분히 실험할 수 있다.

학습 결과 파일:

| 파일 | 역할 |
|---|---|
| `models/news_direction_lgbm.pkl` | LightGBM 방향성 분류 모델 |
| `models/news_impact_lgbm.pkl` | LightGBM 영향률 회귀 모델 |
| `models/news_direction_catboost.pkl` | CatBoost 방향성 분류 모델 |
| `models/news_impact_catboost.pkl` | CatBoost 영향률 회귀 모델 |
| `models/news_price_training_metrics.json` | 학습 성능과 feature 목록 |

## 8. 학습 결과 확인

metrics JSON을 확인한다.

```powershell
Get-Content models/news_price_training_metrics.json
```

서비스에서 모델 파일을 읽을 수 있게 같은 PowerShell 세션 또는 `.env`에 다음 경로를 둔다.

```powershell
$env:NEWS_DIRECTION_MODEL_PATH = "models/news_direction_lgbm.pkl"
$env:NEWS_IMPACT_MODEL_PATH = "models/news_impact_lgbm.pkl"
$env:NEWS_CATBOOST_DIRECTION_MODEL_PATH = "models/news_direction_catboost.pkl"
$env:NEWS_CATBOOST_IMPACT_MODEL_PATH = "models/news_impact_catboost.pkl"
$env:NEWS_ENSEMBLE_CATBOOST_WEIGHT = "0.50"
```

AI 서비스를 실행한다.

```powershell
uvicorn app.main:app --env-file .env --host 0.0.0.0 --port 8001
```

`.env`의 모델 경로를 쓰려면 `--env-file`이 필요하다. 같은 프로세스 환경 변수로 지정한 값은 그대로 사용할 수 있다.

다른 PowerShell에서 테스트 요청을 보낸다.

```powershell
curl.exe -X POST http://localhost:8001/news-price-signal `
  -H "Content-Type: application/json" `
  -d "{
    `"region`": {`"sido`": `"서울특별시`", `"sigungu`": `"강남구`", `"dong`": `"역삼동`"},
    `"analysisDate`": `"2026-06-18`",
    `"horizonDays`": 90,
    `"articles`": [
      {
        `"title`": `"강남권 교통 개발 기대감 확대`",
        `"summary`": `"교통 개선과 개발 호재로 인근 부동산 시장 관심이 커지고 있다.`",
        `"publishedAt`": `"2026-06-15`",
        `"source`": `"테스트`"
      }
    ]
  }"
```

응답의 `modelInfo.directionModel`, `modelInfo.impactModel`이 `lightgbm+catboost` 계열로 나오면 학습 산출물이 로딩된 것이다.

## 9. 주의 사항

- `data/`와 `models/*.pkl`, `models/*metrics*.json`, `models/*lora*/`는 git에 커밋하지 않는다.
- Google News RSS는 과거 전체 기사 보관소가 아니다. 제대로 된 장기 학습을 하려면 별도 뉴스 저장소나 상용 뉴스 API로 과거 뉴스를 확보해야 한다.
- 현재 DB 가격 기간이 `2025-02-01`부터 `2026-05-31`이면 `horizon-days 90` 기준으로 2026년 3월 이후 가격점은 미래 가격이 부족해 학습 row에서 빠질 수 있다.
- 최종 학습 전에 `data/training/news_price_training.csv`의 row 수와 라벨 분포를 반드시 확인한다.

## 변경 이력

| 날짜 | 변경 | 비고 |
|---|---|---|
| 2026-06-18 | 최초 작성 | 뉴스 가격 예측 모델 학습 runbook |
