import json

from sklearn.dummy import DummyRegressor

from training.common import TrainResult, load_model, new_version, save_model, should_promote


def test_a_first_model_is_always_promoted():
    assert should_promote(100.0, None, higher_is_better=False)
    assert should_promote(0.1, None, higher_is_better=True)


def test_a_lower_error_replaces_the_current_model():
    assert should_promote(80.0, 100.0, higher_is_better=False)
    assert not should_promote(120.0, 100.0, higher_is_better=False)


def test_a_higher_score_replaces_the_current_model():
    assert should_promote(0.95, 0.90, higher_is_better=True)
    assert not should_promote(0.85, 0.90, higher_is_better=True)


def test_a_tie_does_not_replace_the_current_model():
    assert not should_promote(100.0, 100.0, higher_is_better=False)
    assert not should_promote(0.9, 0.9, higher_is_better=True)


def test_the_improvement_must_be_bigger_than_the_minimum_gain():
    assert not should_promote(99.5, 100.0, higher_is_better=False, min_gain=1.0)
    assert should_promote(98.0, 100.0, higher_is_better=False, min_gain=1.0)


def test_a_saved_model_comes_back_with_its_details(tmp_path):
    model = DummyRegressor(strategy="constant", constant=7.0).fit([[0]], [7.0])

    save_model(tmp_path / "models", "price", model, {"version": "v1", "metrics": {"mae": 12.5}})
    loaded = load_model(tmp_path / "models", "price")

    assert loaded is not None
    pipeline, metadata = loaded
    assert pipeline.predict([[1]])[0] == 7.0
    assert metadata == {"version": "v1", "metrics": {"mae": 12.5}}
    assert json.loads((tmp_path / "models" / "price.json").read_text())["version"] == "v1"


def test_a_model_that_was_never_trained_is_none(tmp_path):
    assert load_model(tmp_path, "price") is None


def test_versions_differ_for_different_models():
    one = DummyRegressor(strategy="constant", constant=1.0).fit([[0]], [1.0])
    two = DummyRegressor(strategy="constant", constant=2.0).fit([[0]], [2.0])

    assert new_version(one) != new_version(two)
    assert "-" in new_version(one)


def test_the_summary_says_what_happened():
    kept = TrainResult("price", "v1", {"mae": 90.0}, {"mae": 80.0}, promoted=False)
    first = TrainResult("moderation", "v1", {"f1": 0.97}, None, promoted=True)

    assert "kept the current model" in kept.summary() and "mae=80.000" in kept.summary()
    assert "PROMOTED" in first.summary() and "no current model" in first.summary()
