"""Build supervised training rows from crawled news and regional price history."""

from __future__ import annotations

import argparse
import csv
import statistics
from dataclasses import dataclass
from datetime import date, timedelta
from pathlib import Path
from typing import Iterable

from ..predictor import (
    RuleBasedDirectionPredictor,
    build_feature_names,
    build_feature_vector,
    build_market_feature_values,
)
from ..schemas import (
    MarketMetricsPayload,
    NewsArticlePayload,
    NewsPriceSignalRequest,
    RegionPayload,
)
from ..embedding import (
    AutoEmbeddingFeatureExtractor,
    HuggingFaceEmbeddingFeatureExtractor,
    ZeroEmbeddingFeatureExtractor,
)
from ..sentiment import (
    AutoSentimentAnalyzer,
    HuggingFaceSentimentAnalyzer,
    RuleBasedSentimentAnalyzer,
)
from ..workflow import NewsPriceSignalWorkflow

LABELS = ("DOWN", "NEUTRAL", "UP")
META_COLUMNS = (
    "sido",
    "sigungu",
    "dong",
    "analysis_date",
    "target_date",
    "current_price",
    "future_price",
    "target_impact_pct",
    "target_direction",
)
TRAINING_COLUMNS = (*META_COLUMNS, *build_feature_names())


@dataclass(frozen=True)
class RawNewsArticle:
    sido: str
    sigungu: str
    dong: str
    title: str
    summary: str | None
    content: str | None
    published_at: date
    source: str | None
    url: str | None


@dataclass(frozen=True)
class PricePoint:
    sido: str
    sigungu: str
    dong: str
    observed_at: date
    price: float
    deal_count: int = 1


@dataclass(frozen=True)
class DatasetBuildResult:
    row_count: int
    skipped_without_future_price: int
    skipped_without_articles: int
    skipped_low_deal_count: int
    skipped_unstable_price: int
    skipped_outlier_impact: int
    output_path: Path


def read_news_csv(path: Path) -> list[RawNewsArticle]:
    articles: list[RawNewsArticle] = []
    with path.open("r", encoding="utf-8-sig", newline="") as file:
        for row in csv.DictReader(file):
            published_at = _parse_date(_pick(row, "published_at", "publishedAt", "date"))
            title = _pick(row, "title", "headline")
            if not published_at or not title:
                continue
            articles.append(
                RawNewsArticle(
                    sido=_pick(row, "sido", "province"),
                    sigungu=_pick(row, "sigungu", "district"),
                    dong=_pick(row, "dong", "neighborhood"),
                    title=title,
                    summary=_optional(_pick(row, "summary", "description")),
                    content=_optional(_pick(row, "content", "body")),
                    published_at=published_at,
                    source=_optional(_pick(row, "source", "publisher")),
                    url=_clean_url(_pick(row, "url", "link")),
                )
            )
    return articles


def read_price_csv(path: Path) -> list[PricePoint]:
    prices: list[PricePoint] = []
    with path.open("r", encoding="utf-8-sig", newline="") as file:
        for row in csv.DictReader(file):
            observed_at = _parse_date(
                _pick(row, "observed_at", "observedAt", "date", "trade_date")
            )
            price = _parse_float(_pick(row, "price", "avg_price", "average_price", "median_price"))
            if not observed_at or price is None or price <= 0:
                continue
            prices.append(
                PricePoint(
                    sido=_pick(row, "sido", "province"),
                    sigungu=_pick(row, "sigungu", "district"),
                    dong=_pick(row, "dong", "neighborhood"),
                    observed_at=observed_at,
                    price=price,
                    deal_count=_parse_int(_pick(row, "deal_count", "dealCount")) or 1,
                )
            )
    return prices


def build_training_rows(
    news_articles: list[RawNewsArticle],
    price_points: list[PricePoint],
    *,
    horizon_days: int = 90,
    lookback_days: int = 90,
    future_tolerance_days: int = 14,
    max_articles_per_sample: int = 80,
    min_articles_per_sample: int = 1,
    label_threshold_pct: float = 5.0,
    min_deals_per_point: int = 10,
    max_abs_impact_pct: float = 50.0,
    price_smoothing_window: int = 3,
    min_history_points: int = 3,
    sentiment_backend: str = "rule",
    sentiment_model: str | None = None,
    embedding_backend: str = "auto",
    embedding_model: str | None = None,
) -> tuple[list[dict[str, str | float]], int, int, int, int, int]:
    workflow = NewsPriceSignalWorkflow(
        sentiment_analyzer=_build_sentiment(sentiment_backend, sentiment_model),
        predictor=RuleBasedDirectionPredictor(),
        embedding_extractor=_build_embedding(embedding_backend, embedding_model),
    )
    prices_by_region = {
        key: _smooth_price_points(sorted(points, key=lambda point: point.observed_at), price_smoothing_window)
        for key, points in _group_prices(price_points).items()
    }
    sigungu_prices = _aggregate_area_prices(prices_by_region, "sigungu")
    sido_prices = _aggregate_area_prices(prices_by_region, "sido")
    rows: list[dict[str, str | float]] = []
    skipped_without_future = 0
    skipped_without_articles = 0
    skipped_low_deal_count = 0
    skipped_unstable_price = 0
    skipped_outlier_impact = 0

    for region_key, points in prices_by_region.items():
        sorted_points = sorted(points, key=lambda point: point.observed_at)
        for current in sorted_points:
            if current.deal_count < min_deals_per_point:
                skipped_low_deal_count += 1
                continue
            if not _has_stable_history(sorted_points, current, min_history_points):
                skipped_unstable_price += 1
                continue

            future = _find_future_price(
                sorted_points,
                current,
                horizon_days=horizon_days,
                tolerance_days=future_tolerance_days,
            )
            if future is None:
                skipped_without_future += 1
                continue
            if future.deal_count < min_deals_per_point:
                skipped_low_deal_count += 1
                continue

            impact_pct = ((future.price - current.price) / current.price) * 100.0
            if max_abs_impact_pct > 0 and abs(impact_pct) > max_abs_impact_pct:
                skipped_outlier_impact += 1
                continue

            selected = _select_articles(
                news_articles,
                region_key=region_key,
                analysis_date=current.observed_at,
                lookback_days=lookback_days,
                limit=max_articles_per_sample,
            )
            if len(selected) < min_articles_per_sample:
                skipped_without_articles += 1
                continue

            market_metrics = _build_market_metrics(
                sorted_points,
                current,
                sigungu_points=sigungu_prices.get((current.sido, current.sigungu), []),
                sido_points=sido_prices.get((current.sido,), []),
            )
            response = workflow.analyze(
                NewsPriceSignalRequest(
                    region=RegionPayload(
                        sido=current.sido,
                        sigungu=current.sigungu,
                        dong=current.dong or None,
                    ),
                    marketMetrics=market_metrics,
                    analysisDate=current.observed_at,
                    horizonDays=horizon_days,
                    articles=selected,
                )
            )
            feature_values = build_feature_vector(
                response.signalScore,
                response.confidence,
                response.articleSignals,
                response.modelInfo.semanticFeatures,
                build_market_feature_values(market_metrics),
            )
            row: dict[str, str | float] = {
                "sido": current.sido,
                "sigungu": current.sigungu,
                "dong": current.dong,
                "analysis_date": current.observed_at.isoformat(),
                "target_date": future.observed_at.isoformat(),
                "current_price": round(current.price, 4),
                "future_price": round(future.price, 4),
                "target_impact_pct": round(impact_pct, 4),
                "target_direction": label_direction(impact_pct, label_threshold_pct),
            }
            row.update(
                {
                    feature_name: round(float(feature_value), 6)
                    for feature_name, feature_value in zip(build_feature_names(), feature_values)
                }
            )
            rows.append(row)

    return (
        rows,
        skipped_without_future,
        skipped_without_articles,
        skipped_low_deal_count,
        skipped_unstable_price,
        skipped_outlier_impact,
    )


def write_training_dataset(
    news_csv: Path,
    prices_csv: Path,
    output_csv: Path,
    *,
    horizon_days: int = 90,
    lookback_days: int = 90,
    future_tolerance_days: int = 14,
    max_articles_per_sample: int = 80,
    min_articles_per_sample: int = 1,
    label_threshold_pct: float = 5.0,
    min_deals_per_point: int = 10,
    max_abs_impact_pct: float = 50.0,
    price_smoothing_window: int = 3,
    min_history_points: int = 3,
    sentiment_backend: str = "rule",
    sentiment_model: str | None = None,
    embedding_backend: str = "auto",
    embedding_model: str | None = None,
) -> DatasetBuildResult:
    (
        rows,
        skipped_without_future,
        skipped_without_articles,
        skipped_low_deal_count,
        skipped_unstable_price,
        skipped_outlier_impact,
    ) = build_training_rows(
        read_news_csv(news_csv),
        read_price_csv(prices_csv),
        horizon_days=horizon_days,
        lookback_days=lookback_days,
        future_tolerance_days=future_tolerance_days,
        max_articles_per_sample=max_articles_per_sample,
        min_articles_per_sample=min_articles_per_sample,
        label_threshold_pct=label_threshold_pct,
        min_deals_per_point=min_deals_per_point,
        max_abs_impact_pct=max_abs_impact_pct,
        price_smoothing_window=price_smoothing_window,
        min_history_points=min_history_points,
        sentiment_backend=sentiment_backend,
        sentiment_model=sentiment_model,
        embedding_backend=embedding_backend,
        embedding_model=embedding_model,
    )
    output_csv.parent.mkdir(parents=True, exist_ok=True)
    with output_csv.open("w", encoding="utf-8", newline="") as file:
        writer = csv.DictWriter(file, fieldnames=list(TRAINING_COLUMNS))
        writer.writeheader()
        writer.writerows(rows)
    return DatasetBuildResult(
        row_count=len(rows),
        skipped_without_future_price=skipped_without_future,
        skipped_without_articles=skipped_without_articles,
        skipped_low_deal_count=skipped_low_deal_count,
        skipped_unstable_price=skipped_unstable_price,
        skipped_outlier_impact=skipped_outlier_impact,
        output_path=output_csv,
    )


def label_direction(impact_pct: float, threshold_pct: float) -> str:
    if impact_pct >= threshold_pct:
        return "UP"
    if impact_pct <= -threshold_pct:
        return "DOWN"
    return "NEUTRAL"


def _build_sentiment(backend: str, model_name: str | None):
    normalized = backend.lower()
    if normalized == "rule":
        return RuleBasedSentimentAnalyzer()
    if normalized in {"hf", "huggingface"}:
        return HuggingFaceSentimentAnalyzer(model_name)
    if normalized == "auto":
        return AutoSentimentAnalyzer()
    raise ValueError("sentiment_backend must be one of: rule, hf, huggingface, auto")


def _build_embedding(backend: str, model_name: str | None):
    normalized = backend.lower()
    if normalized in {"none", "zero", "off"}:
        return ZeroEmbeddingFeatureExtractor()
    if normalized in {"hf", "huggingface"}:
        return HuggingFaceEmbeddingFeatureExtractor(model_name)
    if normalized == "auto":
        return AutoEmbeddingFeatureExtractor()
    raise ValueError("embedding_backend must be one of: none, zero, off, hf, huggingface, auto")


def _group_prices(price_points: Iterable[PricePoint]) -> dict[tuple[str, str, str], list[PricePoint]]:
    grouped: dict[tuple[str, str, str], list[PricePoint]] = {}
    for point in price_points:
        grouped.setdefault(_region_key(point.sido, point.sigungu, point.dong), []).append(point)
    return grouped


def _smooth_price_points(points: list[PricePoint], window: int) -> list[PricePoint]:
    if window <= 1:
        return points
    smoothed: list[PricePoint] = []
    for index, point in enumerate(points):
        start = max(0, index - window + 1)
        price = statistics.median(item.price for item in points[start : index + 1])
        smoothed.append(
            PricePoint(
                sido=point.sido,
                sigungu=point.sigungu,
                dong=point.dong,
                observed_at=point.observed_at,
                price=float(price),
                deal_count=point.deal_count,
            )
        )
    return smoothed


def _aggregate_area_prices(
    prices_by_region: dict[tuple[str, str, str], list[PricePoint]],
    level: str,
) -> dict[tuple[str, ...], list[PricePoint]]:
    grouped: dict[tuple[str, ...], dict[date, list[PricePoint]]] = {}
    for points in prices_by_region.values():
        for point in points:
            if level == "sigungu":
                key = (point.sido, point.sigungu)
            elif level == "sido":
                key = (point.sido,)
            else:
                raise ValueError("level must be one of: sigungu, sido")
            grouped.setdefault(key, {}).setdefault(point.observed_at, []).append(point)

    area_prices: dict[tuple[str, ...], list[PricePoint]] = {}
    for key, by_month in grouped.items():
        rows: list[PricePoint] = []
        for observed_at, points in by_month.items():
            total_deal_count = sum(max(point.deal_count, 1) for point in points)
            price = sum(point.price * max(point.deal_count, 1) for point in points) / total_deal_count
            rows.append(
                PricePoint(
                    sido=key[0],
                    sigungu=key[1] if len(key) > 1 else "",
                    dong="",
                    observed_at=observed_at,
                    price=price,
                    deal_count=total_deal_count,
                )
            )
        area_prices[key] = sorted(rows, key=lambda point: point.observed_at)
    return area_prices


def _has_stable_history(points: list[PricePoint], current: PricePoint, min_history_points: int) -> bool:
    if min_history_points <= 1:
        return True
    history_count = sum(1 for point in points if point.observed_at <= current.observed_at)
    return history_count >= min_history_points


def _find_future_price(
    points: list[PricePoint],
    current: PricePoint,
    *,
    horizon_days: int,
    tolerance_days: int,
) -> PricePoint | None:
    target_date = current.observed_at + timedelta(days=horizon_days)
    candidates = [
        point
        for point in points
        if point.observed_at > current.observed_at
        and abs((point.observed_at - target_date).days) <= tolerance_days
    ]
    if not candidates:
        return None
    return min(candidates, key=lambda point: abs((point.observed_at - target_date).days))


def _build_market_metrics(
    points: list[PricePoint],
    current: PricePoint,
    *,
    sigungu_points: list[PricePoint] | None = None,
    sido_points: list[PricePoint] | None = None,
) -> MarketMetricsPayload:
    deal_count_change_pct = _deal_count_change_pct(
        points,
        current,
        days_back=90,
        tolerance_days=21,
    )
    return MarketMetricsPayload(
        priceMomentum30d=_price_momentum_pct(
            points,
            current,
            days_back=30,
            tolerance_days=14,
        ),
        priceMomentum90d=_price_momentum_pct(
            points,
            current,
            days_back=90,
            tolerance_days=21,
        ),
        volumeChangePct=deal_count_change_pct,
        jeonseRatio=0.0,
        supplyIndex=0.0,
        dealCount=float(current.deal_count),
        dealCountChangePct=deal_count_change_pct,
        priceVolatility90d=_price_volatility_pct(points, current, days_back=90),
        sigunguPriceMomentum90d=_area_price_momentum_pct(
            sigungu_points or [],
            current.observed_at,
            days_back=90,
            tolerance_days=21,
        ),
        sidoPriceMomentum90d=_area_price_momentum_pct(
            sido_points or [],
            current.observed_at,
            days_back=90,
            tolerance_days=21,
        ),
    )


def _price_momentum_pct(
    points: list[PricePoint],
    current: PricePoint,
    *,
    days_back: int,
    tolerance_days: int,
) -> float:
    target_date = current.observed_at - timedelta(days=days_back)
    candidates = [
        point
        for point in points
        if point.observed_at < current.observed_at
        and abs((point.observed_at - target_date).days) <= tolerance_days
        and point.price > 0
    ]
    if not candidates:
        return 0.0
    prior = min(candidates, key=lambda point: abs((point.observed_at - target_date).days))
    return ((current.price - prior.price) / prior.price) * 100.0


def _deal_count_change_pct(
    points: list[PricePoint],
    current: PricePoint,
    *,
    days_back: int,
    tolerance_days: int,
) -> float:
    target_date = current.observed_at - timedelta(days=days_back)
    candidates = [
        point
        for point in points
        if point.observed_at < current.observed_at
        and abs((point.observed_at - target_date).days) <= tolerance_days
        and point.deal_count > 0
    ]
    if not candidates:
        return 0.0
    prior = min(candidates, key=lambda point: abs((point.observed_at - target_date).days))
    return ((current.deal_count - prior.deal_count) / prior.deal_count) * 100.0


def _price_volatility_pct(
    points: list[PricePoint],
    current: PricePoint,
    *,
    days_back: int,
) -> float:
    start_date = current.observed_at - timedelta(days=days_back)
    window = [
        point
        for point in points
        if start_date <= point.observed_at <= current.observed_at and point.price > 0
    ]
    window.sort(key=lambda point: point.observed_at)
    if len(window) < 3:
        return 0.0
    returns = [
        ((right.price - left.price) / left.price) * 100.0
        for left, right in zip(window, window[1:])
        if left.price > 0
    ]
    if len(returns) < 2:
        return 0.0
    return float(statistics.pstdev(returns))


def _area_price_momentum_pct(
    points: list[PricePoint],
    observed_at: date,
    *,
    days_back: int,
    tolerance_days: int,
) -> float:
    current = _find_area_point(points, observed_at, tolerance_days=14)
    if current is None:
        return 0.0
    return _price_momentum_pct(
        points,
        current,
        days_back=days_back,
        tolerance_days=tolerance_days,
    )


def _find_area_point(
    points: list[PricePoint],
    observed_at: date,
    *,
    tolerance_days: int,
) -> PricePoint | None:
    candidates = [
        point
        for point in points
        if abs((point.observed_at - observed_at).days) <= tolerance_days and point.price > 0
    ]
    if not candidates:
        return None
    return min(candidates, key=lambda point: abs((point.observed_at - observed_at).days))


def _select_articles(
    articles: list[RawNewsArticle],
    *,
    region_key: tuple[str, str, str],
    analysis_date: date,
    lookback_days: int,
    limit: int,
) -> list[NewsArticlePayload]:
    start_date = analysis_date - timedelta(days=lookback_days)
    selected = [
        article
        for article in articles
        if _matches_region(article, region_key)
        and start_date <= article.published_at <= analysis_date
    ]
    selected.sort(key=lambda article: article.published_at, reverse=True)
    return [
        NewsArticlePayload(
            title=article.title,
            summary=article.summary,
            content=article.content,
            publishedAt=article.published_at,
            source=article.source,
            url=article.url,
        )
        for article in selected[:limit]
    ]


def _matches_region(article: RawNewsArticle, target: tuple[str, str, str]) -> bool:
    sido, sigungu, dong = target
    if _norm(article.sido) != sido or _norm(article.sigungu) != sigungu:
        return False
    return not dong or not article.dong or _norm(article.dong) == dong


def _region_key(sido: str, sigungu: str, dong: str) -> tuple[str, str, str]:
    return (_norm(sido), _norm(sigungu), _norm(dong))


def _pick(row: dict[str, str], *names: str) -> str:
    for name in names:
        value = row.get(name)
        if value is not None and value.strip():
            return value.strip()
    return ""


def _optional(value: str) -> str | None:
    return value or None


def _clean_url(value: str) -> str | None:
    if value.startswith(("http://", "https://")):
        return value
    return None


def _parse_date(value: str) -> date | None:
    if not value:
        return None
    try:
        return date.fromisoformat(value[:10])
    except ValueError:
        return None


def _parse_float(value: str) -> float | None:
    if not value:
        return None
    try:
        return float(value.replace(",", ""))
    except ValueError:
        return None


def _parse_int(value: str) -> int | None:
    if not value:
        return None
    try:
        return int(float(value.replace(",", "")))
    except ValueError:
        return None


def _norm(value: str) -> str:
    return value.strip()


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--news-csv", required=True, type=Path)
    parser.add_argument("--prices-csv", required=True, type=Path)
    parser.add_argument("--output-csv", required=True, type=Path)
    parser.add_argument("--horizon-days", type=int, default=90)
    parser.add_argument("--lookback-days", type=int, default=90)
    parser.add_argument("--future-tolerance-days", type=int, default=14)
    parser.add_argument("--max-articles-per-sample", type=int, default=80)
    parser.add_argument("--min-articles-per-sample", type=int, default=1)
    parser.add_argument("--label-threshold-pct", type=float, default=5.0)
    parser.add_argument("--min-deals-per-point", type=int, default=10)
    parser.add_argument("--max-abs-impact-pct", type=float, default=50.0)
    parser.add_argument("--price-smoothing-window", type=int, default=3)
    parser.add_argument("--min-history-points", type=int, default=3)
    parser.add_argument(
        "--sentiment-backend",
        choices=("rule", "hf", "huggingface", "auto"),
        default="rule",
    )
    parser.add_argument("--sentiment-model", default=None)
    parser.add_argument(
        "--embedding-backend",
        choices=("none", "zero", "off", "hf", "huggingface", "auto"),
        default="auto",
    )
    parser.add_argument("--embedding-model", default=None)
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    result = write_training_dataset(
        args.news_csv,
        args.prices_csv,
        args.output_csv,
        horizon_days=args.horizon_days,
        lookback_days=args.lookback_days,
        future_tolerance_days=args.future_tolerance_days,
        max_articles_per_sample=args.max_articles_per_sample,
        min_articles_per_sample=args.min_articles_per_sample,
        label_threshold_pct=args.label_threshold_pct,
        min_deals_per_point=args.min_deals_per_point,
        max_abs_impact_pct=args.max_abs_impact_pct,
        price_smoothing_window=args.price_smoothing_window,
        min_history_points=args.min_history_points,
        sentiment_backend=args.sentiment_backend,
        sentiment_model=args.sentiment_model,
        embedding_backend=args.embedding_backend,
        embedding_model=args.embedding_model,
    )
    print(f"wrote {result.row_count} rows -> {result.output_path}")
    print(f"skipped_without_future_price={result.skipped_without_future_price}")
    print(f"skipped_without_articles={result.skipped_without_articles}")
    print(f"skipped_low_deal_count={result.skipped_low_deal_count}")
    print(f"skipped_unstable_price={result.skipped_unstable_price}")
    print(f"skipped_outlier_impact={result.skipped_outlier_impact}")


if __name__ == "__main__":
    main()
