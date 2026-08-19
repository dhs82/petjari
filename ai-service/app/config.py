"""ai-service 설정 — 환경변수로 외부화 (코드에 비밀/경로 하드코딩 금지)."""

import os
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent
MODELS_DIR = BASE_DIR / "models"


class Settings:
    # 가전/가구 옵션 인식 모델: best.pt 단일 모델이 6클래스를 모두 담당
    # (refrigerator·microwave·tv·bed·washing_machine·air_conditioner)
    appliance_model_path: str = os.getenv("YOLO_MODEL", str(MODELS_DIR / "best.pt"))

    # 신뢰도 임계값 — 이 값 이상만 옵션으로 인정
    conf_threshold: float = float(os.getenv("YOLO_CONF_THRESHOLD", "0.40"))

    # CORS 허용 오리진 (백엔드가 프록시하므로 기본은 비움; 직접 호출 허용 시 설정)
    cors_origins: list[str] = [
        o.strip() for o in os.getenv("AI_SERVICE_CORS_ORIGINS", "").split(",") if o.strip()
    ]

    # 뉴스 기반 가격 방향성 신호 분석. 기본은 모델 파일이 없어도 동작하는 auto/fallback 모드.
    news_sentiment_backend: str = os.getenv("NEWS_SENTIMENT_BACKEND", "auto").lower()
    news_sentiment_model: str = os.getenv(
        "NEWS_SENTIMENT_MODEL", "FISA-conclave/klue-roberta-news-sentiment"
    )
    news_sentiment_device: str = os.getenv("NEWS_SENTIMENT_DEVICE", "auto").lower()
    news_sentiment_max_length: int = int(os.getenv("NEWS_SENTIMENT_MAX_LENGTH", "512"))
    news_sentiment_lora_adapter_path: str = os.getenv(
        "NEWS_SENTIMENT_LORA_ADAPTER_PATH",
        str(MODELS_DIR / "news_sentiment_lora"),
    )
    news_sentiment_lora_base_model: str = os.getenv(
        "NEWS_SENTIMENT_LORA_BASE_MODEL",
        "klue/roberta-large",
    )
    news_embedding_backend: str = os.getenv("NEWS_EMBEDDING_BACKEND", "auto").lower()
    news_embedding_model: str = os.getenv("NEWS_EMBEDDING_MODEL", "nlpai-lab/KURE-v1")
    news_embedding_device: str = os.getenv("NEWS_EMBEDDING_DEVICE", "auto").lower()
    news_embedding_max_length: int = int(os.getenv("NEWS_EMBEDDING_MAX_LENGTH", "256"))
    news_rerank_backend: str = os.getenv("NEWS_RERANK_BACKEND", "auto").lower()
    news_rerank_model: str = os.getenv(
        "NEWS_RERANK_MODEL", "dragonkue/bge-reranker-v2-m3-ko"
    )
    news_rerank_device: str = os.getenv("NEWS_RERANK_DEVICE", "auto").lower()
    news_rerank_max_length: int = int(os.getenv("NEWS_RERANK_MAX_LENGTH", "512"))
    news_direction_model_path: str = os.getenv(
        "NEWS_DIRECTION_MODEL_PATH", str(MODELS_DIR / "news_direction_lgbm.pkl")
    )
    news_impact_model_path: str = os.getenv(
        "NEWS_IMPACT_MODEL_PATH", str(MODELS_DIR / "news_impact_lgbm.pkl")
    )
    news_catboost_direction_model_path: str = os.getenv(
        "NEWS_CATBOOST_DIRECTION_MODEL_PATH",
        str(MODELS_DIR / "news_direction_catboost.pkl"),
    )
    news_catboost_impact_model_path: str = os.getenv(
        "NEWS_CATBOOST_IMPACT_MODEL_PATH",
        str(MODELS_DIR / "news_impact_catboost.pkl"),
    )
    news_ensemble_catboost_weight: float = float(os.getenv("NEWS_ENSEMBLE_CATBOOST_WEIGHT", "0.50"))
    news_direction_min_probability: float = float(
        os.getenv("NEWS_DIRECTION_MIN_PROBABILITY", "0.65")
    )
    news_signal_max_articles: int = int(os.getenv("NEWS_SIGNAL_MAX_ARTICLES", "80"))

    # RSS 기반 뉴스 수집. {query} 자리에는 URL 인코딩된 검색어가 들어간다.
    news_crawl_provider: str = os.getenv("NEWS_CRAWL_PROVIDER", "google-news-rss")
    news_crawl_feed_url_template: str = os.getenv(
        "NEWS_CRAWL_FEED_URL_TEMPLATE",
        "https://news.google.com/rss/search?q={query}&hl=ko&gl=KR&ceid=KR:ko",
    )
    news_crawl_timeout_seconds: float = float(os.getenv("NEWS_CRAWL_TIMEOUT_SECONDS", "8"))
    news_crawl_user_agent: str = os.getenv(
        "NEWS_CRAWL_USER_AGENT",
        "PETJARI-ai-service/1.0 (+https://example.local/petjari)",
    )


settings = Settings()
