import os
import sys

from fastapi.testclient import TestClient

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import agent_inbox_bridge.main as bridge_main
from agent_inbox_bridge.models import ThreadStatePatch
from agent_inbox_bridge.state_store import StateStore


def _make_backup_client(tmp_path, monkeypatch):
    state_db = tmp_path / "bridge_state.db"
    store = StateStore(str(state_db))
    monkeypatch.setenv("AGENT_INBOX_STATE_DB", str(state_db))
    monkeypatch.setattr(bridge_main, "get_state_store", lambda: store)
    token, _ = store.generate_jwt(sub="mobile", device_name="BackupTest")
    headers = {"Authorization": f"Bearer {token}"}
    return TestClient(bridge_main.app), store, headers


def test_backup_endpoints_require_auth(tmp_path, monkeypatch):
    client, _store, _headers = _make_backup_client(tmp_path, monkeypatch)
    assert client.get("/api/v1/backup/export").status_code == 401
    assert client.post("/api/v1/backup/import", json={"mode": "merge", "thread_states": {}}).status_code == 401


def test_backup_export_and_import_merge_replace_and_validation(tmp_path, monkeypatch):
    client, store, headers = _make_backup_client(tmp_path, monkeypatch)

    store.update_thread_state(
        "hermes:t1",
        ThreadStatePatch(
            pinned=True,
            custom_title="My Pinned Thread",
            note="Remember to deploy",
            labels=["urgent", "ops"],
            snooze_until="2099-01-01T00:00:00+00:00",
        ),
    )
    pref_resp = client.put(
        "/api/v1/preferences",
        json={"default_agent": "hermes", "default_workspace": "/tmp/ws"},
        headers=headers,
    )
    assert pref_resp.status_code == 200

    # Export backup
    exp = client.get("/api/v1/backup/export", headers=headers)
    assert exp.status_code == 200
    payload = exp.json()
    assert payload["version"] == 1
    assert payload["exported_at"]
    assert payload["preferences"]["default_agent"] == "hermes"
    assert payload["preferences"]["default_workspace"] == "/tmp/ws"
    assert "hermes:t1" in payload["thread_states"]
    assert payload["thread_states"]["hermes:t1"]["pinned"] is True
    assert payload["thread_states"]["hermes:t1"]["custom_title"] == "My Pinned Thread"
    assert payload["thread_states"]["hermes:t1"]["note"] == "Remember to deploy"
    assert payload["thread_states"]["hermes:t1"]["labels"] == ["urgent", "ops"]
    assert "jwt_secret" not in payload
    assert "paired_devices" not in payload

    # Add a second thread state and mutate t1
    store.update_thread_state("hermes:t2", ThreadStatePatch(starred=True, note="Keep in merge"))
    store.update_thread_state("hermes:t1", ThreadStatePatch(note="Mutated"))

    # Merge import restores t1 while preserving t2
    imp_merge = client.post(
        "/api/v1/backup/import",
        json={
            "mode": "merge",
            "thread_states": payload["thread_states"],
        },
        headers=headers,
    )
    assert imp_merge.status_code == 200
    assert imp_merge.json() == {
        "mode": "merge",
        "restored_thread_states": 1,
        "restored_preferences": False,
    }
    assert store.get_thread_state("hermes:t1")["note"] == "Remember to deploy"
    assert store.get_thread_state("hermes:t2")["starred"] is True

    # Replace import clears t2 and restores preferences
    imp_replace = client.post(
        "/api/v1/backup/import",
        json={
            "mode": "replace",
            "preferences": {"default_agent": "agy", "default_workspace": "/tmp/restored"},
            "thread_states": payload["thread_states"],
        },
        headers=headers,
    )
    assert imp_replace.status_code == 200
    assert imp_replace.json() == {
        "mode": "replace",
        "restored_thread_states": 1,
        "restored_preferences": True,
    }
    assert store.get_thread_state("hermes:t1")["custom_title"] == "My Pinned Thread"
    assert store.get_thread_state("hermes:t2") is None
    assert store.get_preferences()["default_workspace"] == "/tmp/restored"

    # Invalid snooze_until must fail with 422 before modifying DB
    bad = client.post(
        "/api/v1/backup/import",
        json={
            "mode": "replace",
            "thread_states": {
                "hermes:bad": {"snooze_until": "not-a-timestamp"},
            },
        },
        headers=headers,
    )
    assert bad.status_code == 422
    assert store.get_thread_state("hermes:t1") is not None