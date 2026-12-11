import json
import os
import sqlite3
import sys
import time

import pytest
from fastapi.testclient import TestClient

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from main import app


@pytest.fixture(scope="function")
def edge_client(tmp_path, monkeypatch):
    hermes_db = tmp_path / "hermes_state.db"
    agy_db = tmp_path / "agy_summaries.db"
    brain_dir = tmp_path / "brain"
    state_db = tmp_path / "bridge_state.db"
    uploads_dir = tmp_path / "uploads"
    uploads_dir.mkdir(parents=True, exist_ok=True)

    hcon = sqlite3.connect(str(hermes_db))
    hcon.execute(
        """
        CREATE TABLE sessions (
            id TEXT PRIMARY KEY,
            display_name TEXT,
            title TEXT,
            cwd TEXT,
            last_activity_at REAL,
            started_at REAL,
            last_read_at REAL,
            message_count INTEGER,
            ended_at REAL,
            archived INTEGER,
            pinned INTEGER,
            hidden INTEGER,
            last_activity_description TEXT
        )
        """
    )
    hcon.execute(
        """
        CREATE TABLE messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            session_id TEXT,
            role TEXT,
            content TEXT,
            tool_name TEXT,
            timestamp REAL,
            active INTEGER
        )
        """
    )
    now = time.time() - 600
    hcon.execute(
        "INSERT INTO sessions VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        ("h1", None, "Hermes Task", "/home/testuser", now, now - 10, None, 2, now, 0, 0, 0, "Done"),
    )
    hcon.execute(
        "INSERT INTO messages (session_id, role, content, tool_name, timestamp, active) VALUES (?, ?, ?, ?, ?, ?)",
        ("h1", "user", "Check server", None, now - 5, 1),
    )
    hcon.execute(
        "INSERT INTO messages (session_id, role, content, tool_name, timestamp, active) VALUES (?, ?, ?, ?, ?, ?)",
        ("h1", "assistant", "Server is OK", None, now, 1),
    )
    hcon.commit()
    hcon.close()

    acon = sqlite3.connect(str(agy_db))
    acon.execute(
        """
        CREATE TABLE conversation_summaries (
            conversation_id TEXT PRIMARY KEY,
            title TEXT,
            preview TEXT,
            step_count INTEGER,
            last_modified_time TEXT,
            status TEXT,
            not_fully_idle INTEGER,
            workspace_uris TEXT,
            parent_conversation_id TEXT
        )
        """
    )
    acon.execute(
        "INSERT INTO conversation_summaries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        (
            "a1",
            "Agy Build App",
            "Let's build Agent Inbox",
            4,
            "2026-11-27 04:00:00+00:00",
            "CASCADE_RUN_STATUS_IDLE",
            0,
            '["file:///home/testuser/workspace/agent-inbox"]',
            "",
        ),
    )
    acon.commit()
    acon.close()

    tpath = brain_dir / "a1" / ".system_generated" / "logs" / "transcript.jsonl"
    tpath.parent.mkdir(parents=True, exist_ok=True)
    tpath.write_text(
        json.dumps(
            {
                "step_index": 0,
                "type": "USER_INPUT",
                "created_at": "2026-11-27T04:00:00Z",
                "content": "<USER_REQUEST>\nHello Agy\n</USER_REQUEST>",
            }
        )
        + "\n"
        + json.dumps(
            {
                "step_index": 1,
                "type": "PLANNER_RESPONSE",
                "created_at": "2026-11-27T04:00:05Z",
                "response": "Hi there!",
                "tool_calls": [{"name": "run_command"}],
            }
        )
        + "\n",
        encoding="utf-8",
    )

    monkeypatch.setenv("HERMES_STATE_DB", str(hermes_db))
    monkeypatch.setenv("AGY_SUMMARIES_DB", str(agy_db))
    monkeypatch.setenv("AGY_BRAIN_DIR", str(brain_dir))
    monkeypatch.setenv("AGENT_INBOX_STATE_DB", str(state_db))
    monkeypatch.setenv("AGENT_INBOX_SEARCH_DB", str(tmp_path / "search_index.db"))
    monkeypatch.setenv("AGENT_INBOX_UPLOAD_DIR", str(uploads_dir))
    monkeypatch.setenv("OPENCODE_BIN", "")
    monkeypatch.setenv("OPENCODE_DB", str(tmp_path / "missing_opencode.db"))

    return TestClient(app)


def _auth_headers(client: TestClient) -> dict:
    r1 = client.post("/api/v1/pair/create")
    assert r1.status_code == 200
    tok = r1.json()["pair_token"]
    r2 = client.post("/api/v1/pair/exchange", json={"pair_token": tok, "device_name": "EdgeTest"})
    assert r2.status_code == 200
    return {"Authorization": f"Bearer {r2.json()['access_token']}"}


PROTECTED_ENDPOINTS = [
    ("GET", "/api/v1/threads", None),
    ("GET", "/api/v1/threads/stale", None),
    ("GET", "/api/v1/threads/hermes:h1", None),
    ("GET", "/api/v1/threads/hermes:h1/messages", None),
    ("GET", "/api/v1/threads/hermes:h1/export", None),
    ("PATCH", "/api/v1/threads/hermes:h1/state", {"read": True}),
    ("POST", "/api/v1/threads/hermes:h1/reply", {"message": "ping"}),
    ("POST", "/api/v1/threads/hermes:h1/cancel", None),
    ("POST", "/api/v1/threads/bulk-state", {"thread_ids": ["hermes:h1"], "patch": {"read": True}}),
    ("GET", "/api/v1/models", None),
    ("GET", "/api/v1/workspaces", None),
    ("GET", "/api/v1/uploads", None),
    ("DELETE", "/api/v1/uploads/sample.txt", None),
    ("POST", "/api/v1/uploads/cleanup", None),
    ("GET", "/api/v1/preferences", None),
    ("PUT", "/api/v1/preferences", {}),
    ("POST", "/api/v1/search/rebuild", None),
    ("GET", "/api/v1/labels", None),
    ("POST", "/api/v1/labels/rename", {"old_name": "a", "new_name": "b"}),
    ("DELETE", "/api/v1/labels/bug", None),
    ("GET", "/api/v1/stats", None),
    ("GET", "/api/v1/devices", None),
    ("DELETE", "/api/v1/devices/fake-id", None),
]


def test_all_protected_endpoints_require_auth(edge_client):
    bad_headers = {"Authorization": "Bearer invalid.jwt.token"}
    for method, path, payload in PROTECTED_ENDPOINTS:
        kwargs = {"json": payload} if payload is not None else {}
        res_missing = edge_client.request(method, path, **kwargs)
        assert res_missing.status_code == 401, f"{method} {path} without auth returned {res_missing.status_code}"

        res_invalid = edge_client.request(method, path, headers=bad_headers, **kwargs)
        assert res_invalid.status_code == 401, f"{method} {path} with bad token returned {res_invalid.status_code}"


def test_pair_exchange_empty_invalid_and_reuse(edge_client):
    assert edge_client.post("/api/v1/pair/exchange", json={"pair_token": ""}).status_code == 401
    assert edge_client.post("/api/v1/pair/exchange", json={"pair_token": "no-such-token"}).status_code == 401

    created = edge_client.post("/api/v1/pair/create")
    assert created.status_code == 200
    tok = created.json()["pair_token"]

    first = edge_client.post("/api/v1/pair/exchange", json={"pair_token": tok})
    assert first.status_code == 200
    assert first.json()["access_token"]

    second = edge_client.post("/api/v1/pair/exchange", json={"pair_token": tok})
    assert second.status_code == 401


def test_query_parameter_boundary_validation(edge_client):
    headers = _auth_headers(edge_client)

    # /api/v1/threads boundaries
    assert edge_client.get("/api/v1/threads?limit=0", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads?limit=201", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads?offset=-1", headers=headers).status_code == 422
    r_far = edge_client.get("/api/v1/threads?limit=1&offset=999", headers=headers)
    assert r_far.status_code == 200
    assert r_far.json()["items"] == []

    # /api/v1/threads/stale boundaries
    assert edge_client.get("/api/v1/threads/stale?days=-1", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads/stale?days=3651", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads/stale?limit=0", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads/stale?limit=501", headers=headers).status_code == 422

    # /api/v1/threads/{id}/messages boundaries
    assert edge_client.get("/api/v1/threads/hermes:h1/messages?limit=0", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads/hermes:h1/messages?limit=501", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads/hermes:h1/messages?offset=-1", headers=headers).status_code == 422
    assert edge_client.get("/api/v1/threads/hermes:h1/messages?order=invalid", headers=headers).status_code == 422

    # /api/v1/uploads/cleanup boundaries
    assert edge_client.post("/api/v1/uploads/cleanup?older_than_days=-1", headers=headers).status_code == 422
    assert edge_client.post("/api/v1/uploads/cleanup?older_than_days=3651", headers=headers).status_code == 422


def test_not_found_and_empty_input_edge_cases(edge_client):
    headers = _auth_headers(edge_client)

    assert edge_client.get("/api/v1/threads/nonexistent:id", headers=headers).status_code == 404
    assert edge_client.get("/api/v1/threads/nonexistent:id/messages", headers=headers).status_code == 404
    assert edge_client.get("/api/v1/threads/nonexistent:id/export", headers=headers).status_code == 404
    assert edge_client.patch("/api/v1/threads/nonexistent:id/state", json={"read": True}, headers=headers).status_code == 404
    assert edge_client.post("/api/v1/threads/nonexistent:id/reply", json={"message": "hi"}, headers=headers).status_code == 404
    assert edge_client.post("/api/v1/threads/hermes:h1/reply", json={"message": "   "}, headers=headers).status_code == 400
    assert edge_client.post("/api/v1/threads/nonexistent:id/cancel", headers=headers).status_code == 404
    assert edge_client.delete("/api/v1/devices/nonexistent-device-id", headers=headers).status_code == 404
    assert edge_client.delete("/api/v1/labels/%20%20%20", headers=headers).status_code == 422


def test_bulk_state_empty_whitespace_dedup_and_invalid_snooze(edge_client):
    headers = _auth_headers(edge_client)

    r_empty = edge_client.post(
        "/api/v1/threads/bulk-state",
        json={"thread_ids": [], "patch": {"read": True}},
        headers=headers,
    )
    assert r_empty.status_code == 200
    assert r_empty.json() == {"updated_ids": [], "not_found_ids": [], "updated_count": 0}

    r_mixed = edge_client.post(
        "/api/v1/threads/bulk-state",
        json={
            "thread_ids": ["", "   ", "hermes:h1", " hermes:h1 ", "missing:1"],
            "patch": {"starred": True},
        },
        headers=headers,
    )
    assert r_mixed.status_code == 200
    assert r_mixed.json() == {
        "updated_ids": ["hermes:h1"],
        "not_found_ids": ["missing:1"],
        "updated_count": 1,
    }

    r_bad_bulk = edge_client.post(
        "/api/v1/threads/bulk-state",
        json={"thread_ids": ["hermes:h1"], "patch": {"snooze_until": "not-a-date"}},
        headers=headers,
    )
    assert r_bad_bulk.status_code == 422

    r_bad_patch = edge_client.patch(
        "/api/v1/threads/hermes:h1/state",
        json={"snooze_until": "2026-99-99"},
        headers=headers,
    )
    assert r_bad_patch.status_code == 422


def test_upload_empty_body_and_path_traversal_blocked(edge_client):
    headers = _auth_headers(edge_client)

    r_empty = edge_client.post(
        "/api/v1/uploads",
        content=b"",
        headers={**headers, "X-Filename": "empty.txt", "Content-Type": "text/plain"},
    )
    assert r_empty.status_code == 400

    r_get_trav = edge_client.get("/api/v1/uploads/..%2F..%2Fetc%2Fpasswd", headers=headers)
    assert r_get_trav.status_code in (400, 404)

    r_del_trav = edge_client.delete("/api/v1/uploads/..%2F..%2Fetc%2Fpasswd", headers=headers)
    assert r_del_trav.status_code in (400, 404)

    assert edge_client.get("/api/v1/uploads/does-not-exist-file.png", headers=headers).status_code == 404
    assert edge_client.delete("/api/v1/uploads/does-not-exist-file.png", headers=headers).status_code == 404