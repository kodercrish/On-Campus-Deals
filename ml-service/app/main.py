import time

from fastapi import FastAPI, HTTPException, Request, Response
from prometheus_client import CONTENT_TYPE_LATEST, generate_latest

from app import deals, metrics
from app.config import Settings
from app.features import category_text, moderation_text, price_text
from app.prediction_log import input_hash, log_prediction
from app.schemas import (CategoryGuess, CategoryRequest, CategoryResponse, Deal, DealsRequest, DealsResponse,
                         ModerationRequest, ModerationResponse, PriceRequest, PriceResponse, SimilarMatch,
                         SimilarRequest, SimilarResponse)
from app.similar import rank_similar
from app.store import ModelStore


def _needs(store: ModelStore, name: str):
    model = store.get(name)
    if model is None:
        raise HTTPException(status_code=503, detail=f"The {name} model has not been trained yet")
    return model


def create_app(settings: Settings | None = None) -> FastAPI:
    settings = settings or Settings.from_env()
    store = ModelStore(settings.models_dir)
    for name, loaded in store.models.items():
        metrics.MODEL_INFO.labels(name, loaded.version).set(1)

    app = FastAPI(title="OnCampus Deals ML service")
    app.state.store = store

    @app.post("/predict/price", response_model=PriceResponse)
    def predict_price(body: PriceRequest, request: Request) -> PriceResponse:
        model = _needs(store, "price")
        started = time.perf_counter()
        text = price_text(body.title, body.description, body.category, body.condition)
        suggested = float(model.pipeline.predict([text])[0])
        metrics.LATENCY.labels("price").observe(time.perf_counter() - started)
        metrics.PREDICTIONS.labels("price").inc()

        # The range is as wide as the model's typical miss on its test data.
        spread = min(max(model.metrics.get("mape", 0.2), 0.05), 0.5)
        result = PriceResponse(suggested_price=_round(suggested), low=_round(suggested * (1 - spread)),
                               high=_round(suggested * (1 + spread)), model_version=model.version)
        log_prediction("price", model.version, input_hash(text),
                       {"suggested_price": result.suggested_price, "category": body.category,
                        "condition": body.condition}, request_id=request.headers.get("x-request-id"))
        return result

    @app.post("/moderate", response_model=ModerationResponse)
    def moderate(body: ModerationRequest, request: Request) -> ModerationResponse:
        model = _needs(store, "moderation")
        started = time.perf_counter()
        text = moderation_text(body.title, body.description)
        score = float(model.pipeline.predict_proba([text])[0][1])
        metrics.LATENCY.labels("moderation").observe(time.perf_counter() - started)
        metrics.PREDICTIONS.labels("moderation").inc()
        metrics.SCORE.observe(score)

        flagged = score >= settings.moderation_threshold
        if flagged:
            metrics.FLAGGED.inc()
        result = ModerationResponse(flagged=flagged, score=round(score, 4), model_version=model.version)
        log_prediction("moderation", model.version, input_hash(text),
                       {"flagged": flagged, "score": result.score}, request_id=request.headers.get("x-request-id"))
        return result

    @app.post("/predict/category", response_model=CategoryResponse)
    def predict_category(body: CategoryRequest, request: Request) -> CategoryResponse:
        model = _needs(store, "category")
        started = time.perf_counter()
        text = category_text(body.title, body.description)
        probabilities = model.pipeline.predict_proba([text])[0]
        metrics.LATENCY.labels("category").observe(time.perf_counter() - started)
        metrics.PREDICTIONS.labels("category").inc()

        best_first = sorted(zip(model.pipeline.classes_, probabilities), key=lambda pair: pair[1], reverse=True)
        guesses = [CategoryGuess(category=name, confidence=round(float(p), 4)) for name, p in best_first[:3]]
        result = CategoryResponse(category=guesses[0].category, confidence=guesses[0].confidence,
                                  alternatives=guesses[1:], model_version=model.version)
        log_prediction("category", model.version, input_hash(text),
                       {"category": result.category, "confidence": result.confidence},
                       request_id=request.headers.get("x-request-id"))
        return result

    @app.post("/predict/deals", response_model=DealsResponse)
    def predict_deals(body: DealsRequest, request: Request) -> DealsResponse:
        """Rates many listings at once: is the asking price a great deal, fair, or high for what it is."""
        model = _needs(store, "price")
        if not body.items:
            return DealsResponse(deals=[], model_version=model.version)
        started = time.perf_counter()
        texts = [price_text(i.title, i.description, i.category, i.condition) for i in body.items]
        fair_prices = model.pipeline.predict(texts)
        metrics.LATENCY.labels("deals").observe(time.perf_counter() - started)
        metrics.PREDICTIONS.labels("deals").inc(len(body.items))

        rated = []
        for item, fair in zip(body.items, fair_prices):
            fair = _round(float(fair))
            rating, ratio = deals.rate(item.price, fair)
            rated.append(Deal(id=item.id, rating=rating, fair_price=fair, ratio=round(ratio, 3)))
        log_prediction("deals", model.version, input_hash(*texts),
                       {"items": len(rated), "great": sum(d.rating == "GREAT" for d in rated)},
                       request_id=request.headers.get("x-request-id"))
        return DealsResponse(deals=rated, model_version=model.version)

    @app.post("/similar", response_model=SimilarResponse)
    def similar(body: SimilarRequest) -> SimilarResponse:
        started = time.perf_counter()
        matches = rank_similar(body.target.model_dump(), [c.model_dump() for c in body.candidates], body.limit)
        metrics.LATENCY.labels("similar").observe(time.perf_counter() - started)
        metrics.PREDICTIONS.labels("similar").inc()
        return SimilarResponse(matches=[SimilarMatch(id=i, score=score) for i, score in matches])

    @app.get("/healthz")
    def liveness() -> dict:
        return {"status": "ok"}

    @app.get("/readyz")
    def readiness(response: Response) -> dict:
        if not store.ready:
            response.status_code = 503
        return {"ready": store.ready, "models": {name: m.version for name, m in store.models.items()}}

    @app.get("/version")
    def version() -> dict:
        return {name: {"version": m.version, "metrics": m.metrics} for name, m in store.models.items()}

    @app.get("/metrics")
    def prometheus() -> Response:
        return Response(generate_latest(), media_type=CONTENT_TYPE_LATEST)

    return app


def _round(value: float) -> float:
    """Prices are shown in whole tens of rupees, never negative."""
    return float(max(10, round(value / 10) * 10))


app = create_app()
