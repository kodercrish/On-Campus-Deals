# ML service (A06)

Two small models behind a FastAPI service. Marketplace calls it when a listing is created.

| Endpoint | What it does |
|---|---|
| `POST /predict/price` | Suggests a price (and a range) from title, description, category and condition |
| `POST /moderate` | Flags listings that look like scams, off-platform deals or banned items |
| `GET /healthz`, `/readyz` | Liveness, and readiness (both models loaded) for Kubernetes |
| `GET /version` | Version and test scores of each loaded model |
| `GET /metrics` | Prometheus metrics (predictions, latency, flagged count, scores) |

Every answer carries `model_version`. Every prediction is also logged as one JSON line on stdout
(model, version, a hash of the input, the output, the request id), for the log pipeline and for
spotting drift later. The listing text itself is never logged.

## About the data

There is no real listing history yet, so the models are trained on **synthetic** listings
(`training/data.py`, seeded so the same seed gives the same data). That makes the scores look
better than they would on real data (moderation reaches 1.0). The point of this service is the
loop around the models: train, check, version, serve, watch. To use real data, replace
`make_listings` and `make_moderation_examples` with a loader and keep the rest.

## Run it

    python -m venv .venv && .venv/Scripts/activate      # Windows; use bin/activate elsewhere
    pip install -r requirements-dev.txt
    python -m training.train_all                        # trains both, records the runs in MLflow
    uvicorn app.main:app --port 8090
    pytest

`train_all` only replaces a saved model if the new one scores better on the same test data
(lower error for price, higher F1 for moderation). Runs and model versions are recorded in
MLflow (a local SQLite file under `mlflow/`, or the server in `MLFLOW_TRACKING_URI`); a model
that passed gets the registry alias `production`. Look at them with `mlflow ui --backend-store-uri sqlite:///mlflow/mlflow.db`.

## Settings

| Variable | Default | |
|---|---|---|
| `MODELS_DIR` | `models` | where the trained models are |
| `MODERATION_THRESHOLD` | `0.5` | a listing is flagged at or above this score |
| `MLFLOW_TRACKING_URI` | local SQLite | where training runs are recorded |

The Docker image trains the models while it is built, so the container starts with no setup.
