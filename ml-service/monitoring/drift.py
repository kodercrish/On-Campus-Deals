"""Drift check: are the live predictions still like the ones on the data the models were trained on?

    python -m monitoring.drift --models-dir models --es http://localhost:9200 --out drift

Reference: the current models' answers on the synthetic training data. Live: the predictions the
service logged (Elasticsearch, index oncampus-logs-*). Inputs are only logged as hashes, so the
check compares what the models answered: the moderation score and the suggested price.
Writes one Evidently HTML report per model and drift.json with the summary. Exit code is 0 either
way: drift is something to look at (and a reason to retrain), not a broken build.
"""
import argparse
import json
from pathlib import Path

import numpy as np
import pandas as pd
import requests
from evidently import Report
from evidently.presets import DataDriftPreset

from training.common import load_model
from training.data import make_listings, make_moderation_examples

MIN_LIVE = 30   # fewer than this and the comparison says nothing


def live_predictions(es: str, model: str, field: str, days: int) -> pd.DataFrame:
    query = {
        "size": 5000,
        "_source": [f"log.output.{field}"],
        "query": {"bool": {"filter": [
            {"term": {"log.event.keyword": "prediction"}},
            {"term": {"log.model.keyword": model}},
            {"range": {"@timestamp": {"gte": f"now-{days}d"}}},
        ]}},
    }
    r = requests.post(f"{es}/oncampus-logs-*/_search", json=query, timeout=30)
    r.raise_for_status()
    values = [hit["_source"]["log"]["output"][field] for hit in r.json()["hits"]["hits"]]
    return pd.DataFrame({field: values}, dtype=float)


def reference_predictions(models_dir: Path, model: str, field: str, rows: int) -> pd.DataFrame | None:
    loaded = load_model(models_dir, model)
    if loaded is None:
        return None
    pipeline = loaded[0]
    if model == "moderation":
        texts, _ = make_moderation_examples(rows, seed=7)
        values = pipeline.predict_proba(texts)[:, 1]
    else:
        values = pipeline.predict([x.text for x in make_listings(rows, seed=7)])
    return pd.DataFrame({field: np.asarray(values, dtype=float)})


def check(models_dir: Path, es: str, out: Path, days: int, rows: int) -> dict:
    out.mkdir(parents=True, exist_ok=True)
    summary = {}
    for model, field in [("moderation", "score"), ("price", "suggested_price")]:
        live = live_predictions(es, model, field, days)
        reference = reference_predictions(models_dir, model, field, rows)
        if reference is None:
            summary[model] = {"status": "no model"}
            continue
        if len(live) < MIN_LIVE:
            summary[model] = {"status": "not enough live predictions", "live": len(live)}
            continue
        snapshot = Report([DataDriftPreset()]).run(live, reference)
        snapshot.save_html(str(out / f"drift-{model}.html"))
        drift = next(m for m in snapshot.dict()["metrics"] if m["metric_name"].startswith("ValueDrift"))
        p_value = float(drift["value"])
        summary[model] = {"status": "drift" if p_value < 0.05 else "no drift", "p_value": round(p_value, 4),
                          "live": len(live), "live_mean": round(float(live[field].mean()), 4),
                          "reference_mean": round(float(reference[field].mean()), 4)}
    (out / "drift.json").write_text(json.dumps(summary, indent=2))
    return summary


def main(argv=None) -> dict:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--models-dir", default="models")
    parser.add_argument("--es", default="http://localhost:9200")
    parser.add_argument("--out", default="drift")
    parser.add_argument("--days", type=int, default=7)
    parser.add_argument("--rows", type=int, default=1000)
    args = parser.parse_args(argv)
    summary = check(Path(args.models_dir), args.es, Path(args.out), args.days, args.rows)
    for model, result in summary.items():
        print(f"{model}: {result}")
    return summary


if __name__ == "__main__":
    main()
