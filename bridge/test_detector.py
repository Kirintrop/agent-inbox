from agent_inbox_bridge.detector import detect_agents, get_enabled_agents
from test_bridge import _get_auth_headers, client  # noqa: F401


def _isolate(monkeypatch, tmp_path, hermes_db=None):
    monkeypatch.setenv("AGY_BIN", "")
    monkeypatch.setenv("HERMES_BIN", "")
    monkeypatch.setenv("OPENCODE_BIN", "")
    monkeypatch.setenv("AGY_SUMMARIES_DB", str(tmp_path / "missing_agy.db"))
    monkeypatch.setenv("HERMES_STATE_DB", str(hermes_db or (tmp_path / "missing_hermes.db")))
    monkeypatch.setenv("OPENCODE_DB", str(tmp_path / "missing_opencode.db"))
    monkeypatch.setenv("AGENT_INBOX_AGENTS", "")


def test_detect_agents_none_available(tmp_path, monkeypatch):
    _isolate(monkeypatch, tmp_path)

    detected = detect_agents()
    assert detected["agy"]["available"] is False
    assert detected["agy"]["enabled"] is False
    assert detected["hermes"]["available"] is False
    assert detected["hermes"]["enabled"] is False
    assert detected["opencode"]["available"] is False
    assert detected["opencode"]["enabled"] is False
    assert get_enabled_agents() == []


def test_detect_agents_single_available_by_db(tmp_path, monkeypatch):
    hermes_db = tmp_path / "state.db"
    hermes_db.write_bytes(b"")
    _isolate(monkeypatch, tmp_path, hermes_db=hermes_db)

    assert get_enabled_agents() == ["hermes"]


def test_detect_opencode_by_db(tmp_path, monkeypatch):
    opencode_db = tmp_path / "opencode.db"
    opencode_db.write_bytes(b"")
    _isolate(monkeypatch, tmp_path)
    monkeypatch.setenv("OPENCODE_DB", str(opencode_db))

    detected = detect_agents()
    assert detected["opencode"]["available"] is True
    assert detected["opencode"]["enabled"] is True
    assert detected["opencode"]["db_path"] == str(opencode_db)
    assert get_enabled_agents() == ["opencode"]


def test_detect_agents_env_override(client, tmp_path, monkeypatch):  # noqa: F811
    monkeypatch.setenv("AGENT_INBOX_AGENTS", "hermes")

    resp = client.get("/api/v1/health")
    assert resp.status_code == 200
    body = resp.json()
    assert body["enabled_agents"] == ["hermes"]
    assert body["agents"]["agy"] == 0
    assert body["agents"]["hermes"] >= 1
    assert "detected_agents" in body
    assert body["detected_agents"]["hermes"]["enabled"] is True
    assert body["detected_agents"]["agy"]["enabled"] is False

    headers = _get_auth_headers(client)
    t_resp = client.get("/api/v1/threads", headers=headers)
    assert t_resp.status_code == 200
    items = t_resp.json()["items"]
    assert len(items) >= 1
    assert all(item["agent"] == "hermes" for item in items)
