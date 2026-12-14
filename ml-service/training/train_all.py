"""Trains the three models.   python -m training.train_all [--models-dir models] [--no-mlflow]

A new model only replaces the one in use if it scores better on the same test data.
Exit code is 0 either way; the printed summary says what happened.
"""
import argparse
import os
from pathlib import Path

from training import category, moderation, price
from training.tracking import MlflowTracker, NullTracker


def main(argv=None) -> list:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--models-dir", default=os.environ.get("MODELS_DIR", "models"))
    parser.add_argument("--rows", type=int, default=6000)
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument("--no-mlflow", action="store_true", help="do not record the run in MLflow")
    args = parser.parse_args(argv)

    models_dir = Path(args.models_dir)
    if args.no_mlflow:
        tracker = NullTracker()
    else:
        uri = os.environ.get("MLFLOW_TRACKING_URI") or MlflowTracker.default_uri(models_dir.parent)
        tracker = MlflowTracker(uri)

    results = [price.train(models_dir, tracker, rows=args.rows, seed=args.seed),
               moderation.train(models_dir, tracker, rows=args.rows, seed=args.seed),
               category.train(models_dir, tracker, rows=args.rows, seed=args.seed)]
    for result in results:
        print(result.summary())
    return results


if __name__ == "__main__":
    main()
