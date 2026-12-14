"""Prometheus metrics, served at /metrics."""
from prometheus_client import Counter, Gauge, Histogram

PREDICTIONS = Counter("ml_predictions_total", "Predictions made", ["model"])
FLAGGED = Counter("ml_moderation_flagged_total", "Listings the moderation model flagged")
LATENCY = Histogram("ml_prediction_seconds", "Time to make one prediction", ["model"],
                    buckets=(0.001, 0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1))
MODEL_INFO = Gauge("ml_model_loaded", "1 for each model version that is loaded", ["model", "version"])
SCORE = Histogram("ml_moderation_score", "Scores given by the moderation model",
                  buckets=(0.05, 0.1, 0.25, 0.4, 0.5, 0.6, 0.75, 0.9, 0.95, 0.99))
