# PETJARI AI 추론 서비스 (FastAPI + YOLO)
FROM python:3.12-slim

# OpenCV/ultralytics 런타임 의존 (headless 환경용)
RUN apt-get update && apt-get install -y --no-install-recommends \
    libgl1 libglib2.0-0 \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app
COPY distortion_detector ./distortion_detector
# 모델 가중치는 빌드 시 주입하거나 볼륨 마운트 (models/ 는 .gitignore 됨)
COPY models ./models

EXPOSE 8001
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8001"]
