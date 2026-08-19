"""A 분기: 비율 인지(aspect-aware) CNN.

EfficientNet-B0 백본의 풀링 피처에 '원본 W/H 비율'을 스칼라 1개로 concat 한 뒤
헤드를 통과시킨다. 이 스칼라 덕분에 정사각 리사이즈로는 사라지는 균일 가로왜곡
단서를 모델이 사용할 수 있다.
"""

from __future__ import annotations

import torch
import torch.nn as nn
from torchvision import transforms
from torchvision.models import EfficientNet_B0_Weights, efficientnet_b0

# ImageNet 정규화 (백본 사전학습 기준)
NORMALIZE = transforms.Normalize(
    mean=[0.485, 0.456, 0.406], std=[0.229, 0.224, 0.225]
)
TO_TENSOR = transforms.ToTensor()


def preprocess(pil_image) -> torch.Tensor:
    """letterbox 된 PIL 이미지 -> 정규화된 CHW 텐서."""
    return NORMALIZE(TO_TENSOR(pil_image))


class DistortionNet(nn.Module):
    def __init__(self, pretrained: bool = True, feat_dim: int = 1280):
        super().__init__()
        weights = EfficientNet_B0_Weights.DEFAULT if pretrained else None
        backbone = efficientnet_b0(weights=weights)
        self.features = backbone.features
        self.pool = nn.AdaptiveAvgPool2d(1)
        # 풀링 피처(feat_dim) + 비율 스칼라 1개
        self.head = nn.Sequential(
            nn.Linear(feat_dim + 1, 256),
            nn.ReLU(inplace=True),
            nn.Dropout(0.3),
            nn.Linear(256, 1),
        )

    def forward(self, x: torch.Tensor, aspect: torch.Tensor) -> torch.Tensor:
        """x: (B,3,H,W),  aspect: (B,) = log(W/H).  반환: (B,) 로짓."""
        f = self.pool(self.features(x)).flatten(1)
        z = torch.cat([f, aspect.view(-1, 1).to(f.dtype)], dim=1)
        return self.head(z).squeeze(1)

    @torch.no_grad()
    def predict_proba(self, x: torch.Tensor, aspect: torch.Tensor) -> torch.Tensor:
        return torch.sigmoid(self.forward(x, aspect))
