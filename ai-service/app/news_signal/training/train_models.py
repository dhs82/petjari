"""Train LightGBM models for news-based price direction and impact prediction."""

from __future__ import annotations

import argparse
import csv
import json
import math
import warnings
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

from ..predictor import build_feature_names
from .build_dataset import LABELS


def train_from_csv(
    dataset_csv: Path,
    *,
    direction_output: Path,
    impact_output: Path,
    metrics_output: Path,
    test_size: float = 0.2,
    random_state: int = 42,
    n_estimators: int = 240,
    learning_rate: float = 0.045,
    num_leaves: int = 15,
    device_type: str = "cpu",
    catboost_direction_output: Path | None = None,
    catboost_impact_output: Path | None = None,
    train_catboost: bool = True,
    catboost_iterations: int = 260,
    catboost_learning_rate: float = 0.045,
    catboost_depth: int = 6,
    split_strategy: str = "time",
    min_direction_probability: float = 0.65,
) -> dict:
    rows = _read_rows(dataset_csv)
    _validate_label_coverage([row["label"] for row in rows])

    feature_names = build_feature_names()
    train_rows, test_rows = _split_rows(rows, test_size, random_state, split_strategy)
    _validate_label_coverage([row["label"] for row in train_rows])
    x_train = _features(train_rows, feature_names)
    x_test = _features(test_rows, feature_names)
    y_train = [str(row["label"]) for row in train_rows]
    y_test = [str(row["label"]) for row in test_rows]
    impact_train = [float(row["impact"]) for row in train_rows]
    impact_test = [float(row["impact"]) for row in test_rows]
    labels = [str(row["label"]) for row in rows]

    from lightgbm import LGBMClassifier, LGBMRegressor
    from sklearn.metrics import accuracy_score, classification_report, mean_absolute_error

    direction_model = LGBMClassifier(
        objective="multiclass",
        class_weight="balanced",
        n_estimators=n_estimators,
        learning_rate=learning_rate,
        num_leaves=num_leaves,
        n_jobs=-1,
        device_type=device_type,
        random_state=random_state,
        verbosity=-1,
    )
    direction_model.fit(x_train, y_train)

    impact_model = LGBMRegressor(
        objective="regression",
        n_estimators=n_estimators,
        learning_rate=learning_rate,
        num_leaves=num_leaves,
        n_jobs=-1,
        device_type=device_type,
        random_state=random_state,
        verbosity=-1,
    )
    impact_model.fit(x_train, impact_train)

    with warnings.catch_warnings():
        warnings.filterwarnings(
            "ignore",
            message="X does not have valid feature names",
            category=UserWarning,
        )
        direction_pred = direction_model.predict(x_test)
        direction_proba = direction_model.predict_proba(x_test)
        impact_pred = impact_model.predict(x_test)

    catboost_direction_model = None
    catboost_impact_model = None
    catboost_direction_pred = None
    catboost_impact_pred = None
    catboost_direction_proba = None
    if train_catboost:
        from catboost import CatBoostClassifier, CatBoostRegressor

        catboost_direction_model = CatBoostClassifier(
            loss_function="MultiClass",
            auto_class_weights="Balanced",
            iterations=catboost_iterations,
            learning_rate=catboost_learning_rate,
            depth=catboost_depth,
            random_seed=random_state,
            verbose=False,
            allow_writing_files=False,
        )
        catboost_direction_model.fit(x_train, y_train)

        catboost_impact_model = CatBoostRegressor(
            loss_function="RMSE",
            iterations=catboost_iterations,
            learning_rate=catboost_learning_rate,
            depth=catboost_depth,
            random_seed=random_state,
            verbose=False,
            allow_writing_files=False,
        )
        catboost_impact_model.fit(x_train, impact_train)

        catboost_direction_pred = _normalize_prediction_labels(
            catboost_direction_model.predict(x_test)
        )
        catboost_direction_proba = catboost_direction_model.predict_proba(x_test)
        catboost_impact_pred = catboost_impact_model.predict(x_test)

    ensemble_pred = None
    ensemble_impact_pred = None
    ensemble_proba = None
    if train_catboost and catboost_direction_proba is not None and catboost_impact_pred is not None:
        ensemble_proba = _average_probabilities(
            direction_proba,
            getattr(direction_model, "classes_", LABELS),
            catboost_direction_proba,
            getattr(catboost_direction_model, "classes_", LABELS),
        )
        ensemble_pred = [
            max(LABELS, key=lambda label: row.get(label, 0.0)) for row in ensemble_proba
        ]
        ensemble_impact_pred = [
            (float(lightgbm_value) + float(catboost_value)) / 2.0
            for lightgbm_value, catboost_value in zip(impact_pred, catboost_impact_pred)
        ]

    final_direction_pred = ensemble_pred if ensemble_pred is not None else direction_pred
    final_impact_pred = ensemble_impact_pred if ensemble_impact_pred is not None else impact_pred
    final_proba = ensemble_proba if ensemble_pred is not None else _probability_rows(
        direction_proba,
        getattr(direction_model, "classes_", LABELS),
    )
    serving_direction_pred = _apply_direction_abstention(
        final_proba,
        min_direction_probability,
    )
    metrics = {
        "createdAt": datetime.now(timezone.utc).isoformat(),
        "dataset": str(dataset_csv),
        "rowCount": len(rows),
        "trainRows": len(x_train),
        "testRows": len(x_test),
        "splitStrategy": split_strategy,
        "trainDateRange": _date_range(train_rows),
        "testDateRange": _date_range(test_rows),
        "labelCounts": dict(Counter(labels)),
        "featureNames": feature_names,
        "baselines": _baseline_metrics(y_train, y_test, test_rows),
        "lightgbm": {
            "directionAccuracy": round(float(accuracy_score(y_test, direction_pred)), 4),
            "directionReport": classification_report(
                y_test,
                direction_pred,
                output_dict=True,
                zero_division=0,
            ),
            "impactMaePct": round(float(mean_absolute_error(impact_test, impact_pred)), 4),
        },
        "catboost": (
            {
                "directionAccuracy": round(float(accuracy_score(y_test, catboost_direction_pred)), 4),
                "directionReport": classification_report(
                    y_test,
                    catboost_direction_pred,
                    output_dict=True,
                    zero_division=0,
                ),
                "impactMaePct": round(float(mean_absolute_error(impact_test, catboost_impact_pred)), 4),
            }
            if train_catboost and catboost_direction_pred is not None and catboost_impact_pred is not None
            else None
        ),
        "ensemble": (
            {
                "directionAccuracy": round(float(accuracy_score(y_test, ensemble_pred)), 4),
                "directionReport": classification_report(
                    y_test,
                    ensemble_pred,
                    output_dict=True,
                    zero_division=0,
                ),
                "impactMaePct": round(float(mean_absolute_error(impact_test, ensemble_impact_pred)), 4),
            }
            if ensemble_pred is not None and ensemble_impact_pred is not None
            else None
        ),
        "rawDirectionAccuracy": round(float(accuracy_score(y_test, final_direction_pred)), 4),
        "directionAccuracy": round(float(accuracy_score(y_test, serving_direction_pred)), 4),
        "serving": _serving_metrics(
            y_test,
            final_direction_pred,
            serving_direction_pred,
            final_proba,
            min_direction_probability,
        ),
        "impactMaePct": round(float(mean_absolute_error(impact_test, final_impact_pred)), 4),
        "modelParams": {
            "nEstimators": n_estimators,
            "learningRate": learning_rate,
            "numLeaves": num_leaves,
            "randomState": random_state,
            "testSize": test_size,
            "deviceType": device_type,
            "catboostIterations": catboost_iterations,
            "catboostLearningRate": catboost_learning_rate,
            "catboostDepth": catboost_depth,
            "trainCatBoost": train_catboost,
            "splitStrategy": split_strategy,
            "minDirectionProbability": min_direction_probability,
        },
    }

    import joblib

    direction_output.parent.mkdir(parents=True, exist_ok=True)
    impact_output.parent.mkdir(parents=True, exist_ok=True)
    metrics_output.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(direction_model, direction_output)
    joblib.dump(impact_model, impact_output)
    if train_catboost and catboost_direction_model is not None and catboost_impact_model is not None:
        resolved_catboost_direction_output = catboost_direction_output or Path(
            "models/news_direction_catboost.pkl"
        )
        resolved_catboost_impact_output = catboost_impact_output or Path(
            "models/news_impact_catboost.pkl"
        )
        resolved_catboost_direction_output.parent.mkdir(parents=True, exist_ok=True)
        resolved_catboost_impact_output.parent.mkdir(parents=True, exist_ok=True)
        joblib.dump(catboost_direction_model, resolved_catboost_direction_output)
        joblib.dump(catboost_impact_model, resolved_catboost_impact_output)
        metrics["catboostModelPaths"] = {
            "direction": str(resolved_catboost_direction_output),
            "impact": str(resolved_catboost_impact_output),
        }
    metrics_output.write_text(
        json.dumps(metrics, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    return metrics


def _read_rows(dataset_csv: Path) -> list[dict[str, str | float]]:
    feature_names = build_feature_names()
    required = {"analysis_date", "target_direction", "target_impact_pct", *feature_names}
    rows: list[dict[str, str | float]] = []
    with dataset_csv.open("r", encoding="utf-8-sig", newline="") as file:
        reader = csv.DictReader(file)
        missing = sorted(required - set(reader.fieldnames or []))
        if missing:
            raise ValueError(f"dataset is missing required columns: {', '.join(missing)}")
        for raw in reader:
            rows.append(
                {
                    "analysis_date": str(raw["analysis_date"]).strip(),
                    "label": str(raw["target_direction"]).strip(),
                    "impact": float(str(raw["target_impact_pct"]).replace(",", "")),
                    **{
                        name: float(str(raw[name]).replace(",", ""))
                        for name in feature_names
                    },
                }
            )
    if len(rows) < 12:
        raise ValueError("at least 12 training rows are recommended for a train/test split")
    return rows


def _validate_label_coverage(labels: list[str]) -> None:
    counts = Counter(labels)
    missing = [label for label in LABELS if counts[label] == 0]
    if missing:
        raise ValueError(
            "dataset must include every direction label because the inference API "
            f"expects DOWN/NEUTRAL/UP probabilities. missing={missing}"
        )


def _features(rows: list[dict[str, str | float]], feature_names: list[str]) -> list[list[float]]:
    return [[float(row[name]) for name in feature_names] for row in rows]


def _split_rows(
    rows: list[dict[str, str | float]],
    test_size: float,
    random_state: int,
    split_strategy: str,
) -> tuple[list[dict[str, str | float]], list[dict[str, str | float]]]:
    if not 0 < test_size < 1:
        raise ValueError("test_size must be between 0 and 1")
    if split_strategy == "time":
        return _time_split(rows, test_size)
    if split_strategy == "random":
        return _random_split_rows(rows, test_size, random_state)
    raise ValueError("split_strategy must be one of: time, random")


def _random_split_rows(
    rows: list[dict[str, str | float]],
    test_size: float,
    random_state: int,
) -> tuple[list[dict[str, str | float]], list[dict[str, str | float]]]:
    from sklearn.model_selection import train_test_split

    labels = [str(row["label"]) for row in rows]
    counts = Counter(labels)
    test_count = math.ceil(len(labels) * test_size)
    train_count = len(labels) - test_count
    stratify = (
        labels
        if min(counts.values()) >= 2
        and test_count >= len(LABELS)
        and train_count >= len(LABELS)
        else None
    )
    train_rows, test_rows = train_test_split(
        rows,
        test_size=test_size,
        random_state=random_state,
        stratify=stratify,
    )
    return list(train_rows), list(test_rows)


def _time_split(
    rows: list[dict[str, str | float]],
    test_size: float,
) -> tuple[list[dict[str, str | float]], list[dict[str, str | float]]]:
    sorted_rows = sorted(rows, key=lambda row: str(row["analysis_date"]))
    test_count = max(len(LABELS), math.ceil(len(sorted_rows) * test_size))
    if test_count >= len(sorted_rows):
        raise ValueError("not enough rows for a time-based train/test split")
    split_index = len(sorted_rows) - test_count
    train_rows = sorted_rows[:split_index]
    test_rows = sorted_rows[split_index:]
    return train_rows, test_rows


def _date_range(rows: list[dict[str, str | float]]) -> dict[str, str] | None:
    if not rows:
        return None
    dates = sorted(str(row["analysis_date"]) for row in rows)
    return {"start": dates[0], "end": dates[-1]}


def _baseline_metrics(
    y_train: list[str],
    y_test: list[str],
    test_rows: list[dict[str, str | float]],
) -> dict:
    from sklearn.metrics import accuracy_score, classification_report

    majority_label = Counter(y_train).most_common(1)[0][0]
    majority_pred = [majority_label for _ in y_test]
    momentum_pred = [
        _direction_from_impact(float(row.get("price_momentum_30d", 0.0)), threshold_pct=5.0)
        for row in test_rows
    ]
    return {
        "majority": {
            "label": majority_label,
            "directionAccuracy": round(float(accuracy_score(y_test, majority_pred)), 4),
            "directionReport": classification_report(
                y_test,
                majority_pred,
                output_dict=True,
                zero_division=0,
            ),
        },
        "priceMomentum30d": {
            "directionAccuracy": round(float(accuracy_score(y_test, momentum_pred)), 4),
            "directionReport": classification_report(
                y_test,
                momentum_pred,
                output_dict=True,
                zero_division=0,
            ),
        },
    }


def _probability_rows(probabilities, classes) -> list[dict[str, float]]:
    labels = [str(label) for label in classes]
    return [
        {label: float(row[index]) for index, label in enumerate(labels)}
        for row in probabilities
    ]


def _apply_direction_abstention(
    probabilities: list[dict[str, float]],
    min_direction_probability: float,
) -> list[str]:
    predictions: list[str] = []
    for row in probabilities:
        direction = max(LABELS, key=lambda label: row.get(label, 0.0))
        if direction != "NEUTRAL" and row.get(direction, 0.0) < min_direction_probability:
            predictions.append("NEUTRAL")
        else:
            predictions.append(direction)
    return predictions


def _serving_metrics(
    y_test: list[str],
    raw_pred: list[str],
    serving_pred: list[str],
    probabilities: list[dict[str, float]],
    min_direction_probability: float,
) -> dict:
    from sklearn.metrics import accuracy_score, classification_report

    emitted_indexes = [
        index
        for index, (raw, serving) in enumerate(zip(raw_pred, serving_pred))
        if raw == serving and serving != "NEUTRAL"
    ]
    emitted_correct = sum(1 for index in emitted_indexes if serving_pred[index] == y_test[index])
    directional_count = sum(1 for label in y_test if label != "NEUTRAL")
    max_direction_probabilities = [
        max(row.get("UP", 0.0), row.get("DOWN", 0.0)) for row in probabilities
    ]
    return {
        "minDirectionProbability": min_direction_probability,
        "directionAccuracyWithAbstention": round(float(accuracy_score(y_test, serving_pred)), 4),
        "directionReportWithAbstention": classification_report(
            y_test,
            serving_pred,
            output_dict=True,
            zero_division=0,
        ),
        "directionalCoverage": round(
            len(emitted_indexes) / max(directional_count, 1),
            4,
        ),
        "emittedDirectionalAccuracy": round(
            emitted_correct / max(len(emitted_indexes), 1),
            4,
        ),
        "emittedDirectionalRows": len(emitted_indexes),
        "avgMaxDirectionalProbability": round(
            sum(max_direction_probabilities) / max(len(max_direction_probabilities), 1),
            4,
        ),
    }


def _direction_from_impact(value: float, threshold_pct: float) -> str:
    if value >= threshold_pct:
        return "UP"
    if value <= -threshold_pct:
        return "DOWN"
    return "NEUTRAL"


def _average_probabilities(
    first_probabilities,
    first_classes,
    second_probabilities,
    second_classes,
) -> list[dict[str, float]]:
    rows: list[dict[str, float]] = []
    first_labels = [str(label) for label in first_classes]
    second_labels = [str(label) for label in second_classes]
    for first_row, second_row in zip(first_probabilities, second_probabilities):
        first_by_label = {
            label: float(first_row[index]) for index, label in enumerate(first_labels)
        }
        second_by_label = {
            label: float(second_row[index]) for index, label in enumerate(second_labels)
        }
        rows.append(
            {
                label: (first_by_label.get(label, 0.0) + second_by_label.get(label, 0.0)) / 2.0
                for label in LABELS
            }
        )
    return rows


def _normalize_prediction_labels(predictions) -> list[str]:
    return [_prediction_label_to_str(value) for value in predictions]


def _prediction_label_to_str(value) -> str:
    if hasattr(value, "tolist") and not isinstance(value, (str, bytes)):
        value = value.tolist()
    while isinstance(value, (list, tuple)) and len(value) == 1:
        value = value[0]
        if hasattr(value, "tolist") and not isinstance(value, (str, bytes)):
            value = value.tolist()
    return str(value)


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset-csv", required=True, type=Path)
    parser.add_argument(
        "--direction-output",
        default=Path("models/news_direction_lgbm.pkl"),
        type=Path,
    )
    parser.add_argument(
        "--impact-output",
        default=Path("models/news_impact_lgbm.pkl"),
        type=Path,
    )
    parser.add_argument(
        "--metrics-output",
        default=Path("models/news_price_training_metrics.json"),
        type=Path,
    )
    parser.add_argument(
        "--catboost-direction-output",
        default=Path("models/news_direction_catboost.pkl"),
        type=Path,
    )
    parser.add_argument(
        "--catboost-impact-output",
        default=Path("models/news_impact_catboost.pkl"),
        type=Path,
    )
    parser.add_argument("--test-size", default=0.2, type=float)
    parser.add_argument("--random-state", default=42, type=int)
    parser.add_argument("--n-estimators", default=240, type=int)
    parser.add_argument("--learning-rate", default=0.045, type=float)
    parser.add_argument("--num-leaves", default=15, type=int)
    parser.add_argument("--device-type", choices=("cpu", "gpu"), default="cpu")
    parser.add_argument("--skip-catboost", action="store_true")
    parser.add_argument("--catboost-iterations", default=260, type=int)
    parser.add_argument("--catboost-learning-rate", default=0.045, type=float)
    parser.add_argument("--catboost-depth", default=6, type=int)
    parser.add_argument("--split-strategy", choices=("time", "random"), default="time")
    parser.add_argument("--min-direction-probability", default=0.65, type=float)
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    metrics = train_from_csv(
        args.dataset_csv,
        direction_output=args.direction_output,
        impact_output=args.impact_output,
        metrics_output=args.metrics_output,
        test_size=args.test_size,
        random_state=args.random_state,
        n_estimators=args.n_estimators,
        learning_rate=args.learning_rate,
        num_leaves=args.num_leaves,
        device_type=args.device_type,
        catboost_direction_output=args.catboost_direction_output,
        catboost_impact_output=args.catboost_impact_output,
        train_catboost=not args.skip_catboost,
        catboost_iterations=args.catboost_iterations,
        catboost_learning_rate=args.catboost_learning_rate,
        catboost_depth=args.catboost_depth,
        split_strategy=args.split_strategy,
        min_direction_probability=args.min_direction_probability,
    )
    print(f"direction_accuracy={metrics['directionAccuracy']}")
    print(f"raw_direction_accuracy={metrics['rawDirectionAccuracy']}")
    print(f"impact_mae_pct={metrics['impactMaePct']}")
    print(f"saved_direction_model={args.direction_output}")
    print(f"saved_impact_model={args.impact_output}")
    if not args.skip_catboost:
        print(f"saved_catboost_direction_model={args.catboost_direction_output}")
        print(f"saved_catboost_impact_model={args.catboost_impact_output}")
    print(f"saved_metrics={args.metrics_output}")


if __name__ == "__main__":
    main()
