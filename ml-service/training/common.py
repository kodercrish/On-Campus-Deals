"""Saving and loading trained models, and deciding whether a new one replaces the old.

A trained model is two files in the models folder: <name>.joblib (the scikit-learn pipeline)
and <name>.json (version, metrics and how it was made). The service reads those two files.
"""
import hashlib
import io
import json
from dataclasses import dataclass, field
from datetime import datetime, timezone
from pathlib import Path

import joblib

DATA_NOTE = "synthetic-v1"


def should_promote(new_score: float, current_score: float | None, *, higher_is_better: bool,
                   min_gain: float = 0.0) -> bool:
    """A new model replaces the current one only if it is better. With no current model it always does."""
    if current_score is None:
        return True
    gain = new_score - current_score if higher_is_better else current_score - new_score
    return gain > min_gain


def new_version(pipeline) -> str:
    """Time of training plus a short hash of the model, e.g. 20261214.153045-3fa9c2d1."""
    buffer = io.BytesIO()
    joblib.dump(pipeline, buffer)
    digest = hashlib.sha256(buffer.getvalue()).hexdigest()[:8]
    return f"{datetime.now(timezone.utc).strftime('%Y%m%d.%H%M%S')}-{digest}"


def save_model(models_dir: Path, name: str, pipeline, metadata: dict) -> None:
    models_dir.mkdir(parents=True, exist_ok=True)
    joblib.dump(pipeline, models_dir / f"{name}.joblib")
    (models_dir / f"{name}.json").write_text(json.dumps(metadata, indent=2))


def load_model(models_dir: Path, name: str):
    """The pipeline and its metadata, or None if that model has not been trained yet."""
    model_file = models_dir / f"{name}.joblib"
    meta_file = models_dir / f"{name}.json"
    if not model_file.exists() or not meta_file.exists():
        return None
    return joblib.load(model_file), json.loads(meta_file.read_text())


@dataclass
class TrainResult:
    name: str
    version: str
    metrics: dict
    current_metrics: dict | None
    promoted: bool
    registry_version: str | None = None
    notes: list[str] = field(default_factory=list)

    def summary(self) -> str:
        shown = ", ".join(f"{key}={value:.3f}" for key, value in self.metrics.items())
        if self.current_metrics:
            before = ", ".join(f"{key}={value:.3f}" for key, value in self.current_metrics.items())
            comparison = f"  (current model: {before})"
        else:
            comparison = "  (no current model)"
        decision = "PROMOTED" if self.promoted else "kept the current model"
        return f"{self.name}: {shown}{comparison} -> {decision}"
