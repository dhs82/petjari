"""매물 사진에서 가전/가구 옵션을 인식하는 YOLO 추론기.

단일 커스텀 모델(best.pt)이 6개 클래스를 모두 담당한다.
  refrigerator · microwave · tv · bed · washing_machine · air_conditioner

반환 옵션 코드는 백엔드 PropertyOption ENUM 과 1:1 로 맞춘다.
"""

from __future__ import annotations

import io
import logging
from dataclasses import dataclass

from .config import settings

logger = logging.getLogger(__name__)

# 옵션 코드 ↔ 한국어 라벨 (백엔드 ENUM 과 동일한 코드 사용)
OPTION_LABELS_KO: dict[str, str] = {
    "REFRIGERATOR": "냉장고",
    "MICROWAVE": "전자레인지",
    "TV": "TV",
    "BED": "침대",
    "WASHER": "세탁기",
    "AIR_CONDITIONER": "에어컨",
}

# best.pt 클래스명 → 옵션 코드 (단일 통합 모델, 6클래스)
_LABEL_TO_OPTION: dict[str, str] = {
    "refrigerator": "REFRIGERATOR",
    "microwave": "MICROWAVE",
    "tv": "TV",
    "bed": "BED",
    "washing_machine": "WASHER",
    "air_conditioner": "AIR_CONDITIONER",
}


@dataclass(frozen=True)
class Detection:
    option: str
    label_ko: str
    confidence: float


class ApplianceDetector:
    """프로세스 1회 로드 후 재사용하는 추론기 (모델 로딩은 비용이 큼)."""

    def __init__(self) -> None:
        try:
            from ultralytics import YOLO
        except ImportError as exc:
            raise RuntimeError(
                "가전·가구 탐지 의존성(ultralytics/Pillow)이 설치되지 않았습니다."
            ) from exc
        logger.info("Loading appliance model: %s", settings.appliance_model_path)
        self._model = YOLO(settings.appliance_model_path)
        self._conf = settings.conf_threshold

    def detect_image(self, image_bytes: bytes) -> list[Detection]:
        """이미지 한 장에서 옵션을 탐지해 신뢰도 내림차순으로 반환."""
        try:
            from PIL import Image
        except ImportError as exc:
            raise RuntimeError("이미지 디코딩 의존성(Pillow)이 설치되지 않았습니다.") from exc
        image = Image.open(io.BytesIO(image_bytes)).convert("RGB")
        best: dict[str, float] = {}
        result = self._model.predict(image, verbose=False)[0]
        names = self._model.names
        for box in result.boxes:
            label = names[int(box.cls[0])]
            conf = float(box.conf[0])
            option = _LABEL_TO_OPTION.get(label)
            if option and conf >= self._conf:
                best[option] = max(best.get(option, 0.0), conf)
        return [
            Detection(option=opt, label_ko=OPTION_LABELS_KO[opt], confidence=round(conf, 4))
            for opt, conf in sorted(best.items(), key=lambda kv: -kv[1])
        ]

    def detect_images(self, images: list[bytes]) -> list[Detection]:
        """여러 장의 합집합 — 옵션별 최고 신뢰도를 유지."""
        merged: dict[str, float] = {}
        for image_bytes in images:
            for det in self.detect_image(image_bytes):
                merged[det.option] = max(merged.get(det.option, 0.0), det.confidence)
        return [
            Detection(option=opt, label_ko=OPTION_LABELS_KO[opt], confidence=round(conf, 4))
            for opt, conf in sorted(merged.items(), key=lambda kv: -kv[1])
        ]
