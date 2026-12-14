"""Price suggestion: predicts what a listing should cost from its title, description, category and condition."""
import numpy as np
from sklearn.compose import TransformedTargetRegressor
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import Ridge
from sklearn.metrics import mean_absolute_error
from sklearn.model_selection import train_test_split
from sklearn.pipeline import make_pipeline

from training.common import DATA_NOTE, TrainResult, load_model, new_version, save_model, should_promote
from training.data import make_listings
from training.tracking import NullTracker

NAME = "price"


def build_pipeline(alpha: float = 1.0):
    # The price is learned on a log scale, so a 300 rupee book and a 30000 rupee laptop weigh the same.
    return TransformedTargetRegressor(
        regressor=make_pipeline(TfidfVectorizer(ngram_range=(1, 2), min_df=2, sublinear_tf=True), Ridge(alpha=alpha)),
        func=np.log1p,
        inverse_func=np.expm1,
    )


def evaluate(pipeline, texts, prices) -> dict:
    predicted = pipeline.predict(texts)
    return {
        "mae": float(mean_absolute_error(prices, predicted)),
        # the typical miss as a share of the real price
        "mape": float(np.mean(np.abs(predicted - prices) / prices)),
    }


def train(models_dir, tracker=None, *, rows: int = 6000, seed: int = 42, alpha: float = 1.0) -> TrainResult:
    tracker = tracker or NullTracker()
    listings = make_listings(rows, seed=seed)
    texts = [x.text for x in listings]
    prices = np.array([x.price for x in listings])
    x_train, x_test, y_train, y_test = train_test_split(texts, prices, test_size=0.2, random_state=seed)

    pipeline = build_pipeline(alpha).fit(x_train, y_train)
    metrics = evaluate(pipeline, x_test, y_test)

    # The new model is judged on the same test set as the one currently in use.
    current = load_model(models_dir, NAME)
    current_metrics = evaluate(current[0], x_test, y_test) if current else None
    promoted = should_promote(metrics["mape"], current_metrics["mape"] if current_metrics else None,
                              higher_is_better=False)

    version = new_version(pipeline)
    registry_version = tracker.record(NAME, pipeline, {"rows": rows, "seed": seed, "alpha": alpha, "data": DATA_NOTE},
                                      metrics, promoted, version)
    if promoted:
        save_model(models_dir, NAME, pipeline, {"name": NAME, "version": version, "metrics": metrics,
                                                "data": DATA_NOTE, "registry_version": registry_version})
    return TrainResult(NAME, version, metrics, current_metrics, promoted, registry_version)
