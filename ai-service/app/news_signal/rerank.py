"""News relevance reranking for regional real-estate analysis."""

from __future__ import annotations

import logging
import math
from dataclasses import dataclass

from ..config import settings
from .crawling_types import NewsCandidate

logger = logging.getLogger(__name__)

_PRICE_IMPACT_TERMS: tuple[str, ...] = (
    "부동산",
    "아파트",
    "매매가",
    "전세가",
    "거래량",
    "실거래",
    "재개발",
    "재건축",
    "분양",
    "입주",
    "교통",
    "역세권",
    "GTX",
    "규제",
    "금리",
    "대출",
    "침수",
    "소음",
)


@dataclass(frozen=True)
class RerankResult:
    articles: list[NewsCandidate]
    backend: str
    model_name: str | None = None


class KeywordNewsReranker:
    """Cheap fallback reranker based on region and real-estate keyword overlap."""

    backend_name = "keyword"
    model_name = None

    def rerank(
        self,
        query: str,
        articles: list[NewsCandidate],
        limit: int,
    ) -> RerankResult:
        query_terms = _tokenize(query)
        scored = [
            (
                self._score(query_terms, article),
                idx,
                article,
            )
            for idx, article in enumerate(articles)
        ]
        scored.sort(key=lambda item: (item[0], -item[1]), reverse=True)
        return RerankResult(
            articles=[article for _, _, article in scored[:limit]],
            backend=self.backend_name,
            model_name=self.model_name,
        )

    def _score(self, query_terms: set[str], article: NewsCandidate) -> float:
        text = article.text.lower()
        query_overlap = sum(1 for term in query_terms if term.lower() in text)
        impact_overlap = sum(1 for term in _PRICE_IMPACT_TERMS if term.lower() in text)
        return query_overlap * 1.2 + impact_overlap


class HuggingFaceNewsReranker:
    """Cross-encoder reranker for query/article relevance."""

    backend_name = "huggingface"

    def __init__(self, model_name: str | None = None) -> None:
        self.model_name = model_name or settings.news_rerank_model
        self._tokenizer = None
        self._model = None

    def rerank(
        self,
        query: str,
        articles: list[NewsCandidate],
        limit: int,
    ) -> RerankResult:
        if not articles:
            return RerankResult([], self.backend_name, self.model_name)
        scores = self._score(query, articles)
        ranked = sorted(
            zip(scores, range(len(articles)), articles),
            key=lambda item: (item[0], -item[1]),
            reverse=True,
        )
        return RerankResult(
            articles=[article for _, _, article in ranked[:limit]],
            backend=self.backend_name,
            model_name=self.model_name,
        )

    def _load(self):
        if self._model is None or self._tokenizer is None:
            from transformers import AutoModelForSequenceClassification, AutoTokenizer

            device = self._resolve_device()
            logger.info("Loading news reranker model: %s on device=%s", self.model_name, device)
            self._tokenizer = AutoTokenizer.from_pretrained(self.model_name)
            self._model = AutoModelForSequenceClassification.from_pretrained(
                self.model_name,
                trust_remote_code=True,
            )
            self._model.eval()
            if device >= 0:
                self._model.to(f"cuda:{device}")
        return self._tokenizer, self._model

    def _score(self, query: str, articles: list[NewsCandidate]) -> list[float]:
        import torch

        tokenizer, model = self._load()
        encoded = tokenizer(
            [query for _ in articles],
            [article.text for article in articles],
            padding=True,
            truncation=True,
            max_length=settings.news_rerank_max_length,
            return_tensors="pt",
        )
        device = next(model.parameters()).device
        encoded = {key: value.to(device) for key, value in encoded.items()}
        with torch.no_grad():
            logits = model(**encoded).logits
        if logits.shape[-1] == 1:
            raw_scores = logits.squeeze(-1)
        else:
            raw_scores = logits[:, -1]
        return [float(_sigmoid(score)) for score in raw_scores.detach().cpu().tolist()]

    def _resolve_device(self) -> int:
        configured = settings.news_rerank_device
        if configured == "cpu":
            return -1
        if configured.startswith("cuda"):
            return 0
        if configured.isdigit():
            return int(configured)
        try:
            import torch

            return 0 if torch.cuda.is_available() else -1
        except Exception:  # noqa: BLE001 - torch import failure should not break fallback
            return -1


class AutoNewsReranker:
    """Use a cross-encoder when available and fall back to keyword ranking."""

    def __init__(self) -> None:
        self._hf = HuggingFaceNewsReranker()
        self._fallback = KeywordNewsReranker()
        self._disabled = settings.news_rerank_backend in {"none", "off", "keyword"}

    def rerank(
        self,
        query: str,
        articles: list[NewsCandidate],
        limit: int,
    ) -> RerankResult:
        if not self._disabled:
            try:
                return self._hf.rerank(query, articles, limit)
            except Exception as exc:  # noqa: BLE001 - keep crawling usable if model fails
                logger.warning("Falling back to keyword news reranker: %s", exc)
                self._disabled = True
        return self._fallback.rerank(query, articles, limit)


def build_news_reranker():
    backend = settings.news_rerank_backend
    if backend in {"none", "off", "keyword"}:
        return KeywordNewsReranker()
    if backend in {"hf", "huggingface"}:
        return HuggingFaceNewsReranker()
    return AutoNewsReranker()


def _tokenize(text: str) -> set[str]:
    return {token.strip("()\"' ").lower() for token in text.split() if token.strip("()\"' ")}


def _sigmoid(value: float) -> float:
    return 1.0 / (1.0 + math.exp(-value))
