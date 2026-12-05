import json
from test_bridge import _get_auth_headers, client  # noqa: F401


def test_hermes_models_include_hset_metadata(client, tmp_path, monkeypatch):  # noqa: F811
    from adapters import ModelCatalog

    cfg_yaml = tmp_path / "config.yaml"
    cfg_yaml.write_text(
        "model:\n"
        "  default: nvidia/Qwen3.8-Flash-Next-FP4-Local\n"
        "  context_length: 262144\n"
        "agent:\n"
        "  reasoning_effort: medium\n"
        "  reasoning_overrides:\n"
        "    gemini-3-8-flash: low\n",
        encoding="utf-8",
    )
    ctx_json = tmp_path / "model_contexts.json"
    ctx_json.write_text(json.dumps({"gemini/gemini-3.8-flash": 131072}), encoding="utf-8")
    reg_sh = tmp_path / "model_registry.sh"
    reg_sh.write_text(
        'GEMINI_MODELS=("gemini/gemini-3.8-flash")\n'
        'OPENROUTER_MODELS=()\n',
        encoding="utf-8",
    )

    monkeypatch.setenv("HERMES_CONFIG_YAML", str(cfg_yaml))
    monkeypatch.setenv("HERMES_MODEL_CONTEXTS_JSON", str(ctx_json))
    monkeypatch.setenv("MODEL_REGISTRY_FILE", str(reg_sh))
    ModelCatalog._cache.clear()

    headers = _get_auth_headers(client)
    res = client.get("/api/v1/models?agent=hermes&refresh=true", headers=headers)
    assert res.status_code == 200
    models = {m["id"]: m for m in res.json()["models"]}
    assert "gemini/gemini-3.8-flash" in models
    g = models["gemini/gemini-3.8-flash"]
    assert g["default_context_length"] == 131072
    assert g["max_context_length"] == 1048576
    assert 131072 in g["context_options"]
    assert 1048576 in g["context_options"]
    assert g["default_reasoning"] == "low"
    assert g["reasoning_options"] == ["none", "low", "medium", "high"]


def test_create_hermes_session_with_reasoning_and_context(client, tmp_path, monkeypatch):  # noqa: F811
    captured = {}

    class DummyProc:
        pid = 43210

        def wait(self):
            return 0

    def fake_popen(cmd, **kwargs):
        captured["cmd"] = list(cmd)
        return DummyProc()

    monkeypatch.setattr("subprocess.Popen", fake_popen)
    fake_hermes = tmp_path / "hermes"
    fake_hermes.write_text("#!/bin/sh\nexit 0\n", encoding="utf-8")
    fake_hermes.chmod(0o755)
    ctx_json = tmp_path / "model_contexts.json"
    cfg_yaml = tmp_path / "config.yaml"
    cfg_yaml.write_text("model:\n  default: other/model\n", encoding="utf-8")

    monkeypatch.setenv("HERMES_BIN", str(fake_hermes))
    monkeypatch.setenv("HERMES_MODEL_CONTEXTS_JSON", str(ctx_json))
    monkeypatch.setenv("HERMES_CONFIG_YAML", str(cfg_yaml))

    headers = _get_auth_headers(client)
    res = client.post(
        "/api/v1/threads",
        json={
            "agent": "hermes",
            "prompt": "Hello with options",
            "model": "gemini/gemini-3.8-flash",
            "context_length": 131072,
            "reasoning_effort": "low",
        },
        headers=headers,
    )
    assert res.status_code == 202
    assert "--provider" in captured["cmd"]
    assert "gemini" in captured["cmd"]
    assert "--reasoning" in captured["cmd"]
    idx = captured["cmd"].index("--reasoning")
    assert captured["cmd"][idx + 1] == "low"
    saved = json.loads(ctx_json.read_text(encoding="utf-8"))
    assert saved["gemini/gemini-3.8-flash"] == 131072


def test_create_hermes_session_invalid_options_returns_400(client):  # noqa: F811
    headers = _get_auth_headers(client)
    res1 = client.post(
        "/api/v1/threads",
        json={"agent": "hermes", "prompt": "Hi", "reasoning_effort": "invalid_level"},
        headers=headers,
    )
    assert res1.status_code == 400

    res2 = client.post(
        "/api/v1/threads",
        json={"agent": "hermes", "prompt": "Hi", "context_length": 100},
        headers=headers,
    )
    assert res2.status_code == 400