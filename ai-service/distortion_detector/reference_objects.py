"""C 분기: YOLO 검출 물체의 비율 이상 검사 (가장 설명력 높은 신호).

이미 띄워둔 YOLO 가 검출한 박스를 받아, '실제로 비율이 고정된 물체'의
관측 가로/세로 비율을 표준값과 비교한다. 예: 표준 실내 문은 폭:높이 ≈ 0.9m:2.0m
이므로 W/H ≈ 0.45. 관측 W/H 가 0.58 이면 가로로 약 1.3배 늘어난 것.

YOLO 출력 연동
-------------
detections 는 dict 리스트로 받는다:
    {"cls": "door", "x1":.., "y1":.., "x2":.., "y2":.., "conf":..}
cls 이름은 너의 YOLO 라벨에 맞춰 REFERENCE_RATIOS 키를 수정하면 된다.
"""

from __future__ import annotations

import statistics
from dataclasses import dataclass, field

# 표준 물체의 폭/높이(W/H) 기대값. 값은 YOLO 클래스명에 맞게 조정.
#   door  : 표준 실내문 0.9 x 2.0 m
#   outlet: 듀플렉스 콘센트 (세로형) ~ 0.7
#   switch: 스위치 플레이트 ~ 0.6
# tol 은 허용 오차(상대). 클수록 보수적(오탐 적고 미탐 많음).
REFERENCE_RATIOS: dict[str, dict] = {
    "door":   {"wh": 0.45, "tol": 0.18},
    "outlet": {"wh": 0.70, "tol": 0.25},
    "switch": {"wh": 0.60, "tol": 0.25},
}


@dataclass
class ReferenceResult:
    n_used: int                    # 판정에 쓴 기준물체 수
    est_h_stretch: float           # 추정 가로 배수 (1.0=정상, >1=가로로 늘어남)
    per_object: list = field(default_factory=list)

    def as_dict(self) -> dict:
        return {
            "n_used": self.n_used,
            "est_h_stretch": round(self.est_h_stretch, 3),
            "per_object": self.per_object,
        }


def analyze(detections: list[dict]) -> ReferenceResult:
    """detections 의 기준물체로 가로 왜곡 배수를 추정.

    물체의 W/H 가 기대값보다 크면 가로로 늘어난 것:
        stretch_h = observed_wh / expected_wh
    여러 물체의 중앙값으로 안정화한다.
    """
    estimates: list[float] = []
    per_object: list[dict] = []

    for d in detections or []:
        ref = REFERENCE_RATIOS.get(str(d.get("cls", "")).lower())
        if ref is None:
            continue
        w = float(d["x2"]) - float(d["x1"])
        h = float(d["y2"]) - float(d["y1"])
        if w <= 1 or h <= 1:
            continue
        obs = w / h
        stretch = obs / ref["wh"]              # >1: 가로로 퍼짐, <1: 세로로 퍼짐
        # 허용오차 안이면 정상(1.0)으로 본다.
        if abs(stretch - 1.0) <= ref["tol"]:
            stretch = 1.0
        estimates.append(stretch)
        per_object.append({
            "cls": d.get("cls"),
            "observed_wh": round(obs, 3),
            "expected_wh": ref["wh"],
            "stretch_h": round(stretch, 3),
        })

    if not estimates:
        return ReferenceResult(0, 1.0, [])

    return ReferenceResult(len(estimates), float(statistics.median(estimates)), per_object)
