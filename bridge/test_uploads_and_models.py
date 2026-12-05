import time
from pathlib import Path

from adapters import ModelCatalog
from models import ModelOption
from test_bridge import _get_auth_headers, client  # noqa: F401


def test_upload_file_success(client, tmp_path, monkeypatch):
    monkeypatch.setenv("AGENT_INBOX_UPLOAD_DIR", str(tmp_path))
    headers = _get_auth_headers(client)
    headers["X-Filename"] = "%E3%82%B9%E3%82%AF%E3%82%B7%E3%83%A7.png"
    headers["Content-Type"] = "image/png"
    payload = b"\x89PNG\r\n\x1a\nfakeimagebytes"

    res = client.post("/api/v1/uploads", content=payload, headers=headers)
    assert res.status_code == 200, res.text
    data = res.json()
    assert data["filename"] == "スクショ.png"
    assert data["mime_type"] == "image/png"
    assert data["size"] == len(payload)
    saved_path = Path(data["path"])
    assert saved_path.is_file()
    assert saved_path.parent == tmp_path
    assert saved_path.read_bytes() == payload


def test_upload_file_empty_returns_400(client, tmp_path, monkeypatch):
    monkeypatch.setenv("AGENT_INBOX_UPLOAD_DIR", str(tmp_path))
    headers = _get_auth_headers(client)
    headers["X-Filename"] = "empty.txt"

    res = client.post("/api/v1/uploads", content=b"", headers=headers)
    assert res.status_code == 400


def test_upload_file_requires_auth(client):
    res = client.post("/api/v1/uploads", content=b"abc")
    assert res.status_code == 401


def test_model_catalog_swr_returns_stale_immediately(monkeypatch):
    old_models = [ModelOption(id="old-model", label="Old Model")]
    new_models = [ModelOption(id="new-model", label="New Model")]
    ModelCatalog._cache["agy"] = (time.time() - 999.0, old_models)
    ModelCatalog._refreshing.discard("agy")

    def fake_load():
        time.sleep(0.05)
        return new_models

    monkeypatch.setattr(ModelCatalog, "_load_agy_models", classmethod(lambda cls: fake_load()))

    t0 = time.perf_counter()
    first = ModelCatalog.get_models("agy")
    elapsed = time.perf_counter() - t0
    assert first == old_models
    assert elapsed < 0.04

    deadline = time.time() + 2.0
    while time.time() < deadline:
        cur = ModelCatalog.get_models("agy")
        if cur == new_models:
            break
        time.sleep(0.05)
    assert ModelCatalog.get_models("agy") == new_models


def test_get_uploaded_file_success_and_not_found(client, tmp_path, monkeypatch):
    monkeypatch.setenv("AGENT_INBOX_UPLOAD_DIR", str(tmp_path))
    headers = _get_auth_headers(client)
    headers["X-Filename"] = "thumb.png"
    headers["Content-Type"] = "image/png"
    payload = b"\x89PNG\r\n\x1a\nthumbnailbytes"

    up = client.post("/api/v1/uploads", content=payload, headers=headers)
    assert up.status_code == 200
    stored_name = Path(up.json()["path"]).name

    auth_only = {"Authorization": headers["Authorization"]}
    got = client.get(f"/api/v1/uploads/{stored_name}", headers=auth_only)
    assert got.status_code == 200
    assert got.content == payload

    missing = client.get("/api/v1/uploads/does_not_exist.png", headers=auth_only)
    assert missing.status_code == 404

    unauth = client.get(f"/api/v1/uploads/{stored_name}")
    assert unauth.status_code == 401