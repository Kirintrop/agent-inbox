"""B52: 実行中キューの API と順次 dispatch を固定する。"""

import os
import stat
import sys
import time

import pytest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from test_bridge import _get_auth_headers, client  # noqa: E402,F401

from agent_inbox_bridge.adapters import ReplyDispatcher, RunQueue  # noqa: E402


@pytest.fixture(autouse=True)
def _clean_queue():
    RunQueue.reset()
    yield
    RunQueue.reset()


def _fake_hermes(tmp_path) -> str:
    """query-file の内容と start/end 時刻を EVENTS_OUT に記録する偽 hermes。

    1件あたり 0.35 秒かかるので、順次実行なら start/end が交互に並ぶ。
    """
    events = tmp_path / "events.txt"
    path = tmp_path / "fake_hermes_queue.sh"
    path.write_text(
        "#!/usr/bin/env bash\n"
        'msg_file=""\n'
        'prev=""\n'
        'for a in "$@"; do\n'
        '  if [ "$prev" = "--query-file" ]; then msg_file="$a"; fi\n'
        "  prev=\"$a\"\n"
        "done\n"
        'msg=$(cat "$msg_file")\n'
        'printf \'start %s %s\\n\' "$msg" "$(date +%s.%N)" >> "$EVENTS_OUT"\n'
        "sleep 0.35\n"
        'printf \'end %s %s\\n\' "$msg" "$(date +%s.%N)" >> "$EVENTS_OUT"\n'
        "exit 0\n",
        encoding="utf-8",
    )
    path.chmod(path.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
    return str(path)


def _setup_bin(tmp_path, monkeypatch) -> str:
    monkeypatch.setenv("HERMES_BIN", _fake_hermes(tmp_path))
    monkeypatch.setenv("AGENT_INBOX_REPLY_LOG_DIR", str(tmp_path / "logs"))
    monkeypatch.setenv("EVENTS_OUT", str(tmp_path / "events.txt"))
    return str(tmp_path / "events.txt")


def _events(path: str) -> list[str]:
    if not os.path.exists(path):
        return []
    return [ln for ln in open(path, encoding="utf-8").read().split("\n") if ln]


def _wait(predicate, timeout: float = 10.0, message: str = "condition"):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if predicate():
            return True
        time.sleep(0.02)
    raise AssertionError(f"timeout waiting for {message}")


def test_queue_requires_auth(client):
    assert client.post("/api/v1/threads/hermes:h1/queue", json={"message": "x"}).status_code == 401
    assert client.get("/api/v1/threads/hermes:h1/queue").status_code == 401
    assert client.delete("/api/v1/threads/hermes:h1/queue/abc").status_code == 401


def test_queue_unknown_thread_is_404(client):
    headers = _get_auth_headers(client)
    assert client.get("/api/v1/threads/hermes:nope/queue", headers=headers).status_code == 404
    assert (
        client.post("/api/v1/threads/hermes:nope/queue", headers=headers, json={"message": "x"}).status_code
        == 404
    )
    assert (
        client.delete("/api/v1/threads/hermes:nope/queue/abc", headers=headers).status_code == 404
    )


def test_queue_empty_message_is_400(client, tmp_path, monkeypatch):
    _setup_bin(tmp_path, monkeypatch)
    headers = _get_auth_headers(client)
    r = client.post("/api/v1/threads/hermes:h1/queue", headers=headers, json={"message": "   "})
    assert r.status_code == 400


def test_enqueue_when_idle_dispatches_immediately(client, tmp_path, monkeypatch):
    events = _setup_bin(tmp_path, monkeypatch)
    headers = _get_auth_headers(client)

    r = client.post("/api/v1/threads/hermes:h1/queue", headers=headers, json={"message": "one"})
    assert r.status_code == 202
    body = r.json()
    assert body["status"] == "dispatched"
    assert body["pid"] and body["pid"] > 0
    assert body["total"] == 0

    _wait(lambda: len(_events(events)) >= 2, message="first run finished")
    q = client.get("/api/v1/threads/hermes:h1/queue", headers=headers).json()
    assert q["total"] == 0 and q["items"] == []


def test_enqueue_while_running_then_sequential_dispatch(client, tmp_path, monkeypatch):
    """実行中に2件積むと、run 終了ごとに1件ずつ順番に dispatch される。"""
    events = _setup_bin(tmp_path, monkeypatch)
    headers = _get_auth_headers(client)

    # 1本目を reply で開始
    r1 = client.post("/api/v1/threads/hermes:h1/reply", headers=headers, json={"message": "m1"})
    assert r1.status_code == 202
    assert ReplyDispatcher.is_running("hermes:h1")

    a = client.post("/api/v1/threads/hermes:h1/queue", headers=headers, json={"message": "m2"})
    b = client.post("/api/v1/threads/hermes:h1/queue", headers=headers, json={"message": "m3"})
    assert a.status_code == 202 and b.status_code == 202
    assert a.json()["status"] == "queued"
    assert b.json()["status"] == "queued"
    assert a.json()["position"] == 1 and a.json()["total"] == 1
    assert b.json()["position"] == 2 and b.json()["total"] == 2

    q = client.get("/api/v1/threads/hermes:h1/queue", headers=headers).json()
    assert q["running"] is True
    assert [i["message"] for i in q["items"]] == ["m2", "m3"]
    assert [i["position"] for i in q["items"]] == [1, 2]
    assert q["items"][0]["id"] == a.json()["item_id"]

    # m1 → m2 → m3 が重ならず順に走る
    _wait(lambda: len(_events(events)) >= 6, timeout=15.0, message="3 runs finished")
    lines = _events(events)
    assert [ln.split()[0] for ln in lines] == ["start", "end"] * 3, lines
    assert [ln.split()[1] for ln in lines] == ["m1", "m1", "m2", "m2", "m3", "m3"], lines

    _wait(
        lambda: client.get("/api/v1/threads/hermes:h1/queue", headers=headers).json()["total"] == 0,
        message="queue drained",
    )
    assert ReplyDispatcher.is_running("hermes:h1") is False


def test_delete_queue_item(client, tmp_path, monkeypatch):
    _setup_bin(tmp_path, monkeypatch)
    headers = _get_auth_headers(client)

    assert client.post("/api/v1/threads/hermes:h1/reply", headers=headers, json={"message": "run"}).status_code == 202
    a = client.post("/api/v1/threads/hermes:h1/queue", headers=headers, json={"message": "keep"}).json()
    b = client.post("/api/v1/threads/hermes:h1/queue", headers=headers, json={"message": "drop"}).json()

    d = client.delete(f"/api/v1/threads/hermes:h1/queue/{b['item_id']}", headers=headers)
    assert d.status_code == 200
    assert d.json() == {
        "thread_id": "hermes:h1",
        "item_id": b["item_id"],
        "removed": True,
        "status": "removed",
        "remaining": 1,
    }

    q = client.get("/api/v1/threads/hermes:h1/queue", headers=headers).json()
    assert [i["message"] for i in q["items"]] == ["keep"]
    assert q["items"][0]["id"] == a["item_id"]

    # 同じ ID の二度目の削除は not_found（キューは壊れない）
    d2 = client.delete(f"/api/v1/threads/hermes:h1/queue/{b['item_id']}", headers=headers)
    assert d2.status_code == 200
    assert d2.json()["status"] == "not_found" and d2.json()["removed"] is False
    assert d2.json()["remaining"] == 1


def test_pump_does_not_dispatch_while_running(monkeypatch):
    """スレッドロック下の実行中判定: run 中は queue の先頭が spawn されない。"""
    from agent_inbox_bridge.models import ThreadSummary

    thread = ThreadSummary(
        id="hermes:h1",
        agent="hermes",
        external_id="h1",
        title="t",
        snippet="s",
        status="idle",
        workspace=os.path.expanduser("~"),
        updated_at="2026-12-12T00:00:00+00:00",
        unread=False,
        starred=False,
        archived=False,
        labels=[],
        message_count=1,
    )
    RunQueue.enqueue(thread, "queued-1")

    calls = []
    monkeypatch.setattr(ReplyDispatcher, "is_running", classmethod(lambda cls, tid: True))
    monkeypatch.setattr(
        ReplyDispatcher,
        "dispatch",
        classmethod(lambda cls, t, m: calls.append(m) or 999),
    )
    assert RunQueue.pump(thread) is None
    assert calls == []
    assert RunQueue.count(thread.id) == 1

    # run が終われば dispatch され、キューの先頭が消える
    monkeypatch.setattr(ReplyDispatcher, "is_running", classmethod(lambda cls, tid: False))
    assert RunQueue.pump(thread) == 999
    assert calls == ["queued-1"]
    assert RunQueue.count(thread.id) == 0


def test_pump_drops_item_that_fails_to_start(monkeypatch):
    """起動に失敗した項目は残さない（reaper のたびに再試行し続けない）。"""
    from agent_inbox_bridge.models import ThreadSummary

    thread = ThreadSummary(
        id="agy:a1",
        agent="agy",
        external_id="a1",
        title="t",
        snippet="s",
        status="idle",
        workspace=os.path.expanduser("~"),
        updated_at="2026-12-12T00:00:00+00:00",
        unread=False,
        starred=False,
        archived=False,
        labels=[],
        message_count=1,
    )
    RunQueue.enqueue(thread, "boom")

    def _fail(cls, t, m):
        raise FileNotFoundError("agy binary not found")

    monkeypatch.setattr(ReplyDispatcher, "is_running", classmethod(lambda cls, tid: False))
    monkeypatch.setattr(ReplyDispatcher, "dispatch", classmethod(_fail))
    with pytest.raises(FileNotFoundError):
        RunQueue.pump(thread)
    assert RunQueue.count(thread.id) == 0
