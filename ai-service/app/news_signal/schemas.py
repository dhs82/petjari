"""뉴스 가격 신호 API 요청/응답 스키마."""

from __future__ import annotations

from datetime import date
from typing import Literal

from pydantic import BaseModel, Field, HttpUrl

Direction = Literal["UP", "DOWN", "NEUTRAL"]
SentimentLabel = Literal["POSITIVE", "NEGATIVE", "NEUTRAL"]
NewsCategory = Literal[
    "TRANSPORT",
    "DEVELOPMENT",
    "REGULATION",
    "RISK",
    "SUPPLY",
    "MARKET",
    "NEUTRAL",
]


class RegionPayload(BaseModel):
    sido: str = Field(..., min_length=1)
    sigungu: str = Field(..., min_length=1)
    dong: str | None = None

    def display_name(self) -> str:
        parts = [self.sido, self.sigungu, self.dong]
        return " ".join(part.strip() for part in parts if part and part.strip())


class NewsArticlePayload(BaseModel):
    title: str = Field(..., min_length=1, max_length=300)
    summary: str | None = Field(default=None, max_length=2000)
    content: str | None = Field(default=None, max_length=8000)
    publishedAt: date | None = None
    source: str | None = Field(default=None, max_length=100)
    url: HttpUrl | None = None


class MarketMetricsPayload(BaseModel):
    priceMomentum30d: float | None = None
    priceMomentum90d: float | None = None
    volumeChangePct: float | None = None
    jeonseRatio: float | None = None
    supplyIndex: float | None = None
    dealCount: float | None = None
    dealCountChangePct: float | None = None
    priceVolatility90d: float | None = None
    sigunguPriceMomentum90d: float | None = None
    sidoPriceMomentum90d: float | None = None


class NewsPriceSignalRequest(BaseModel):
    region: RegionPayload
    articles: list[NewsArticlePayload] = Field(default_factory=list)
    marketMetrics: MarketMetricsPayload | None = None
    analysisDate: date | None = None
    horizonDays: int = Field(default=90, ge=7, le=365)


class NewsCrawlRequest(BaseModel):
    region: RegionPayload
    keywords: list[str] = Field(default_factory=list, max_length=20)
    maxArticles: int = Field(default=50, ge=1, le=100)
    daysBack: int = Field(default=30, ge=1, le=3650)


class NewsCrawlResponse(BaseModel):
    region: str
    provider: str
    query: str
    rerankerBackend: str | None = None
    rerankerModel: str | None = None
    articles: list[NewsArticlePayload]
    warnings: list[str] = Field(default_factory=list)


class ArticleSignal(BaseModel):
    title: str
    source: str | None = None
    publishedAt: date | None = None
    url: str | None = None
    sentiment: SentimentLabel
    sentimentConfidence: float = Field(ge=0, le=1)
    category: NewsCategory
    categoryConfidence: float = Field(ge=0, le=1)
    recencyWeight: float = Field(ge=0, le=1)
    impactScore: float = Field(ge=-100, le=100)
    reason: str


class ModelInfo(BaseModel):
    workflow: str
    sentimentBackend: str
    sentimentModel: str | None = None
    embeddingBackend: str | None = None
    embeddingModel: str | None = None
    semanticFeatures: list[float] = Field(default_factory=list, exclude=True)
    directionModel: str
    impactModel: str


class NewsPriceSignalResponse(BaseModel):
    region: str
    direction: Direction
    signalScore: float = Field(ge=-100, le=100)
    upProbability: float = Field(ge=0, le=1)
    downProbability: float = Field(ge=0, le=1)
    neutralProbability: float = Field(ge=0, le=1)
    expectedImpactPct: float
    confidence: float = Field(ge=0, le=1)
    explanation: str
    articleSignals: list[ArticleSignal]
    modelInfo: ModelInfo
    warnings: list[str] = Field(default_factory=list)
