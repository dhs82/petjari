# Runtime model injection

This directory intentionally contains no weights. Copy or download approved artifacts at deploy time:

- `best.pt`: the existing six-class appliance/furniture detector used by `POST /detect`
- `news_direction_lgbm.pkl`, `news_impact_lgbm.pkl` and optional CatBoost/LoRA artifacts: trained news-signal outputs

Set `YOLO_MODEL` and the `NEWS_*_MODEL_PATH` variables when using other locations. Without appliance weights, the service still starts, `/health` reports `modelsLoaded: false`, and `/detect` returns 503. News scoring uses its documented rule fallback when trained artifacts are absent.

Use an access-controlled model registry or deployment secret/artifact store. Do not commit model binaries here.
