"""Build expanded RSS crawl jobs for news-price training data."""

from __future__ import annotations

import csv
import re
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable, Mapping

DEFAULT_KEYWORD_GROUPS: tuple[dict[str, object], ...] = (
    {
        "name": "pet_living",
        "keywords": ["반려동물 동반 주거", "반려동물 허용 주택", "펫세권", "동물병원", "산책로"],
    },
    {
        "name": "market",
        "keywords": ["부동산", "아파트", "매매가", "실거래가", "전세가"],
    },
    {
        "name": "development",
        "keywords": ["재건축", "재개발", "정비사업", "분양", "착공"],
    },
    {
        "name": "transport",
        "keywords": ["교통", "역세권", "GTX", "철도", "도로"],
    },
    {
        "name": "supply",
        "keywords": ["입주", "공급", "미분양", "청약", "분양권"],
    },
    {
        "name": "risk",
        "keywords": ["금리", "대출", "규제", "하락", "거래절벽"],
    },
)


@dataclass(frozen=True)
class RegionSeed:
    slug: str
    sido: str
    sigungu: str
    dong: str
    keywords: tuple[str, ...] = ()


@dataclass(frozen=True)
class CrawlJob:
    slug: str
    sido: str
    sigungu: str
    dong: str | None
    keywords: tuple[str, ...]
    scope: str
    keyword_group: str


def load_high_volume_regions(
    price_csv: Path,
    *,
    limit: int = 40,
    min_months: int = 2,
    exclude: Iterable[Mapping[str, object]] = (),
) -> list[dict[str, object]]:
    """Return high-volume region seeds from exported monthly price CSV rows."""

    excluded_keys = {
        _region_key(str(item.get("sido", "")), str(item.get("sigungu", "")), str(item.get("dong", "")))
        for item in exclude
    }
    stats: dict[tuple[str, str, str], dict[str, object]] = defaultdict(
        lambda: {"months": 0, "deal_count": 0}
    )
    with price_csv.open("r", encoding="utf-8-sig", newline="") as file:
        for row in csv.DictReader(file):
            sido = _pick(row, "sido")
            sigungu = _pick(row, "sigungu")
            dong = _pick(row, "dong")
            if not sido or not sigungu or not dong:
                continue
            key = _region_key(sido, sigungu, dong)
            if key in excluded_keys:
                continue
            stats[key]["months"] = int(stats[key]["months"]) + 1
            stats[key]["deal_count"] = int(stats[key]["deal_count"]) + _parse_int(
                _pick(row, "deal_count")
            )

    ranked = [
        (key, values)
        for key, values in stats.items()
        if int(values["months"]) >= min_months
    ]
    ranked.sort(
        key=lambda item: (
            int(item[1]["deal_count"]),
            int(item[1]["months"]),
            item[0],
        ),
        reverse=True,
    )
    regions: list[dict[str, object]] = []
    for index, ((sido, sigungu, dong), values) in enumerate(ranked[:limit], start=1):
        regions.append(
            {
                "slug": f"auto-{index:03d}-{_ascii_slug(sigungu)}-{_ascii_slug(dong)}",
                "sido": sido,
                "sigungu": sigungu,
                "dong": dong,
                "keywords": [],
                "priceMonths": int(values["months"]),
                "dealCount": int(values["deal_count"]),
            }
        )
    return regions


def merge_region_seeds(
    seed_regions: Iterable[Mapping[str, object]],
    auto_regions: Iterable[Mapping[str, object]],
    *,
    limit: int | None = None,
) -> list[dict[str, object]]:
    merged: list[dict[str, object]] = []
    seen: set[tuple[str, str, str]] = set()
    for item in (*list(seed_regions), *list(auto_regions)):
        key = _region_key(
            str(item.get("sido", "")),
            str(item.get("sigungu", "")),
            str(item.get("dong", "")),
        )
        if key in seen or not all(key):
            continue
        seen.add(key)
        merged.append(dict(item))
        if limit is not None and len(merged) >= limit:
            break
    return merged


def build_crawl_jobs(
    regions: Iterable[Mapping[str, object]],
    keyword_groups: Iterable[Mapping[str, object]] = DEFAULT_KEYWORD_GROUPS,
    *,
    include_dong_scope: bool = True,
    include_sigungu_scope: bool = True,
) -> list[dict[str, object]]:
    jobs: list[CrawlJob] = []
    for region in regions:
        seed = _to_region_seed(region)
        scopes: list[tuple[str, str | None]] = []
        if include_dong_scope and seed.dong:
            scopes.append(("dong", seed.dong))
        if include_sigungu_scope:
            scopes.append(("sigungu", None))

        for scope_name, dong in scopes:
            for group in keyword_groups:
                group_name = str(group.get("name", "general"))
                keywords = tuple(str(keyword) for keyword in group.get("keywords", ()))
                merged_keywords = _merge_keywords(seed.keywords, keywords)
                jobs.append(
                    CrawlJob(
                        slug=f"{seed.slug}-{scope_name}-{_ascii_slug(group_name)}",
                        sido=seed.sido,
                        sigungu=seed.sigungu,
                        dong=dong,
                        keywords=merged_keywords,
                        scope=scope_name,
                        keyword_group=group_name,
                    )
                )
    return [job.__dict__ for job in jobs]


def _to_region_seed(item: Mapping[str, object]) -> RegionSeed:
    keywords = item.get("keywords", ())
    if isinstance(keywords, str):
        keyword_tuple = (keywords,)
    else:
        keyword_tuple = tuple(str(keyword) for keyword in keywords)
    return RegionSeed(
        slug=str(item.get("slug") or _ascii_slug(str(item.get("sigungu", "region")))),
        sido=str(item.get("sido", "")).strip(),
        sigungu=str(item.get("sigungu", "")).strip(),
        dong=str(item.get("dong", "")).strip(),
        keywords=keyword_tuple,
    )


def _merge_keywords(first: Iterable[str], second: Iterable[str]) -> tuple[str, ...]:
    merged: list[str] = []
    seen: set[str] = set()
    for keyword in (*list(first), *list(second)):
        cleaned = keyword.strip()
        if cleaned and cleaned not in seen:
            seen.add(cleaned)
            merged.append(cleaned)
    return tuple(merged)


def _pick(row: dict[str, str], name: str) -> str:
    return (row.get(name) or "").strip()


def _parse_int(value: str) -> int:
    try:
        return int(float(value.replace(",", "")))
    except ValueError:
        return 0


def _region_key(sido: str, sigungu: str, dong: str) -> tuple[str, str, str]:
    return (sido.strip(), sigungu.strip(), dong.strip())


def _ascii_slug(value: str) -> str:
    slug = re.sub(r"[^a-zA-Z0-9]+", "-", value.lower()).strip("-")
    return slug or "region"
