"""
UniRide Delay Prediction Pipeline (University of Azad Jammu & Kashmir)
----------------------------------------------------------------------
Trains and evaluates Scikit-learn regression models (LinearRegression &
RandomForestRegressor) to predict bus delay minutes on Muzaffarabad / UAJK
corridors using exported Firestore trip & location logs.

Usage:
    # Train on exported pilot CSV data:
    python train_delay_model.py --csv trip_delay_logs.csv

    # Evaluate pipeline architecture on explicitly marked synthetic pilot data:
    python train_delay_model.py --synthetic-demo
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Tuple

import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import RandomForestRegressor
from sklearn.linear_model import LinearRegression
from sklearn.metrics import mean_absolute_error, root_mean_squared_error
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, StandardScaler


FEATURE_COLUMNS = [
    "route_id",
    "hour_of_day",
    "day_of_week",
    "distance_km",
    "traffic_level",
    "weather_condition",
    "road_condition_score",
    "passenger_load_ratio",
]
TARGET_COLUMN = "delay_minutes"


def generate_synthetic_pilot_dataset(n_samples: int = 600, seed: int = 42) -> pd.DataFrame:
    """
    Generates an explicitly labeled SYNTHETIC dataset modeled on UAJK Muzaffarabad
    corridors (Chehla, Chattar, Jalalabad, King Abdullah Campus) for pipeline testing
    when live Firestore pilot CSV logs are not yet exported.
    """
    rng = np.random.default_rng(seed)
    routes = ["route_chehla", "route_chattar", "route_jalalabad", "route_kac"]
    weather_options = ["clear", "rain", "fog"]

    route_id = rng.choice(routes, size=n_samples)
    hour_of_day = rng.integers(7, 18, size=n_samples)
    day_of_week = rng.integers(0, 5, size=n_samples)  # Mon-Fri university days
    distance_km = np.round(rng.uniform(2.5, 16.0, size=n_samples), 2)
    traffic_level = rng.integers(1, 6, size=n_samples)  # 1 (light) to 5 (congested)
    weather_condition = rng.choice(weather_options, size=n_samples, p=[0.65, 0.25, 0.10])
    road_condition_score = rng.integers(1, 5, size=n_samples)  # 1 (good) to 4 (landslide/slow)
    passenger_load_ratio = np.round(rng.uniform(0.25, 1.0, size=n_samples), 2)

    peak_bonus = np.where((hour_of_day == 8) | (hour_of_day == 13) | (hour_of_day == 15), 4.0, 0.0)
    weather_bonus = np.where(weather_condition == "rain", 3.5, np.where(weather_condition == "fog", 5.0, 0.0))
    route_bonus = np.where(route_id == "route_kac", 2.8, 1.0)

    noise = rng.normal(0.0, 1.6, size=n_samples)
    delay_minutes = np.clip(
        0.45 * distance_km
        + 1.9 * (traffic_level - 1)
        + 1.4 * (road_condition_score - 1)
        + 2.2 * passenger_load_ratio
        + peak_bonus
        + weather_bonus
        + route_bonus
        + noise,
        0.0,
        45.0,
    )

    return pd.DataFrame(
        {
            "route_id": route_id,
            "hour_of_day": hour_of_day,
            "day_of_week": day_of_week,
            "distance_km": distance_km,
            "traffic_level": traffic_level,
            "weather_condition": weather_condition,
            "road_condition_score": road_condition_score,
            "passenger_load_ratio": passenger_load_ratio,
            "delay_minutes": np.round(delay_minutes, 2),
        }
    )


def build_preprocessor() -> ColumnTransformer:
    categorical = ["route_id", "weather_condition"]
    numeric = [
        "hour_of_day",
        "day_of_week",
        "distance_km",
        "traffic_level",
        "road_condition_score",
        "passenger_load_ratio",
    ]
    return ColumnTransformer(
        transformers=[
            ("cat", OneHotEncoder(handle_unknown="ignore"), categorical),
            ("num", StandardScaler(), numeric),
        ]
    )


def train_and_evaluate(df: pd.DataFrame, output_dir: Path, is_synthetic: bool) -> Tuple[dict, Path]:
    missing = [col for col in FEATURE_COLUMNS + [TARGET_COLUMN] if col not in df.columns]
    if missing:
        raise ValueError(f"Input dataset is missing required columns: {missing}")

    X = df[FEATURE_COLUMNS]
    y = df[TARGET_COLUMN]
    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=0.2, random_state=42)

    candidates = {
        "linear_regression": Pipeline(
            [("prep", build_preprocessor()), ("model", LinearRegression())]
        ),
        "random_forest": Pipeline(
            [
                ("prep", build_preprocessor()),
                ("model", RandomForestRegressor(n_estimators=180, max_depth=12, random_state=42)),
            ]
        ),
    }

    metrics = {
        "dataset_source": "SYNTHETIC_DEMO_ONLY" if is_synthetic else "FIRESTORE_PILOT_EXPORT",
        "row_count": int(len(df)),
        "models": {},
    }

    best_name = None
    best_rmse = float("inf")
    best_pipeline = None

    for name, pipeline in candidates.items():
        pipeline.fit(X_train, y_train)
        preds = pipeline.predict(X_test)
        mae = float(mean_absolute_error(y_test, preds))
        rmse = float(root_mean_squared_error(y_test, preds))
        metrics["models"][name] = {
            "mae_minutes": round(mae, 3),
            "rmse_minutes": round(rmse, 3),
        }
        if rmse < best_rmse:
            best_rmse = rmse
            best_name = name
            best_pipeline = pipeline

    metrics["selected_model"] = best_name
    output_dir.mkdir(parents=True, exist_ok=True)
    model_path = output_dir / "uniride_delay_model.joblib"
    metrics_path = output_dir / "delay_model_metrics.json"
    joblib.dump(best_pipeline, model_path)
    metrics_path.write_text(json.dumps(metrics, indent=2), encoding="utf-8")
    return metrics, model_path


def main() -> None:
    parser = argparse.ArgumentParser(description="Train UniRide delay prediction model")
    parser.add_argument("--csv", type=Path, help="Path to exported Firestore trip delay CSV")
    parser.add_argument(
        "--synthetic-demo",
        action="store_true",
        help="Run pipeline on explicitly labeled synthetic UAJK pilot data",
    )
    parser.add_argument("--out", type=Path, default=Path("artifacts"), help="Output artifact folder")
    args = parser.parse_args()

    if args.csv:
        df = pd.read_csv(args.csv)
        is_synthetic = False
    elif args.synthetic_demo:
        df = generate_synthetic_pilot_dataset()
        is_synthetic = True
    else:
        raise SystemExit(
            "Provide --csv <path-to-firestore-export.csv> or pass --synthetic-demo explicitly."
        )

    metrics, model_path = train_and_evaluate(df, args.out, is_synthetic=is_synthetic)
    print(json.dumps({"metrics": metrics, "saved_model": str(model_path)}, indent=2))


if __name__ == "__main__":
    main()
