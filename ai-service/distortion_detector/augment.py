"""합성 데이터 생성 + 비율 보존 전처리.

핵심 아이디어
-------------
정상 실내 사진만 모으면, 코드로 가로/세로를 다르게 늘려 "왜곡" 라벨을
무한히 만들 수 있다(라벨링 공짜). 다만 두 가지를 반드시 지킨다:

1. 정상(label 0)에도 *등방* 리사이즈 + JPEG 재압축을 섞는다.
   -> 모델이 "그냥 크기/압축 변화"가 아니라 "축마다 다른 비율 변화"만
      왜곡으로 학습하도록.
2. 모델 입력은 정사각 리사이즈가 아니라 *letterbox(비율 보존 패딩)* 로 만들고,
   원본 W/H 비율을 별도 피처로 넘긴다.
   -> 정사각 리사이즈는 균일 가로왜곡의 배수 f 를 캔버스 비율과 상쇄시켜
      원리적으로 못 잡는다. letterbox + 비율 피처로 그 구멍을 막는다.
"""

from __future__ import annotations

import io
import math
import random
from dataclasses import dataclass

from PIL import Image

INPUT_SIZE = 224


# --------------------------------------------------------------------------- #
# 기본 기하 변형
# --------------------------------------------------------------------------- #
def anisotropic_resize(img: Image.Image, fx: float, fy: float) -> Image.Image:
    """가로 fx, 세로 fy 배로 리샘플(보간). fx != fy 면 비율 왜곡."""
    w, h = img.size
    nw, nh = max(1, round(w * fx)), max(1, round(h * fy))
    return img.resize((nw, nh), Image.BICUBIC)


def center_crop_to_aspect(img: Image.Image, aspect_wh: float) -> Image.Image:
    """이미지를 목표 가로/세로 비율(aspect_wh = W/H)로 중앙 크롭."""
    w, h = img.size
    cur = w / h
    if cur > aspect_wh:          # 너무 넓음 -> 좌우 크롭
        nw = round(h * aspect_wh)
        x0 = (w - nw) // 2
        return img.crop((x0, 0, x0 + nw, h))
    else:                        # 너무 높음 -> 상하 크롭
        nh = round(w / aspect_wh)
        y0 = (h - nh) // 2
        return img.crop((0, y0, w, y0 + nh))


def jpeg_recompress(img: Image.Image, quality: int) -> Image.Image:
    buf = io.BytesIO()
    img.convert("RGB").save(buf, format="JPEG", quality=quality)
    buf.seek(0)
    return Image.open(buf).convert("RGB")


def letterbox(img: Image.Image, size: int = INPUT_SIZE, color=(114, 114, 114)) -> Image.Image:
    """비율을 유지한 채 size x size 캔버스에 맞춰 패딩. (정사각 리사이즈 금지)"""
    w, h = img.size
    scale = size / max(w, h)
    nw, nh = max(1, round(w * scale)), max(1, round(h * scale))
    resized = img.resize((nw, nh), Image.BICUBIC)
    canvas = Image.new("RGB", (size, size), color)
    canvas.paste(resized, ((size - nw) // 2, (size - nh) // 2))
    return canvas


# --------------------------------------------------------------------------- #
# 합성 샘플 생성
# --------------------------------------------------------------------------- #
@dataclass
class Sample:
    image: Image.Image      # letterbox 적용된 INPUT_SIZE x INPUT_SIZE
    aspect: float           # 모델에 줄 피처: log(W/H)  (업로드될 이미지 기준)
    label: int              # 0 = 정상, 1 = 왜곡
    meta: dict              # 디버깅/분석용


def make_normal(img: Image.Image) -> Sample:
    """정상 샘플: 등방 리사이즈 + JPEG 재압축(난이도/도메인 매칭)."""
    f = random.uniform(0.7, 1.15)
    out = anisotropic_resize(img, f, f)
    if random.random() < 0.8:
        out = jpeg_recompress(out, random.randint(60, 95))
    w, h = out.size
    return Sample(letterbox(out), math.log(w / h), 0,
                  {"mode": "normal", "iso_scale": round(f, 3)})


def make_distorted(img: Image.Image) -> Sample:
    """왜곡 샘플.

    mode='canvas' : 늘린 캔버스를 그대로 (W/H 비율이 변함 -> 비율 피처가 잡음)
    mode='crop'   : 늘린 뒤 원래 비율로 크롭 (캔버스 비율은 정상처럼 위장.
                    내부 물체 비율 + 리샘플링 흔적만 남는 어려운 케이스)
    """
    horizontal = random.random() < 0.5
    f = random.uniform(1.12, 1.40)          # 미세 왜곡 포함하려면 하한을 1.05로
    fx, fy = (f, 1.0) if horizontal else (1.0, f)

    orig_w, orig_h = img.size
    stretched = anisotropic_resize(img, fx, fy)

    mode = "canvas" if random.random() < 0.5 else "crop"
    if mode == "crop":
        stretched = center_crop_to_aspect(stretched, orig_w / orig_h)
    if random.random() < 0.8:
        stretched = jpeg_recompress(stretched, random.randint(60, 95))

    w, h = stretched.size
    return Sample(letterbox(stretched), math.log(w / h), 1,
                  {"mode": f"distort_{mode}",
                   "axis": "h" if horizontal else "v",
                   "factor": round(f, 3)})


def make_sample(img: Image.Image, p_distort: float = 0.5) -> Sample:
    img = img.convert("RGB")
    return make_distorted(img) if random.random() < p_distort else make_normal(img)
