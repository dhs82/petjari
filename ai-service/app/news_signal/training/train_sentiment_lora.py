"""Train a LoRA adapter for real-estate news sentiment classification."""

from __future__ import annotations

import argparse
import csv
import json
import random
from collections import Counter
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Iterable

from ...config import settings

LABEL_TO_ID = {"NEGATIVE": 0, "NEUTRAL": 1, "POSITIVE": 2}
ID_TO_LABEL = {value: key for key, value in LABEL_TO_ID.items()}


@dataclass(frozen=True)
class SentimentExample:
    text: str
    label: str


class EncodedSentimentDataset:
    def __init__(self, examples: list[SentimentExample], tokenizer, max_length: int) -> None:
        encoded = tokenizer(
            [example.text for example in examples],
            padding=True,
            truncation=True,
            max_length=max_length,
            return_tensors="pt",
        )
        encoded["labels"] = [LABEL_TO_ID[example.label] for example in examples]
        self._encoded = encoded

    def __len__(self) -> int:
        return len(self._encoded["labels"])

    def __getitem__(self, index: int) -> dict:
        import torch

        return {
            key: value[index] if hasattr(value, "__getitem__") else torch.tensor(value[index])
            for key, value in self._encoded.items()
        }


def train_lora_from_csv(
    dataset_csv: Path,
    *,
    output_dir: Path,
    metrics_output: Path | None = None,
    base_model_name: str | None = None,
    test_size: float = 0.2,
    random_state: int = 42,
    epochs: int = 3,
    batch_size: int = 16,
    learning_rate: float = 2e-4,
    weight_decay: float = 0.01,
    max_length: int | None = None,
    lora_r: int = 16,
    lora_alpha: int = 32,
    lora_dropout: float = 0.05,
    target_modules: tuple[str, ...] = ("query", "value"),
    device: str = "auto",
    fp16: bool | None = None,
) -> dict:
    examples = read_sentiment_csv(dataset_csv)
    _validate_label_coverage(example.label for example in examples)
    train_examples, eval_examples = _split_examples(
        examples,
        test_size=test_size,
        random_state=random_state,
    )

    import torch
    from peft import LoraConfig, TaskType, get_peft_model
    from torch.utils.data import DataLoader
    from transformers import AutoModelForSequenceClassification, AutoTokenizer

    resolved_model_name = base_model_name or settings.news_sentiment_lora_base_model
    resolved_max_length = max_length or settings.news_sentiment_max_length
    resolved_device = _resolve_device(device)
    use_fp16 = (
        torch.cuda.is_available() and resolved_device.type == "cuda"
        if fp16 is None
        else fp16 and resolved_device.type == "cuda"
    )

    tokenizer = AutoTokenizer.from_pretrained(resolved_model_name)
    model = AutoModelForSequenceClassification.from_pretrained(
        resolved_model_name,
        num_labels=len(LABEL_TO_ID),
        id2label=ID_TO_LABEL,
        label2id=LABEL_TO_ID,
        ignore_mismatched_sizes=True,
    )
    model = get_peft_model(
        model,
        LoraConfig(
            task_type=TaskType.SEQ_CLS,
            inference_mode=False,
            r=lora_r,
            lora_alpha=lora_alpha,
            lora_dropout=lora_dropout,
            target_modules=list(target_modules),
        ),
    )
    model.to(resolved_device)

    train_loader = DataLoader(
        EncodedSentimentDataset(train_examples, tokenizer, resolved_max_length),
        batch_size=batch_size,
        shuffle=True,
    )
    eval_loader = DataLoader(
        EncodedSentimentDataset(eval_examples, tokenizer, resolved_max_length),
        batch_size=batch_size,
        shuffle=False,
    )
    optimizer = torch.optim.AdamW(
        (param for param in model.parameters() if param.requires_grad),
        lr=learning_rate,
        weight_decay=weight_decay,
    )
    scaler = _make_grad_scaler(torch, resolved_device.type, use_fp16)
    history: list[dict[str, float | int]] = []

    for epoch in range(1, epochs + 1):
        model.train()
        total_loss = 0.0
        total_items = 0
        for batch in train_loader:
            batch = _to_device(batch, resolved_device)
            optimizer.zero_grad(set_to_none=True)
            with _autocast(torch, resolved_device.type, use_fp16):
                output = model(**batch)
                loss = output.loss
            scaler.scale(loss).backward()
            scaler.step(optimizer)
            scaler.update()
            total_loss += float(loss.detach().cpu()) * len(batch["labels"])
            total_items += len(batch["labels"])

        eval_metrics = _evaluate(model, eval_loader, resolved_device, use_fp16)
        history.append(
            {
                "epoch": epoch,
                "trainLoss": round(total_loss / max(total_items, 1), 6),
                **eval_metrics,
            }
        )

    output_dir.mkdir(parents=True, exist_ok=True)
    model.save_pretrained(output_dir)
    tokenizer.save_pretrained(output_dir)
    metrics_path = metrics_output or output_dir / "sentiment_lora_metrics.json"
    metrics = {
        "createdAt": datetime.now(timezone.utc).isoformat(),
        "dataset": str(dataset_csv),
        "baseModel": resolved_model_name,
        "outputDir": str(output_dir),
        "rowCount": len(examples),
        "trainRows": len(train_examples),
        "evalRows": len(eval_examples),
        "labelCounts": dict(Counter(example.label for example in examples)),
        "maxLength": resolved_max_length,
        "device": str(resolved_device),
        "fp16": use_fp16,
        "lora": {
            "r": lora_r,
            "alpha": lora_alpha,
            "dropout": lora_dropout,
            "targetModules": list(target_modules),
        },
        "history": history,
        "final": history[-1] if history else {},
    }
    metrics_path.write_text(json.dumps(metrics, ensure_ascii=False, indent=2), encoding="utf-8")
    return metrics


def read_sentiment_csv(path: Path) -> list[SentimentExample]:
    examples: list[SentimentExample] = []
    with path.open("r", encoding="utf-8-sig", newline="") as file:
        reader = csv.DictReader(file)
        for row in reader:
            label = normalize_label(_pick(row, "label", "sentiment", "target_sentiment"))
            text = _build_text(row)
            if label and text:
                examples.append(SentimentExample(text=text, label=label))
    if len(examples) < 6:
        raise ValueError("at least 6 labeled sentiment rows are recommended for LoRA training")
    return examples


def normalize_label(value: str) -> str | None:
    normalized = value.strip().lower()
    if normalized in {"positive", "pos", "up", "label_2", "2", "good"}:
        return "POSITIVE"
    if normalized in {"negative", "neg", "down", "label_0", "0", "bad"}:
        return "NEGATIVE"
    if normalized in {"neutral", "neu", "label_1", "1", "flat"}:
        return "NEUTRAL"
    if "호재" in normalized or "상승" in normalized:
        return "POSITIVE"
    if "악재" in normalized or "하락" in normalized:
        return "NEGATIVE"
    if "중립" in normalized or "보합" in normalized:
        return "NEUTRAL"
    return None


def _evaluate(model, loader, device, use_fp16: bool) -> dict[str, float]:
    import torch

    model.eval()
    total_loss = 0.0
    total_items = 0
    correct = 0
    with torch.no_grad():
        for batch in loader:
            batch = _to_device(batch, device)
            with _autocast(torch, device.type, use_fp16):
                output = model(**batch)
            logits = output.logits
            predictions = logits.argmax(dim=-1)
            labels = batch["labels"]
            correct += int((predictions == labels).sum().detach().cpu())
            total_loss += float(output.loss.detach().cpu()) * len(labels)
            total_items += len(labels)
    return {
        "evalLoss": round(total_loss / max(total_items, 1), 6),
        "evalAccuracy": round(correct / max(total_items, 1), 4),
    }


def _make_grad_scaler(torch, device_type: str, enabled: bool):
    return torch.amp.GradScaler(device_type, enabled=enabled)


def _autocast(torch, device_type: str, enabled: bool):
    return torch.amp.autocast(device_type, enabled=enabled)


def _split_examples(
    examples: list[SentimentExample],
    *,
    test_size: float,
    random_state: int,
) -> tuple[list[SentimentExample], list[SentimentExample]]:
    from sklearn.model_selection import train_test_split

    labels = [example.label for example in examples]
    counts = Counter(labels)
    eval_count = max(1, round(len(examples) * test_size))
    train_count = len(examples) - eval_count
    stratify = labels if min(counts.values()) >= 2 and train_count >= 3 and eval_count >= 3 else None
    train, eval_rows = train_test_split(
        examples,
        test_size=test_size,
        random_state=random_state,
        stratify=stratify,
    )
    return list(train), list(eval_rows)


def _validate_label_coverage(labels: Iterable[str]) -> None:
    counts = Counter(labels)
    missing = [label for label in LABEL_TO_ID if counts[label] == 0]
    if missing:
        raise ValueError(f"dataset must include NEGATIVE/NEUTRAL/POSITIVE labels. missing={missing}")


def _resolve_device(configured: str):
    import torch

    normalized = configured.lower()
    if normalized == "cpu":
        return torch.device("cpu")
    if normalized.startswith("cuda"):
        return torch.device("cuda:0")
    if normalized.isdigit():
        return torch.device(f"cuda:{normalized}")
    return torch.device("cuda:0" if torch.cuda.is_available() else "cpu")


def _to_device(batch: dict, device) -> dict:
    return {key: value.to(device) for key, value in batch.items()}


def _build_text(row: dict[str, str]) -> str:
    text = _pick(row, "text")
    if text:
        return text
    return "\n".join(
        part
        for part in (
            _pick(row, "title", "headline"),
            _pick(row, "summary", "description"),
            _pick(row, "content", "body"),
        )
        if part
    )


def _pick(row: dict[str, str], *names: str) -> str:
    for name in names:
        value = row.get(name)
        if value is not None and value.strip():
            return value.strip()
    return ""


def _target_modules(value: str) -> tuple[str, ...]:
    return tuple(module.strip() for module in value.split(",") if module.strip())


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset-csv", required=True, type=Path)
    parser.add_argument(
        "--output-dir",
        default=Path(settings.news_sentiment_lora_adapter_path),
        type=Path,
    )
    parser.add_argument("--metrics-output", default=None, type=Path)
    parser.add_argument("--base-model", default=settings.news_sentiment_lora_base_model)
    parser.add_argument("--test-size", default=0.2, type=float)
    parser.add_argument("--random-state", default=42, type=int)
    parser.add_argument("--epochs", default=3, type=int)
    parser.add_argument("--batch-size", default=16, type=int)
    parser.add_argument("--learning-rate", default=2e-4, type=float)
    parser.add_argument("--weight-decay", default=0.01, type=float)
    parser.add_argument("--max-length", default=settings.news_sentiment_max_length, type=int)
    parser.add_argument("--lora-r", default=16, type=int)
    parser.add_argument("--lora-alpha", default=32, type=int)
    parser.add_argument("--lora-dropout", default=0.05, type=float)
    parser.add_argument("--target-modules", default="query,value")
    parser.add_argument("--device", default="auto")
    parser.add_argument("--fp16", action="store_true")
    parser.add_argument("--no-fp16", action="store_true")
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    fp16 = None
    if args.fp16:
        fp16 = True
    if args.no_fp16:
        fp16 = False
    metrics = train_lora_from_csv(
        args.dataset_csv,
        output_dir=args.output_dir,
        metrics_output=args.metrics_output,
        base_model_name=args.base_model,
        test_size=args.test_size,
        random_state=args.random_state,
        epochs=args.epochs,
        batch_size=args.batch_size,
        learning_rate=args.learning_rate,
        weight_decay=args.weight_decay,
        max_length=args.max_length,
        lora_r=args.lora_r,
        lora_alpha=args.lora_alpha,
        lora_dropout=args.lora_dropout,
        target_modules=_target_modules(args.target_modules),
        device=args.device,
        fp16=fp16,
    )
    print(f"saved_lora_adapter={metrics['outputDir']}")
    print(f"eval_accuracy={metrics.get('final', {}).get('evalAccuracy')}")
    print(f"eval_loss={metrics.get('final', {}).get('evalLoss')}")


if __name__ == "__main__":
    main()
