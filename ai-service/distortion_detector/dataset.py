"""학습용 Dataset. 정상 이미지 폴더에서 온더플라이로 정상/왜곡 샘플을 생성.

폴더 구조 (라벨 불필요 — 정상 사진만 모으면 됨):
    data/normal/*.jpg

split 누수 방지: 같은 *원본 파일*이 train/val 에 동시에 들어가지 않도록
파일 경로 단위로 split 한 뒤 각각 Dataset 에 넘긴다.
"""

from __future__ import annotations

import glob
import os

import torch
from PIL import Image
from torch.utils.data import Dataset

from .augment import make_sample
from .model import preprocess


def list_images(root: str) -> list[str]:
    exts = ("*.jpg", "*.jpeg", "*.png", "*.webp")
    files: list[str] = []
    for e in exts:
        files += glob.glob(os.path.join(root, "**", e), recursive=True)
    return sorted(files)


class DistortionDataset(Dataset):
    def __init__(self, files: list[str], p_distort: float = 0.5):
        self.files = files
        self.p_distort = p_distort

    def __len__(self) -> int:
        return len(self.files)

    def __getitem__(self, idx: int):
        try:
            img = Image.open(self.files[idx])
            s = make_sample(img, self.p_distort)
        except Exception:
            # 깨진 파일은 인접 인덱스로 대체
            img = Image.open(self.files[(idx + 1) % len(self.files)])
            s = make_sample(img, self.p_distort)
        x = preprocess(s.image)
        aspect = torch.tensor(s.aspect, dtype=torch.float32)
        y = torch.tensor(float(s.label), dtype=torch.float32)
        return x, aspect, y
