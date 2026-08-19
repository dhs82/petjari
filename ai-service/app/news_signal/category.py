"""부동산 뉴스 영향 카테고리 분류."""

from __future__ import annotations

from dataclasses import dataclass

from .schemas import NewsCategory


@dataclass(frozen=True)
class CategoryResult:
    category: NewsCategory
    confidence: float
    matched_keywords: list[str]


_CATEGORY_KEYWORDS: dict[NewsCategory, tuple[str, ...]] = {
    "TRANSPORT": (
        "gtx",
        "광역철도",
        "지하철",
        "역세권",
        "노선",
        "개통",
        "도로",
        "교통",
        "환승",
        "철도",
    ),
    "DEVELOPMENT": (
        "재개발",
        "재건축",
        "정비사업",
        "복합개발",
        "도시개발",
        "착공",
        "준공",
        "개발",
        "상권",
        "공원",
    ),
    "REGULATION": (
        "규제",
        "토지거래허가",
        "대출",
        "금리",
        "세금",
        "분양가상한제",
        "실거주",
        "전매",
        "허가구역",
    ),
    "RISK": (
        "침수",
        "범죄",
        "화재",
        "소음",
        "민원",
        "붕괴",
        "사고",
        "유해",
        "기피",
        "악취",
        "지연",
        "취소",
    ),
    "SUPPLY": (
        "입주",
        "공급",
        "분양",
        "미분양",
        "물량",
        "청약",
        "신축",
        "임대주택",
    ),
    "MARKET": (
        "거래량",
        "매매가",
        "전세가",
        "가격",
        "상승",
        "하락",
        "매수",
        "매도",
        "시장",
        "실거래",
    ),
    "NEUTRAL": (),
}


class KeywordCategoryClassifier:
    """학습 모델 전 단계에서 쓰는 키워드 기반 카테고리 분류기."""

    def classify(self, text: str) -> CategoryResult:
        normalized = text.lower()
        scores: dict[NewsCategory, list[str]] = {}
        for category, keywords in _CATEGORY_KEYWORDS.items():
            matched = [keyword for keyword in keywords if keyword.lower() in normalized]
            if matched:
                scores[category] = matched

        if not scores:
            return CategoryResult("NEUTRAL", 0.55, [])

        category, matched = max(scores.items(), key=lambda item: (len(item[1]), item[0]))
        confidence = min(0.95, 0.58 + len(matched) * 0.08)
        return CategoryResult(category, round(confidence, 3), matched[:5])
