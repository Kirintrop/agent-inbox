import argparse
import hashlib
import pathlib
import subprocess
import sys
import pytest

ANDROID_DIR = pathlib.Path(__file__).resolve().parent
if str(ANDROID_DIR) not in sys.path:
    sys.path.insert(0, str(ANDROID_DIR))

import release  # noqa: E402


def _make_args(**overrides):
    defaults = dict(
        version_code=None,
        version_name=None,
        track="alpha",
        status="completed",
        release_name=None,
        notes_ja="日本語ノート",
        notes_en="English notes",
        prerelease=False,
        skip_build=False,
        skip_play=False,
        skip_github=False,
        dry_run=False,
        package="io.github.kirintrop.agentinbox",
        sa_key=pathlib.Path("/tmp/fake-sa.json"),
        repo=None,
    )
    defaults.update(overrides)
    return argparse.Namespace(**defaults)


def _setup_signing(tmp_path):
    sdir = tmp_path / "signing"
    sdir.mkdir()
    (sdir / "upload.keystore").write_bytes(b"fake-keystore")
    (sdir / "signing.env").write_text(
        "# comment\n"
        'ANDROID_KEYSTORE_PASSWORD="pw1"\n'
        "ANDROID_KEY_ALIAS='upload'\n"
        "ANDROID_KEY_PASSWORD=pw2\n",
        encoding="utf-8",
    )
    return sdir


def test_resolve_version(tmp_path):
    vfile = tmp_path / "play_version_code"
    assert release.resolve_version(None, None, vfile) == (1, "0.1.1")
    vfile.write_text("9\n")
    assert release.resolve_version(None, None, vfile) == (10, "0.1.10")
    assert release.resolve_version(9, "0.1.9", vfile) == (9, "0.1.9")
    with pytest.raises(ValueError):
        release.resolve_version(0, None, vfile)


def test_load_signing_env(tmp_path):
    sdir = _setup_signing(tmp_path)
    env = release.load_signing_env(sdir / "signing.env")
    assert env == {
        "ANDROID_KEYSTORE_PASSWORD": "pw1",
        "ANDROID_KEY_ALIAS": "upload",
        "ANDROID_KEY_PASSWORD": "pw2",
    }
    bad = tmp_path / "bad.env"
    bad.write_text("ANDROID_KEY_ALIAS=upload\n")
    with pytest.raises(ValueError):
        release.load_signing_env(bad)


def test_prepare_github_assets_and_notes(tmp_path):
    src = tmp_path / "app-sideload-release.apk"
    src.write_bytes(b"apk-binary-payload")
    out = tmp_path / "out"
    out.mkdir()
    apk, sums, sha = release.prepare_github_assets(src, "0.1.9", out)
    expected = hashlib.sha256(b"apk-binary-payload").hexdigest()
    assert apk.name == "agent-inbox-v0.1.9-sideload.apk"
    assert sha == expected
    assert sums.read_text() == f"{expected}  agent-inbox-v0.1.9-sideload.apk\n"
    notes = release.build_github_release_notes("0.1.9", 9, "EN body", "JA body", apk.name, sha)
    assert "EN body" in notes and "JA body" in notes and expected in notes


def test_preflight_check(tmp_path):
    sdir = _setup_signing(tmp_path)
    sa = tmp_path / "sa.json"
    sa.write_text("{}")

    with pytest.raises(ValueError):
        release.preflight_check(_make_args(skip_play=True, skip_github=True, sa_key=sa), "0.1.9", sdir)

    def fail_auth(cmd, **kw):
        return subprocess.CompletedProcess(cmd, 1, "", "not logged in")

    with pytest.raises(RuntimeError):
        release.preflight_check(_make_args(sa_key=sa), "0.1.9", sdir, runner=fail_auth)

    def tag_exists(cmd, **kw):
        return subprocess.CompletedProcess(cmd, 0, "ok", "")

    with pytest.raises(RuntimeError):
        release.preflight_check(_make_args(sa_key=sa), "0.1.9", sdir, runner=tag_exists)

    def ok_runner(cmd, **kw):
        if cmd[:3] == ["gh", "release", "view"]:
            return subprocess.CompletedProcess(cmd, 1, "", "release not found")
        return subprocess.CompletedProcess(cmd, 0, "ok", "")

    release.preflight_check(_make_args(sa_key=sa), "0.1.9", sdir, runner=ok_runner)


def test_build_and_verify_tasks(tmp_path):
    sdir = _setup_signing(tmp_path)
    script_dir = tmp_path / "android"
    aab = script_dir / "app/build/outputs/bundle/playRelease/app-play-release.aab"
    apk = script_dir / "app/build/outputs/apk/sideload/release/app-sideload-release.apk"
    aab.parent.mkdir(parents=True)
    apk.parent.mkdir(parents=True)
    aab.write_bytes(b"aab-data")
    apk.write_bytes(b"apk-data")

    calls = []

    def fake_runner(cmd, **kw):
        calls.append(cmd)
        return subprocess.CompletedProcess(cmd, 0, "", "")

    res = release.build_and_verify(10, "0.1.10", False, False, sdir, tmp_path / "cache", "img:36", script_dir, runner=fake_runner)
    assert "bundlePlayRelease" in calls[0] and "assembleSideloadRelease" in calls[0]
    assert "-w" in calls[0] and "/work" in calls[0]
    assert res["aab_path"] == aab and res["apk_path"] == apk

    calls.clear()
    res2 = release.build_and_verify(9, "0.1.9", True, False, sdir, tmp_path / "cache", "img:36", script_dir, runner=fake_runner)
    assert "bundlePlayRelease" not in calls[0] and "assembleSideloadRelease" in calls[0]
    assert "aab_path" not in res2 and res2["apk_path"] == apk


def test_run_release_dry_run_parallel_and_partial_failure(tmp_path):
    sdir = _setup_signing(tmp_path)
    sa = tmp_path / "sa.json"
    sa.write_text("{}")
    vfile = tmp_path / "play_version_code"
    vfile.write_text("9\n")
    script_dir = tmp_path / "android"
    aab = script_dir / "app/build/outputs/bundle/playRelease/app-play-release.aab"
    apk = script_dir / "app/build/outputs/apk/sideload/release/app-sideload-release.apk"
    aab.parent.mkdir(parents=True)
    apk.parent.mkdir(parents=True)
    aab.write_bytes(b"aab")
    apk.write_bytes(b"apk")

    def ok_runner(cmd, **kw):
        if cmd[:3] == ["gh", "release", "view"]:
            return subprocess.CompletedProcess(cmd, 1, "", "not found")
        if cmd[:3] == ["gh", "release", "create"]:
            return subprocess.CompletedProcess(cmd, 0, "https://github.com/ethereal-kardia/agent-inbox/releases/tag/v0.1.10\n", "")
        return subprocess.CompletedProcess(cmd, 0, "ok", "")

    # 1. dry-run
    dry = release.run_release(_make_args(dry_run=True, sa_key=sa), sdir, tmp_path / "c", "img", script_dir, vfile, tmp_path, runner=ok_runner)
    assert dry["dry_run"] is True and dry["version_code"] == 10
    assert vfile.read_text().strip() == "9"

    # 2. parallel success
    play_called = []

    def fake_deploy(ns):
        play_called.append(ns)
        return {"track": ns.track, "version_code": 10}

    ok = release.run_release(_make_args(sa_key=sa), sdir, tmp_path / "c", "img", script_dir, vfile, tmp_path, runner=ok_runner, deploy_fn=fake_deploy)
    assert len(play_called) == 1
    assert ok["play"]["version_code"] == 10
    assert ok["github"]["tag"] == "v0.1.10"
    assert vfile.read_text().strip() == "10"

    # 3. partial failure does not bump version_file
    def fail_gh_create(cmd, **kw):
        if cmd[:3] == ["gh", "release", "view"]:
            return subprocess.CompletedProcess(cmd, 1, "", "not found")
        if cmd[:3] == ["gh", "release", "create"]:
            raise subprocess.CalledProcessError(1, cmd, stderr="gh error")
        return subprocess.CompletedProcess(cmd, 0, "ok", "")

    with pytest.raises(RuntimeError, match="github"):
        release.run_release(_make_args(sa_key=sa), sdir, tmp_path / "c", "img", script_dir, vfile, tmp_path, runner=fail_gh_create, deploy_fn=fake_deploy)
    assert vfile.read_text().strip() == "10"

    # 4. skip-play only runs GitHub
    gh_only = release.run_release(_make_args(version_code=9, version_name="0.1.9", skip_play=True, sa_key=sa), sdir, tmp_path / "c", "img", script_dir, vfile, tmp_path, runner=ok_runner)
    assert gh_only["play"] is None and gh_only["github"]["tag"] == "v0.1.9"