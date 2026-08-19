# AGENTS.md — ai-service 작업 지침

> PETJARI AI 서비스의 모델 학습 코드, 노트북, 모델 산출물 관리 규칙이다.

## 1. 적용 범위

이 파일은 `ai-service/` 전체에 적용된다. 특히 다음 파일을 함께 관리한다.

- 학습 코드: `app/news_signal/training/export_region_prices.py`
- 학습 코드: `app/news_signal/training/build_dataset.py`
- 학습 코드: `app/news_signal/training/train_models.py`
- 추론 feature schema: `app/news_signal/predictor.py`
- API schema: `app/news_signal/schemas.py`
- 재학습 노트북: `notebooks/news-price-model-training.ipynb`

## 2. 정본과 중복 금지

Python 학습 코드가 정본이다. 노트북은 학습 로직을 다시 구현하지 않고 정본 함수를 호출해야 한다.

- 가격 추출은 `export_region_prices(...)`를 호출한다.
- 학습 데이터셋 생성은 `write_training_dataset(...)`를 호출한다.
- 모델 학습은 `train_from_csv(...)`를 호출한다.
- 노트북 안에 라벨 계산, feature 계산, split, baseline 계산, 모델 학습 루프를 복붙하지 않는다.

## 3. 코드와 노트북 동기화 규칙

다음 값이나 동작을 바꾸면 학습 코드와 노트북을 함께 수정한다.

| 항목 | 코드 위치 | 노트북 위치 |
|---|---|---|
| DB 전체 가격 이력 | `DEFAULT_HISTORY_MONTHS` | `HISTORY_MONTHS` |
| 월 최소 거래 수 | `DEFAULT_MIN_DEALS_PER_MONTH` | `MIN_DEALS_PER_MONTH` |
| 샘플 최소 거래 수 | `min_deals_per_point` | `MIN_DEALS_PER_POINT` |
| 라벨 임계값 | `label_threshold_pct` | `LABEL_THRESHOLD_PCT` |
| 가격 smoothing window | `price_smoothing_window` | `PRICE_SMOOTHING_WINDOW` |
| 최소 히스토리 개수 | `min_history_points` | `MIN_HISTORY_POINTS` |
| 이상치 제거 임계값 | `max_abs_impact_pct` | `MAX_ABS_IMPACT_PCT` |
| 시간순/랜덤 검증 split | `split_strategy` | `split_strategy=\"time\"` 호출부 |
| 낮은 확신 보류 기준 | `min_direction_probability` / `NEWS_DIRECTION_MIN_PROBABILITY` | `MIN_DIRECTION_PROBABILITY` |

노트북 값만 바꾸는 실험용 변경이면 변수명을 `EXPERIMENT_*`로 두고, 정본 기본값 변경이 아님을 셀 주석에 적는다. 정본 기본값 변경이라면 반드시 Python 코드 기본값도 같이 바꾼다.

## 4. Feature Schema 변경 규칙

`MARKET_FEATURE_NAMES`, `FEATURE_NAMES`, `MarketMetricsPayload`를 바꾸면 다음을 함께 확인한다.

- `build_feature_vector(...)`와 `build_market_feature_values(...)` 순서가 일치한다.
- `build_dataset.py`가 새 feature 값을 채운다.
- `train_models.py`가 새 feature를 읽는다.
- `notebooks/news-price-model-training.ipynb`의 feature zero check 목록을 갱신한다.
- 기존 모델 파일은 feature 수가 달라질 수 있으므로 재학습 필요성을 최종 보고에 적는다.

## 5. 변경 후 검증

학습 코드나 노트북을 수정하면 다음을 실행한다.

```powershell
python -m json.tool ai-service/notebooks/news-price-model-training.ipynb > $null
$env:PYTHONPATH='ai-service'; python -m compileall -q ai-service/app
$env:PYTHONPATH='ai-service'; python -m unittest discover -s ai-service/tests
git diff --check
```

`pytest`가 설치되어 있지 않을 수 있으므로 기본 검증은 `unittest`를 사용한다.

## 6. 재학습 산출물

`models/`와 `data/`는 git에 커밋하지 않는다. 학습 산출물은 로컬 개발 또는 별도 모델 저장소/배포 주입 대상으로 본다.

커밋 전에는 다음 명령으로 모델 산출물이 추적되지 않는지 확인한다.

```powershell
git status --ignored --short ai-service/models ai-service/data
git ls-files ai-service/models ai-service/data
```

`git ls-files`에 모델이나 데이터 파일이 나오면 의도된 예외인지 사용자에게 확인한다.

## 7. 보고 원칙

최종 보고에는 다음을 짧게 포함한다.

- 학습 코드와 노트북이 같은 함수 경로를 쓰는지 여부
- 바뀐 기본 학습 파라미터
- 실행한 검증 명령
- 재학습이 필요한지 여부
