"""B51: GET /api/v1/runs?since=<epoch>&finished_only=true の差分API。

実行中のみを返す従来動作を壊さず、終了済み run を since で絞って返せることを固定する。
"""
import os
import subprocess
import sys
import time

import pytest
from fastapi.testclient import TestClient

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from main import app
from agent_inbox_bridge.adapters import ReplyDispatcher, RunRecord


@pytest.fixture(scope="function")
def client(tmp_path, monkeypatch):
    # 実機DB/実バイナリに触れない（読み取り専用ダミーパス）
    monkeypatch.setenv("HERMES_STATE_DB", str(tmp_path / "missing_hermes.db"))
    monkeypatch.setenv("AGY_SUMMARIES_DB", str(tmp_path / "missing_agy.db"))
    monkeypatch.setenv("AGY_BRAIN_DIR", str(tmp_path / "missing_brain"))
    monkeypatch.setenv("AGENT_INBOX_STATE_DB", str(tmp_path / "bridge_state.db"))
    monkeypatch.setenv("AGENT_INBOX_SEARCH_DB", str(tmp_path / "search_index.db"))
    monkeypatch.setenv("OPENCODE_BIN", "")
    monkeypatch.setenv("OPENCODE_DB", str(tmp_path / "missing_opencode.db"))
    monkeypatch.setenv("AGENT_INBOX_REPLY_LOG_DIR", str(tmp_path / "logs"))

    with ReplyDispatcher._lock:
        ReplyDispatcher._runs.clear()
        ReplyDispatcher._last_runs.clear()
        ReplyDispatcher._active_procs.clear()
        ReplyDispatcher._policy_info.clear()

    yield TestClient(app)

    with ReplyDispatcher._lock:
        ReplyDispatcher._runs.clear()
        ReplyDispatcher._last_runs.clear()
        ReplyDispatcher._active_procs.clear()
        ReplyDispatcher._policy_info.clear()


def _auth_headers(client: TestClient) -> dict:
    tok = client.post("/api/v1/pair/create").json()["pair_token"]
    jwt_token = client.post("/api/v1/pair/exchange", json={"pair_token": tok}).json()["access_token"]
    return {"Authorization": f"Bearer {jwt_token}"}


def _record(thread_id: str, started_at: float, finished_at=None, exit_code=None, agent: str = "hermes") -> RunRecord:
    rec = RunRecord(
        thread_id=thread_id,
        agent=agent,
        pid=4242,
        started_at=started_at,
        log_path=f"/tmp/nonexistent-{thread_id}.log",
        cwd="/tmp",
        proc=None,
    )
    rec.finished_at = finished_at
    rec.exit_code = exit_code
    return rec


def _track_finished(*records: RunRecord) -> None:
    with ReplyDispatcher._lock:
        for rec in records:
            ReplyDispatcher._last_runs[rec.thread_id] = rec


def test_finished_only_returns_finished_runs_filtered_by_since(client):
    headers = _auth_headers(client)
    now = time.time()
    _track_finished(
        _record("hermes:old", now - 100, now - 90, 0),
        _record("hermes:new", now - 30, now - 20, 3),
        _record("hermes:running", now - 5),  # 未終了は finished_only に出ない
    )

    r = client.get(f"/api/v1/runs?finished_only=true&since={now - 60:.3f}", headers=headers)
    assert r.status_code == 200
    body = r.json()
    ids = [run["thread_id"] for run in body["runs"]]
    assert ids == ["hermes:new"]
    assert body["total"] == 1
    run = body["runs"][0]
    assert run["running"] is False
    assert run["exit_code"] == 3
    assert run["finished_at"] is not None


def test_finished_only_without_since_returns_all_sorted_desc(client):
    headers = _auth_headers(client)
    now = time.time()
    _track_finished(
        _record("hermes:a", now - 100, now - 95, 0),
        _record("hermes:b", now - 50, now - 45, 1),
    )

    body = client.get("/api/v1/runs?finished_only=true", headers=headers).json()
    assert [run["thread_id"] for run in body["runs"]] == ["hermes:b", "hermes:a"]
    assert body["total"] == 2


def test_since_boundary_is_exclusive(client):
    headers = _auth_headers(client)
    now = time.time()
    # finished_at と since を同じ10進表現にして、丸め誤差で境界判定がぶれないようにする
    edge = float(f"{now - 5:.3f}")
    _track_finished(_record("hermes:edge", now - 10, edge, 0))
    exact = f"{edge:.6f}"

    # finished_at == since は含めない（watermark 方式で二重通知しないため）
    body = client.get(f"/api/v1/runs?finished_only=true&since={exact}", headers=headers).json()
    assert body["total"] == 0

    body = client.get(f"/api/v1/runs?finished_only=true&since={now - 6:.6f}", headers=headers).json()
    assert [run["thread_id"] for run in body["runs"]] == ["hermes:edge"]


def test_default_mode_still_returns_only_active_runs(client):
    headers = _auth_headers(client)
    now = time.time()
    proc = subprocess.Popen(["sleep", "30"])
    try:
        active = RunRecord(
            thread_id="hermes:live",
            agent="hermes",
            pid=proc.pid,
            started_at=now - 1,
            log_path="/tmp/nonexistent-live.log",
            cwd="/tmp",
            proc=proc,
        )
        with ReplyDispatcher._lock:
            ReplyDispatcher._runs["hermes:live"] = active
        _track_finished(_record("hermes:done", now - 100, now - 90, 0))

        body = client.get("/api/v1/runs", headers=headers).json()
        assert [run["thread_id"] for run in body["runs"]] == ["hermes:live"]
        assert body["runs"][0]["running"] is True

        # since は実行中 run では started_at で絞る
        body = client.get(f"/api/v1/runs?since={now:.3f}", headers=headers).json()
        assert body["total"] == 0
    finally:
        proc.terminate()
        proc.wait(timeout=5)


def test_negative_since_is_rejected(client):
    headers = _auth_headers(client)
    r = client.get("/api/v1/runs?since=-1&finished_only=true", headers=headers)
    assert r.status_code == 422
