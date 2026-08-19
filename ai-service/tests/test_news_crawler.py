from __future__ import annotations

import unittest
from datetime import date, datetime, timezone
from email.utils import format_datetime

from fastapi.testclient import TestClient

import app.main as main_module
from app.news_signal.crawling.rss import RssNewsCrawler, build_query, parse_feed
from app.news_signal.rerank import KeywordNewsReranker
from app.news_signal.schemas import NewsCrawlRequest, RegionPayload


class FakeResponse:
    def __init__(self, text: str) -> None:
        self.text = text

    def raise_for_status(self) -> None:
        return None


class FakeSession:
    def __init__(self, text: str) -> None:
        self.text = text
        self.requested_urls: list[str] = []

    def get(self, url: str, headers: dict[str, str], timeout: float) -> FakeResponse:
        self.requested_urls.append(url)
        return FakeResponse(self.text)


class NewsCrawlerTest(unittest.TestCase):
    def test_build_query_uses_region_and_default_keywords(self) -> None:
        query = build_query(RegionPayload(sido="서울특별시", sigungu="강남구", dong="역삼동"))

        self.assertIn("서울특별시 강남구 역삼동", query)
        self.assertIn("반려동물 동반 주거", query)
        self.assertIn("부동산", query)

    def test_parse_feed_cleans_rss_items(self) -> None:
        xml = self._rss_xml(
            """
            <item>
              <title>강남권 GTX 개통 기대감</title>
              <description><![CDATA[<b>교통 호재</b>로 가격 상승 기대]]></description>
              <link>https://example.com/news/1</link>
              <pubDate>Wed, 17 Jun 2026 09:00:00 GMT</pubDate>
              <source>테스트뉴스</source>
            </item>
            """
        )

        articles = parse_feed(xml)

        self.assertEqual(len(articles), 1)
        self.assertEqual(articles[0].title, "강남권 GTX 개통 기대감")
        self.assertEqual(articles[0].summary, "교통 호재 로 가격 상승 기대")
        self.assertEqual(articles[0].published_at, date(2026, 6, 17))
        self.assertEqual(articles[0].source, "테스트뉴스")

    def test_crawler_limits_and_deduplicates_articles(self) -> None:
        pub_date = format_datetime(datetime.now(timezone.utc))
        xml = self._rss_xml(
            f"""
            <item>
              <title>유성구 도안동 재개발 호재</title>
              <description>개발 기대감 확대</description>
              <link>https://example.com/news/1</link>
              <pubDate>{pub_date}</pubDate>
              <source>테스트뉴스</source>
            </item>
            <item>
              <title>유성구 도안동 재개발 호재</title>
              <description>중복 기사</description>
              <link>https://example.com/news/1</link>
              <pubDate>{pub_date}</pubDate>
              <source>테스트뉴스</source>
            </item>
            """
        )
        session = FakeSession(xml)
        crawler = RssNewsCrawler(session=session, reranker=KeywordNewsReranker())

        response = crawler.crawl(
            NewsCrawlRequest(
                region=RegionPayload(sido="대전광역시", sigungu="유성구", dong="도안동"),
                maxArticles=10,
                daysBack=30,
            ),
        )

        self.assertEqual(len(response.articles), 1)
        self.assertEqual(response.articles[0].title, "유성구 도안동 재개발 호재")
        self.assertTrue(session.requested_urls)

    def test_fastapi_crawl_news_endpoint_returns_articles(self) -> None:
        pub_date = format_datetime(datetime.now(timezone.utc))
        main_module._news_crawler = RssNewsCrawler(
            session=FakeSession(
                self._rss_xml(
                    f"""
                    <item>
                      <title>강남구 역삼동 상권 개발</title>
                      <description>부동산 시장 관심 확대</description>
                      <link>https://example.com/news/2</link>
                      <pubDate>{pub_date}</pubDate>
                      <source>테스트뉴스</source>
                    </item>
                    """
                )
            ),
            reranker=KeywordNewsReranker(),
        )
        client = TestClient(main_module.app)

        response = client.post(
            "/crawl-news",
            json={
                "region": {"sido": "서울특별시", "sigungu": "강남구", "dong": "역삼동"},
                "maxArticles": 5,
                "daysBack": 30,
            },
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["rerankerBackend"], "keyword")
        self.assertEqual(body["articles"][0]["title"], "강남구 역삼동 상권 개발")
        self.assertIn("서울특별시 강남구 역삼동", body["query"])

    def _rss_xml(self, items: str) -> str:
        return f"""<?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0">
          <channel>
            <title>Test Feed</title>
            {items}
          </channel>
        </rss>
        """


if __name__ == "__main__":
    unittest.main()
