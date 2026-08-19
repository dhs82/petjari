"""뉴스 집계 피처를 상승/하락 방향성으로 변환하는 예측기."""

from __future__ import annotations

import logging
import warnings
from pathlib import Path
from typing import Any

from ..config import settings
from .embedding import SEMANTIC_FEATURE_NAMES
from .schemas import ArticleSignal, Direction, MarketMetricsPayload, NewsCategory
from .scoring import clamp

logger = logging.getLogger(__name__)

_CATEGORY_ORDER: tuple[NewsCategory, ...] = (
    "TRANSPORT",
    "DEVELOPMENT",
    "REGULATION",
    "RISK",
    "SUPPLY",
    "MARKET",
    "NEUTRAL",
)

MARKET_FEATURE_NAMES: tuple[str, ...] = (
    "price_momentum_30d",
    "price_momentum_90d",
    "volume_change_pct",
    "jeonse_ratio",
    "supply_index",
    "deal_count",
    "deal_count_change_pct",
    "price_volatility_90d",
    "sigungu_price_momentum_90d",
    "sido_price_momentum_90d",
)

FEATURE_NAMES: tuple[str, ...] = (
    "signal_score",
    "confidence",
    "article_count",
    "positive_count",
    "negative_count",
    "neutral_count",
    "avg_abs_impact",
    *tuple(f"category_{category.lower()}_count" for category in _CATEGORY_ORDER),
    *SEMANTIC_FEATURE_NAMES,
    *MARKET_FEATURE_NAMES,
)


class DirectionPrediction:
    def __init__(
        self,
        direction: Direction,
        up_probability: float,
        down_probability: float,
        neutral_probability: float,
        expected_impact_pct: float,
        model_name: str,
        impact_model_name: str,
    ) -> None:
        self.direction = direction
        self.up_probability = up_probability
        self.down_probability = down_probability
        self.neutral_probability = neutral_probability
        self.expected_impact_pct = expected_impact_pct
        self.model_name = model_name
        self.impact_model_name = impact_model_name


def build_feature_vector(
    signal_score: float,
    confidence: float,
    article_signals: list[ArticleSignal],
    semantic_features: list[float] | None = None,
    market_features: list[float] | None = None,
) -> list[float]:
    positive = sum(1 for signal in article_signals if signal.sentiment == "POSITIVE")
    negative = sum(1 for signal in article_signals if signal.sentiment == "NEGATIVE")
    neutral = sum(1 for signal in article_signals if signal.sentiment == "NEUTRAL")
    category_counts = [
        sum(1 for signal in article_signals if signal.category == category)
        for category in _CATEGORY_ORDER
    ]
    avg_abs_impact = (
        sum(abs(signal.impactScore) for signal in article_signals) / len(article_signals)
        if article_signals
        else 0.0
    )
    safe_semantic_features = list(semantic_features or [])
    if len(safe_semantic_features) < len(SEMANTIC_FEATURE_NAMES):
        safe_semantic_features.extend(
            [0.0] * (len(SEMANTIC_FEATURE_NAMES) - len(safe_semantic_features))
        )
    safe_market_features = list(market_features or [])
    if len(safe_market_features) < len(MARKET_FEATURE_NAMES):
        safe_market_features.extend(
            [0.0] * (len(MARKET_FEATURE_NAMES) - len(safe_market_features))
        )
    return [
        signal_score,
        confidence,
        len(article_signals),
        positive,
        negative,
        neutral,
        avg_abs_impact,
        *category_counts,
        *safe_semantic_features[: len(SEMANTIC_FEATURE_NAMES)],
        *safe_market_features[: len(MARKET_FEATURE_NAMES)],
    ]


def build_market_feature_values(market_metrics: MarketMetricsPayload | None) -> list[float]:
    if market_metrics is None:
        return [0.0 for _ in MARKET_FEATURE_NAMES]
    return [
        _safe_float(market_metrics.priceMomentum30d),
        _safe_float(market_metrics.priceMomentum90d),
        _safe_float(market_metrics.volumeChangePct),
        _safe_float(market_metrics.jeonseRatio),
        _safe_float(market_metrics.supplyIndex),
        _safe_float(market_metrics.dealCount),
        _safe_float(market_metrics.dealCountChangePct),
        _safe_float(market_metrics.priceVolatility90d),
        _safe_float(market_metrics.sigunguPriceMomentum90d),
        _safe_float(market_metrics.sidoPriceMomentum90d),
    ]


def build_feature_names() -> list[str]:
    return list(FEATURE_NAMES)


class RuleBasedDirectionPredictor:
    model_name = "rule"
    impact_model_name = "rule"

    def predict(
        self,
        signal_score: float,
        confidence: float,
        article_signals: list[ArticleSignal],
        semantic_features: list[float] | None = None,
        market_features: list[float] | None = None,
    ) -> DirectionPrediction:
        adjusted_signal_score = _adjust_signal_with_market_features(signal_score, market_features)
        strength = min(abs(adjusted_signal_score) / 100.0, 1.0)
        neutral_probability = clamp(0.62 * (1.0 - strength), 0.10, 0.62)
        if adjusted_signal_score >= 0:
            up_probability = clamp(0.32 + 0.58 * strength, 0.0, 0.9)
            down_probability = max(0.03, 1.0 - up_probability - neutral_probability)
        else:
            down_probability = clamp(0.32 + 0.58 * strength, 0.0, 0.9)
            up_probability = max(0.03, 1.0 - down_probability - neutral_probability)

        total = up_probability + down_probability + neutral_probability
        up_probability /= total
        down_probability /= total
        neutral_probability /= total

        if adjusted_signal_score >= 20:
            direction: Direction = "UP"
        elif adjusted_signal_score <= -20:
            direction = "DOWN"
        else:
            direction = "NEUTRAL"

        return DirectionPrediction(
            direction=direction,
            up_probability=round(up_probability, 3),
            down_probability=round(down_probability, 3),
            neutral_probability=round(neutral_probability, 3),
            expected_impact_pct=round(clamp(adjusted_signal_score * 0.04, -5.0, 5.0), 2),
            model_name=self.model_name,
            impact_model_name=self.impact_model_name,
        )


class LightGbmDirectionPredictor:
    """학습 산출물이 있으면 LightGBM/sklearn 객체를 로드해 사용한다."""

    model_family_name = "lightgbm"

    def __init__(
        self,
        fallback: RuleBasedDirectionPredictor | None = None,
        direction_model_path: str | None = None,
        impact_model_path: str | None = None,
    ) -> None:
        self._fallback = fallback or RuleBasedDirectionPredictor()
        self.direction_model_path = direction_model_path or settings.news_direction_model_path
        self.impact_model_path = impact_model_path or settings.news_impact_model_path
        self._direction_model = self._load_model(self.direction_model_path)
        self._impact_model = self._load_model(self.impact_model_path)

    def is_available(self) -> bool:
        return self._direction_model is not None

    def _load_model(self, model_path: str) -> Any | None:
        path = Path(model_path)
        if not path.exists():
            return None
        try:
            import joblib

            logger.info("Loading %s news price model: %s", self.model_family_name, path)
            model = joblib.load(path)
            expected_features = _model_feature_count(model)
            if expected_features is not None and expected_features != len(FEATURE_NAMES):
                logger.warning(
                    "Ignoring incompatible model %s: expected %s features, current schema has %s",
                    path,
                    expected_features,
                    len(FEATURE_NAMES),
                )
                return None
            return model
        except Exception as exc:  # noqa: BLE001 - 모델 파일이 깨져도 fallback 유지
            logger.warning("Could not load model %s: %s", path, exc)
            return None

    def predict(
        self,
        signal_score: float,
        confidence: float,
        article_signals: list[ArticleSignal],
        semantic_features: list[float] | None = None,
        market_features: list[float] | None = None,
    ) -> DirectionPrediction:
        if self._direction_model is None:
            return self._fallback.predict(
                signal_score,
                confidence,
                article_signals,
                semantic_features,
                market_features,
            )

        features = [
            build_feature_vector(
                signal_score,
                confidence,
                article_signals,
                semantic_features,
                market_features,
            )
        ]
        try:
            with warnings.catch_warnings():
                warnings.filterwarnings(
                    "ignore",
                    message="X does not have valid feature names",
                    category=UserWarning,
                )
                proba = self._direction_model.predict_proba(features)[0]
            classes = getattr(self._direction_model, "classes_", ("DOWN", "NEUTRAL", "UP"))
            proba_by_class = {
                str(label): float(proba[idx]) for idx, label in enumerate(classes)
            }
            down_probability = proba_by_class.get("DOWN", 0.0)
            neutral_probability = proba_by_class.get("NEUTRAL", 0.0)
            up_probability = proba_by_class.get("UP", 0.0)
            direction = max(
                ("DOWN", "NEUTRAL", "UP"),
                key=lambda label: proba_by_class.get(label, 0.0),
            )
            if self._impact_model is None:
                expected_impact_pct = self._fallback.predict(
                    signal_score,
                    confidence,
                    article_signals,
                    semantic_features,
                    market_features,
                ).expected_impact_pct
                impact_model = "rule"
            else:
                with warnings.catch_warnings():
                    warnings.filterwarnings(
                        "ignore",
                        message="X does not have valid feature names",
                        category=UserWarning,
                    )
                    expected_impact_pct = float(self._impact_model.predict(features)[0])
                impact_model = self.impact_model_path
            return DirectionPrediction(
                direction=direction,
                up_probability=round(up_probability, 3),
                down_probability=round(down_probability, 3),
                neutral_probability=round(neutral_probability, 3),
                expected_impact_pct=round(clamp(expected_impact_pct, -8.0, 8.0), 2),
                model_name=self.direction_model_path,
                impact_model_name=impact_model,
            )
        except Exception as exc:  # noqa: BLE001 - 추론 실패 시 fallback
            logger.warning("LightGBM prediction failed, using rule fallback: %s", exc)
            return self._fallback.predict(
                signal_score,
                confidence,
                article_signals,
                semantic_features,
                market_features,
            )


class CatBoostDirectionPredictor(LightGbmDirectionPredictor):
    """학습 산출물이 있으면 CatBoost 객체를 로드해 사용한다."""

    model_family_name = "catboost"

    def __init__(self, fallback: RuleBasedDirectionPredictor | None = None) -> None:
        super().__init__(
            fallback=fallback,
            direction_model_path=settings.news_catboost_direction_model_path,
            impact_model_path=settings.news_catboost_impact_model_path,
        )


class EnsembleDirectionPredictor:
    """Blend LightGBM and CatBoost predictions when both model families are available."""

    def __init__(
        self,
        lightgbm_predictor: LightGbmDirectionPredictor | None = None,
        catboost_predictor: CatBoostDirectionPredictor | None = None,
        fallback: RuleBasedDirectionPredictor | None = None,
        catboost_weight: float | None = None,
        min_direction_probability: float | None = None,
    ) -> None:
        self._fallback = fallback or RuleBasedDirectionPredictor()
        self._lightgbm = lightgbm_predictor or LightGbmDirectionPredictor(self._fallback)
        self._catboost = catboost_predictor or CatBoostDirectionPredictor(self._fallback)
        self._catboost_weight = clamp(
            settings.news_ensemble_catboost_weight if catboost_weight is None else catboost_weight,
            0.0,
            1.0,
        )
        self._min_direction_probability = clamp(
            (
                settings.news_direction_min_probability
                if min_direction_probability is None
                else min_direction_probability
            ),
            0.0,
            1.0,
        )

    def predict(
        self,
        signal_score: float,
        confidence: float,
        article_signals: list[ArticleSignal],
        semantic_features: list[float] | None = None,
        market_features: list[float] | None = None,
    ) -> DirectionPrediction:
        weighted_predictions: list[tuple[DirectionPrediction, float]] = []
        lightgbm_available = self._lightgbm.is_available()
        catboost_available = self._catboost.is_available()

        if lightgbm_available:
            weight = 1.0 - self._catboost_weight if catboost_available else 1.0
            weighted_predictions.append(
                (
                    self._lightgbm.predict(
                        signal_score,
                        confidence,
                        article_signals,
                        semantic_features,
                        market_features,
                    ),
                    weight,
                )
            )
        if catboost_available:
            weight = self._catboost_weight if lightgbm_available else 1.0
            weighted_predictions.append(
                (
                    self._catboost.predict(
                        signal_score,
                        confidence,
                        article_signals,
                        semantic_features,
                        market_features,
                    ),
                    weight,
                )
            )

        if not weighted_predictions:
            return self._fallback.predict(
                signal_score,
                confidence,
                article_signals,
                semantic_features,
                market_features,
            )
        if len(weighted_predictions) == 1:
            return _apply_direction_abstention(
                weighted_predictions[0][0],
                self._min_direction_probability,
            )

        total_weight = sum(weight for _, weight in weighted_predictions) or 1.0
        up_probability = sum(
            prediction.up_probability * weight for prediction, weight in weighted_predictions
        ) / total_weight
        down_probability = sum(
            prediction.down_probability * weight for prediction, weight in weighted_predictions
        ) / total_weight
        neutral_probability = sum(
            prediction.neutral_probability * weight for prediction, weight in weighted_predictions
        ) / total_weight
        expected_impact_pct = sum(
            prediction.expected_impact_pct * weight for prediction, weight in weighted_predictions
        ) / total_weight

        probability_total = up_probability + down_probability + neutral_probability
        if probability_total > 0:
            up_probability /= probability_total
            down_probability /= probability_total
            neutral_probability /= probability_total
        probabilities = {
            "UP": up_probability,
            "DOWN": down_probability,
            "NEUTRAL": neutral_probability,
        }
        direction = max(("DOWN", "NEUTRAL", "UP"), key=lambda label: probabilities[label])
        prediction = DirectionPrediction(
            direction=direction,  # type: ignore[arg-type]
            up_probability=round(up_probability, 3),
            down_probability=round(down_probability, 3),
            neutral_probability=round(neutral_probability, 3),
            expected_impact_pct=round(clamp(expected_impact_pct, -8.0, 8.0), 2),
            model_name="ensemble(" + ",".join(
                prediction.model_name for prediction, _ in weighted_predictions
            ) + ")",
            impact_model_name="ensemble(" + ",".join(
                prediction.impact_model_name for prediction, _ in weighted_predictions
            ) + ")",
        )
        return _apply_direction_abstention(prediction, self._min_direction_probability)


def build_direction_predictor() -> EnsembleDirectionPredictor:
    return EnsembleDirectionPredictor()


def _model_feature_count(model: Any) -> int | None:
    n_features = getattr(model, "n_features_in_", None)
    if isinstance(n_features, int) and n_features > 0:
        return n_features
    feature_names = getattr(model, "feature_names_", None)
    if feature_names:
        return len(feature_names)
    return None


def _adjust_signal_with_market_features(
    signal_score: float,
    market_features: list[float] | None,
) -> float:
    values = list(market_features or [])
    if len(values) < len(MARKET_FEATURE_NAMES):
        values.extend([0.0] * (len(MARKET_FEATURE_NAMES) - len(values)))
    (
        momentum_30d,
        momentum_90d,
        volume_change_pct,
        jeonse_ratio,
        supply_index,
        deal_count,
        deal_count_change_pct,
        price_volatility_90d,
        sigungu_price_momentum_90d,
        sido_price_momentum_90d,
    ) = values[: len(MARKET_FEATURE_NAMES)]
    jeonse_signal = clamp((jeonse_ratio - 60.0) * 0.25, -10.0, 10.0) if jeonse_ratio > 0 else 0.0
    supply_signal = clamp((100.0 - supply_index) * 0.12, -12.0, 12.0) if supply_index > 0 else 0.0
    liquidity_signal = clamp(deal_count_change_pct * 0.08, -8.0, 8.0)
    regional_signal = clamp(
        sigungu_price_momentum_90d * 0.8 + sido_price_momentum_90d * 0.5,
        -20.0,
        20.0,
    )
    volatility_penalty = clamp(price_volatility_90d * 0.15, 0.0, 8.0)
    low_liquidity_penalty = -4.0 if 0 < deal_count < 10 else 0.0
    market_signal = clamp(
        momentum_30d * 3.0
        + momentum_90d * 1.4
        + volume_change_pct * 0.08
        + jeonse_signal
        + supply_signal
        + liquidity_signal
        + regional_signal
        + low_liquidity_penalty
        - volatility_penalty,
        -45.0,
        45.0,
    )
    return clamp(signal_score + market_signal * 0.35, -100.0, 100.0)


def _apply_direction_abstention(
    prediction: DirectionPrediction,
    min_direction_probability: float,
) -> DirectionPrediction:
    if prediction.direction == "NEUTRAL" or min_direction_probability <= 0:
        return prediction

    directional_probability = (
        prediction.up_probability if prediction.direction == "UP" else prediction.down_probability
    )
    if directional_probability >= min_direction_probability:
        return prediction

    neutral_probability = max(prediction.neutral_probability, min_direction_probability)
    remaining = max(0.0, 1.0 - neutral_probability)
    directional_total = prediction.up_probability + prediction.down_probability
    if directional_total > 0:
        up_probability = remaining * (prediction.up_probability / directional_total)
        down_probability = remaining * (prediction.down_probability / directional_total)
    else:
        up_probability = down_probability = remaining / 2.0
    return DirectionPrediction(
        direction="NEUTRAL",
        up_probability=round(up_probability, 3),
        down_probability=round(down_probability, 3),
        neutral_probability=round(neutral_probability, 3),
        expected_impact_pct=0.0,
        model_name=f"{prediction.model_name}:abstain<{min_direction_probability:.2f}",
        impact_model_name=prediction.impact_model_name,
    )


def _safe_float(value: float | None) -> float:
    if value is None:
        return 0.0
    try:
        return float(value)
    except (TypeError, ValueError):
        return 0.0
