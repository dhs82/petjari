"""A+B 보정 결합기(meta-classifier) 학습.

단순 OR 은 FPR 을 합쳐버린다(=26%). 대신 [cnn_prob, b_strength] 2피처로
로지스틱 회귀를 학습하고, 목표 FPR 에 맞춰 임계값을 잡는다.

val split 을 meta_train / meta_test 로 나눠 과적합 없이 평가.
결과는 checkpoints/meta.json 에 저장 -> infer.py 가 있으면 자동 사용.

사용법:
    python -m src.train_meta --data data/raw/indoorCVPR_09/Images --target-fpr 0.08
"""

from __future__ import annotations

import argparse
import json
import math
import os
import random

import numpy as np
import torch
from PIL import Image

from . import forensics
from .augment import (anisotropic_resize, center_crop_to_aspect, jpeg_recompress,
                      letterbox)
from .dataset import list_images
from .model import DistortionNet, preprocess
from .train import split_files


# ----- 샘플 생성 (정상 + 다양한 왜곡) -----
def gen_variants(img):
    """한 원본에서 (letterbox, aspect, raw_rgb, label, tag) 리스트 생성."""
    img = img.convert("RGB")
    w, h = img.size
    out = []

    def pack(pil, label, tag):
        ow, oh = pil.size
        out.append((letterbox(pil), math.log(ow / oh), np.asarray(pil), label, tag))

    pack(jpeg_recompress(img, random.randint(70, 95)), 0, "normal")
    for axis in ("h", "v"):
        for factor in (1.12, 1.22, 1.33):
            for mode in ("canvas", "crop"):
                fx, fy = (factor, 1.0) if axis == "h" else (1.0, factor)
                d = anisotropic_resize(img, fx, fy)
                if mode == "crop":
                    d = center_crop_to_aspect(d, w / h)
                pack(jpeg_recompress(d, random.randint(70, 95)), 1, f"{axis}{factor}{mode}")
    return out


# ----- numpy 로지스틱 회귀 -----
def fit_lr(X, y, iters=3000, lr=0.3):
    mu, sd = X.mean(0), X.std(0) + 1e-9
    Xs = (X - mu) / sd
    Xb = np.hstack([Xs, np.ones((len(Xs), 1))])
    w = np.zeros(Xb.shape[1])
    for _ in range(iters):
        p = 1 / (1 + np.exp(-Xb @ w))
        w -= lr * (Xb.T @ (p - y)) / len(y)
    return w, mu, sd


def lr_score(X, w, mu, sd):
    Xs = (X - mu) / sd
    Xb = np.hstack([Xs, np.ones((len(Xs), 1))])
    return 1 / (1 + np.exp(-Xb @ w))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", required=True)
    ap.add_argument("--ckpt", default="checkpoints/distortion.pt")
    ap.add_argument("--out", default="checkpoints/meta.json")
    ap.add_argument("--n", type=int, default=400, help="사용할 원본 수")
    ap.add_argument("--target-fpr", type=float, default=0.08)
    args = ap.parse_args()

    dev = "cuda" if torch.cuda.is_available() else "cpu"
    model = DistortionNet(pretrained=False).to(dev)
    model.load_state_dict(torch.load(args.ckpt, map_location=dev)["model"])
    model.eval()

    _, val = split_files(list_images(args.data))
    files = random.Random(0).sample(val, min(args.n, len(val)))
    rnd = random.Random(1)
    rnd.shuffle(files)
    cut = int(len(files) * 0.7)
    train_files, test_files = files[:cut], files[cut:]

    @torch.no_grad()
    def features(variants):
        """variants -> (X[n,2], y[n], tags). 피처: [cnn_prob, b_strength]."""
        lbs = torch.stack([preprocess(v[0]) for v in variants]).to(dev)
        asp = torch.tensor([v[1] for v in variants], dtype=torch.float32, device=dev)
        probs = model.predict_proba(lbs, asp).cpu().numpy()
        rows, ys, tags = [], [], []
        for i, v in enumerate(variants):
            fb = forensics.analyze(v[2])
            rows.append([float(probs[i]), fb.strength])
            ys.append(v[3]); tags.append(v[4])
        return np.array(rows), np.array(ys, dtype=float), tags

    def build(file_list):
        Xs, ys, tags = [], [], []
        for f in file_list:
            try:
                vs = gen_variants(Image.open(f))
            except Exception:
                continue
            X, y, t = features(vs)
            Xs.append(X); ys.append(y); tags += t
        return np.vstack(Xs), np.concatenate(ys), tags

    print(f"피처 추출: train={len(train_files)} test={len(test_files)} 원본 ...")
    Xtr, ytr, _ = build(train_files)
    Xte, yte, tte = build(test_files)

    w, mu, sd = fit_lr(Xtr, ytr)

    # 목표 FPR 에 맞춰 임계값: train 정상 점수 분포의 (1-fpr) 분위
    s_tr = lr_score(Xtr, w, mu, sd)
    neg = s_tr[ytr == 0]
    thr = float(np.quantile(neg, 1 - args.target_fpr))

    # test 평가
    s_te = lr_score(Xte, w, mu, sd)
    pred = (s_te >= thr).astype(int)
    fpr = pred[yte == 0].mean()
    rec = pred[yte == 1].mean()
    print(f"\n[meta-classifier]  thr={thr:.3f}")
    print(f"  test FPR(정상 오탐) = {fpr:.3f}   test recall(왜곡 탐지) = {rec:.3f}")

    # 버킷별 recall
    tags_arr = np.array(tte)
    print("\n  버킷별 recall:")
    for mode in ("canvas", "crop"):
        for factor in ("1.12", "1.22", "1.33"):
            m = np.array([(("h" + factor + mode) in t or ("v" + factor + mode) in t)
                          for t in tags_arr])
            if m.sum():
                print(f"    {mode:7} x{factor}: {pred[m].mean():.3f}")

    os.makedirs(os.path.dirname(args.out) or ".", exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as fp:
        json.dump({"w": w.tolist(), "mu": mu.tolist(), "sd": sd.tolist(),
                   "threshold": thr, "features": ["cnn_prob", "b_strength"],
                   "target_fpr": args.target_fpr}, fp, indent=2)
    print(f"\n  saved -> {args.out}")


if __name__ == "__main__":
    main()
