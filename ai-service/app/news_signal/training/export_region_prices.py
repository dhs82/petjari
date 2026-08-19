"""Export monthly regional price history from PETJARI MySQL transaction deals.

The generated CSV is consumed by ``build_dataset.py`` and uses this schema:

    sido,sigungu,dong,observed_at,price,deal_count,price_metric

``price`` defaults to the monthly median of deal_amount / exclusive_area_m2.
This keeps the model target stable against outlier transactions.
"""

from __future__ import annotations

import argparse
import csv
import json
import os
import statistics
from dataclasses import dataclass
from datetime import date, datetime
from decimal import Decimal
from functools import lru_cache
from pathlib import Path
from typing import Iterable, Literal, Sequence

PriceMetric = Literal["unit_m2_median", "unit_m2_average", "total_median", "total_average"]

DEFAULT_DEAL_TYPES = ("APT_TRADE", "RH_TRADE")
DEFAULT_OUTPUT_CSV = Path("data/raw/region_prices.csv")
DEFAULT_HISTORY_MONTHS = 0
DEFAULT_MIN_DEALS_PER_MONTH = 10


@dataclass(frozen=True)
class DealPriceObservation:
    sido: str
    sigungu: str
    dong: str
    deal_date: date
    deal_amount: float
    exclusive_area_m2: float


@dataclass(frozen=True)
class RegionPricePoint:
    sido: str
    sigungu: str
    dong: str
    observed_at: date
    price: float
    deal_count: int
    price_metric: PriceMetric


@dataclass(frozen=True)
class RegionPriceExportResult:
    fetched_rows: int
    exported_rows: int
    skipped_groups: int
    output_path: Path


@dataclass(frozen=True)
class RegionNameLookup:
    sido_by_code: dict[str, str]
    sigungu_by_code: dict[str, str]
    sido_code_by_sigungu_code: dict[str, str]

    def resolve(self, sido: str, sigungu: str, sigungu_cd: str) -> tuple[str, str]:
        raw_sido = sido.strip()
        raw_sigungu = sigungu.strip()
        sigungu_code = _pick_sigungu_code(sigungu_cd, raw_sigungu)
        sido_code = self.sido_code_by_sigungu_code.get(sigungu_code, "")
        if not sido_code and _is_code(raw_sido):
            sido_code = raw_sido

        resolved_sido = self.sido_by_code.get(sido_code, "")
        resolved_sigungu = self.sigungu_by_code.get(sigungu_code, "")
        return (
            resolved_sido if _should_replace_with_lookup(raw_sido, resolved_sido) else raw_sido,
            resolved_sigungu
            if _should_replace_with_lookup(raw_sigungu, resolved_sigungu)
            else raw_sigungu,
        )


def export_region_prices(
    *,
    output_csv: Path,
    host: str,
    port: int,
    database: str,
    user: str,
    password: str,
    deal_types: Sequence[str] = DEFAULT_DEAL_TYPES,
    start_date: date | None = None,
    end_date: date | None = None,
    min_deals_per_month: int = 1,
    price_metric: PriceMetric = "unit_m2_median",
) -> RegionPriceExportResult:
    observations = fetch_deal_price_observations(
        host=host,
        port=port,
        database=database,
        user=user,
        password=password,
        deal_types=deal_types,
        start_date=start_date,
        end_date=end_date,
    )
    points, skipped_groups = aggregate_region_prices(
        observations,
        min_deals_per_month=min_deals_per_month,
        price_metric=price_metric,
    )
    write_region_prices_csv(points, output_csv)
    return RegionPriceExportResult(
        fetched_rows=len(observations),
        exported_rows=len(points),
        skipped_groups=skipped_groups,
        output_path=output_csv,
    )


def fetch_deal_price_observations(
    *,
    host: str,
    port: int,
    database: str,
    user: str,
    password: str,
    deal_types: Sequence[str],
    start_date: date | None,
    end_date: date | None,
) -> list[DealPriceObservation]:
    try:
        import pymysql
        from pymysql.cursors import DictCursor
    except ImportError as exc:
        raise RuntimeError(
            "PyMySQL is required for DB export. Install ai-service requirements first."
        ) from exc

    query, params = _build_deal_query(deal_types, start_date, end_date)
    connection = pymysql.connect(
        host=host,
        port=port,
        user=user,
        password=password,
        database=database,
        charset="utf8mb4",
        cursorclass=DictCursor,
    )
    try:
        with connection.cursor() as cursor:
            cursor.execute(query, params)
            return [_row_to_observation(row) for row in cursor.fetchall()]
    finally:
        connection.close()


def aggregate_region_prices(
    observations: Iterable[DealPriceObservation],
    *,
    min_deals_per_month: int = 1,
    price_metric: PriceMetric = "unit_m2_median",
) -> tuple[list[RegionPricePoint], int]:
    if min_deals_per_month < 1:
        raise ValueError("min_deals_per_month must be at least 1")

    grouped: dict[tuple[str, str, str, date], list[float]] = {}
    for observation in observations:
        if observation.deal_amount <= 0 or observation.exclusive_area_m2 <= 0:
            continue
        observed_at = observation.deal_date.replace(day=1)
        key = (
            observation.sido.strip(),
            observation.sigungu.strip(),
            observation.dong.strip(),
            observed_at,
        )
        grouped.setdefault(key, []).append(_price_value(observation, price_metric))

    points: list[RegionPricePoint] = []
    skipped_groups = 0
    for (sido, sigungu, dong, observed_at), values in grouped.items():
        if len(values) < min_deals_per_month:
            skipped_groups += 1
            continue
        price = _aggregate_values(values, price_metric)
        points.append(
            RegionPricePoint(
                sido=sido,
                sigungu=sigungu,
                dong=dong,
                observed_at=observed_at,
                price=round(price, 4),
                deal_count=len(values),
                price_metric=price_metric,
            )
        )
    points.sort(key=lambda item: (item.sido, item.sigungu, item.dong, item.observed_at))
    return points, skipped_groups


def write_region_prices_csv(points: Sequence[RegionPricePoint], output_csv: Path) -> None:
    output_csv.parent.mkdir(parents=True, exist_ok=True)
    with output_csv.open("w", encoding="utf-8", newline="") as file:
        writer = csv.DictWriter(
            file,
            fieldnames=[
                "sido",
                "sigungu",
                "dong",
                "observed_at",
                "price",
                "deal_count",
                "price_metric",
            ],
        )
        writer.writeheader()
        for point in points:
            writer.writerow(
                {
                    "sido": point.sido,
                    "sigungu": point.sigungu,
                    "dong": point.dong,
                    "observed_at": point.observed_at.isoformat(),
                    "price": point.price,
                    "deal_count": point.deal_count,
                    "price_metric": point.price_metric,
                }
            )


def _build_deal_query(
    deal_types: Sequence[str],
    start_date: date | None,
    end_date: date | None,
) -> tuple[str, list[object]]:
    if not deal_types:
        raise ValueError("at least one deal type is required")

    placeholders = ", ".join(["%s"] * len(deal_types))
    params: list[object] = list(deal_types)
    filters = [
        f"td.deal_type IN ({placeholders})",
        "td.deal_date IS NOT NULL",
        "td.deal_amount IS NOT NULL",
        "td.deal_amount > 0",
        "td.exclusive_area_m2 IS NOT NULL",
        "td.exclusive_area_m2 > 0",
    ]
    if start_date is not None:
        filters.append("td.deal_date >= %s")
        params.append(start_date)
    if end_date is not None:
        filters.append("td.deal_date <= %s")
        params.append(end_date)

    query = f"""
        SELECT
            COALESCE(r_id.sido, r_dong.sido, r_sgg.sido, LEFT(td.sigungu_cd, 2), '') AS sido,
            COALESCE(r_id.sigungu, r_dong.sigungu, r_sgg.sigungu, td.sigungu_cd, '') AS sigungu,
            COALESCE(r_id.eupmyeondong, r_dong.eupmyeondong, td.umd_name, '') AS dong,
            td.sigungu_cd AS sigungu_cd,
            td.deal_date,
            td.deal_amount,
            td.exclusive_area_m2
        FROM transaction_deals td
        LEFT JOIN regions r_id
            ON r_id.id = td.region_id
        LEFT JOIN regions r_dong
            ON r_dong.sigungu_cd = td.sigungu_cd
           AND r_dong.eupmyeondong = td.umd_name
        LEFT JOIN (
            SELECT sigungu_cd, MIN(sido) AS sido, MIN(sigungu) AS sigungu
            FROM regions
            WHERE sigungu_cd IS NOT NULL
            GROUP BY sigungu_cd
        ) r_sgg
            ON r_sgg.sigungu_cd = td.sigungu_cd
        WHERE {" AND ".join(filters)}
        ORDER BY sido, sigungu, dong, td.deal_date
    """
    return query, params


def _row_to_observation(row: dict[str, object]) -> DealPriceObservation:
    sido, sigungu = _normalize_region_names(row)
    return DealPriceObservation(
        sido=sido,
        sigungu=sigungu,
        dong=str(row.get("dong") or ""),
        deal_date=_parse_db_date(row["deal_date"]),
        deal_amount=_parse_number(row["deal_amount"]),
        exclusive_area_m2=_parse_number(row["exclusive_area_m2"]),
    )


def _normalize_region_names(row: dict[str, object]) -> tuple[str, str]:
    return _load_region_name_lookup().resolve(
        str(row.get("sido") or ""),
        str(row.get("sigungu") or ""),
        str(row.get("sigungu_cd") or ""),
    )


@lru_cache(maxsize=1)
def _load_region_name_lookup() -> RegionNameLookup:
    data_dir = _find_backend_region_data_dir()
    if data_dir is None:
        return RegionNameLookup({}, {}, {})

    sido_rows = _load_json_rows(data_dir / "sido.json")
    sigungu_rows = _load_json_rows(data_dir / "sigungu.json")
    sido_by_code = {
        str(row.get("code") or "").strip(): str(row.get("name") or "").strip()
        for row in sido_rows
        if str(row.get("code") or "").strip()
    }
    sigungu_by_code = {
        str(row.get("code") or "").strip(): str(row.get("name") or "").strip()
        for row in sigungu_rows
        if str(row.get("code") or "").strip()
    }
    sido_code_by_sigungu_code = {
        str(row.get("code") or "").strip(): str(row.get("sido") or "").strip()
        for row in sigungu_rows
        if str(row.get("code") or "").strip()
    }
    return RegionNameLookup(sido_by_code, sigungu_by_code, sido_code_by_sigungu_code)


def _find_backend_region_data_dir() -> Path | None:
    for parent in Path(__file__).resolve().parents:
        candidate = parent / "backend" / "src" / "main" / "resources" / "data"
        if (candidate / "sido.json").exists() and (candidate / "sigungu.json").exists():
            return candidate
    return None


def _load_json_rows(path: Path) -> list[dict[str, object]]:
    try:
        rows = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return []
    if not isinstance(rows, list):
        return []
    return [row for row in rows if isinstance(row, dict)]


def _pick_sigungu_code(sigungu_cd: str, sigungu: str) -> str:
    if _is_code(sigungu_cd):
        return sigungu_cd.strip()
    if _is_code(sigungu):
        return sigungu.strip()
    return ""


def _should_replace_with_lookup(raw_value: str, resolved_value: str) -> bool:
    return bool(resolved_value) and (not raw_value or _is_code(raw_value))


def _is_code(value: str) -> bool:
    stripped = value.strip()
    return stripped.isdigit() and len(stripped) in {2, 5}


def _price_value(observation: DealPriceObservation, price_metric: PriceMetric) -> float:
    if price_metric.startswith("unit_m2"):
        return observation.deal_amount / observation.exclusive_area_m2
    return observation.deal_amount


def _aggregate_values(values: Sequence[float], price_metric: PriceMetric) -> float:
    if price_metric.endswith("average"):
        return statistics.fmean(values)
    return float(statistics.median(values))


def _parse_db_date(value: object) -> date:
    if isinstance(value, datetime):
        return value.date()
    if isinstance(value, date):
        return value
    return date.fromisoformat(str(value)[:10])


def _parse_number(value: object) -> float:
    if isinstance(value, Decimal):
        return float(value)
    return float(str(value).replace(",", ""))


def _parse_date_arg(value: str | None) -> date | None:
    if not value:
        return None
    return date.fromisoformat(value)


def _resolve_history_start(
    start_date: date | None,
    end_date: date | None,
    history_months: int,
) -> date | None:
    if start_date is not None or history_months <= 0:
        return start_date
    anchor = end_date or date.today()
    return _add_months(anchor.replace(day=1), -(history_months - 1))


def _add_months(value: date, months: int) -> date:
    month_index = value.year * 12 + (value.month - 1) + months
    year = month_index // 12
    month = month_index % 12 + 1
    return value.replace(year=year, month=month)


def _parse_deal_types(value: str) -> tuple[str, ...]:
    return tuple(part.strip() for part in value.split(",") if part.strip())


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-csv", default=DEFAULT_OUTPUT_CSV, type=Path)
    parser.add_argument("--db-host", default=os.getenv("PETJARI_DB_HOST", "localhost"))
    parser.add_argument("--db-port", default=int(os.getenv("PETJARI_DB_PORT", "3306")), type=int)
    parser.add_argument("--db-name", default=os.getenv("PETJARI_DB_NAME", "petjari"))
    parser.add_argument("--db-user", default=os.getenv("PETJARI_DB_USER", "petjari"))
    parser.add_argument(
        "--db-password",
        default=os.getenv(
            "PETJARI_DB_PASSWORD",
            os.getenv("PETJARI_BATCH_DB_PASSWORD", ""),
        ),
    )
    parser.add_argument(
        "--deal-types",
        default=",".join(DEFAULT_DEAL_TYPES),
        help="Comma-separated deal types. Default: APT_TRADE,RH_TRADE",
    )
    parser.add_argument("--start-date", default=None, help="Inclusive YYYY-MM-DD")
    parser.add_argument("--end-date", default=None, help="Inclusive YYYY-MM-DD")
    parser.add_argument(
        "--history-months",
        default=DEFAULT_HISTORY_MONTHS,
        type=int,
        help="Default month window when --start-date is omitted. 0 uses every date in the DB.",
    )
    parser.add_argument("--min-deals-per-month", default=DEFAULT_MIN_DEALS_PER_MONTH, type=int)
    parser.add_argument(
        "--price-metric",
        choices=("unit_m2_median", "unit_m2_average", "total_median", "total_average"),
        default="unit_m2_median",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    end_date = _parse_date_arg(args.end_date)
    start_date = _resolve_history_start(
        _parse_date_arg(args.start_date),
        end_date,
        args.history_months,
    )
    result = export_region_prices(
        output_csv=args.output_csv,
        host=args.db_host,
        port=args.db_port,
        database=args.db_name,
        user=args.db_user,
        password=args.db_password,
        deal_types=_parse_deal_types(args.deal_types),
        start_date=start_date,
        end_date=end_date,
        min_deals_per_month=args.min_deals_per_month,
        price_metric=args.price_metric,
    )
    print(f"fetched_rows={result.fetched_rows}")
    print(f"exported_rows={result.exported_rows}")
    print(f"skipped_groups={result.skipped_groups}")
    print(f"output_csv={result.output_path}")


if __name__ == "__main__":
    main()
