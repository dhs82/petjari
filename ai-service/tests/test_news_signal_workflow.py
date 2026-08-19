from __future__ import annotations

import unittest
from datetime import date

from fastapi.testclient import TestClient

import app.main as main_module
from app.news_signal.embedding import ZeroEmbeddingFeatureExtractor
from app.news_signal.predictor import RuleBasedDirectionPredictor
from app.news_signal.schemas import NewsArticlePayload, NewsPriceSignalRequest, RegionPayload
from app.news_signal.sentiment import RuleBasedSentimentAnalyzer
from app.news_signal.workflow import NewsPriceSignalWorkflow


class NewsPriceSignalWorkflowTest(unittest.TestCase):
    def setUp(self) -> None:
        self.workflow = NewsPriceSignalWorkflow(
            sentiment_analyzer=RuleBasedSentimentAnalyzer(),
            predictor=RuleBasedDirectionPredictor(),
            embedding_extractor=ZeroEmbeddingFeatureExtractor(),
        )

    def test_positive_transport_news_returns_up_signal(self) -> None:
        request = NewsPriceSignalRequest(
            region=RegionPayload(sido="서울특별시", sigungu="강남구", dong="역삼동"),
            analysisDate=date(2026, 6, 18),
            articles=[
                NewsArticlePayload(
                    title="강남권 GTX 연장 확정 기대감 확대",
                    summary="교통 개발 호재로 인근 부동산 시장 관심이 증가하고 있다.",
                    publishedAt=date(2026, 6, 15),
                    source="테스트뉴스",
                )
            ],
        )

        result = self.workflow.analyze(request)

        self.assertEqual(result.direction, "UP")
        self.assertGreater(result.signalScore, 20)
        self.assertGreater(result.upProbability, result.downProbability)
        self.assertEqual(result.articleSignals[0].sentiment, "POSITIVE")
        self.assertEqual(result.articleSignals[0].category, "TRANSPORT")

    def test_negative_risk_news_returns_down_signal(self) -> None:
        request = NewsPriceSignalRequest(
            region=RegionPayload(sido="부산광역시", sigungu="해운대구"),
            analysisDate=date(2026, 6, 18),
            articles=[
                NewsArticlePayload(
                    title="해운대구 침수 피해와 민원 증가",
                    summary="반복 침수와 소음 민원으로 주거 선호도 하락 우려가 커졌다.",
                    publishedAt=date(2026, 6, 10),
                )
            ],
        )

        result = self.workflow.analyze(request)

        self.assertEqual(result.direction, "DOWN")
        self.assertLess(result.signalScore, -20)
        self.assertGreater(result.downProbability, result.upProbability)
        self.assertEqual(result.articleSignals[0].category, "RISK")

    def test_empty_articles_returns_neutral_with_warning(self) -> None:
        request = NewsPriceSignalRequest(
            region=RegionPayload(sido="대전광역시", sigungu="유성구"),
            analysisDate=date(2026, 6, 18),
            articles=[],
        )

        result = self.workflow.analyze(request)

        self.assertEqual(result.direction, "NEUTRAL")
        self.assertEqual(result.signalScore, 0)
        self.assertTrue(result.warnings)

    def test_fastapi_endpoint_returns_news_signal_response(self) -> None:
        main_module._news_signal_workflow = self.workflow
        client = TestClient(main_module.app)

        response = client.post(
            "/news-price-signal",
            json={
                "region": {"sido": "서울특별시", "sigungu": "강남구"},
                "analysisDate": "2026-06-18",
                "articles": [
                    {
                        "title": "강남권 GTX 연장 확정 기대감 확대",
                        "summary": "교통 개발 호재로 시장 관심이 증가하고 있다.",
                        "publishedAt": "2026-06-15",
                    }
                ],
            },
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["direction"], "UP")
        self.assertEqual(body["articleSignals"][0]["category"], "TRANSPORT")
        self.assertNotIn("semanticFeatures", body["modelInfo"])


if __name__ == "__main__":
    unittest.main()
