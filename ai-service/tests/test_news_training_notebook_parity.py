from __future__ import annotations

import ast
import inspect
import json
import re
import unittest
from pathlib import Path

from app.news_signal.training import build_dataset, export_region_prices, train_models


class NewsTrainingNotebookParityTest(unittest.TestCase):
    def test_notebook_uses_training_functions_instead_of_reimplementing_pipeline(self) -> None:
        source = _notebook_source()

        self.assertIn("export_region_prices(", source)
        self.assertIn("write_training_dataset(", source)
        self.assertIn("train_from_csv(", source)
        self.assertNotIn("LGBMClassifier(", source)
        self.assertNotIn("CatBoostClassifier(", source)

    def test_notebook_defaults_match_training_code_defaults(self) -> None:
        source = _notebook_source()
        notebook_values = _literal_assignments(source)
        dataset_defaults = _defaults(build_dataset.write_training_dataset)
        train_defaults = _defaults(train_models.train_from_csv)

        expected = {
            "HISTORY_MONTHS": export_region_prices.DEFAULT_HISTORY_MONTHS,
            "MIN_DEALS_PER_MONTH": export_region_prices.DEFAULT_MIN_DEALS_PER_MONTH,
            "LABEL_THRESHOLD_PCT": dataset_defaults["label_threshold_pct"],
            "MIN_DEALS_PER_POINT": dataset_defaults["min_deals_per_point"],
            "MAX_ABS_IMPACT_PCT": dataset_defaults["max_abs_impact_pct"],
            "PRICE_SMOOTHING_WINDOW": dataset_defaults["price_smoothing_window"],
            "MIN_HISTORY_POINTS": dataset_defaults["min_history_points"],
            "MIN_DIRECTION_PROBABILITY": train_defaults["min_direction_probability"],
        }

        for name, value in expected.items():
            self.assertIn(name, notebook_values)
            self.assertEqual(notebook_values[name], value)
        self.assertIn('split_strategy="time"', source)
        self.assertEqual(train_defaults["split_strategy"], "time")


def _notebook_source() -> str:
    notebook_path = Path(__file__).resolve().parents[1] / "notebooks" / "news-price-model-training.ipynb"
    notebook = json.loads(notebook_path.read_text(encoding="utf-8"))
    return "\n".join("".join(cell.get("source", [])) for cell in notebook["cells"])


def _literal_assignments(source: str) -> dict[str, object]:
    values: dict[str, object] = {}
    for line in source.splitlines():
        match = re.fullmatch(r"([A-Z][A-Z0-9_]*)\s*=\s*(.+)", line.strip())
        if not match:
            continue
        name, raw_value = match.groups()
        try:
            values[name] = ast.literal_eval(raw_value)
        except (SyntaxError, ValueError):
            continue
    return values


def _defaults(function) -> dict[str, object]:
    signature = inspect.signature(function)
    return {
        name: parameter.default
        for name, parameter in signature.parameters.items()
        if parameter.default is not inspect.Parameter.empty
    }


if __name__ == "__main__":
    unittest.main()
