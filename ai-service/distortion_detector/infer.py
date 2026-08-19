"""A + B + C 결합 추론 + 사람이 읽을 reason 생성.

결합 정책
---------
A(cnn_prob) + B(b_strength) 는 보정된 meta-classifier(checkpoints/meta.json,
train_meta.py 로 학습)로 묶는다. 목표 FPR 에 맞춰 임계값이 정해져 단순 OR 보다
정상 오탐이 훨씬 낮다. meta.json 이 없으면 단순 임계 규칙으로 폴백한다.
C(YOLO 기준물체) 는 부가 신호로, 강하게 잡히면 결과를 왜곡으로 올린다(override).
"""

from __future__ import annotations

import json
import os
from dataclasses import dataclass, field

import numpy as np
import torch
from PIL import Image

from . import forensics, reference_objects
from .augment import letterbox
from .model import DistortionNet, preprocess

# 폴백 임계값 (meta.json 없을 때만 사용)
TH_CNN = 0.5            # A: 왜곡 확률
TH_BSTR = 0.66         # B: 축 비대칭 강도 (|hf_ratio|>=0.30 -> strength>=0.66)
TH_REF = 0.15          # C: 기준물체 추정 배수의 1.0 이탈 (15%)


def _load_meta(ckpt_path: str):
    """체크포인트와 같은 폴더의 meta.json 로드(없으면 None)."""
    path = os.path.join(os.path.dirname(ckpt_path) or ".", "meta.json")
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as f:
        m = json.load(f)
    m["w"] = np.array(m["w"]); m["mu"] = np.array(m["mu"]); m["sd"] = np.array(m["sd"])
    return m


@dataclass
class Detector:
    model: DistortionNet
    device: str = "cpu"
    meta: dict | None = None

    @classmethod
    def load(cls, ckpt_path: str, device: str | None = None) -> "Detector":
        device = device or ("cuda" if torch.cuda.is_available() else "cpu")
        model = DistortionNet(pretrained=False).to(device)
        state = torch.load(ckpt_path, map_location=device)
        model.load_state_dict(state["model"])
        model.eval()
        return cls(model, device, _load_meta(ckpt_path))

    def _meta_score(self, cnn_prob: float, b_strength: float) -> float:
        """meta-classifier 확률 점수 (0~1)."""
        m = self.meta
        x = (np.array([cnn_prob, b_strength]) - m["mu"]) / m["sd"]
        z = float(np.dot(m["w"][:-1], x) + m["w"][-1])
        return 1.0 / (1.0 + np.exp(-z))

    # ----- A 분기 -----
    def _cnn_prob(self, pil: Image.Image) -> tuple[float, float]:
        import math
        w, h = pil.size
        aspect = math.log(w / h)
        x = preprocess(letterbox(pil.convert("RGB"))).unsqueeze(0).to(self.device)
        a = torch.tensor([aspect], dtype=torch.float32, device=self.device)
        prob = float(self.model.predict_proba(x, a).item())
        return prob, aspect

    def detect(self, pil: Image.Image, yolo_detections: list | None = None) -> dict:
        prob, _ = self._cnn_prob(pil)
        fb = forensics.analyze(np.asarray(pil.convert("RGB")))
        rc = reference_objects.analyze(yolo_detections or [])

        b_active = fb.stretched_axis != "none"
        c_flag = rc.n_used > 0 and abs(rc.est_h_stretch - 1.0) > TH_REF

        if self.meta is not None:
            # A+B 보정 결합기 (목표 FPR 에 맞춘 임계값)
            score = self._meta_score(prob, fb.strength)
            ab_flag = score >= self.meta["threshold"]
        else:
            # 폴백: 단순 OR
            score = max(prob, fb.strength)
            ab_flag = prob > TH_CNN or (fb.strength >= TH_BSTR and b_active)

        a_flag = prob > TH_CNN
        b_flag = ab_flag and b_active and fb.strength >= TH_BSTR
        distorted = bool(ab_flag or c_flag)     # C 는 부가 override

        return {
            "distorted": distorted,
            "score": round(float(score), 3),
            "signals": {"A_cnn": bool(a_flag), "B_forensic": bool(b_flag), "C_reference": bool(c_flag)},
            "cnn_prob": round(prob, 3),
            "forensic": fb.as_dict(),
            "reference": rc.as_dict(),
            "reason": _build_reason(prob, fb, rc, a_flag, b_active and fb.strength >= TH_BSTR, c_flag),
        }


def _build_reason(prob, fb, rc, a, b, c) -> str:
    parts: list[str] = []
    # C 가 가장 설명력 높으니 먼저
    if c and rc.n_used:
        axis = "가로" if rc.est_h_stretch > 1 else "세로"
        factor = rc.est_h_stretch if rc.est_h_stretch > 1 else 1.0 / rc.est_h_stretch
        parts.append(f"기준물체({rc.n_used}개) 기준 {axis}로 약 {factor:.2f}배 늘어남")
    if b:
        axis = {"h": "가로", "v": "세로"}.get(fb.stretched_axis, "한 축")
        parts.append(f"{axis} 방향 디테일 손실 감지(강도 {fb.strength:.2f})")
    if a:
        parts.append(f"CNN 왜곡 확률 {prob:.0%}")
    if not parts:
        return "비율 왜곡 징후 없음"
    return " · ".join(parts)
