# UniRide Machine Learning Pipeline (UAJK FYP)

This directory contains the Python + Scikit-learn machine learning scripts for **UniRide**:

1. `train_delay_model.py`: Compares `LinearRegression` and `RandomForestRegressor` on exported Firestore trip logs (`route_id`, `hour_of_day`, `day_of_week`, `distance_km`, `traffic_level`, `weather_condition`, `road_condition_score`, `passenger_load_ratio`) using **MAE** and **RMSE**, and exports the best pipeline (`artifacts/uniride_delay_model.joblib`).
2. `demand_forecasting.py`: Aggregates student `waiting_list_entries` by stop, section (`Boys` / `Girls`), and departure hour using `KMeans` spatial hotspot clustering and `Ridge` regression to highlight where extra shuttles should be scheduled.

## Setup

```bash
cd ml
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

## Running with Real Firestore Exports vs. Synthetic Pilot Mode

Export pilot logs from Firestore collections (`trips`, `location_updates`, `waiting_list_entries`) into CSV format, then run:

```bash
python train_delay_model.py --csv trip_delay_logs.csv
python demand_forecasting.py --csv waiting_list_export.csv
```

To test the ML pipeline before pilot logs are collected (explicitly labeled `SYNTHETIC_DEMO_ONLY`):

```bash
python train_delay_model.py --synthetic-demo
python demand_forecasting.py --synthetic-demo
```

> In the Android app, real-time ETA uses OSRM road routing (with Haversine fallback when offline) plus speed-and-congestion baseline prediction (`RoutingAndDelayPredictor.kt`) rather than fabricating historical model outputs.
