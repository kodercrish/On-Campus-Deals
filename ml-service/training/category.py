"""Category suggestion: guesses which category a listing belongs to from its title and description."""
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score
from sklearn.model_selection import GroupKFold
from sklearn.pipeline import make_pipeline, make_union

from training.common import DATA_NOTE, TrainResult, load_model, new_version, save_model, should_promote
from training.data import make_category_examples
from training.tracking import NullTracker

NAME = "category"


def build_pipeline(c: float = 10.0):
    # Word features know "textbook"; character features still work on a word the model has not seen ("textbooks").
    features = make_union(
        TfidfVectorizer(ngram_range=(1, 2), min_df=2, sublinear_tf=True),
        TfidfVectorizer(analyzer="char_wb", ngram_range=(3, 5), min_df=3, sublinear_tf=True),
    )
    return make_pipeline(features, LogisticRegression(alpha=1.0 / c, max_iter=1000))


def evaluate(pipeline, texts, labels) -> dict:
    predicted = pipeline.predict(texts)
    return {"accuracy": float(accuracy_score(labels, predicted)),
            "macro_f1": float(f1_score(labels, predicted, average="macro"))}


def train(models_dir, tracker=None, *, rows: int = 6000, seed: int = 42, c: float = 10.0) -> TrainResult:
    tracker = tracker or NullTracker()
    texts, labels, items = make_category_examples(rows, seed=seed)

    # The score is measured on items the model has not seen: each fold keeps whole items out of training.
    # That is the honest number for a seller typing something new. The model that is kept learns from everything.
    scores = []
    for train_idx, test_idx in GroupKFold(n_splits=5).split(texts, labels, items):
        fold = build_pipeline(c).fit([texts[i] for i in train_idx], [labels[i] for i in train_idx])
        scores.append(evaluate(fold, [texts[i] for i in test_idx], [labels[i] for i in test_idx]))
    metrics = {key: float(np.mean([score[key] for score in scores])) for key in scores[0]}
    pipeline = build_pipeline(c).fit(texts, labels)

    # No shared test set here (the kept model has seen every item), so compare with the score stored with it.
    current = load_model(models_dir, NAME)
    current_metrics = current[1]["metrics"] if current else None
    promoted = should_promote(metrics["accuracy"], current_metrics["accuracy"] if current_metrics else None,
                              higher_is_better=True)

    version = new_version(pipeline)
    registry_version = tracker.record(NAME, pipeline, {"rows": rows, "seed": seed, "C": c, "data": DATA_NOTE},
                                      metrics, promoted, version)
    if promoted:
        save_model(models_dir, NAME, pipeline, {"name": NAME, "version": version, "metrics": metrics,
                                                "data": DATA_NOTE, "registry_version": registry_version})
    return TrainResult(NAME, version, metrics, current_metrics, promoted, registry_version)
