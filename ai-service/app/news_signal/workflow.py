"""LangGraph 기반 뉴스 가격 방향성 신호 워크플로우."""

from __future__ import annotations

from datetime import date
from typing import Any, TypedDict

from ..config import settings
from .category import KeywordCategoryClassifier
from .embedding import build_embedding_feature_extractor
from .predictor import build_direction_predictor, build_market_feature_values
from .schemas import (
    ArticleSignal,
    ModelInfo,
    NewsArticlePayload,
    NewsPriceSignalRequest,
    NewsPriceSignalResponse,
)
from .scoring import aggregate_signal, article_impact, recency_weight
from .sentiment import build_sentiment_analyzer

try:
    from langgraph.graph import END, START, StateGraph
except Exception:  # noqa: BLE001 - langgraph 미설치 환경에서도 fallback 실행
    END = START = None
    StateGraph = None


class NewsPriceState(TypedDict, total=False):
    request: NewsPriceSignalRequest
    region: str
    analysis_date: date
    normalized_texts: list[str]
    semantic_features: list[float]
    market_features: list[float]
    embedding_backend: str
    embedding_model: str | None
    article_signals: list[ArticleSignal]
    signal_score: float
    aggregate_confidence: float
    direction: str
    up_probability: float
    down_probability: float
    neutral_probability: float
    expected_impact_pct: float
    explanation: str
    model_info: ModelInfo
    warnings: list[str]


class NewsPriceSignalWorkflow:
    """뉴스 목록을 받아 지역별 가격 방향성 신호를 산출한다."""

    def __init__(
        self,
        sentiment_analyzer: Any | None = None,
        predictor: Any | None = None,
        embedding_extractor: Any | None = None,
    ) -> None:
        self.sentiment_analyzer = sentiment_analyzer or build_sentiment_analyzer()
        self.embedding_extractor = embedding_extractor or build_embedding_feature_extractor()
        self.category_classifier = KeywordCategoryClassifier()
        self.predictor = predictor or build_direction_predictor()
        self._compiled = self._compile_graph()

    def analyze(self, request: NewsPriceSignalRequest) -> NewsPriceSignalResponse:
        limited_articles = request.articles[: settings.news_signal_max_articles]
        warnings: list[str] = []
        if len(request.articles) > len(limited_articles):
            warnings.append(f"뉴스는 최대 {settings.news_signal_max_articles}건까지만 분석했습니다.")
        state: NewsPriceState = {
            "request": request.model_copy(update={"articles": limited_articles}),
            "warnings": warnings,
        }
        result = self._invoke(state)
        return NewsPriceSignalResponse(
            region=result["region"],
            direction=result["direction"],  # type: ignore[arg-type]
            signalScore=result["signal_score"],
            upProbability=result["up_probability"],
            downProbability=result["down_probability"],
            neutralProbability=result["neutral_probability"],
            expectedImpactPct=result["expected_impact_pct"],
            confidence=result["aggregate_confidence"],
            explanation=result["explanation"],
            articleSignals=result["article_signals"],
            modelInfo=result["model_info"],
            warnings=result["warnings"],
        )

    def _compile_graph(self):
        if StateGraph is None:
            return None
        graph = StateGraph(NewsPriceState)
        graph.add_node("normalize_articles", self._normalize_articles)
        graph.add_node("extract_semantic_features", self._extract_semantic_features)
        graph.add_node("classify_sentiment", self._classify_sentiment)
        graph.add_node("classify_category", self._classify_category)
        graph.add_node("score_articles", self._score_articles)
        graph.add_node("aggregate_region_signal", self._aggregate_region_signal)
        graph.add_node("predict_direction", self._predict_direction)
        graph.add_node("build_explanation", self._build_explanation)
        graph.add_edge(START, "normalize_articles")
        graph.add_edge("normalize_articles", "extract_semantic_features")
        graph.add_edge("extract_semantic_features", "classify_sentiment")
        graph.add_edge("classify_sentiment", "classify_category")
        graph.add_edge("classify_category", "score_articles")
        graph.add_edge("score_articles", "aggregate_region_signal")
        graph.add_edge("aggregate_region_signal", "predict_direction")
        graph.add_edge("predict_direction", "build_explanation")
        graph.add_edge("build_explanation", END)
        return graph.compile()

    def _invoke(self, state: NewsPriceState) -> NewsPriceState:
        if self._compiled is not None:
            return self._compiled.invoke(state)
        for node in (
            self._normalize_articles,
            self._extract_semantic_features,
            self._classify_sentiment,
            self._classify_category,
            self._score_articles,
            self._aggregate_region_signal,
            self._predict_direction,
            self._build_explanation,
        ):
            state.update(node(state))
        return state

    def _normalize_articles(self, state: NewsPriceState) -> dict:
        request = state["request"]
        analysis_date = request.analysisDate or date.today()
        texts = [self._article_text(article) for article in request.articles]
        warnings = list(state.get("warnings", []))
        if not texts:
            warnings.append("분석할 뉴스가 없어 중립 신호를 반환했습니다.")
        return {
            "region": request.region.display_name(),
            "analysis_date": analysis_date,
            "normalized_texts": texts,
            "market_features": build_market_feature_values(request.marketMetrics),
            "warnings": warnings,
        }

    def _extract_semantic_features(self, state: NewsPriceState) -> dict:
        embedding = self.embedding_extractor.extract(state.get("normalized_texts", []))
        return {
            "semantic_features": embedding.features,
            "embedding_backend": embedding.backend,
            "embedding_model": embedding.model_name,
        }

    def _classify_sentiment(self, state: NewsPriceState) -> dict:
        signals: list[ArticleSignal] = []
        for article, text in zip(state["request"].articles, state.get("normalized_texts", [])):
            sentiment = self.sentiment_analyzer.classify(text)
            signals.append(
                ArticleSignal(
                    title=article.title,
                    source=article.source,
                    publishedAt=article.publishedAt,
                    url=str(article.url) if article.url else None,
                    sentiment=sentiment.sentiment,
                    sentimentConfidence=sentiment.confidence,
                    category="NEUTRAL",
                    categoryConfidence=0.55,
                    recencyWeight=recency_weight(article.publishedAt, state["analysis_date"]),
                    impactScore=0.0,
                    reason="",
                )
            )
        return {"article_signals": signals}

    def _classify_category(self, state: NewsPriceState) -> dict:
        updated: list[ArticleSignal] = []
        for signal, text in zip(state.get("article_signals", []), state.get("normalized_texts", [])):
            category = self.category_classifier.classify(text)
            updated.append(
                signal.model_copy(
                    update={
                        "category": category.category,
                        "categoryConfidence": category.confidence,
                    }
                )
            )
        return {"article_signals": updated}

    def _score_articles(self, state: NewsPriceState) -> dict:
        scored: list[ArticleSignal] = []
        for signal in state.get("article_signals", []):
            impact = article_impact(
                signal.sentiment,
                signal.category,
                signal.sentimentConfidence,
                signal.categoryConfidence,
                signal.recencyWeight,
            )
            scored.append(
                signal.model_copy(
                    update={
                        "impactScore": impact,
                        "reason": self._reason(signal.category, signal.sentiment, impact),
                    }
                )
            )
        return {"article_signals": scored}

    def _aggregate_region_signal(self, state: NewsPriceState) -> dict:
        signal_score, confidence = aggregate_signal(state.get("article_signals", []))
        return {"signal_score": signal_score, "aggregate_confidence": confidence}

    def _predict_direction(self, state: NewsPriceState) -> dict:
        prediction = self.predictor.predict(
            state.get("signal_score", 0.0),
            state.get("aggregate_confidence", 0.0),
            state.get("article_signals", []),
            state.get("semantic_features", []),
            state.get("market_features", []),
        )
        return {
            "direction": prediction.direction,
            "up_probability": prediction.up_probability,
            "down_probability": prediction.down_probability,
            "neutral_probability": prediction.neutral_probability,
            "expected_impact_pct": prediction.expected_impact_pct,
            "model_info": ModelInfo(
                workflow="langgraph" if StateGraph is not None else "sequential-fallback",
                sentimentBackend=getattr(self.sentiment_analyzer, "backend_name", "auto"),
                sentimentModel=getattr(self.sentiment_analyzer, "model_name", None),
                embeddingBackend=state.get("embedding_backend"),
                embeddingModel=state.get("embedding_model"),
                semanticFeatures=state.get("semantic_features", []),
                directionModel=prediction.model_name,
                impactModel=prediction.impact_model_name,
            ),
        }

    def _build_explanation(self, state: NewsPriceState) -> dict:
        direction_ko = {"UP": "상승", "DOWN": "하락", "NEUTRAL": "중립"}[state["direction"]]
        top = sorted(
            state.get("article_signals", []),
            key=lambda signal: abs(signal.impactScore),
            reverse=True,
        )[:3]
        if not top:
            explanation = f"{state['region']}의 분석 가능한 뉴스가 없어 가격 방향성은 중립으로 판단했습니다."
        else:
            factors = ", ".join(f"{signal.category} {signal.impactScore:+.1f}점" for signal in top)
            explanation = (
                f"{state['region']}의 뉴스 영향 점수는 {state['signal_score']:+.1f}점입니다. "
                f"{state['request'].horizonDays}일 기준 가격 방향성은 {direction_ko} 신호이며, "
                f"주요 근거는 {factors}입니다."
            )
        return {"explanation": explanation}

    def _article_text(self, article: NewsArticlePayload) -> str:
        return "\n".join(
            part.strip()
            for part in (article.title, article.summary or "", article.content or "")
            if part and part.strip()
        )

    def _reason(self, category: str, sentiment: str, impact: float) -> str:
        polarity = "호재" if impact > 0 else "악재" if impact < 0 else "중립"
        return f"{category} 카테고리의 {sentiment} 뉴스로 분류되어 {polarity} 점수에 반영되었습니다."
