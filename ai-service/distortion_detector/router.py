"""기존 FastAPI 앱(예: YOLO 서비스)에 얹는 드롭인 라우터.

통합 (메인 app.py 에서)
----------------------
    from distortion_detector.router import router as distortion_router, set_yolo_detector
    app.include_router(distortion_router)

    # (선택) C 분기: 이미지를 받아 detections 리스트를 돌려주는 기존 YOLO 함수 등록
    #   detections: [{"cls":"door","x1":..,"y1":..,"x2":..,"y2":..,"conf":..}, ...]
    set_yolo_detector(my_yolo_detect_fn)

체크포인트는 패키지 안 checkpoints/ 에서 자동 로드(CWD 무관).
다른 경로면 환경변수 DISTORTION_CKPT 로 덮어쓰기.
"""

from __future__ import annotations

import io
import importlib.util
import os
from typing import Any, Callable, Optional

from fastapi import APIRouter, File, HTTPException, UploadFile

# 패키지 기준 기본 체크포인트 경로
_DEFAULT_CKPT = os.path.join(os.path.dirname(__file__), "checkpoints", "distortion.pt")

router = APIRouter(prefix="/distortion", tags=["distortion"])

_detector: Optional[Any] = None
_yolo_detect: Optional[Callable[[Any], list]] = None


def set_yolo_detector(fn: Callable[[Any], list]) -> None:
    """C 분기용(선택): PIL 이미지를 받아 detections 리스트를 반환하는 함수 등록."""
    global _yolo_detect
    _yolo_detect = fn


def _ckpt_path() -> str:
    return os.environ.get("DISTORTION_CKPT", _DEFAULT_CKPT)


def _dependencies_ready() -> bool:
    """왜곡 모델의 무거운 선택 의존성이 현재 런타임에 설치됐는지 확인한다."""
    return all(
        importlib.util.find_spec(package) is not None
        for package in ("PIL", "torch", "torchvision")
    )


def _get_detector() -> Any:
    global _detector
    if _detector is None:
        ckpt = _ckpt_path()
        if not os.path.exists(ckpt):
            raise HTTPException(503, f"모델 체크포인트 없음: {ckpt}")
        if not _dependencies_ready():
            raise HTTPException(
                503,
                "왜곡 감지 의존성(Pillow/PyTorch/torchvision)이 설치되지 않았습니다.",
            )
        try:
            from .infer import Detector
        except ImportError as exc:
            raise HTTPException(503, f"왜곡 감지 의존성을 불러오지 못했습니다: {exc}") from exc
        _detector = Detector.load(ckpt)
    return _detector


@router.post("/detect")
async def detect(file: UploadFile = File(...)):
    if importlib.util.find_spec("PIL") is None:
        raise HTTPException(503, "이미지 디코딩 의존성(Pillow)이 설치되지 않았습니다.")
    try:
        from PIL import Image

        raw = await file.read()
        pil = Image.open(io.BytesIO(raw)).convert("RGB")
    except Exception:
        raise HTTPException(400, "이미지 디코딩 실패")

    detections = []
    if _yolo_detect is not None:
        try:
            detections = _yolo_detect(pil) or []
        except Exception:
            detections = []   # C 실패해도 A/B 로 판정 진행

    return _get_detector().detect(pil, yolo_detections=detections)


@router.get("/health")
async def health():
    dependencies_ready = _dependencies_ready()
    checkpoint_present = os.path.exists(_ckpt_path())
    return {
        "model_ready": checkpoint_present and dependencies_ready,
        "checkpoint_present": checkpoint_present,
        "dependencies_ready": dependencies_ready,
        "yolo_linked": _yolo_detect is not None,
    }
