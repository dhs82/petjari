"""Semantic embedding features for regional news price prediction."""

from __future__ import annotations

import logging
from dataclasses import dataclass
from typing import Any

from ..config import settings

logger = logging.getLogger(__name__)

SEMANTIC_FEATURE_NAMES: tuple[str, ...] = (
    "semantic_transport_score",
    "semantic_development_score",
    "semantic_regulation_score",
    "semantic_risk_score",
    "semantic_supply_score",
    "semantic_market_score",
    "semantic_neutral_score",
)

_ANCHOR_TEXTS: tuple[str, ...] = (
    "교통 개발 지하철 GTX 철도 역세권 도로 개통 환승 호재",
    "재개발 재건축 도시개발 정비사업 상권 개발 공원 조성 호재",
    "부동산 규제 대출 금리 세금 토지거래허가 전매 제한 실거주 의무",
    "침수 범죄 화재 소음 사고 악취 붕괴 지연 취소 기피시설 악재",
    "아파트 입주 공급 분양 미분양 청약 신축 임대주택 물량",
    "매매가 전세가 거래량 실거래 상승 하락 매수 매도 부동산 시장",
    "지역 일반 소식 행정 문화 생활 정보 중립 뉴스",
)


@dataclass(frozen=True)
class EmbeddingFeatureResult:
    features: list[float]
    backend: str
    model_name: str | None = None


class ZeroEmbeddingFeatureExtractor:
    """Fallback extractor that preserves a stable feature schema."""

    backend_name = "none"
    model_name = None

    def extract(self, texts: list[str]) -> EmbeddingFeatureResult:
        return EmbeddingFeatureResult(
            features=[0.0 for _ in SEMANTIC_FEATURE_NAMES],
            backend=self.backend_name,
            model_name=self.model_name,
        )


class HuggingFaceEmbeddingFeatureExtractor:
    """Encode articles and compare them to real-estate semantic anchors."""

    backend_name = "huggingface"

    def __init__(self, model_name: str | None = None) -> None:
        self.model_name = model_name or settings.news_embedding_model
        self._sentence_model = None
        self._tokenizer = None
        self._model = None
        self._anchor_embeddings = None

    def extract(self, texts: list[str]) -> EmbeddingFeatureResult:
        if not texts:
            return EmbeddingFeatureResult(
                features=[0.0 for _ in SEMANTIC_FEATURE_NAMES],
                backend=self.backend_name,
                model_name=self.model_name,
            )
        article_embeddings = self._encode([self._format_passage(text) for text in texts])
        anchor_embeddings = self._anchors()
        similarities = article_embeddings @ anchor_embeddings.T
        semantic_scores = similarities.mean(dim=0).detach().cpu().tolist()
        return EmbeddingFeatureResult(
            features=[round(float(score), 6) for score in semantic_scores],
            backend=self.backend_name,
            model_name=self.model_name,
        )

    def _load_sentence_transformer(self) -> Any | None:
        if self._sentence_model is None:
            try:
                from sentence_transformers import SentenceTransformer

                device = self._resolve_device()
                device_name = f"cuda:{device}" if device >= 0 else "cpu"
                logger.info(
                    "Loading sentence embedding model: %s on device=%s",
                    self.model_name,
                    device_name,
                )
                self._sentence_model = SentenceTransformer(
                    self.model_name,
                    device=device_name,
                    trust_remote_code=True,
                )
            except Exception as exc:  # noqa: BLE001 - fallback to plain transformers
                logger.warning(
                    "SentenceTransformer load failed, using AutoModel fallback: %s",
                    exc,
                )
                self._sentence_model = False
        return self._sentence_model if self._sentence_model is not False else None

    def _load_transformer(self):
        if self._model is None or self._tokenizer is None:
            from transformers import AutoModel, AutoTokenizer

            device = self._resolve_device()
            logger.info(
                "Loading transformer embedding model: %s on device=%s",
                self.model_name,
                device,
            )
            self._tokenizer = AutoTokenizer.from_pretrained(self.model_name)
            self._model = AutoModel.from_pretrained(self.model_name, trust_remote_code=True)
            self._model.eval()
            if device >= 0:
                self._model.to(f"cuda:{device}")
        return self._tokenizer, self._model

    def _encode(self, texts: list[str]):
        import torch
        import torch.nn.functional as functional

        sentence_model = self._load_sentence_transformer()
        if sentence_model is not None:
            return sentence_model.encode(
                texts,
                convert_to_tensor=True,
                normalize_embeddings=True,
                show_progress_bar=False,
            )

        tokenizer, model = self._load_transformer()
        encoded = tokenizer(
            texts,
            padding=True,
            truncation=True,
            max_length=settings.news_embedding_max_length,
            return_tensors="pt",
        )
        device = next(model.parameters()).device
        encoded = {key: value.to(device) for key, value in encoded.items()}
        with torch.no_grad():
            output = model(**encoded)
        embeddings = _average_pool(output.last_hidden_state, encoded["attention_mask"])
        return functional.normalize(embeddings, p=2, dim=1)

    def _anchors(self):
        if self._anchor_embeddings is None:
            self._anchor_embeddings = self._encode(
                [self._format_query(anchor) for anchor in _ANCHOR_TEXTS]
            )
        return self._anchor_embeddings

    def _resolve_device(self) -> int:
        configured = settings.news_embedding_device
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

    def _format_passage(self, text: str) -> str:
        if "e5" in self.model_name.lower():
            return f"passage: {text}"
        return text

    def _format_query(self, text: str) -> str:
        if "e5" in self.model_name.lower():
            return f"query: {text}"
        return text


class AutoEmbeddingFeatureExtractor:
    """Use Hugging Face embeddings when available and fall back to zero features."""

    def __init__(self) -> None:
        self._hf = HuggingFaceEmbeddingFeatureExtractor()
        self._fallback = ZeroEmbeddingFeatureExtractor()
        self._disabled = settings.news_embedding_backend in {"none", "zero", "off"}

    def extract(self, texts: list[str]) -> EmbeddingFeatureResult:
        if not self._disabled:
            try:
                return self._hf.extract(texts)
            except Exception as exc:  # noqa: BLE001 - keep serving if model download/load fails
                logger.warning("Falling back to zero embedding features: %s", exc)
                self._disabled = True
        return self._fallback.extract(texts)


def build_embedding_feature_extractor():
    backend = settings.news_embedding_backend
    if backend in {"none", "zero", "off"}:
        return ZeroEmbeddingFeatureExtractor()
    if backend in {"hf", "huggingface"}:
        return HuggingFaceEmbeddingFeatureExtractor()
    return AutoEmbeddingFeatureExtractor()


def _average_pool(last_hidden_state, attention_mask):
    masked = last_hidden_state.masked_fill(~attention_mask[..., None].bool(), 0.0)
    return masked.sum(dim=1) / attention_mask.sum(dim=1)[..., None]
