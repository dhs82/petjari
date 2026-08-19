"""A 분기 학습 스크립트.

사용법:
    python -m src.train --data data/normal --epochs 8 --out checkpoints/distortion.pt

평가 포인트(중요):
  - 전체 정확도뿐 아니라 'crop 모드(캔버스 위장) 왜곡'과 '미세 왜곡' 구간을
    따로 보는 게 좋다. 그 구간이 A 단독의 한계 구간이고, B/C 가 메우는 곳이다.
"""

from __future__ import annotations

import argparse
import os
import random

import torch
from torch.utils.data import DataLoader

from .dataset import DistortionDataset, list_images
from .model import DistortionNet


def split_files(files: list[str], val_ratio: float = 0.15, seed: int = 42):
    rnd = random.Random(seed)
    files = files[:]
    rnd.shuffle(files)
    n_val = max(1, int(len(files) * val_ratio))
    return files[n_val:], files[:n_val]


@torch.no_grad()
def evaluate(model, loader, device) -> dict:
    model.eval()
    tp = tn = fp = fn = 0
    for x, aspect, y in loader:
        x, aspect = x.to(device), aspect.to(device)
        p = model.predict_proba(x, aspect).cpu()
        pred = (p > 0.5).float()
        tp += int(((pred == 1) & (y == 1)).sum())
        tn += int(((pred == 0) & (y == 0)).sum())
        fp += int(((pred == 1) & (y == 0)).sum())
        fn += int(((pred == 0) & (y == 1)).sum())
    total = tp + tn + fp + fn
    acc = (tp + tn) / total if total else 0.0
    prec = tp / (tp + fp) if (tp + fp) else 0.0
    rec = tp / (tp + fn) if (tp + fn) else 0.0
    return {"acc": acc, "precision": prec, "recall": rec,
            "tp": tp, "tn": tn, "fp": fp, "fn": fn}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", required=True, help="정상 이미지 폴더")
    ap.add_argument("--epochs", type=int, default=8)
    ap.add_argument("--batch", type=int, default=32)
    ap.add_argument("--lr", type=float, default=3e-4)
    ap.add_argument("--out", default="checkpoints/distortion.pt")
    ap.add_argument("--workers", type=int, default=4)
    args = ap.parse_args()

    device = "cuda" if torch.cuda.is_available() else "cpu"
    files = list_images(args.data)
    if not files:
        raise SystemExit(f"이미지를 못 찾음: {args.data}")
    train_files, val_files = split_files(files)
    print(f"train={len(train_files)}  val={len(val_files)}  device={device}")

    train_ds = DistortionDataset(train_files)
    val_ds = DistortionDataset(val_files)
    train_dl = DataLoader(train_ds, batch_size=args.batch, shuffle=True,
                          num_workers=args.workers, drop_last=True)
    val_dl = DataLoader(val_ds, batch_size=args.batch, num_workers=args.workers)

    model = DistortionNet(pretrained=True).to(device)
    opt = torch.optim.AdamW(model.parameters(), lr=args.lr, weight_decay=1e-4)
    loss_fn = torch.nn.BCEWithLogitsLoss()

    best = -1.0
    for epoch in range(1, args.epochs + 1):
        model.train()
        running = 0.0
        for i, (x, aspect, y) in enumerate(train_dl):
            x, aspect, y = x.to(device), aspect.to(device), y.to(device)
            opt.zero_grad()
            logits = model(x, aspect)
            loss = loss_fn(logits, y)
            loss.backward()
            opt.step()
            running += loss.item()
            if i % 50 == 0:
                print(f"  ep{epoch} it{i} loss={loss.item():.4f}")
        metrics = evaluate(model, val_dl, device)
        print(f"[epoch {epoch}] train_loss={running/len(train_dl):.4f}  val={metrics}")

        if metrics["acc"] > best:
            best = metrics["acc"]
            os.makedirs(os.path.dirname(args.out) or ".", exist_ok=True)
            torch.save({"model": model.state_dict(), "metrics": metrics}, args.out)
            print(f"  saved -> {args.out} (acc={best:.4f})")


if __name__ == "__main__":
    main()
