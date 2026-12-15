# ---- build stage: train the models ----
FROM python:3.13-slim AS build
WORKDIR /build
COPY requirements.txt requirements-train.txt ./
RUN pip install --no-cache-dir -r requirements-train.txt
COPY app ./app
COPY training ./training
COPY release ./release
# In the pipeline, the models promoted by the "Train models" stage are in release/ and are shipped as they are.
# Otherwise (a plain checkout) it trains its own on the synthetic data, seeded so every build gives the same models.
RUN if [ -f release/price.joblib ]; then mkdir /models && cp release/*.joblib release/*.json /models/;     else python -m training.train_all --no-mlflow --models-dir /models; fi

# ---- run stage: only what serving needs ----
FROM python:3.13-slim
WORKDIR /srv
RUN groupadd --system app && useradd --system --gid app app
COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
COPY --from=build /models /srv/models
ENV MODELS_DIR=/srv/models
USER app
EXPOSE 8090
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8090"]
