# ML service (A06)

Three small models and a similarity search behind a FastAPI service. Marketplace calls it to check
new listings, to suggest prices and categories while someone is selling, and to rate and recommend
listings while someone is shopping.

| Endpoint | What it does | Where the user sees it |
|---|---|---|
| `POST /predict/price` | Suggests a price (and a range) from title, description, category and condition | "Suggest a price" on the sell form |
| `POST /predict/category` | Guesses the category from the title and description, with a confidence | "Looks like Books" on the sell form |
| `POST /predict/deals` | Rates many listings at once: asking price against the fair price (`GREAT`, `FAIR` or `HIGH`) | "Great deal" badges, the deals row, the price meter |
| `POST /similar` | Ranks candidate listings by how alike they are to one (tf-idf cosine, same category counts for a bit more) | "You might also like" |
| `POST /moderate` | Flags listings that look like scams, off-platform deals or banned items | A flagged listing is refused when it is posted |
| `GET /healthz`, `/readyz` | Liveness, and readiness (all models loaded) for Kubernetes | |
| `GET /version` | Version and test scores of each loaded model | |
| `GET /metrics` | Prometheus metrics (predictions, latency, flagged count, scores) | |

Every answer from a model carries `model_version`. Every prediction is also logged as one JSON line
on stdout (model, version, a hash of the input, the output, the request id), for the log pipeline
and for spotting drift later. The listing text itself is never logged. `/similar` is not a trained
model: it weighs words from the listings it is given, so it has nothing to version.

## About the data

There is no real listing history yet, so the models are trained on **synthetic** listings
(`training/data.py`, seeded so the same seed gives the same data). The catalog in that file has the
same 90 kinds of item as the sample data in `scripts/seed`, so prices and deal ratings make sense
for them. That makes the scores look better than they would on real data (moderation reaches 1.0).
The category model is scored on items it has not seen (each cross-validation fold keeps whole items
out of training), which is why its accuracy is only about 0.5: it is good at known items and unsure
about new ones, and the app only shows a category hint when the confidence is 0.6 or more.
To use real data, replace `make_listings`, `make_moderation_examples` and `make_category_examples`
with a loader and keep the rest.

## Run it

    python -m venv .venv && .venv/Scripts/activate      # Windows; use bin/activate elsewhere
    pip install -r requirements-dev.txt
    python -m training.train_all                        # trains all three, records the runs in MLflow
    uvicorn app.main:app --port 8090
    pytest

`train_all` only replaces a saved model if the new one scores better (lower error for price, higher
F1 for moderation, higher accuracy for category). Price and moderation are compared with the saved
model on the same test data; the category model is compared with the score saved next to it.
Runs and model versions are recorded in MLflow (a local SQLite file under `mlflow/`, or the server
in `MLFLOW_TRACKING_URI`); a model that passed gets the registry alias `production`. Look at them with
`mlflow ui --backend-store-uri sqlite:///mlflow/mlflow.db`.

## Settings

| Variable | Default | |
|---|---|---|
| `MODELS_DIR` | `models` | where the trained models are |
| `MODERATION_THRESHOLD` | `0.5` | a listing is flagged at or above this score |
| `MLFLOW_TRACKING_URI` | local SQLite | where training runs are recorded |

The Docker image trains the models while it is built, so the container starts with no setup.
