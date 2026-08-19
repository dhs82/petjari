from __future__ import annotations

import csv
import tempfile
import unittest
from datetime import date
from pathlib import Path

from app.news_signal.embedding import SEMANTIC_FEATURE_NAMES, ZeroEmbeddingFeatureExtractor
from app.news_signal.predictor import MARKET_FEATURE_NAMES, build_feature_names
from app.news_signal.training.build_dataset import (
    PricePoint,
    _build_market_metrics,
    label_direction,
    read_news_csv,
    read_price_csv,
    write_training_dataset,
)
from app.news_signal.training.crawl_plan import build_crawl_jobs, load_high_volume_regions
from app.news_signal.training.train_sentiment_lora import (
    normalize_label,
    read_sentiment_csv,
)
from app.news_signal.training.train_models import _normalize_prediction_labels
from app.news_signal.training.export_region_prices import (
    DealPriceObservation,
    _row_to_observation,
    aggregate_region_prices,
    write_region_prices_csv,
)


class NewsSignalTrainingDatasetTest(unittest.TestCase):
    def test_label_direction_uses_threshold(self) -> None:
        self.assertEqual(label_direction(1.2, 1.0), "UP")
        self.assertEqual(label_direction(-1.2, 1.0), "DOWN")
        self.assertEqual(label_direction(0.5, 1.0), "NEUTRAL")

    def test_sentiment_lora_label_parser_accepts_expected_labels(self) -> None:
        self.assertEqual(normalize_label("positive"), "POSITIVE")
        self.assertEqual(normalize_label("악재"), "NEGATIVE")
        self.assertEqual(normalize_label("중립"), "NEUTRAL")
        self.assertIsNone(normalize_label("unknown"))

    def test_semantic_feature_schema_is_stable_without_model(self) -> None:
        result = ZeroEmbeddingFeatureExtractor().extract(["뉴스 텍스트"])

        self.assertEqual(result.features, [0.0 for _ in SEMANTIC_FEATURE_NAMES])
        self.assertTrue(set(SEMANTIC_FEATURE_NAMES).issubset(build_feature_names()))
        self.assertTrue(set(MARKET_FEATURE_NAMES).issubset(build_feature_names()))

    def test_market_metrics_use_recent_price_history(self) -> None:
        current = PricePoint("Seoul", "Gangnam", "Samseong", date(2026, 1, 1), 100.0)
        points = [
            PricePoint("Seoul", "Gangnam", "Samseong", date(2025, 10, 3), 90.0),
            PricePoint("Seoul", "Gangnam", "Samseong", date(2025, 12, 2), 95.0),
            current,
        ]

        metrics = _build_market_metrics(points, current)

        self.assertAlmostEqual(metrics.priceMomentum30d or 0.0, 5.2632, places=3)
        self.assertAlmostEqual(metrics.priceMomentum90d or 0.0, 11.1111, places=3)

    def test_build_training_dataset_from_news_and_prices(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            news_csv = root / "news.csv"
            prices_csv = root / "prices.csv"
            output_csv = root / "training.csv"

            self._write_csv(
                news_csv,
                ["sido", "sigungu", "dong", "title", "summary", "published_at"],
                [
                    {
                        "sido": "서울특별시",
                        "sigungu": "강남구",
                        "dong": "역삼동",
                        "title": "강남권 GTX 개통 호재 기대감 확대",
                        "summary": "교통 개발 호재와 가격 상승 기대가 커지고 있다.",
                        "published_at": "2025-12-20",
                    }
                ],
            )
            self._write_csv(
                prices_csv,
                ["sido", "sigungu", "dong", "observed_at", "price"],
                [
                    {
                        "sido": "서울특별시",
                        "sigungu": "강남구",
                        "dong": "역삼동",
                        "observed_at": "2026-01-01",
                        "price": "100000",
                    },
                    {
                        "sido": "서울특별시",
                        "sigungu": "강남구",
                        "dong": "역삼동",
                        "observed_at": "2026-04-01",
                        "price": "103000",
                    },
                ],
            )

            result = write_training_dataset(
                news_csv,
                prices_csv,
                output_csv,
                label_threshold_pct=1.0,
                min_deals_per_point=1,
                max_abs_impact_pct=50.0,
                price_smoothing_window=1,
                min_history_points=1,
                embedding_backend="none",
            )

            self.assertEqual(result.row_count, 1)
            self.assertEqual(result.skipped_without_articles, 0)
            with output_csv.open(encoding="utf-8") as file:
                rows = list(csv.DictReader(file))
            self.assertEqual(rows[0]["target_direction"], "UP")
            self.assertGreater(float(rows[0]["signal_score"]), 0)
            self.assertEqual(float(rows[0]["article_count"]), 1.0)
            for feature_name in build_feature_names():
                self.assertIn(feature_name, rows[0])

    def test_region_price_exporter_aggregates_monthly_unit_price_median(self) -> None:
        observations = [
            DealPriceObservation("Seoul", "Gangnam", "Yeoksam", date(2026, 1, 3), 900000000, 90),
            DealPriceObservation("Seoul", "Gangnam", "Yeoksam", date(2026, 1, 20), 1200000000, 100),
            DealPriceObservation("Seoul", "Gangnam", "Yeoksam", date(2026, 1, 21), 1300000000, 100),
            DealPriceObservation("Seoul", "Gangnam", "Yeoksam", date(2026, 2, 1), 1100000000, 100),
            DealPriceObservation("Seoul", "Gangnam", "Samseong", date(2026, 1, 1), 800000000, 80),
        ]

        points, skipped = aggregate_region_prices(
            observations,
            min_deals_per_month=2,
            price_metric="unit_m2_median",
        )

        self.assertEqual(skipped, 2)
        self.assertEqual(len(points), 1)
        self.assertEqual(points[0].observed_at, date(2026, 1, 1))
        self.assertEqual(points[0].deal_count, 3)
        self.assertEqual(points[0].price, 12000000.0)

    def test_region_price_exporter_resolves_sigungu_codes_to_names(self) -> None:
        observation = _row_to_observation(
            {
                "sido": "11",
                "sigungu": "11680",
                "sigungu_cd": "11680",
                "dong": "Yeoksam",
                "deal_date": date(2026, 1, 3),
                "deal_amount": 900000000,
                "exclusive_area_m2": 90,
            }
        )

        self.assertEqual(observation.sido, "\uc11c\uc6b8\ud2b9\ubcc4\uc2dc")
        self.assertEqual(observation.sigungu, "\uac15\ub0a8\uad6c")

    def test_region_price_exporter_writes_training_price_csv_schema(self) -> None:
        observations = [
            DealPriceObservation("Seoul", "Gangnam", "Yeoksam", date(2026, 1, 3), 900000000, 90),
            DealPriceObservation("Seoul", "Gangnam", "Yeoksam", date(2026, 1, 20), 1200000000, 100),
        ]
        points, _ = aggregate_region_prices(observations)

        with tempfile.TemporaryDirectory() as temp_dir:
            output_csv = Path(temp_dir) / "region_prices.csv"
            write_region_prices_csv(points, output_csv)

            with output_csv.open(encoding="utf-8") as file:
                rows = list(csv.DictReader(file))

        self.assertEqual(rows[0]["sido"], "Seoul")
        self.assertEqual(rows[0]["observed_at"], "2026-01-01")
        self.assertEqual(rows[0]["price_metric"], "unit_m2_median")
        self.assertIn("price", rows[0])
        self.assertIn("deal_count", rows[0])

    def test_crawl_plan_loads_high_volume_regions_from_price_csv(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            price_csv = Path(temp_dir) / "region_prices.csv"
            self._write_csv(
                price_csv,
                ["sido", "sigungu", "dong", "observed_at", "price", "deal_count"],
                [
                    {
                        "sido": "Seoul",
                        "sigungu": "Gangnam",
                        "dong": "Yeoksam",
                        "observed_at": "2026-01-01",
                        "price": "100",
                        "deal_count": "10",
                    },
                    {
                        "sido": "Seoul",
                        "sigungu": "Gangnam",
                        "dong": "Yeoksam",
                        "observed_at": "2026-02-01",
                        "price": "110",
                        "deal_count": "11",
                    },
                    {
                        "sido": "Seoul",
                        "sigungu": "Mapo",
                        "dong": "Ahyeon",
                        "observed_at": "2026-01-01",
                        "price": "90",
                        "deal_count": "30",
                    },
                ],
            )

            regions = load_high_volume_regions(price_csv, limit=3, min_months=2)

        self.assertEqual(len(regions), 1)
        self.assertEqual(regions[0]["sido"], "Seoul")
        self.assertEqual(regions[0]["sigungu"], "Gangnam")
        self.assertEqual(regions[0]["dong"], "Yeoksam")
        self.assertEqual(regions[0]["dealCount"], 21)

    def test_crawl_plan_builds_dong_and_sigungu_keyword_jobs(self) -> None:
        jobs = build_crawl_jobs(
            [
                {
                    "slug": "seoul-gangnam-yeoksam",
                    "sido": "Seoul",
                    "sigungu": "Gangnam",
                    "dong": "Yeoksam",
                    "keywords": ["real estate"],
                }
            ],
            [{"name": "market", "keywords": ["price", "transaction"]}],
        )

        self.assertEqual(len(jobs), 2)
        self.assertEqual(jobs[0]["scope"], "dong")
        self.assertEqual(jobs[0]["dong"], "Yeoksam")
        self.assertEqual(jobs[1]["scope"], "sigungu")
        self.assertIsNone(jobs[1]["dong"])
        self.assertEqual(jobs[0]["keywords"], ("real estate", "price", "transaction"))

    def test_csv_readers_skip_invalid_rows(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            news_csv = root / "news.csv"
            prices_csv = root / "prices.csv"
            self._write_csv(
                news_csv,
                ["sido", "sigungu", "title", "published_at"],
                [
                    {
                        "sido": "서울특별시",
                        "sigungu": "강남구",
                        "title": "",
                        "published_at": "2026-01-01",
                    }
                ],
            )
            self._write_csv(
                prices_csv,
                ["sido", "sigungu", "observed_at", "price"],
                [
                    {
                        "sido": "서울특별시",
                        "sigungu": "강남구",
                        "observed_at": "bad-date",
                        "price": "100000",
                    }
                ],
            )

            self.assertEqual(read_news_csv(news_csv), [])
            self.assertEqual(read_price_csv(prices_csv), [])

    def test_read_sentiment_lora_csv_builds_text_from_news_columns(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            dataset_csv = Path(temp_dir) / "sentiment.csv"
            self._write_csv(
                dataset_csv,
                ["title", "summary", "label"],
                [
                    {"title": "GTX opening", "summary": "demand grows", "label": "positive"},
                    {"title": "flood risk", "summary": "complaints grow", "label": "negative"},
                    {"title": "local notice", "summary": "no price impact", "label": "neutral"},
                    {"title": "new park", "summary": "better access", "label": "positive"},
                    {"title": "rate hike", "summary": "buyers slow", "label": "negative"},
                    {"title": "survey", "summary": "mixed opinions", "label": "neutral"},
                ],
            )

            examples = read_sentiment_csv(dataset_csv)

            self.assertEqual(len(examples), 6)
            self.assertIn("GTX opening", examples[0].text)
            self.assertEqual({example.label for example in examples}, {"POSITIVE", "NEGATIVE", "NEUTRAL"})

    def test_train_models_normalizes_catboost_prediction_labels(self) -> None:
        import numpy as np

        labels = _normalize_prediction_labels(np.array([["UP"], ["DOWN"], ["NEUTRAL"]]))

        self.assertEqual(labels, ["UP", "DOWN", "NEUTRAL"])

    def _write_csv(self, path: Path, fieldnames: list[str], rows: list[dict[str, str]]) -> None:
        with path.open("w", encoding="utf-8", newline="") as file:
            writer = csv.DictWriter(file, fieldnames=fieldnames)
            writer.writeheader()
            writer.writerows(rows)


if __name__ == "__main__":
    unittest.main()
