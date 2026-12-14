"""Experiment tracking and the model registry (MLflow).

Every training run is recorded: its settings, its scores and the model itself. A model that
passed the check is also given the alias "production" in the registry, so it is easy to see
which one is live and to compare runs later.
"""
from pathlib import Path


class NullTracker:
    """Does nothing. For quick runs and tests."""

    def record(self, name: str, pipeline, params: dict, metrics: dict, promoted: bool, version: str) -> str | None:
        return None


class MlflowTracker:
    def __init__(self, tracking_uri: str, experiment: str = "oncampus-deals"):
        import mlflow

        self._mlflow = mlflow
        mlflow.set_tracking_uri(tracking_uri)
        mlflow.set_experiment(experiment)

    @staticmethod
    def default_uri(base: Path) -> str:
        """A local SQLite file, so no server is needed. Point MLFLOW_TRACKING_URI at a real server later."""
        folder = base / "mlflow"
        folder.mkdir(parents=True, exist_ok=True)
        return f"sqlite:///{(folder / 'mlflow.db').as_posix()}"

    def record(self, name: str, pipeline, params: dict, metrics: dict, promoted: bool, version: str) -> str | None:
        """Logs one run and registers the model. Returns the registry version number."""
        from mlflow.tracking import MlflowClient

        mlflow = self._mlflow
        registered_name = f"oncampus-{name}"
        with mlflow.start_run(run_name=f"{name}-{version}"):
            mlflow.log_params(params)
            mlflow.log_metrics(metrics)
            mlflow.set_tags({"model": name, "version": version, "promoted": str(promoted).lower()})
            info = mlflow.sklearn.log_model(pipeline, name="model", registered_model_name=registered_name)
        registry_version = str(info.registered_model_version)
        if promoted:
            MlflowClient().set_registered_model_alias(registered_name, "production", registry_version)
        return registry_version
