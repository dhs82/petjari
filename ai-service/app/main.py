"""PETJARI AI 추론 서비스 (FastAPI).

매물 사진을 받아 가전/가구 옵션(냉장고·전자레인지·TV·침대·세탁기·에어컨)을 인식한다.
Spring Boot 백엔드가 내부에서 호출하는 마이크로서비스 (브라우저 직접 노출 X 권장).
"""

from __future__ import annotations

import logging
import os

from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

from distortion_detector.router import _ckpt_path as _distortion_ckpt_path
from distortion_detector.router import _dependencies_ready as _distortion_dependencies_ready
from distortion_detector.router import router as distortion_router

from .config import settings
from .detector import OPTION_LABELS_KO, ApplianceDetector
from .news_signal.crawling.rss import RssNewsCrawler
from .news_signal.schemas import (
    NewsCrawlRequest,
    NewsCrawlResponse,
    NewsPriceSignalRequest,
    NewsPriceSignalResponse,
)
from .news_signal.workflow import NewsPriceSignalWorkflow

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("ai-service")

app = FastAPI(
    title="PETJARI AI 추론 서비스",
    description="반려동물 동반 주거 매물의 사진 옵션 인식과 주거 뉴스 가격 신호를 분석한다.",
    version="1.1.0",
)

if settings.cors_origins:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origins,
        allow_methods=["POST"],
        allow_headers=["*"],
    )

# 매물 사진 비율 왜곡(가로 늘림) 탐지 — /distortion/detect, /distortion/health
# 체크포인트(distortion.pt)는 런타임에 checkpoints/ 또는 DISTORTION_CKPT로 주입한다.
# C 분기(YOLO 기준물체)는 가전 클래스 비율 편차가 커 오탐을 유발하므로 연결하지 않는다(A+B 만 사용).
app.include_router(distortion_router)

# 모델은 무거우므로 시작 시 1회만 로드해 재사용
_detector: ApplianceDetector | None = None
_news_signal_workflow: NewsPriceSignalWorkflow | None = None
_news_crawler: RssNewsCrawler | None = None


@app.on_event("startup")
def _load_models() -> None:
    global _detector, _news_crawler, _news_signal_workflow
    try:
        _detector = ApplianceDetector()
    except Exception:  # noqa: BLE001 - 뉴스 API는 이미지 모델 없이도 제공
        _detector = None
        logger.exception("Appliance detector could not be loaded")
    _news_crawler = RssNewsCrawler()
    _news_signal_workflow = NewsPriceSignalWorkflow()
    logger.info("Models loaded. conf_threshold=%s", settings.conf_threshold)


class DetectionItem(BaseModel):
    option: str
    labelKo: str
    confidence: float


class DetectResponse(BaseModel):
    options: list[str]
    detections: list[DetectionItem]


@app.get("/health")
def health() -> dict:
    return {
        "status": "ok",
        "modelsLoaded": _detector is not None,
        "distortionReady": os.path.exists(_distortion_ckpt_path())
        and _distortion_dependencies_ready(),
        "newsSignalLoaded": _news_signal_workflow is not None,
        "newsCrawlerLoaded": _news_crawler is not None,
    }


@app.get("/options")
def options() -> dict:
    """지원하는 옵션 코드 ↔ 한국어 라벨 (백엔드/프론트 동기화 확인용)."""
    return OPTION_LABELS_KO


@app.post("/detect", response_model=DetectResponse)
async def detect(files: list[UploadFile] = File(...)) -> DetectResponse:
    """매물 사진 1~N장을 받아 인식된 옵션의 합집합을 반환."""
    if _detector is None:
        raise HTTPException(status_code=503, detail="Models not loaded yet")
    if not files:
        raise HTTPException(status_code=400, detail="No files provided")

    images: list[bytes] = []
    for f in files:
        content = await f.read()
        if content:
            images.append(content)
    if not images:
        raise HTTPException(status_code=400, detail="Empty image files")

    try:
        detections = _detector.detect_images(images)
    except Exception as exc:  # noqa: BLE001 - 추론 실패를 502로 변환
        logger.exception("Detection failed")
        raise HTTPException(status_code=502, detail=f"Detection failed: {exc}") from exc

    return DetectResponse(
        options=[d.option for d in detections],
        detections=[
            DetectionItem(option=d.option, labelKo=d.label_ko, confidence=d.confidence)
            for d in detections
        ],
    )


@app.post("/crawl-news", response_model=NewsCrawlResponse)
def crawl_news(request: NewsCrawlRequest) -> NewsCrawlResponse:
    """지역/키워드 기준 RSS 뉴스를 수집한다."""
    if _news_crawler is None:
        raise HTTPException(status_code=503, detail="News crawler not loaded yet")
    return _news_crawler.crawl(request)


@app.post("/news-price-signal", response_model=NewsPriceSignalResponse)
def news_price_signal(request: NewsPriceSignalRequest) -> NewsPriceSignalResponse:
    """크롤링한 뉴스 목록을 받아 지역 가격 방향성 신호를 산출한다."""
    if _news_signal_workflow is None:
        raise HTTPException(status_code=503, detail="News signal workflow not loaded yet")
    try:
        return _news_signal_workflow.analyze(request)
    except Exception as exc:  # noqa: BLE001 - 추론 실패를 502로 변환
        logger.exception("News price signal analysis failed")
        raise HTTPException(status_code=502, detail=f"News signal analysis failed: {exc}") from exc
