"""B 분기: 축별 고주파 에너지 비대칭으로 한 축 늘림(스트레치) 탐지.

원리 (실측으로 검증됨)
---------------------
한 축을 보간으로 늘리면 그 축이 저역통과(흐려짐) 처리돼 고주파 디테일이 준다.
=> 가로/세로 1차 미분 에너지를 비교한 hf_ratio 로 늘린 축을 가린다.

    hf_ratio = (가로HF - 세로HF) / (가로HF + 세로HF)
      < 0 : 가로가 상대적으로 흐림  -> 가로로 늘림  (매물 "넓어보이기" 사기)
      > 0 : 세로가 상대적으로 흐림  -> 세로로 늘림
      ~ 0 : 정상

실측(Indoor67, factor 1.3, JPEG q85): 정상 mean≈0±0.2, 가로늘림≈-0.29, 세로늘림≈+0.22.

주의(정직하게)
--------------
- 단일 이미지의 자연적 비대칭(가로줄 많은 사진 등)이 노이즈로 섞인다(std≈0.2).
  그래서 B 는 단독 판정이 아니라 A 와 결합해 쓰고, 강도가 약하면 보류한다.
- 정확한 배수(scale)는 안 준다. 배수/설명은 A·C 가 보강.
- 폐기: 기존 Gallagher 2차차분 주기성은 JPEG 사진에서 분리력이 없어 제거함.
"""

from __future__ import annotations

from dataclasses import dataclass

import numpy as np

# 의심으로 보는 |hf_ratio| 하한. 0.30 이면 정상 오탐 ~13%, 가로1.3x 포착 ~48%.
TH_RATIO = 0.30


def _gray(image_rgb: np.ndarray) -> np.ndarray:
    a = np.asarray(image_rgb, dtype=np.float64)
    if a.ndim == 3:
        a = a[..., :3] @ np.array([0.299, 0.587, 0.114])
    return a


def _hf_energy(gray: np.ndarray, axis: int) -> float:
    """axis 방향 1차 미분 제곱 에너지 = 그 축의 고주파 디테일량."""
    d = np.diff(gray, axis=axis)
    return float(np.mean(d * d))


@dataclass
class ForensicResult:
    hf_ratio: float          # (가로HF - 세로HF)/합. 음수=가로늘림, 양수=세로늘림
    stretched_axis: str      # 'h' | 'v' | 'none'
    strength: float          # 0~1 의심 강도 (|hf_ratio| 정규화)

    def as_dict(self) -> dict:
        return {
            "hf_ratio": round(self.hf_ratio, 3),
            "stretched_axis": self.stretched_axis,
            "strength": round(self.strength, 3),
        }


def analyze(image_rgb: np.ndarray) -> ForensicResult:
    """image_rgb: HxWx3 ndarray."""
    g = _gray(image_rgb)
    h_hf = _hf_energy(g, axis=1)     # 가로(열) 방향 디테일
    v_hf = _hf_energy(g, axis=0)     # 세로(행) 방향 디테일
    ratio = (h_hf - v_hf) / (h_hf + v_hf + 1e-9)

    if ratio <= -TH_RATIO:
        axis = "h"                   # 가로가 흐림 -> 가로로 늘림
    elif ratio >= TH_RATIO:
        axis = "v"
    else:
        axis = "none"

    strength = float(min(1.0, abs(ratio) / 0.45))
    return ForensicResult(ratio, axis, strength)
