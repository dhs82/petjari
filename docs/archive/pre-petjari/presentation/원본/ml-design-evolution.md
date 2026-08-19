> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# ML 설계 발전 과정 발표 요약

> 마루가 단순 규칙 기반 분석에서 이미지 인식, 뉴스 감성, 가격 방향성 모델을 분리한 ML 파이프라인으로 발전한 과정을 발표용으로 정리한다.

## 1. 한 줄 결론

마루의 ML 설계는 **한 번에 모든 것을 예측하는 단일 모델**이 아니라, **이미지 옵션 탐지, 뉴스 감성 분류, 가격 방향성 예측, 왜곡 탐지, fallback**을 나눈 파이프라인으로 발전했다.

즉, "AI를 붙였다"가 아니라 **어떤 입력은 CV 모델로 처리하고, 어떤 입력은 NLP와 가격 시계열 feature로 처리하며, 모델이 없거나 확신이 낮을 때는 서비스가 멈추지 않게 설계했다**는 점이 핵심이다.

## 2. 핵심 숫자

기준: 2026-06-23 로컬 `ai-service` 소스, 모델 metric JSON, 로컬 AI 서버 반복 호출.

| 지표                         | 값             |
| ---------------------------- | -------------- |
| FastAPI endpoint             | 7개            |
| ML/AI 기능 축                | 3개            |
| Python 파일                  | 37개           |
| 테스트 파일                  | 5개            |
| 재학습 노트북                | 1개            |
| 뉴스 가격 학습 raw 데이터    | 1,030건        |
| 뉴스 가격 최종 학습 데이터   | 270건          |
| 가격 모델 feature            | 31개           |
| 뉴스 crawl CSV               | 488개 파일     |
| 뉴스 crawl row               | 19,218건       |
| 현재 확인한 모델 산출물      | 9개            |
| 모델 산출물 총 크기          | 약 133.92 MB   |
| `/news-price-signal` 평균 응답 | 311.53ms       |
| `/news-price-signal` P95      | 345.18ms       |

주요 모델 산출물:

| 모델 파일                                      | 크기      | 역할                         |
| ---------------------------------------------- | --------: | ---------------------------- |
| `models/best.pt`                               | 49.61 MB  | 6클래스 가전·가구 옵션 탐지  |
| `distortion_detector/checkpoints/distortion.pt` | 16.83 MB  | 매물 사진 비율 왜곡 탐지     |
| `models/news_sentiment_lora/adapter_model.safetensors` | 10.03 MB | 뉴스 감성 LoRA adapter       |
| `models/news_direction_lgbm.pkl`               | 0.73 MB   | 가격 방향성 LightGBM 분류    |
| `models/news_impact_lgbm.pkl`                  | 0.20 MB   | 가격 영향률 LightGBM 회귀    |
| `models/news_direction_catboost.pkl`           | 0.54 MB   | 가격 방향성 CatBoost 분류    |
| `models/news_impact_catboost.pkl`              | 0.28 MB   | 가격 영향률 CatBoost 회귀    |
| `models/yolov8m.pt`                            | 49.72 MB  | 초기 COCO 사전학습/legacy 후보 |
| `models/custom.pt`                             | 5.98 MB   | 초기 커스텀/legacy 후보       |

현재 `app/detector.py`의 serving 경로는 `best.pt` 단일 6클래스 모델을 사용한다. `yolov8m.pt`, `custom.pt`는 파일로는 남아 있지만 발표에서는 "초기 분리 모델 후보에서 단일 모델로 정리했다"는 맥락으로만 쓰면 된다.

뉴스 감성 LoRA의 라벨 분포, 학습 설정, epoch별 정답률은 [`lora-design-evolution.md`](lora-design-evolution.md)를 정본으로 둔다.

가격 방향성 라벨 분포:

| 라벨      | 건수 | 비율  |
| --------- | ---: | ----: |
| `NEUTRAL` | 144 | 53.3% |
| `UP`      |  65 | 24.1% |
| `DOWN`    |  61 | 22.6% |

## 3. 발전 흐름

```mermaid
flowchart LR
    A["룰 기반 판단 - 키워드와 점수"] --> B["YOLO 옵션 탐지 - 매물 사진 자동 체크"]
    B --> C["단일 6클래스 모델 - best.pt로 통합"]
    C --> D["뉴스 RSS 수집 - 지역·키워드 기반"]
    D --> E["감성 LoRA - 뉴스 호재·악재 분류"]
    E --> F["31개 feature - 뉴스+시장지표 결합"]
    F --> G["LightGBM/CatBoost - 방향성·영향률 예측"]
    G --> H["ensemble + abstention - 낮은 확신은 중립 처리"]
    H --> I["왜곡 탐지 - 사진 신뢰도 보조"]
```

단계별로 보면 "모델을 하나 붙였다"가 아니라, 입력 데이터 성격에 맞춰 **CV, NLP, tabular ML, 운영 fallback**을 분리해 온 흐름이다.

| 단계               | 불편했던 지점                         | 설계 변화                                  | 발표용 지표                         |
| ------------------ | ------------------------------------- | ------------------------------------------ | ----------------------------------- |
| 1. 룰 기반 분석    | 키워드 점수만으로 설명력이 약함        | 감성·카테고리·시장 feature로 분리          | 가격 feature 31개                   |
| 2. 옵션 수동 입력  | 매물 등록자가 가전·가구 옵션을 직접 체크 | YOLO 이미지 옵션 탐지 도입                 | 6개 옵션 코드 자동 탐지             |
| 3. 모델 분산       | COCO/커스텀 모델 경계가 운영상 복잡    | 현재 detector는 `best.pt` 단일 6클래스 사용 | serving 모델 49.61 MB               |
| 4. 뉴스 감성       | 호재·악재를 단어 규칙만으로 판단       | LoRA adapter 기반 감성 분류                | 상세: [`lora-design-evolution.md`](lora-design-evolution.md) |
| 5. 가격 방향성     | 뉴스 점수와 실제 가격 변화 연결이 약함 | LightGBM/CatBoost 지도학습                 | baseline 53.7% → 55.56%             |
| 6. 영향률 회귀     | 상승/하락만으로 크기를 설명하기 어려움 | 영향률 회귀 모델 추가                      | ensemble MAE 6.9717%                |
| 7. 낮은 확신 처리  | 애매한 예측도 상승/하락으로 말할 위험  | `minDirectionProbability=0.65` 보류         | directional coverage 8%             |
| 8. 사진 신뢰도     | 매물 사진이 늘어난 경우 오탐 위험      | CNN+forensic 왜곡 탐지                     | target FPR 8% 기준 meta threshold   |

### 3-1. git 이력으로 본 ML 발전

`ai-service` 기준으로 보면 ML 기능은 2026-06-15부터 2026-06-22까지 5개 핵심 커밋을 거치며 커졌다.

| 날짜 | commit | 무엇이 들어왔나 | 정답률·성능 관점 변화 | 확인 가능한 수치 |
| ---- | ------ | --------------- | --------------------- | ---------------- |
| 2026-06-15 | `525e289` | 매물 옵션 인식 AI 서비스 최초 추가 | 이미지 업로드 → 옵션 코드 추출 구조가 생겼지만, 이 시점에는 모델 정답률 기록이 없음 | 9 files, +357 lines |
| 2026-06-18 | `f9e7c24` | 뉴스 가격 신호 workflow 추가 | 이미지 AI에서 뉴스 NLP와 가격 예측 파이프라인으로 확장. RSS 수집, 감성, 카테고리, scoring, predictor, 학습 코드가 한 번에 들어옴 | 30 files, +10,232 lines, test 4개 |
| 2026-06-20 | `ee8109f` | 뉴스 가격 학습 pipeline 개선 | 노트북 중심 실험을 재현 가능한 Python 학습 코드로 정리. feature schema, predictor, notebook parity test가 생김 | 12 files 변경, +1,321/-5,031 lines, test 5개 |
| 2026-06-21 | `be14d83` | 학습 데이터, 모델 산출물, metric JSON 추적 | 처음으로 발표에 쓸 수 있는 정량 지표가 저장됨. 이후 정답률·loss·MAE는 이 metric JSON을 기준으로 말할 수 있음 | 방향성 55.56%, 영향률 MAE 6.9717% |
| 2026-06-22 | `462e51a` | `best.pt` 단일 모델 교체와 사진 왜곡 탐지 통합 | 옵션 탐지는 단일 6클래스 모델로 정리되고, 사진 신뢰도 검증 단계가 추가됨 | 17 files, +893 lines, target FPR 8% |

주의할 점은 `be14d83` 이전 커밋에는 정답률 JSON이 남아 있지 않다는 점이다. 그래서 "커밋마다 accuracy가 계속 올랐다"라고 말하면 근거가 약하다. 정확한 발표 표현은 **초기에는 기능 구조를 만들었고, 2026-06-21부터 metric JSON을 추적하면서 정량 성능을 관리하기 시작했다**가 맞다.

## 4. 무엇이 불편해서 무엇을 썼나

여기서 ML 성능은 정확도만 뜻하지 않는다. **입력 자동화, feature 분리, 낮은 확신 보류, 모델 파일 누락 시 fallback, 추론 응답시간**까지 포함한다.

### 4-1. 옵션 수동 입력이 불편해서 YOLO 옵션 탐지를 썼다

매물 등록 화면에서 냉장고, 세탁기, 에어컨 같은 옵션을 모두 사용자가 직접 체크하면 누락이 생기기 쉽다. 사진에는 이미 옵션 정보가 들어 있으므로, 이미지에서 후보 옵션을 자동 감지하는 흐름이 필요했다.

그래서 `ai-service`에 `/detect` API를 두고, 업로드한 사진 1장 이상을 YOLO 모델로 분석하게 했다. 현재 detector는 `best.pt` 단일 모델이 6개 클래스를 담당한다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 옵션 입력 | 사용자가 직접 체크 | 사진에서 6개 옵션 자동 후보 생성 | 등록 화면 입력 누락 감소 |
| 모델 구조 | COCO/커스텀 모델 분리 가능성 | `best.pt` 단일 6클래스 detector | 모델 로딩·결과 병합 단순화 |
| 응답 방식 | 이미지별 수동 판단 | 여러 이미지의 옵션별 최고 신뢰도 병합 | 사진 여러 장 처리 기준 통일 |
| 서비스 연결 | 프론트 직접 AI 호출 위험 | Spring Boot 내부 호출 권장 | 브라우저 노출 범위 축소 |

이 설계의 발표 포인트는 "이미지 모델을 붙였다"가 아니라 **매물 등록 단계에서 사용자가 반복 체크하던 작업을 모델 후보 추천으로 줄였다**는 점이다.

### 4-2. 뉴스 호재·악재 판단이 약해서 감성 LoRA를 썼다

부동산 뉴스 감성 분류는 별도 주제로 분리했다. 라벨 분포, LoRA 설정, 1 epoch와 2 epoch의 정답률 변화는 [`lora-design-evolution.md`](lora-design-evolution.md)를 정본으로 둔다.

이 ML 전체 문서에서는 LoRA를 가격 예측 파이프라인 앞단의 **뉴스 문맥 분류 단계**로만 다룬다. LoRA 결과는 이후 가격 모델에서 감성 count와 평균 impact feature로 사용된다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 감성 판단 | 키워드 룰 기반 fallback | LoRA 기반 뉴스 감성 분류 | 뉴스 문맥을 수치화 |
| 가격 모델 연결 | 뉴스 점수 단순 사용 | 감성 count와 평균 impact feature로 전달 | 가격 feature 입력 안정화 |
| 운영 실패 | 모델 실패 시 API 실패 위험 | LoRA 실패 시 rule fallback | 뉴스 분석 응답 유지 |

이 단계에서 ML 설계는 "키워드가 들어 있으면 호재"에서 **뉴스 문장을 감성 feature로 바꿔 가격 모델에 넘기는 구조**로 바뀌었다.

### 4-3. 뉴스만으로 가격을 말하기 어려워서 31개 feature를 썼다

뉴스 감성만으로 가격 방향을 예측하면 시장 상태가 빠진다. 같은 호재 뉴스라도 거래량, 최근 가격 모멘텀, 전세가율, 공급 지표가 다르면 해석이 달라진다.

그래서 가격 모델은 뉴스 점수만 쓰지 않고, 기사 집계 feature, 카테고리 count, semantic feature, 시장 feature를 합쳐 31개 feature를 만든다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 뉴스 정보 | 단일 점수 | 감성 count, 카테고리 count, 평균 impact | 뉴스 신호 분해 가능 |
| 의미 정보 | 키워드 매칭 | 7개 semantic anchor score | 교통·개발·규제·위험 의미 반영 |
| 시장 정보 | 뉴스만 사용 | 10개 market feature | 가격·거래량 맥락 보강 |
| feature 수 | 적은 룰 변수 | 31개 feature schema | 학습 코드와 추론 schema 동기화 |

이 구조 덕분에 발표에서는 "뉴스를 바로 가격으로 바꾼다"가 아니라 **뉴스 신호와 시장 지표를 feature로 만든 뒤 방향성과 영향률을 예측한다**고 설명할 수 있다.

### 4-4. 단일 모델만 쓰기 불안해서 LightGBM과 CatBoost를 같이 썼다

작은 학습 데이터에서는 한 모델의 우연한 편향이 결과에 크게 영향을 줄 수 있다. 그래서 가격 방향성은 LightGBM과 CatBoost를 각각 학습하고, 둘 다 있으면 ensemble로 섞는다.

저장된 metric 기준으로 방향성 accuracy는 단일 모델과 ensemble 모두 55.56%다. 하지만 영향률 회귀 MAE는 LightGBM 7.1554%, CatBoost 7.1533%, ensemble 6.9717%로 낮아졌다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 방향성 예측 | 다수 클래스 baseline 53.7% | LightGBM/CatBoost/ensemble 55.56% | +1.86%p |
| 가격 momentum baseline | 48.15% | ensemble 55.56% | +7.41%p |
| 영향률 MAE | LightGBM 7.1554% | ensemble 6.9717% | 약 2.6% 감소 |
| 모델 누락 | 모델 없으면 실패 위험 | 모델 없으면 rule fallback | 서비스 중단 위험 감소 |

이 결과는 큰 정확도 향상으로 과장하면 안 된다. 발표에서는 **가격 방향성 모델은 아직 데이터가 작아 개선폭이 제한적이고, ensemble은 방향성보다 영향률 MAE를 낮추는 쪽에서 효과가 있었다**고 말하는 것이 정확하다.

### 4-5. 낮은 확신 예측이 위험해서 abstention을 썼다

부동산 가격 방향성은 틀리면 서비스 신뢰도에 직접 영향을 준다. 낮은 확률의 상승·하락을 억지로 말하는 것보다 중립으로 보류하는 편이 낫다.

그래서 `NEWS_DIRECTION_MIN_PROBABILITY=0.65` 기준을 두고, 상승·하락 확률이 낮으면 `NEUTRAL`로 돌리는 abstention을 넣었다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 낮은 확신 | 그래도 UP/DOWN 출력 | 0.65 미만은 `NEUTRAL` | 과한 방향성 주장 감소 |
| raw accuracy | 55.56% | serving accuracy 53.7% | 정확도보다 보수성 선택 |
| 방향성 coverage | 전체 행 방향성 출력 | directional coverage 8% | 불확실한 방향성 출력 축소 |
| 발표 해석 | 모델 성능 과장 위험 | 낮은 확신을 보류하는 운영 정책 | 신뢰도 관리 근거 확보 |

이 값은 성능 자랑용 지표가 아니다. 오히려 현재 가격 방향성 데이터가 작아서 **확신 있게 방향을 말하는 coverage가 8%에 그친다**는 개선 필요 지표다.

### 4-6. 모델 장애가 서비스 장애가 되지 않게 fallback을 썼다

AI 서비스는 모델 파일, GPU, Hugging Face 다운로드, feature schema 불일치 같은 이유로 실패할 수 있다. 이때 API가 죽으면 매물 등록이나 가격 분석 화면이 같이 불안정해진다.

그래서 감성 분석, 임베딩, 방향성 모델 모두 fallback을 둔다. Hugging Face가 실패하면 rule sentiment로, 임베딩이 실패하면 zero semantic feature로, LightGBM/CatBoost가 없거나 feature 수가 맞지 않으면 rule predictor로 내려간다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 감성 모델 실패 | 추론 실패 | rule sentiment fallback | 뉴스 분석 API 지속 응답 |
| 임베딩 모델 실패 | feature 생성 실패 | zero semantic feature | 31개 feature schema 유지 |
| 가격 모델 누락 | 예측 불가 | rule direction predictor | 모델 파일 없는 환경 대응 |
| feature 불일치 | 런타임 에러 | feature 수 검증 후 모델 무시 | 재학습 누락 장애 감소 |

이 구조는 정확도 개선보다 운영 안정성 개선이다. 발표에서는 "AI 모델이 없어도 API가 503으로 끝나지 않도록 fallback 경로를 넣었다"라고 말하면 된다.

### 4-7. 사진 신뢰도 문제가 있어서 왜곡 탐지를 분리했다

부동산 사진은 가로로 늘리거나 비율이 깨지면 공간이 더 넓어 보일 수 있다. 옵션 탐지와 별개로 사진 자체의 신뢰도를 확인하는 보조 모델이 필요했다.

그래서 `/distortion/detect`를 별도 router로 분리하고, CNN 확률과 forensic 신호를 meta-classifier로 결합했다. `meta.json`에는 목표 FPR 8%와 threshold 0.9723이 저장되어 있다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 사진 검증 | 사람이 직접 의심 | CNN + forensic 결합 | 왜곡 의심 자동 표시 가능 |
| 단순 OR 문제 | 정상 사진 오탐 위험 | 목표 FPR 기반 meta threshold | 오탐 관리 기준 확보 |
| 옵션 탐지와 결합 | 한 모델에 섞일 수 있음 | `/distortion/*` 별도 API | 옵션 인식과 사진 신뢰도 분리 |
| 준비 상태 확인 | 알기 어려움 | `/distortion/health` | 체크포인트 존재 여부 확인 |

이 단계는 ML을 "예측"에만 쓰지 않고, **사용자가 보는 매물 정보의 신뢰도를 보조하는 품질 검사**로 확장한 것이다.

## 5. 가장 중요한 설계 결정 3개

### 5-1. 단일 모델보다 파이프라인을 선택

마루의 ML 입력은 이미지, 뉴스 텍스트, 지역 가격 시계열, 시장 지표로 나뉜다. 그래서 하나의 큰 모델이 아니라 YOLO, 감성 LoRA, semantic feature, LightGBM/CatBoost, rule fallback을 단계별로 연결했다. 감성 LoRA의 상세 학습 지표는 [`lora-design-evolution.md`](lora-design-evolution.md)에 분리했다.

이 결정으로 각 단계의 실패 위치와 개선 지표를 따로 말할 수 있다.

### 5-2. 학습 코드와 노트북의 정본 분리

`ai-service/AGENTS.md` 기준으로 학습 로직의 정본은 Python 코드다. 노트북은 `export_region_prices`, `write_training_dataset`, `train_from_csv`를 호출해야 하며, 학습 로직을 복붙하지 않는다.

이 결정으로 발표에서 "노트북으로 실험했지만 운영 재학습 경로는 Python 함수로 관리한다"라고 말할 수 있다.

### 5-3. 낮은 확신과 모델 실패를 운영 정책으로 처리

가격 방향성은 확신이 낮으면 `NEUTRAL`로 보류하고, 모델 파일이 없거나 schema가 맞지 않으면 rule fallback으로 내려간다.

이 결정은 정확도를 과장하지 않기 위한 장치다. 마루의 ML은 "항상 답을 내는 모델"이 아니라 **모르는 경우를 중립·fallback으로 처리하는 모델**이다.

## 6. 실무형 성능 효과

실측 기준:

- 측정 대상: 로컬 `ai-service`, 실행 중인 AI 서버 `http://localhost:8001`
- 측정 방식: 저장된 metric JSON 확인, 모델 파일 크기 확인, PowerShell `Invoke-WebRequest` 반복 호출
- 반복 기준: `/health`, `/options`는 30회, `/news-price-signal`은 워밍업 후 20회
- 제외 항목: 외부 RSS 네트워크, 콜드 스타트 모델 로딩 시간, 운영 서버 TPS, GPU/CPU 환경 차이

git 이력 기준 가격 모델 개선 요약:

| 비교 | 이전 상태 | 이후 상태 | 직접 개선값 | 근거 |
| ---- | --------- | --------- | ----------- | ---- |
| 가격 방향성 | majority baseline 53.7% | ensemble 55.56% | +1.86%p | `news_price_training_metrics.json` |
| 가격 방향성 | price momentum baseline 48.15% | ensemble 55.56% | +7.41%p | `news_price_training_metrics.json` |
| 가격 영향률 회귀 | LightGBM MAE 7.1554% | ensemble MAE 6.9717% | 약 2.6% 감소 | `news_price_training_metrics.json` |
| 운영 출력 정책 | raw direction accuracy 55.56% | serving accuracy 53.7%, coverage 8% | 정답률 향상이 아니라 낮은 확신 보류 | `minDirectionProbability=0.65` |

감성 LoRA의 정답률 개선은 [`lora-design-evolution.md`](lora-design-evolution.md)에서 별도로 다룬다. 이 표의 마지막 abstention 항목은 성능 향상이 아니라, 확신 낮은 상승·하락 예측을 중립으로 돌려 서비스 리스크를 낮춘 운영 정책이다.

가격 모델 metric 요약:

| 개선 항목 | 기준 방식 | 개선 방식 | 결과 |
| --------- | --------- | --------- | ---- |
| 방향성 분류 | majority baseline 53.7% | LightGBM/CatBoost/ensemble 55.56% | +1.86%p |
| 방향성 분류 | price momentum baseline 48.15% | ensemble 55.56% | +7.41%p |
| 영향률 회귀 | LightGBM MAE 7.1554% | ensemble MAE 6.9717% | 약 2.6% 감소 |

추론 속도 실측:

| API                         | 반복 | 응답 크기 | 평균     | P50      | P95      | 발표 해석 |
| --------------------------- | ---: | --------: | -------: | -------: | -------: | --------- |
| `/health`                   | 30회 | 107 B     | 1.16ms   | 0.79ms   | 3.40ms   | 모델 로드 상태 확인은 1ms 안팎 |
| `/options`                  | 30회 | 182 B     | 0.73ms   | 0.71ms   | 0.90ms   | 옵션 코드 동기화 API는 거의 즉시 응답 |
| `/news-price-signal`        | 20회 | 2.5 KB    | 311.53ms | 305.81ms | 345.18ms | 3개 기사 기준 뉴스 가격 신호 추론 |

최적화별 개선 결과:

| 최적화 이름 | 적용한 방식 | 최적화 전 | 최적화 후 | 개선 결과 | 왜 효과가 있었는가 |
| ----------- | ----------- | --------- | --------- | --------- | ------------------ |
| ensemble 최적화 | LightGBM과 CatBoost 평균 | LightGBM MAE 7.1554% | ensemble MAE 6.9717% | 영향률 MAE 약 2.6% 감소 | 두 모델의 회귀 예측을 평균해 편차를 줄였다 |
| abstention 최적화 | 낮은 확신은 중립 처리 | 모든 행 방향성 출력 | coverage 8%만 방향성 출력 | 과한 상승/하락 주장 감소 | 0.65 미만 방향성 확률을 중립으로 보류했다 |
| 모델 로드 최적화 | startup 시 1회 로드 후 재사용 | 요청마다 모델 로드 위험 | `/news-price-signal` 평균 311.53ms | 추론 요청에서 반복 로딩 제거 | FastAPI 전역 객체로 모델과 workflow를 재사용한다 |

주의할 점:

| 항목 | 현재 결과 | 해석 |
| ---- | --------- | ---- |
| 가격 방향성 accuracy | 55.56% | 데이터 270건 기준이라 큰 성능 향상으로 과장하면 안 됨 |
| serving accuracy | 53.7% | abstention 때문에 방향성 출력이 줄어든 운영 정책 결과 |
| directional coverage | 8% | 확신 있는 UP/DOWN이 적어 추가 데이터가 필요함 |
| `/news-price-signal` 속도 | 평균 311.53ms | 로컬 warm 상태 실측이며, 콜드 스타트와 외부 RSS 수집은 제외 |

발표 포인트:

> "마루의 ML 설계에서 가장 큰 개선은 모델 하나의 정확도보다 파이프라인 분리입니다. 감성 LoRA는 별도 문서로 분리하고, 이 문서에서는 가격 모델이 뉴스와 시장 지표를 31개 feature로 만들어 LightGBM/CatBoost ensemble에 넣는 흐름을 설명합니다. 방향성 accuracy는 아직 55.56% 수준이라 과장하지 않고, 낮은 확신은 중립으로 보류하게 설계했습니다."

## 7. 실측 데이터 출처와 실행 과정

### 7-1. 공통 출처

| 항목 | 내용 |
| ---- | ---- |
| 측정일 | 2026-06-23 |
| 측정 대상 | `ai-service/` 소스, `ai-service/models/`, `ai-service/data/`, 로컬 AI 서버 `http://localhost:8001` |
| 측정 도구 | PowerShell, Python JSON 파싱, `Invoke-WebRequest` 반복 호출 |
| 기준 파일 | `models/news_price_training_metrics.json`, `distortion_detector/checkpoints/meta.json` |
| 반복 기준 | AI 서버 warm 상태에서 `/news-price-signal` 20회 순차 요청 |
| 제외 항목 | 외부 RSS 수집 시간, 모델 cold start, 운영 서버 부하테스트, 실제 사용자 데이터 |
| git 이력 기준 | `git log`, `git show --shortstat`, `git show --name-only`, `git cat-file -e` |

### 7-2. 실측 항목 이름

| 이름 | 확인한 것 | 출처 |
| ---- | --------- | ---- |
| `ml_asset_snapshot` | 모델 파일 수와 크기 | `ai-service/models/`, `distortion_detector/checkpoints/` |
| `news_price_training_snapshot` | 가격 방향성 row 수, label 분포, model metric | `news_price_training_metrics.json` |
| `feature_schema_snapshot` | 가격 모델 feature 수와 구성 | `app/news_signal/predictor.py` |
| `ai_endpoint_snapshot` | FastAPI endpoint 수 | `app/main.py`, `distortion_detector/router.py` |
| `news_signal_latency_snapshot` | `/news-price-signal` 평균/P50/P95 | 로컬 AI 서버 반복 HTTP 요청 |
| `distortion_meta_snapshot` | 왜곡 탐지 target FPR와 threshold | `distortion_detector/checkpoints/meta.json` |
| `ml_git_history_snapshot` | ML 기능이 어떤 커밋에서 추가·개선됐는지 | `git log -- ai-service`, `git show --shortstat` |

### 7-3. 실행 과정 요약

1. `ai-service/README.md`, `app/main.py`, `app/config.py`에서 AI 서비스 역할과 endpoint를 확인했다.
2. `models/news_price_training_metrics.json`에서 가격 방향성 학습 row 수, label 분포, baseline, LightGBM, CatBoost, ensemble metric을 읽었다.
3. `app/news_signal/predictor.py`에서 31개 feature schema와 ensemble/fallback/abstention 정책을 확인했다.
4. `distortion_detector/checkpoints/meta.json`에서 왜곡 탐지 meta-classifier threshold와 target FPR을 확인했다.
5. `ai-service/data/`와 `models/`의 파일 row 수와 크기를 집계했다.
6. 로컬 AI 서버 `/health`로 모델 로드 상태를 확인했다.
7. `/news-price-signal`에 3개 기사 payload를 보내 20회 반복 호출하고 평균/P50/P95를 집계했다.
8. `git log --oneline --date=short -- ai-service`로 ML 관련 커밋 5개를 추렸다.
9. `git show --shortstat <commit> -- ai-service`로 커밋별 변경 파일 수와 추가·삭제 라인을 확인했다.
10. `git show --name-only <commit> -- ai-service`로 각 커밋에서 이미지 탐지, 뉴스 workflow, 학습 pipeline, metric JSON, 왜곡 탐지가 언제 들어왔는지 확인했다.
11. LoRA 세부 정답률 수치는 [`lora-design-evolution.md`](lora-design-evolution.md)로 분리했다.

`python -m unittest discover -s ai-service/tests`도 시도했지만, 현재 기본 Python 환경에는 `fastapi`, `pydantic`이 없어 import 단계에서 실패했다. 실행 중인 AI 서버는 별도 환경에서 정상 동작 중이므로, 발표 성능 수치는 HTTP 실측과 저장된 metric JSON만 근거로 사용한다.

## 8. 발표 멘트

> "마루의 ML 설계는 모델 하나로 모든 것을 맞히는 구조가 아닙니다. git 이력 기준으로 6월 15일에는 이미지 옵션 탐지 AI 서비스가 먼저 들어왔고, 6월 18일에는 뉴스 가격 신호 workflow, 6월 20일에는 재현 가능한 학습 pipeline, 6월 21일에는 metric JSON과 모델 산출물 추적, 6월 22일에는 단일 `best.pt`와 사진 왜곡 탐지가 들어왔습니다. LoRA 감성 모델은 별도 문서로 분리했고, 이 문서에서는 가격 방향성이 majority baseline 53.7%에서 ensemble 55.56%로 +1.86%p 오른 흐름을 중심으로 설명합니다. 다만 가격 방향성 데이터는 270건이라 과장하지 않고, 확신이 낮으면 상승·하락을 말하지 않고 중립으로 보류하도록 설계했습니다."
