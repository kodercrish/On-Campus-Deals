import json

import pytest

from training import moderation, price
from training.common import load_model
from training.train_all import main
from training.tracking import NullTracker


@pytest.fixture(scope="module")
def trained(tmp_path_factory):
    models = tmp_path_factory.mktemp("models")
    return models, price.train(models, rows=2500), moderation.train(models, rows=2500)


def test_the_first_run_promotes_both_models_and_saves_them(trained):
    models, price_result, moderation_result = trained

    assert price_result.promoted and moderation_result.promoted
    assert load_model(models, "price") is not None
    assert load_model(models, "moderation") is not None
    assert json.loads((models / "price.json").read_text())["version"] == price_result.version


def test_the_price_model_is_usable(trained):
    _, result, _ = trained

    assert result.metrics["mape"] < 0.35   # typical miss is under about a third of the price


def test_the_price_model_knows_what_matters(trained):
    models, _, _ = trained
    pipeline, _ = load_model(models, "price")
    from app.features import price_text

    laptop = pipeline.predict([price_text("Laptop 8GB RAM", "Used for a year", "ELECTRONICS", "USED")])[0]
    notebook = pipeline.predict([price_text("Notebook pack", "Used for a year", "STATIONERY", "USED")])[0]
    new_cycle = pipeline.predict([price_text("Hero Sprint cycle", "Brand new", "CYCLES", "NEW")])[0]
    used_cycle = pipeline.predict([price_text("Hero Sprint cycle", "Brand new", "CYCLES", "USED")])[0]

    assert laptop > 5 * notebook
    assert new_cycle > used_cycle


def test_moderation_flags_scams_and_leaves_normal_listings_alone(trained):
    models, _, _ = trained
    pipeline, _ = load_model(models, "moderation")
    from app.features import moderation_text

    scam = moderation_text("Cheap laptop - DM now", "Pay advance on UPI first, no meeting. Whatsapp me only.")
    banned = moderation_text("Weed available", "Good quality, deal in person")
    fine = moderation_text("Engineering Physics textbook", "Second edition, no markings. Can pick up from the hostel.")

    assert pipeline.predict([scam, banned, fine]).tolist() == [1, 1, 0]


def test_a_worse_model_does_not_replace_the_current_one(trained, tmp_path):
    models, _, _ = trained
    before = (models / "price.json").read_text()

    # a much weaker model (almost no data) must lose against the saved one
    weak = price.train(models, NullTracker(), rows=120, seed=1)

    assert not weak.promoted
    assert weak.current_metrics is not None
    assert (models / "price.json").read_text() == before


def test_the_command_line_trains_and_reports(tmp_path, capsys):
    results = main(["--models-dir", str(tmp_path / "m"), "--rows", "1500", "--no-mlflow"])

    assert [r.name for r in results] == ["price", "moderation", "category"]
    output = capsys.readouterr().out
    assert "price:" in output and "moderation:" in output and "category:" in output


def test_the_category_model_is_scored_on_items_it_has_not_seen(tmp_path):
    from training import category

    result = category.train(tmp_path, NullTracker(), rows=2500)

    assert result.promoted
    assert 0.3 < result.metrics["accuracy"] < 1.0      # unseen items are hard, so a perfect score would be a bug
    assert category.train(tmp_path, NullTracker(), rows=2500).promoted is False    # the same model is not "better"
