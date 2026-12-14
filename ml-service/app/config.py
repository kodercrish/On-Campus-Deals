import os
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class Settings:
    models_dir: Path
    # A listing is flagged when the model's score is at least this.
    moderation_threshold: float

    @staticmethod
    def from_env() -> "Settings":
        return Settings(
            models_dir=Path(os.environ.get("MODELS_DIR", "models")),
            moderation_threshold=float(os.environ.get("MODERATION_THRESHOLD", "0.5")),
        )
