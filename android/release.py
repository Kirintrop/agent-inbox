#!/usr/bin/env python3
import argparse
import concurrent.futures
import hashlib
import os
import pathlib
import shutil
import subprocess
import sys
import tempfile

SCRIPT_DIR = pathlib.Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))
import deploy_play  # noqa: E402

SIGNING_DIR = pathlib.Path(os.environ.get("XDG_CONFIG_HOME") or (pathlib.Path.home() / ".config")) / "agent-inbox" / "android-signing"
GRADLE_CACHE = pathlib.Path(os.environ.get("XDG_CACHE_HOME") or (pathlib.Path.home() / ".cache")) / "agent-inbox-gradle"
VERSION_FILE = SIGNING_DIR / "play_version_code"
DEFAULT_SDK_IMAGE = os.environ.get("ANDROID_SDK_IMAGE", "ghcr.io/cirruslabs/android-sdk:36")


def resolve_version(version_code, version_name, version_file=VERSION_FILE):
    if version_code is None:
        try:
            version_code = int(version_file.read_text().strip()) + 1
        except (ValueError, FileNotFoundError):
            version_code = 1
    if version_code <= 0:
        raise ValueError("version_code must be positive")
    return version_code, version_name or f"0.1.{version_code}"


def load_signing_env(signing_env_path):
    env = {}
    for line in signing_env_path.read_text().splitlines():
        s = line.strip()
        if not s or s.startswith("#") or "=" not in s:
            continue
        k, v = s.split("=", 1)
        env[k.strip()] = v.strip().strip('"').strip("'")
    missing = [k for k in ("ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEY_ALIAS", "ANDROID_KEY_PASSWORD") if not env.get(k)]
    if missing:
        raise ValueError(f"Missing signing keys: {missing}")
    return env


def compute_sha256(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(8192), b""):
            h.update(chunk)
    return h.hexdigest()


def build_github_release_notes(version_name, version_code, notes_en, notes_ja, apk_filename, apk_sha256):
    lines = [f"# Agent Inbox v{version_name} (build {version_code})", ""]
    if notes_en:
        lines.extend(["## What's New (EN)", notes_en.strip(), ""])
    if notes_ja:
        lines.extend(["## 更新内容 (JA)", notes_ja.strip(), ""])
    lines.extend([
        "## Sideload APK / Obtainium",
        f"- APK: `{apk_filename}` (`io.github.kirintrop.agentinbox.sideload`)",
        f"- SHA-256: `{apk_sha256}`",
        "- Compatible with [Obtainium](https://github.com/ImranR98/Obtainium) via this GitHub repository URL.",
    ])
    return "\n".join(lines) + "\n"


def prepare_github_assets(apk_path, version_name, out_dir):
    apk_filename = f"agent-inbox-v{version_name}-sideload.apk"
    dest = out_dir / apk_filename
    shutil.copy2(apk_path, dest)
    sha = compute_sha256(dest)
    sums = out_dir / "SHA256SUMS.txt"
    sums.write_text(f"{sha}  {apk_filename}\n", encoding="utf-8")
    return dest, sums, sha


def preflight_check(args, version_name, signing_dir=SIGNING_DIR, runner=subprocess.run):
    if args.skip_play and args.skip_github:
        raise ValueError("Cannot skip both Play Store and GitHub Releases")
    if not args.skip_build:
        for fname in ("upload.keystore", "signing.env"):
            if not (signing_dir / fname).exists():
                raise FileNotFoundError(f"Missing {fname} in {signing_dir}")
        load_signing_env(signing_dir / "signing.env")
    if not args.skip_play and not pathlib.Path(args.sa_key).exists():
        raise FileNotFoundError(f"Service account key not found: {args.sa_key}")
    if not args.skip_github:
        if runner(["gh", "auth", "status"], capture_output=True, text=True).returncode != 0:
            raise RuntimeError("GitHub CLI not authenticated")
        view_cmd = ["gh", "release", "view", f"v{version_name}"] + (["--repo", args.repo] if args.repo else [])
        if runner(view_cmd, capture_output=True, text=True).returncode == 0:
            raise RuntimeError(f"GitHub release v{version_name} already exists")


def build_and_verify(version_code, version_name, skip_play, skip_github, signing_dir=SIGNING_DIR, gradle_cache=GRADLE_CACHE, sdk_image=DEFAULT_SDK_IMAGE, script_dir=SCRIPT_DIR, runner=subprocess.run):
    tasks = ([] if skip_play else ["bundlePlayRelease"]) + ([] if skip_github else ["assembleSideloadRelease"])
    if not tasks:
        raise ValueError("No Gradle tasks selected")
    gradle_cache.mkdir(parents=True, exist_ok=True)
    senv = load_signing_env(signing_dir / "signing.env")
    uid = f"{os.getuid()}:{os.getgid()}"
    runner([
        "docker", "run", "--rm", "-u", uid,
        "-e", "GRADLE_USER_HOME=/gradle-cache",
        "-e", "ANDROID_KEYSTORE_PATH=/signing/upload.keystore",
        "-e", f"ANDROID_KEYSTORE_PASSWORD={senv['ANDROID_KEYSTORE_PASSWORD']}",
        "-e", f"ANDROID_KEY_ALIAS={senv['ANDROID_KEY_ALIAS']}",
        "-e", f"ANDROID_KEY_PASSWORD={senv['ANDROID_KEY_PASSWORD']}",
        "-v", f"{gradle_cache}:/gradle-cache",
        "-v", f"{signing_dir}:/signing:ro",
        "-v", f"{script_dir}:/work",
        "-w", "/work", sdk_image,
        "./gradlew", *tasks, f"-PappVersionCode={version_code}", f"-PappVersionName={version_name}", "--no-daemon",
    ], check=True)
    res = {}
    if not skip_play:
        aab = script_dir / "app/build/outputs/bundle/playRelease/app-play-release.aab"
        if not aab.exists():
            raise FileNotFoundError(f"AAB not found: {aab}")
        runner(["docker", "run", "--rm", "-u", uid, "-v", f"{script_dir}:/work:ro", sdk_image, "jarsigner", "-verify", "/work/app/build/outputs/bundle/playRelease/app-play-release.aab"], check=True)
        res.update(aab_path=aab, aab_size=aab.stat().st_size, aab_sha256=compute_sha256(aab))
    if not skip_github:
        apk = script_dir / "app/build/outputs/apk/sideload/release/app-sideload-release.apk"
        if not apk.exists():
            raise FileNotFoundError(f"APK not found: {apk}")
        vscript = 'APKSIGNER=$(command -v apksigner || ls "${ANDROID_HOME:-/opt/android-sdk-linux}"/build-tools/*/apksigner /opt/android-sdk*/build-tools/*/apksigner /usr/local/android-sdk/build-tools/*/apksigner 2>/dev/null | tail -n 1); [ -n "$APKSIGNER" ] || { echo "apksigner not found" >&2; exit 1; }; "$APKSIGNER" verify --verbose --print-certs "$1"'
        runner(["docker", "run", "--rm", "-u", uid, "-v", f"{script_dir}:/work:ro", sdk_image, "sh", "-c", vscript, "--", "/work/app/build/outputs/apk/sideload/release/app-sideload-release.apk"], check=True)
        res.update(apk_path=apk, apk_size=apk.stat().st_size, apk_sha256=compute_sha256(apk))
    return res


def publish_play(args, aab_path, release_name, deploy_fn=None):
    fn = deploy_fn or deploy_play.deploy
    return fn(argparse.Namespace(
        aab=aab_path, package=args.package, track=args.track, status=args.status,
        release_name=release_name, release_notes_ja=args.notes_ja, release_notes_en=args.notes_en,
        sa_key=args.sa_key, dry_run=False,
    ))


def publish_github(version_name, version_code, release_name, apk_path, notes_en, notes_ja, prerelease=False, repo=None, repo_root=REPO_ROOT, runner=subprocess.run):
    with tempfile.TemporaryDirectory() as tmp:
        out = pathlib.Path(tmp)
        apk, sums, sha = prepare_github_assets(apk_path, version_name, out)
        notes_file = out / "release_notes.md"
        notes_file.write_text(build_github_release_notes(version_name, version_code, notes_en, notes_ja, apk.name, sha), encoding="utf-8")
        cmd = ["gh", "release", "create", f"v{version_name}", str(apk), str(sums), "--title", f"v{version_name}", "--notes-file", str(notes_file)]
        if prerelease:
            cmd.append("--prerelease")
        if repo:
            cmd.extend(["--repo", repo])
        proc = runner(cmd, cwd=str(repo_root), capture_output=True, text=True, check=True)
        return {"tag": f"v{version_name}", "release_name": release_name, "url": proc.stdout.strip(), "apk_name": apk.name, "sha256": sha}


def run_release(args, signing_dir=SIGNING_DIR, gradle_cache=GRADLE_CACHE, sdk_image=DEFAULT_SDK_IMAGE, script_dir=SCRIPT_DIR, version_file=VERSION_FILE, repo_root=REPO_ROOT, runner=subprocess.run, deploy_fn=None):
    version_code, version_name = resolve_version(args.version_code, args.version_name, version_file)
    release_name = args.release_name or f"{version_name} ({version_code})"
    preflight_check(args, version_name, signing_dir=signing_dir, runner=runner)
    if args.dry_run:
        return {"dry_run": True, "version_code": version_code, "version_name": version_name, "release_name": release_name, "play": not args.skip_play, "github": not args.skip_github}
    if args.skip_build:
        build_res = {}
        if not args.skip_play:
            aab = script_dir / "app/build/outputs/bundle/playRelease/app-play-release.aab"
            if not aab.exists():
                raise FileNotFoundError(f"AAB not found: {aab}")
            build_res["aab_path"] = aab
        if not args.skip_github:
            apk = script_dir / "app/build/outputs/apk/sideload/release/app-sideload-release.apk"
            if not apk.exists():
                raise FileNotFoundError(f"APK not found: {apk}")
            build_res["apk_path"] = apk
    else:
        build_res = build_and_verify(version_code, version_name, args.skip_play, args.skip_github, signing_dir, gradle_cache, sdk_image, script_dir, runner)
    results, errors = {"play": None, "github": None}, {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as ex:
        fmap = {}
        if not args.skip_play:
            fmap[ex.submit(publish_play, args, build_res["aab_path"], release_name, deploy_fn)] = "play"
        if not args.skip_github:
            fmap[ex.submit(publish_github, version_name, version_code, release_name, build_res["apk_path"], args.notes_en, args.notes_ja, args.prerelease, args.repo, repo_root, runner)] = "github"
        for fut in concurrent.futures.as_completed(fmap):
            name = fmap[fut]
            try:
                results[name] = fut.result()
            except Exception as exc:
                errors[name] = exc
    if errors:
        for k, e in errors.items():
            print(f"[ERROR] {k}: {e}", file=sys.stderr)
        raise RuntimeError(f"Release failed for: {', '.join(sorted(errors))}")
    saved = int(version_file.read_text().strip()) if version_file.exists() and version_file.read_text().strip().isdigit() else 0
    if version_code > saved:
        version_file.parent.mkdir(parents=True, exist_ok=True)
        version_file.write_text(f"{version_code}\n", encoding="utf-8")
    return {"version_code": version_code, "version_name": version_name, "release_name": release_name, "play": results["play"], "github": results["github"]}


def build_parser():
    p = argparse.ArgumentParser(description="Build and publish Agent Inbox to Google Play and GitHub Releases in parallel")
    p.add_argument("--version-code", type=int, default=None)
    p.add_argument("--version-name", type=str, default=None)
    p.add_argument("--track", choices=["internal", "alpha", "beta", "production"], default="alpha")
    p.add_argument("--status", choices=["completed", "draft", "halted", "inProgress"], default="completed")
    p.add_argument("--release-name", type=str, default=None)
    p.add_argument("--notes-ja", type=str, default=None)
    p.add_argument("--notes-en", type=str, default=None)
    p.add_argument("--prerelease", action="store_true")
    p.add_argument("--skip-build", action="store_true")
    p.add_argument("--skip-play", action="store_true")
    p.add_argument("--skip-github", action="store_true")
    p.add_argument("--dry-run", action="store_true")
    p.add_argument("--package", type=str, default=deploy_play.DEFAULT_PACKAGE)
    p.add_argument("--sa-key", type=pathlib.Path, default=pathlib.Path(os.environ.get("GOOGLE_APPLICATION_CREDENTIALS") or deploy_play.DEFAULT_SA_KEY))
    p.add_argument("--repo", type=str, default=None)
    return p


def main(argv=None):
    args = build_parser().parse_args(argv)
    try:
        res = run_release(args)
        print(f"Release summary: {res}")
        return 0
    except Exception as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())