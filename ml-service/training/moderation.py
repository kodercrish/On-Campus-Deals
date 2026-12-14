"""Listing moderation: flags scams, off-platform deals and banned items."""
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import f1_score, precision_score, recall_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import make_pipeline, make_union

from training.common import DATA_NOTE, TrainResult, load_model, new_version, save_model, should_promote
from training.data import make_moderation_examples
from training.tracking import NullTracker

NAME = "moderation"


def build_pipeline(c: float = 10.0):
    # Word features catch phrases ("pay advance"); character features survive misspellings ("whatsap").
    features = make_union(
        TfidfVectorizer(ngram_range=(1, 2), min_df=2, sublinear_tf=True),
        TfidfVectorizer(analyzer="char_wb", ngram_range=(3, 5), min_df=3, sublinear_tf=True),
    )
    # "balanced": violations are rare, so a mistake on one must cost more than a mistake on a normal listing.
    return make_pipeline(features, LogisticRegression(alpha=1.0 / c, class_weight="balanced", max_iter=1000))


def evaluate(pipeline, texts, labels) -> dict:
    predicted = pipeline.predict(texts)
    return {
        "f1": float(f1_score(labels, predicted)),
        "precision": float(precision_score(labels, predicted, zero_division=0)),
        "recall": float(recall_score(labels, predicted)),
    }


def train(models_dir, tracker=None, *, rows: int = 6000, seed: int = 42, c: float = 10.0) -> TrainResult:
    tracker = tracker or NullTracker()
    texts, labels = make_moderation_examples(rows, seed=seed)
    x_train, x_test, y_train, y_test = train_test_split(texts, labels, test_size=0.2, random_state=seed,
                                                        stratify=labels)
    pipeline = build_pipeline(c).fit(x_train, y_train)
    metrics = evaluate(pipeline, x_test, y_test)

    current = load_model(models_dir, NAME)
    current_metrics = evaluate(current[0], x_test, y_test) if current else None
    promoted = should_promote(metrics["f1"], current_metrics["f1"] if current_metrics else None,
                              higher_is_better=True)

    version = new_version(pipeline)
    registry_version = tracker.record(NAME, pipeline, {"rows": rows, "seed": seed, "C": c, "data": DATA_NOTE},
                                      metrics, promoted, version)
    if promoted:
        save_model(models_dir, NAME, pipeline, {"name": NAME, "version": version, "metrics": metrics,
                                                "data": DATA_NOTE, "registry_version": registry_version})
    return TrainResult(NAME, version, metrics, current_metrics, promoted, registry_version)
