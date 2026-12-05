import os
from pathlib import Path

from adapters import WorkspaceCatalog
from test_bridge import _get_auth_headers, client  # noqa: F401


def test_format_label_home_and_subpath(tmp_path):
    home = str(tmp_path)
    sub = tmp_path / "projects" / "app"
    sub.mkdir(parents=True)
    assert WorkspaceCatalog.format_label(home, home) == "~ (Home)"
    assert WorkspaceCatalog.format_label(str(sub), home) == "~/projects/app"
    assert WorkspaceCatalog.format_label("/tmp", home) == os.path.realpath("/tmp")


def test_workspace_browse_requires_auth(client):
    res = client.get("/api/v1/workspaces/browse")
    assert res.status_code == 401


def test_workspace_browse_default_home(client):
    headers = _get_auth_headers(client)
    res = client.get("/api/v1/workspaces/browse", headers=headers)
    assert res.status_code == 200, res.text
    data = res.json()
    home_real = os.path.realpath(os.path.expanduser("~"))
    assert data["current_path"] == home_real
    assert data["home_path"] == home_real
    assert data["current_label"] == "~ (Home)"
    assert isinstance(data["directories"], list)


def test_workspace_browse_subdirectories_and_hidden_excluded(client, tmp_path):
    root = tmp_path / "scan_root"
    root.mkdir()
    (root / "beta").mkdir()
    (root / "Alpha").mkdir()
    (root / ".secret").mkdir()
    (root / "plain_file.txt").write_text("hi")

    headers = _get_auth_headers(client)
    res = client.get(
        "/api/v1/workspaces/browse",
        params={"path": str(root)},
        headers=headers,
    )
    assert res.status_code == 200, res.text
    data = res.json()
    assert data["current_path"] == os.path.realpath(str(root))
    assert data["parent_path"] == os.path.dirname(os.path.realpath(str(root)))
    names = [d["name"] for d in data["directories"]]
    assert names == ["Alpha", "beta"]


def test_workspace_browse_nonexistent_and_relative_returns_400(client, tmp_path):
    headers = _get_auth_headers(client)
    missing = tmp_path / "does_not_exist"
    res1 = client.get(
        "/api/v1/workspaces/browse",
        params={"path": str(missing)},
        headers=headers,
    )
    assert res1.status_code == 400

    res2 = client.get(
        "/api/v1/workspaces/browse",
        params={"path": "relative/path"},
        headers=headers,
    )
    assert res2.status_code == 400


def test_workspace_list_uses_env_root_without_hardcode(client, tmp_path, monkeypatch):
    (tmp_path / "proj_a").mkdir()
    (tmp_path / ".hidden").mkdir()
    monkeypatch.setenv("AGENT_INBOX_WORKSPACE_ROOT", str(tmp_path))
    headers = _get_auth_headers(client)
    res = client.get("/api/v1/workspaces", headers=headers)
    assert res.status_code == 200, res.text
    paths = [w["path"] for w in res.json()["workspaces"]]
    assert os.path.realpath(os.path.expanduser("~")) in paths
    assert os.path.realpath(str(tmp_path / "proj_a")) in paths
    assert os.path.realpath(str(tmp_path / ".hidden")) not in paths