from test_bridge import _get_auth_headers, client  # noqa: F401


def test_preferences_requires_auth(client):
    res_get = client.get("/api/v1/preferences")
    assert res_get.status_code == 401

    res_put = client.put("/api/v1/preferences", json={})
    assert res_put.status_code == 401


def test_preferences_initial_get_returns_uninitialized_defaults(client):
    headers = _get_auth_headers(client)
    res = client.get("/api/v1/preferences", headers=headers)
    assert res.status_code == 200, res.text
    data = res.json()
    assert data["default_agent"] == "agy"
    assert data["default_workspace"] == ""
    assert data["saved_workspaces"] == []
    assert data["shortcuts"] is None
    assert data["updated_at"] is None


def test_preferences_put_and_get_roundtrip(client):
    headers = _get_auth_headers(client)
    payload = {
        "default_agent": "hermes",
        "default_workspace": "/home/testuser/workspace/agent-inbox",
        "saved_workspaces": [
            {
                "path": "/home/testuser/workspace/agent-inbox",
                "alias": "Inbox",
                "pinned": True,
                "last_used_at": 1733300000000,
            }
        ],
        "shortcuts": [
            {
                "id": "sc-1",
                "label": "OK",
                "text": "OKです",
                "action": "SEND_TEXT",
            },
            {
                "id": "sc-2",
                "label": "前",
                "text": "",
                "action": "PREV_SESSION",
            },
            {
                "id": "sc-3",
                "label": "次",
                "action": "NEXT_SESSION",
            },
        ],
    }
    res_put = client.put("/api/v1/preferences", json=payload, headers=headers)
    assert res_put.status_code == 200, res_put.text
    saved = res_put.json()
    assert saved["default_agent"] == "hermes"
    assert saved["default_workspace"] == "/home/testuser/workspace/agent-inbox"
    assert len(saved["saved_workspaces"]) == 1
    assert saved["saved_workspaces"][0]["alias"] == "Inbox"
    assert saved["saved_workspaces"][0]["pinned"] is True
    assert len(saved["shortcuts"]) == 3
    assert saved["shortcuts"][0]["action"] == "SEND_TEXT"
    assert saved["shortcuts"][1]["action"] == "PREV_SESSION"
    assert saved["shortcuts"][2]["action"] == "NEXT_SESSION"
    assert saved["shortcuts"][2]["text"] == ""
    assert isinstance(saved["updated_at"], float)

    res_get = client.get("/api/v1/preferences", headers=headers)
    assert res_get.status_code == 200, res_get.text
    fetched = res_get.json()
    assert fetched == saved


def test_preferences_put_empty_lists_persists_initialized_state(client):
    headers = _get_auth_headers(client)
    payload = {
        "default_agent": "agy",
        "default_workspace": "",
        "saved_workspaces": [],
        "shortcuts": [],
    }
    res_put = client.put("/api/v1/preferences", json=payload, headers=headers)
    assert res_put.status_code == 200, res_put.text
    saved = res_put.json()
    assert saved["shortcuts"] == []
    assert saved["updated_at"] is not None

    res_get = client.get("/api/v1/preferences", headers=headers)
    assert res_get.status_code == 200
    assert res_get.json()["shortcuts"] == []
    assert res_get.json()["updated_at"] == saved["updated_at"]


def test_preferences_invalid_agent_returns_422(client):
    headers = _get_auth_headers(client)
    res = client.put(
        "/api/v1/preferences",
        json={"default_agent": "unknown_agent"},
        headers=headers,
    )
    assert res.status_code == 422