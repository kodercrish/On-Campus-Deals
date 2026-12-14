import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.main import create_app
from training import category, moderation, price


@pytest.fixture(scope="session")
def models_dir(tmp_path_factory):
    folder = tmp_path_factory.mktemp("served-models")
    price.train(folder, rows=2500)
    moderation.train(folder, rows=2500)
    category.train(folder, rows=2500)
    return folder


@pytest.fixture()
def client(models_dir):
    return TestClient(create_app(Settings(models_dir=models_dir, moderation_threshold=0.5)))


@pytest.fixture()
def empty_client(tmp_path):
    return TestClient(create_app(Settings(models_dir=tmp_path, moderation_threshold=0.5)))
