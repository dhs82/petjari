"""뉴스 호재/악재/중립 분류 어댑터."""

from __future__ import annotations

import logging
import json
from dataclasses import dataclass
from pathlib import Path

from ..config import settings
from .schemas import SentimentLabel

logger = logging.getLogger(__name__)


@dataclass(frozen=True)
class SentimentResult:
    sentiment: SentimentLabel
    confidence: float
    backend: str
    model_name: str | None = None


_POSITIVE_WORDS = (
    "호재",
    "개통",
    "착공",
    "유치",
    "확정",
    "기대",
    "상승",
    "회복",
    "개발",
    "재개발",
    "재건축",
    "완화",
    "신설",
    "증가",
    "개선",
)

_NEGATIVE_WORDS = (
    "악재",
    "하락",
    "침체",
    "규제",
    "취소",
    "지연",
    "미분양",
    "침수",
    "범죄",
    "화재",
    "소음",
    "금리",
    "부담",
    "감소",
    "거래절벽",
)


class RuleBasedSentimentAnalyzer:
    """Hugging Face 모델이 없을 때 쓰는 deterministic fallback."""

    backend_name = "rule"
    model_name = None

    def classify(self, text: str) -> SentimentResult:
        normalized = text.lower()
        positive = sum(1 for word in _POSITIVE_WORDS if word.lower() in normalized)
        negative = sum(1 for word in _NEGATIVE_WORDS if word.lower() in normalized)
        score = positive - negative
        if score > 0:
            return SentimentResult("POSITIVE", min(0.9, 0.58 + score * 0.08), self.backend_name)
        if score < 0:
            return SentimentResult("NEGATIVE", min(0.9, 0.58 + abs(score) * 0.08), self.backend_name)
        return SentimentResult("NEUTRAL", 0.62, self.backend_name)


class HuggingFaceSentimentAnalyzer:
    """FISA/klue-roberta 계열 뉴스 감성 모델을 lazy-load하는 어댑터."""

    backend_name = "huggingface"

    def __init__(self, model_name: str | None = None) -> None:
        self.lora_adapter_path = settings.news_sentiment_lora_adapter_path
        self.base_model_name = self._resolve_base_model_name(model_name)
        self.model_name = self._display_model_name()
        self._pipeline = None

    def _load(self):
        if self._pipeline is None:
            from transformers import AutoModelForSequenceClassification, AutoTokenizer, pipeline

            device = self._resolve_device()
            logger.info("Loading news sentiment model: %s on device=%s", self.model_name, device)
            tokenizer = AutoTokenizer.from_pretrained(self.base_model_name)
            model = AutoModelForSequenceClassification.from_pretrained(
                self.base_model_name,
                num_labels=3,
                id2label={0: "NEGATIVE", 1: "NEUTRAL", 2: "POSITIVE"},
                label2id={"NEGATIVE": 0, "NEUTRAL": 1, "POSITIVE": 2},
            )
            if self._has_lora_adapter():
                from peft import PeftModel

                logger.info("Loading news sentiment LoRA adapter: %s", self.lora_adapter_path)
                model = PeftModel.from_pretrained(model, self.lora_adapter_path)
                self.model_name = self._display_model_name(lora_active=True)
            self._pipeline = pipeline(
                "text-classification",
                model=model,
                tokenizer=tokenizer,
                device=device,
            )
        return self._pipeline

    def classify(self, text: str) -> SentimentResult:
        pipe = self._load()
        result = pipe(
            text,
            truncation=True,
            max_length=settings.news_sentiment_max_length,
        )[0]
        label = self._normalize_label(str(result.get("label", "")))
        confidence = float(result.get("score", 0.0))
        return SentimentResult(label, round(confidence, 4), self.backend_name, self.model_name)

    def _has_lora_adapter(self) -> bool:
        adapter_path = Path(self.lora_adapter_path)
        return adapter_path.is_dir() and (adapter_path / "adapter_config.json").is_file()

    def _resolve_base_model_name(self, explicit_model_name: str | None = None) -> str:
        if explicit_model_name:
            return explicit_model_name
        if not self._has_lora_adapter():
            return settings.news_sentiment_model
        adapter_config = Path(self.lora_adapter_path) / "adapter_config.json"
        try:
            data = json.loads(adapter_config.read_text(encoding="utf-8"))
            base_model = str(data.get("base_model_name_or_path") or "").strip()
            if base_model:
                return base_model
        except Exception as exc:  # noqa: BLE001 - config read failure should not break fallback
            logger.warning("Could not read LoRA adapter base model from %s: %s", adapter_config, exc)
        return settings.news_sentiment_lora_base_model

    def _display_model_name(self, lora_active: bool | None = None) -> str:
        active = self._has_lora_adapter() if lora_active is None else lora_active
        if not active:
            return self.base_model_name
        return f"{self.base_model_name}+lora:{self.lora_adapter_path}"

    def _normalize_label(self, label: str) -> SentimentLabel:
        normalized = label.strip().lower()
        if "pos" in normalized or "positive" in normalized or normalized in {"label_2", "2"}:
            return "POSITIVE"
        if "neg" in normalized or "negative" in normalized or normalized in {"label_0", "0"}:
            return "NEGATIVE"
        return "NEUTRAL"

    def _resolve_device(self) -> int:
        configured = settings.news_sentiment_device
        if configured == "cpu":
            return -1
        if configured.startswith("cuda"):
            return 0
        if configured.isdigit():
            return int(configured)
        try:
            import torch

            return 0 if torch.cuda.is_available() else -1
        except Exception:  # noqa: BLE001 - torch import failure should not break fallback path
            return -1


class AutoSentimentAnalyzer:
    """가능하면 Hugging Face를 쓰고 실패하면 룰 기반으로 계속 응답한다."""

    def __init__(self) -> None:
        self._hf = HuggingFaceSentimentAnalyzer()
        self._fallback = RuleBasedSentimentAnalyzer()
        self._disabled = settings.news_sentiment_backend == "rule"

    def classify(self, text: str) -> SentimentResult:
        if not self._disabled:
            try:
                return self._hf.classify(text)
            except Exception as exc:  # noqa: BLE001 - 모델 미설치/다운로드 실패 fallback
                logger.warning("Falling back to rule sentiment analyzer: %s", exc)
                self._disabled = True
        return self._fallback.classify(text)


def build_sentiment_analyzer():
    backend = settings.news_sentiment_backend
    if backend == "hf" or backend == "huggingface":
        return HuggingFaceSentimentAnalyzer()
    if backend == "rule":
        return RuleBasedSentimentAnalyzer()
    return AutoSentimentAnalyzer()
