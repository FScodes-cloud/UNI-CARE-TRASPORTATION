"""
UniRide Waiting-List & Transport Demand Forecasting (UAJK)
----------------------------------------------------------
Uses Scikit-learn KMeans clustering + Ridge regression over waiting_list_entries
logs to identify peak stops, congested departure windows, and recommend extra bus
dispatch capacity for Transport Administrators.

Usage:
    python demand_forecasting.py --csv waiting_list_export.csv
    python demand_forecasting.py --synthetic-demo
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np
import pandas as pd
from sklearn.cluster import KMeans
from sklearn.linear_model import Ridge
from sklearn.preprocessing import OneHotEncoder


def generate_synthetic_waitlist_data(n_rows: int = 400, seed: int = 7) -> pd.DataFrame:
    """Explicitly labeled synthetic waitlist demand samples for offline pipeline verification."""
    rng = np.random.default_rng(seed)
    stops = [
        ("Chehla Bridge", 34.3712, 73.4718),
        ("Chattar Chowk", 34.3420, 73.4755),
        ("Jalalabad Stand", 34.3548, 73.4701),
        ("Domel Stop", 34.3652, 73.4694),
        ("Main Bazaar", 34.3595, 73.4728),
    ]
    indices = rng.choice(len(stops), size=n_rows, p=[0.30, 0.28, 0.18, 0.14, 0.10])
    hours = rng.choice([7, 8, 9, 13, 14, 15], size=n_rows, p=[0.18, 0.36, 0.12, 0.14, 0.12, 0.08])
    sections = rng.choice(["Boys", "Girls"], size=n_rows)

    rows = []
    for idx, hour, sec in zip(indices, hours, sections):
        name, lat, lng = stops[idx]
        rows.append(
            {
                "stop_name": name,
                "latitude": lat + rng.normal(0.0, 0.0004),
                "longitude": lng + rng.normal(0.0, 0.0004),
                "hour_of_day": int(hour),
                "section": sec,
                "waiting_count": int(rng.integers(1, 5)),
            }
        )
    return pd.DataFrame(rows)


def forecast_demand(df: pd.DataFrame, is_synthetic: bool) -> dict:
    required = ["stop_name", "latitude", "longitude", "hour_of_day", "section", "waiting_count"]
    missing = [col for col in required if col not in df.columns]
    if missing:
        raise ValueError(f"Dataset missing required columns: {missing}")

    grouped = (
        df.groupby(["stop_name", "hour_of_day", "section"], as_index=False)["waiting_count"]
        .sum()
        .sort_values("waiting_count", ascending=False)
    )

    encoder = OneHotEncoder(sparse_output=False, handle_unknown="ignore")
    X = np.hstack(
        [
            encoder.fit_transform(grouped[["stop_name", "section"]]),
            grouped[["hour_of_day"]].to_numpy(),
        ]
    )
    y = grouped["waiting_count"].to_numpy()
    ridge = Ridge(alpha=1.0)
    ridge.fit(X, y)
    grouped["predicted_demand"] = np.round(np.clip(ridge.predict(X), 0.0, None), 1)

    n_clusters = min(3, len(df))
    kmeans = KMeans(n_clusters=n_clusters, random_state=42, n_init=10)
    df = df.copy()
    df["hotspot_cluster"] = kmeans.fit_predict(df[["latitude", "longitude"]])

    recommendations = []
    for _, row in grouped.head(5).iterrows():
        extra_buses = 1 if row["predicted_demand"] >= 18 else 0
        recommendations.append(
            {
                "stop_name": row["stop_name"],
                "section": row["section"],
                "hour_of_day": int(row["hour_of_day"]),
                "observed_waitlist_total": int(row["waiting_count"]),
                "predicted_demand_score": float(row["predicted_demand"]),
                "recommended_extra_buses": extra_buses,
            }
        )

    return {
        "dataset_source": "SYNTHETIC_DEMO_ONLY" if is_synthetic else "FIRESTORE_WAITLIST_EXPORT",
        "disclaimer": "Predicted demand forecast — intended for Transport Admin scheduling support.",
        "hotspot_centers": kmeans.cluster_centers_.round(5).tolist(),
        "top_demand_windows": recommendations,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="UniRide Waiting-List Demand Forecasting")
    parser.add_argument("--csv", type=Path, help="Exported waiting_list_entries CSV")
    parser.add_argument(
        "--synthetic-demo",
        action="store_true",
        help="Run pipeline on explicitly marked synthetic demand samples",
    )
    args = parser.parse_args()

    if args.csv:
        df = pd.read_csv(args.csv)
        is_synthetic = False
    elif args.synthetic_demo:
        df = generate_synthetic_waitlist_data()
        is_synthetic = True
    else:
        raise SystemExit(
            "Provide --csv <path-to-waitlist-export.csv> or pass --synthetic-demo explicitly."
        )

    result = forecast_demand(df, is_synthetic=is_synthetic)
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
