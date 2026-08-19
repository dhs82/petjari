"""Shared data types for news crawling and reranking."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import date

from .schemas import NewsArticlePayload


@dataclass(frozen=True)
class NewsCandidate:
    title: str
    summary: str | None
    published_at: date | None
    source: str | None
    url: str | None

    @property
    def text(self) -> str:
        return "\n".join(part for part in (self.title, self.summary or "") if part)

    def to_payload(self) -> NewsArticlePayload:
        return NewsArticlePayload(
            title=_truncate(self.title, 300),
            summary=_truncate(self.summary, 2000) if self.summary else None,
            publishedAt=self.published_at,
            source=_truncate(self.source, 100) if self.source else None,
            url=self.url,
        )


def _truncate(value: str, length: int) -> str:
    return value if len(value) <= length else value[: length - 3].rstrip() + "..."
