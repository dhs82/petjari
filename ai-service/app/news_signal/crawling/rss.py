"""RSS crawler for regional housing and pet-living signals."""

from __future__ import annotations

import argparse
import csv
import html
import re
from datetime import date, datetime, timedelta, timezone
from email.utils import parsedate_to_datetime
from pathlib import Path
from typing import Any
from urllib.parse import quote_plus
from xml.etree import ElementTree

import requests

from ...config import settings
from ..crawling_types import NewsCandidate
from ..rerank import build_news_reranker
from ..schemas import NewsArticlePayload, NewsCrawlRequest, NewsCrawlResponse, RegionPayload

DEFAULT_NEWS_KEYWORDS: tuple[str, ...] = (
    "반려동물 동반 주거",
    "반려동물 허용 주택",
    "펫세권",
    "동물병원",
    "반려견 산책로",
    "주택",
    "부동산",
    "교통",
)


class RssNewsCrawler:
    """Fetch region news from a configurable RSS search endpoint."""

    def __init__(self, session: Any | None = None, reranker: Any | None = None) -> None:
        self._session = session or requests.Session()
        self._reranker = reranker or build_news_reranker()

    def crawl(self, request: NewsCrawlRequest) -> NewsCrawlResponse:
        query = build_query(request.region, request.keywords)
        feed_url = settings.news_crawl_feed_url_template.format(query=quote_plus(query))
        warnings: list[str] = []

        try:
            response = self._session.get(
                feed_url,
                headers={"User-Agent": settings.news_crawl_user_agent},
                timeout=settings.news_crawl_timeout_seconds,
            )
            response.raise_for_status()
        except Exception as exc:  # noqa: BLE001 - upstream crawling failure is returned as a warning
            return NewsCrawlResponse(
                region=request.region.display_name(),
                provider=settings.news_crawl_provider,
                query=query,
                rerankerBackend=None,
                rerankerModel=None,
                articles=[],
                warnings=[f"뉴스 RSS 수집 실패: {exc}"],
            )

        cutoff = date.today() - timedelta(days=request.daysBack)
        try:
            parsed = parse_feed(response.text)
        except ElementTree.ParseError as exc:
            return NewsCrawlResponse(
                region=request.region.display_name(),
                provider=settings.news_crawl_provider,
                query=query,
                rerankerBackend=None,
                rerankerModel=None,
                articles=[],
                warnings=[f"뉴스 RSS 파싱 실패: {exc}"],
            )

        candidates = [
            article
            for article in deduplicate_articles(parsed)
            if article.published_at is None or article.published_at >= cutoff
        ]
        reranked = self._reranker.rerank(query, candidates, request.maxArticles)
        if len(candidates) > request.maxArticles:
            warnings.append(
                f"뉴스 후보 {len(candidates)}건 중 관련도 상위 {request.maxArticles}건을 반환했습니다."
            )
        return NewsCrawlResponse(
            region=request.region.display_name(),
            provider=settings.news_crawl_provider,
            query=query,
            rerankerBackend=reranked.backend,
            rerankerModel=reranked.model_name,
            articles=[article.to_payload() for article in reranked.articles],
            warnings=warnings,
        )


def build_query(region: RegionPayload, keywords: list[str] | None = None) -> str:
    cleaned_keywords = [keyword.strip() for keyword in keywords or [] if keyword.strip()]
    if not cleaned_keywords:
        cleaned_keywords = list(DEFAULT_NEWS_KEYWORDS)
    keyword_expr = " OR ".join(cleaned_keywords)
    return f'{region.display_name()} ({keyword_expr})'


def parse_feed(xml_text: str) -> list[NewsCandidate]:
    root = ElementTree.fromstring(xml_text)
    items = root.findall(".//item")
    if items:
        return [_parse_rss_item(item) for item in items if _text(item, "title")]
    entries = root.findall(".//{http://www.w3.org/2005/Atom}entry")
    return [_parse_atom_entry(entry) for entry in entries if _atom_text(entry, "title")]


def deduplicate_articles(articles: list[NewsCandidate]) -> list[NewsCandidate]:
    seen: set[str] = set()
    deduped: list[NewsCandidate] = []
    for article in sorted(
        articles,
        key=lambda item: item.published_at or date.min,
        reverse=True,
    ):
        key = (article.url or _normalize_title(article.title)).lower()
        if key in seen:
            continue
        seen.add(key)
        deduped.append(article)
    return deduped


def write_news_csv(
    response: NewsCrawlResponse,
    output_csv: Path,
    *,
    region: RegionPayload,
) -> None:
    output_csv.parent.mkdir(parents=True, exist_ok=True)
    with output_csv.open("w", encoding="utf-8", newline="") as file:
        writer = csv.DictWriter(
            file,
            fieldnames=(
                "sido",
                "sigungu",
                "dong",
                "title",
                "summary",
                "content",
                "published_at",
                "source",
                "url",
            ),
        )
        writer.writeheader()
        for article in response.articles:
            writer.writerow(
                {
                    "sido": region.sido,
                    "sigungu": region.sigungu,
                    "dong": region.dong or "",
                    "title": article.title,
                    "summary": article.summary or "",
                    "content": article.content or "",
                    "published_at": article.publishedAt.isoformat()
                    if article.publishedAt
                    else "",
                    "source": article.source or "",
                    "url": str(article.url) if article.url else "",
                }
            )


def _parse_rss_item(item: ElementTree.Element) -> NewsCandidate:
    return NewsCandidate(
        title=_clean_text(_text(item, "title")),
        summary=_clean_text(_text(item, "description")),
        published_at=_parse_date(_text(item, "pubDate")),
        source=_clean_text(_text(item, "source")),
        url=_clean_url(_text(item, "link")),
    )


def _parse_atom_entry(entry: ElementTree.Element) -> NewsCandidate:
    return NewsCandidate(
        title=_clean_text(_atom_text(entry, "title")),
        summary=_clean_text(_atom_text(entry, "summary") or _atom_text(entry, "content")),
        published_at=_parse_date(_atom_text(entry, "published") or _atom_text(entry, "updated")),
        source=_clean_text(_atom_text(entry, "source")),
        url=_clean_url(_atom_link(entry)),
    )


def _text(element: ElementTree.Element, tag: str) -> str:
    child = element.find(tag)
    return child.text.strip() if child is not None and child.text else ""


def _atom_text(element: ElementTree.Element, tag: str) -> str:
    child = element.find(f"{{http://www.w3.org/2005/Atom}}{tag}")
    return child.text.strip() if child is not None and child.text else ""


def _atom_link(element: ElementTree.Element) -> str:
    link = element.find("{http://www.w3.org/2005/Atom}link")
    if link is None:
        return ""
    return str(link.attrib.get("href", "")).strip()


def _parse_date(value: str) -> date | None:
    if not value:
        return None
    try:
        return parsedate_to_datetime(value).astimezone(timezone.utc).date()
    except (TypeError, ValueError):
        pass
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00")).date()
    except ValueError:
        return None


def _clean_text(value: str) -> str:
    decoded = html.unescape(value or "")
    without_tags = re.sub(r"<[^>]+>", " ", decoded)
    return re.sub(r"\s+", " ", without_tags).strip()


def _clean_url(value: str) -> str | None:
    stripped = value.strip()
    if stripped.startswith(("http://", "https://")):
        return stripped
    return None


def _normalize_title(title: str) -> str:
    return re.sub(r"\s+", " ", title).strip()


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sido", required=True)
    parser.add_argument("--sigungu", required=True)
    parser.add_argument("--dong", default=None)
    parser.add_argument("--keyword", action="append", default=[])
    parser.add_argument("--max-articles", type=int, default=50)
    parser.add_argument("--days-back", type=int, default=30)
    parser.add_argument("--output-csv", type=Path, default=None)
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    region = RegionPayload(sido=args.sido, sigungu=args.sigungu, dong=args.dong)
    response = RssNewsCrawler().crawl(
        NewsCrawlRequest(
            region=region,
            keywords=args.keyword,
            maxArticles=args.max_articles,
            daysBack=args.days_back,
        )
    )
    if args.output_csv:
        write_news_csv(response, args.output_csv, region=region)
        print(f"wrote {len(response.articles)} rows -> {args.output_csv}")
    else:
        for article in response.articles:
            published_at = article.publishedAt.isoformat() if article.publishedAt else "-"
            print(f"{published_at}\t{article.source or '-'}\t{article.title}\t{article.url or ''}")
    for warning in response.warnings:
        print(f"warning: {warning}")


if __name__ == "__main__":
    main()
