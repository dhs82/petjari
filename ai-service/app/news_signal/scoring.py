"""뉴스 영향 점수 산식."""

from __future__ import annotations

import math
from datetime import date

from .schemas import ArticleSignal, NewsCategory, SentimentLabel

CATEGORY_WEIGHT: dict[NewsCategory, float] = {
    "TRANSPORT": 1.3,
    "DEVELOPMENT": 1.2,
    "REGULATION": 1.1,
    "RISK": 1.2,
    "SUPPLY": 1.0,
    "MARKET": 0.8,
    "NEUTRAL": 0.2,
}

SENTIMENT_BASE: dict[SentimentLabel, float] = {
    "POSITIVE": 60.0,
    "NEUTRAL": 0.0,
    "NEGATIVE": -60.0,
}

NEGATIVE_CATEGORIES: set[NewsCategory] = {"REGULATION", "RISK"}


def clamp(value: float, low: float, high: float) -> float:
    return max(low, min(high, value))


def recency_weight(published_at: date | None, analysis_date: date) -> float:
    if published_at is None:
        return 0.75
    age_days = max(0, (analysis_date - published_at).days)
    if age_days <= 7:
        return 1.0
    if age_days <= 30:
        return 0.85
    if age_days <= 90:
        return 0.65
    if age_days <= 180:
        return 0.45
    return 0.25


def article_impact(
    sentiment: SentimentLabel,
    category: NewsCategory,
    sentiment_confidence: float,
    category_confidence: float,
    recency: float,
) -> float:
    base = SENTIMENT_BASE[sentiment]
    if sentiment == "POSITIVE" and category in NEGATIVE_CATEGORIES:
        base *= -0.6
    weight = CATEGORY_WEIGHT[category]
    confidence = clamp((sentiment_confidence * 0.7) + (category_confidence * 0.3), 0.0, 1.0)
    return round(clamp(base * weight * recency * confidence, -100.0, 100.0), 1)


def aggregate_signal(article_signals: list[ArticleSignal]) -> tuple[float, float]:
    if not article_signals:
        return 0.0, 0.0
    weights = [max(0.25, signal.recencyWeight) for signal in article_signals]
    weighted_sum = sum(
        signal.impactScore * weight for signal, weight in zip(article_signals, weights)
    )
    mean_score = weighted_sum / sum(weights)
    volume_boost = min(1.25, 0.82 + math.log1p(len(article_signals)) / 5.0)
    signal_score = clamp(mean_score * volume_boost, -100.0, 100.0)
    avg_confidence = sum(
        (
            signal.sentimentConfidence * 0.55
            + signal.categoryConfidence * 0.25
            + signal.recencyWeight * 0.2
        )
        for signal in article_signals
    ) / len(article_signals)
    confidence = clamp(avg_confidence * min(1.0, 0.65 + len(article_signals) * 0.04), 0.0, 0.95)
    return round(signal_score, 1), round(confidence, 3)
