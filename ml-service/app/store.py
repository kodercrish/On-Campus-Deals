"""Holds the trained models the service answers with."""
import json
from dataclasses import dataclass
from pathlib import Path

import joblib

MODEL_NAMES = ("price", "moderation", "category")


@dataclass(frozen=True)
class LoadedModel:
    pipeline: object
    version: str
    metrics: dict


class ModelStore:
    """Loads each model once, at startup. A model that has not been trained is simply missing.

    A model is two files: <name>.joblib (the pipeline) and <name>.json (version and scores).
    """

    def __init__(self, models_dir: Path):
        self.models: dict[str, LoadedModel] = {}
        for name in MODEL_NAMES:
            model_file, meta_file = models_dir / f"{name}.joblib", models_dir / f"{name}.json"
            if model_file.exists() and meta_file.exists():
                meta = json.loads(meta_file.read_text())
                self.models[name] = LoadedModel(joblib.load(model_file), meta["version"], meta.get("metrics", {}))

    def get(self, name: str) -> LoadedModel | None:
        return self.models.get(name)

    @property
    def ready(self) -> bool:
        return all(name in self.models for name in MODEL_NAMES)
