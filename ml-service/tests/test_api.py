import json
import logging

PRICE = {"title": "Hero Sprint cycle", "description": "Used for a year, some wear.", "category": "CYCLES",
         "condition": "USED"}
FINE = {"title": "Engineering Physics textbook", "description": "Second edition. Can pick up from the hostel."}
SCAM = {"title": "Cheap laptop - DM now", "description": "Pay advance on UPI first, no meeting. Whatsapp me only."}


def test_a_price_suggestion_has_a_range_and_the_model_version(client):
    body = client.post("/predict/price", json=PRICE).json()

    assert 1000 < body["suggested_price"] < 4000          # a used cycle, not a laptop
    assert body["low"] < body["suggested_price"] < body["high"]
    assert body["suggested_price"] % 10 == 0
    assert body["model_version"]


def test_the_price_follows_what_is_being_sold(client):
    laptop = client.post("/predict/price", json={**PRICE, "title": "Laptop 8GB RAM", "category": "ELECTRONICS"}).json()
    notebook = client.post("/predict/price", json={**PRICE, "title": "Notebook pack", "category": "STATIONERY"}).json()
    new = client.post("/predict/price", json={**PRICE, "condition": "NEW"}).json()

    assert laptop["suggested_price"] > 5 * notebook["suggested_price"]
    assert new["suggested_price"] > client.post("/predict/price", json=PRICE).json()["suggested_price"]


def test_a_bad_price_request_is_refused(client):
    assert client.post("/predict/price", json={**PRICE, "category": "SPACESHIPS"}).status_code == 422
    assert client.post("/predict/price", json={**PRICE, "title": ""}).status_code == 422
    assert client.post("/predict/price", json={"title": "x"}).status_code == 422


def test_a_scam_is_flagged_and_a_normal_listing_is_not(client):
    scam = client.post("/moderate", json=SCAM).json()
    fine = client.post("/moderate", json=FINE).json()

    assert scam["flagged"] is True and scam["score"] > 0.5
    assert fine["flagged"] is False and fine["score"] < 0.5
    assert scam["model_version"] == fine["model_version"]


def test_a_missing_description_is_fine(client):
    assert client.post("/moderate", json={"title": "Desk lamp"}).status_code == 200


def test_a_bad_moderation_request_is_refused(client):
    assert client.post("/moderate", json={"title": "x" * 121}).status_code == 422
    assert client.post("/moderate", json={"description": "no title"}).status_code == 422


def test_untrained_models_answer_503_instead_of_crashing(empty_client):
    assert empty_client.post("/predict/price", json=PRICE).status_code == 503
    assert empty_client.post("/moderate", json=FINE).status_code == 503


def test_liveness_is_always_ok_but_readiness_needs_both_models(client, empty_client):
    assert empty_client.get("/healthz").status_code == 200
    assert empty_client.get("/readyz").status_code == 503
    ready = client.get("/readyz")
    assert ready.status_code == 200 and set(ready.json()["models"]) == {"price", "moderation"}


def test_version_lists_each_model_with_its_scores(client):
    body = client.get("/version").json()

    assert body["price"]["metrics"]["mape"] < 0.35
    assert "f1" in body["moderation"]["metrics"]


def test_every_prediction_is_logged_without_the_listing_text(client, caplog):
    with caplog.at_level(logging.INFO, logger="predictions"):
        client.post("/predict/price", json=PRICE, headers={"X-Request-Id": "req-42"})
        client.post("/moderate", json=SCAM)

    records = [json.loads(r.getMessage()) for r in caplog.records if r.name == "predictions"]
    assert [r["model"] for r in records] == ["price", "moderation"]
    assert records[0]["request_id"] == "req-42" and records[0]["model_version"]
    assert len(records[0]["input_hash"]) == 16
    assert "Hero" not in caplog.text and "Whatsapp" not in caplog.text
    assert records[1]["output"]["flagged"] is True


def test_metrics_count_predictions(client):
    client.post("/predict/price", json=PRICE)
    client.post("/moderate", json=SCAM)

    text = client.get("/metrics").text

    assert 'ml_predictions_total{model="price"}' in text
    assert 'ml_predictions_total{model="moderation"}' in text
    assert "ml_moderation_flagged_total" in text and "ml_model_loaded" in text
