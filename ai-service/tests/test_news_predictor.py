from __future__ import annotations

import unittest

from app.news_signal.predictor import (
    DirectionPrediction,
    EnsembleDirectionPredictor,
    _model_feature_count,
)


class FakePredictor:
    def __init__(self, prediction: DirectionPrediction, available: bool = True) -> None:
        self._prediction = prediction
        self._available = available

    def is_available(self) -> bool:
        return self._available

    def predict(self, *args, **kwargs) -> DirectionPrediction:
        return self._prediction


class EnsembleDirectionPredictorTest(unittest.TestCase):
    def test_ensemble_blends_lightgbm_and_catboost_probabilities(self) -> None:
        lightgbm = FakePredictor(
            DirectionPrediction("UP", 0.6, 0.1, 0.3, 2.0, "lgbm", "lgbm-impact")
        )
        catboost = FakePredictor(
            DirectionPrediction("UP", 0.5, 0.2, 0.3, 1.0, "cat", "cat-impact")
        )
        predictor = EnsembleDirectionPredictor(
            lightgbm_predictor=lightgbm,
            catboost_predictor=catboost,
            catboost_weight=0.5,
            min_direction_probability=0.0,
        )

        prediction = predictor.predict(0, 0, [])

        self.assertEqual(prediction.direction, "UP")
        self.assertAlmostEqual(prediction.up_probability, 0.55)
        self.assertAlmostEqual(prediction.down_probability, 0.15)
        self.assertAlmostEqual(prediction.neutral_probability, 0.3)
        self.assertAlmostEqual(prediction.expected_impact_pct, 1.5)
        self.assertIn("ensemble", prediction.model_name)

    def test_ensemble_uses_single_available_model(self) -> None:
        lightgbm_prediction = DirectionPrediction(
            "DOWN", 0.2, 0.7, 0.1, -1.5, "lgbm", "lgbm-impact"
        )
        predictor = EnsembleDirectionPredictor(
            lightgbm_predictor=FakePredictor(lightgbm_prediction),
            catboost_predictor=FakePredictor(
                DirectionPrediction("UP", 0.9, 0.05, 0.05, 3.0, "cat", "cat-impact"),
                available=False,
            ),
            min_direction_probability=0.0,
        )

        prediction = predictor.predict(0, 0, [])

        self.assertIs(prediction, lightgbm_prediction)

    def test_model_feature_count_uses_catboost_feature_names(self) -> None:
        class CatBoostLikeModel:
            n_features_in_ = 0
            feature_names_ = ["0", "1", "2"]

        self.assertEqual(_model_feature_count(CatBoostLikeModel()), 3)


if __name__ == "__main__":
    unittest.main()
