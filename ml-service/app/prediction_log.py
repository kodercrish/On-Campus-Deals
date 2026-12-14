"""One JSON line per prediction, written to stdout where the log pipeline picks it up.

This is the raw material for watching the models later: which version answered, what it said,
and a hash of the input (not the text itself, so no listing content ends up in the logs).
"""
import hashlib
import json
import logging
import sys

logger = logging.getLogger("predictions")
logger.setLevel(logging.INFO)
if not logger.handlers:
    # Plain message only: it is already JSON, which Filebeat/Logstash can parse as it is.
    handler = logging.StreamHandler(sys.stdout)
    handler.setFormatter(logging.Formatter("%(message)s"))
    logger.addHandler(handler)


def input_hash(*parts: str) -> str:
    return hashlib.sha256("\x1f".join(parts).encode()).hexdigest()[:16]


def log_prediction(model: str, version: str, inputs: str, output: dict, *, request_id: str | None = None) -> None:
    logger.info(json.dumps({
        "event": "prediction", "model": model, "model_version": version,
        "input_hash": inputs, "output": output, "request_id": request_id,
    }, sort_keys=True))
