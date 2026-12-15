import json
import logging

PRICE = {"title": "Hero Sprint cycle", "description": "Used for a year, some wear.", "category": "CYCLES",
         "condition": "USED"}
FINE = {"title": "Engineering Physics textbook", "description": "Second edition. Can pick up from the hostel."}
DEAL = {"id": "a1", "title": "Hero Sprint cycle", "description": "Used for a year.", "category": "CYCLES",
        "condition": "USED", "price": 2500}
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
    assert empty_client.post("/predict/category", json={"title": "Desk lamp"}).status_code == 503
    assert empty_client.post("/predict/deals", json={"items": [DEAL]}).status_code == 503


def test_liveness_is_always_ok_but_readiness_needs_every_model(client, empty_client):
    assert empty_client.get("/healthz").status_code == 200
    assert empty_client.get("/readyz").status_code == 503
    ready = client.get("/readyz")
    assert ready.status_code == 200 and set(ready.json()["models"]) == {"price", "moderation", "category"}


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


def test_the_category_is_guessed_from_the_title(client):
    cycle = client.post("/predict/category", json={"title": "Hero Sprint cycle", "description": "Used for a year."}).json()
    book = client.post("/predict/category", json={"title": "Engineering Physics textbook"}).json()

    assert cycle["category"] == "CYCLES" and cycle["confidence"] > 0.5
    assert book["category"] == "BOOKS"
    assert len(cycle["alternatives"]) == 2 and cycle["alternatives"][0]["confidence"] <= cycle["confidence"]
    assert cycle["model_version"]


def test_deals_rate_a_low_price_great_and_a_high_price_high(client):
    fair = client.post("/predict/price", json=PRICE).json()["suggested_price"]
    items = [{**PRICE, "id": "low", "price": fair * 0.5}, {**PRICE, "id": "fair", "price": fair},
             {**PRICE, "id": "high", "price": fair * 2}]

    body = client.post("/predict/deals", json={"items": items}).json()
    rated = {d["id"]: d for d in body["deals"]}

    assert [d["id"] for d in body["deals"]] == ["low", "fair", "high"]
    assert (rated["low"]["rating"], rated["fair"]["rating"], rated["high"]["rating"]) == ("GREAT", "FAIR", "HIGH")
    assert rated["low"]["ratio"] < 1 < rated["high"]["ratio"]
    assert rated["fair"]["fair_price"] == fair


def test_deals_accept_an_empty_list_and_refuse_a_free_item(client):
    assert client.post("/predict/deals", json={"items": []}).json()["deals"] == []
    assert client.post("/predict/deals", json={"items": [{**DEAL, "price": 0}]}).status_code == 422


def test_similar_puts_the_same_kind_of_item_first(client):
    cycles = [{"id": "c1", "title": "Gear cycle 21 speed", "description": "Front suspension, disc brakes.", "category": "CYCLES"},
              {"id": "c2", "title": "Mountain bike", "description": "Aluminium frame cycle.", "category": "CYCLES"}]
    others = [{"id": "b1", "title": "Organic Chemistry textbook", "description": "Reaction mechanisms.", "category": "BOOKS"},
              {"id": "e1", "title": "Desk lamp LED", "description": "Three brightness levels.", "category": "ELECTRONICS"}]
    target = {"title": "Hero Sprint cycle", "description": "Single speed cycle, smooth brakes.", "category": "CYCLES"}

    body = client.post("/similar", json={"target": target, "candidates": others + cycles, "limit": 3}).json()

    assert {m["id"] for m in body["matches"][:2]} == {"c1", "c2"}
    assert all(0 < m["score"] <= 1 for m in body["matches"])


def test_similar_with_no_candidates_is_empty(client):
    target = {"title": "Hero Sprint cycle", "category": "CYCLES"}

    assert client.post("/similar", json={"target": target, "candidates": []}).json() == {"matches": []}


def test_similar_also_works_for_a_search_with_no_category(client):
    candidates = [{"id": "lock", "title": "Cycle lock", "description": "Cable lock with keys.", "category": "CYCLES"},
                  {"id": "pump", "title": "Cycle pump", "description": "Works on all valves.", "category": "CYCLES"},
                  {"id": "lamp", "title": "Desk lamp", "description": "Warm light.", "category": "ELECTRONICS"}]

    body = client.post("/similar", json={"target": {"title": "hero cycle"}, "candidates": candidates}).json()

    assert {m["id"] for m in body["matches"]} == {"lock", "pump"}

