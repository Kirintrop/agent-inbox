#!/usr/bin/env python3
import argparse
import hashlib
import os
import sys
import pathlib
from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

# 定数定義
DEFAULT_PACKAGE = "io.github.kirintrop.agentinbox"
DEFAULT_TRACK = "internal"
DEFAULT_STATUS = "completed"
DEFAULT_AAB = pathlib.Path(__file__).resolve().parent / "app" / "build" / "outputs" / "bundle" / "playRelease" / "app-play-release.aab"
DEFAULT_SA_KEY = pathlib.Path.home() / ".hermes" / "pgx-tools-sa.json"
PLAY_SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]

def build_parser():
    parser = argparse.ArgumentParser(description="Deploy signed AAB to Google Play")
    parser.add_argument("--aab", type=pathlib.Path, default=DEFAULT_AAB, help="Path to AAB file")
    parser.add_argument("--package", type=str, default=DEFAULT_PACKAGE, help="Package name")
    parser.add_argument("--track", choices=["internal", "alpha", "beta", "production"], default=DEFAULT_TRACK, help="Track name")
    parser.add_argument("--status", choices=["completed", "draft", "halted", "inProgress"], default=DEFAULT_STATUS, help="Release status")
    parser.add_argument("--release-name", type=str, help="Release name")
    parser.add_argument("--release-notes-ja", type=str, help="Japanese release notes")
    parser.add_argument("--release-notes-en", type=str, help="English release notes")
    default_sa = pathlib.Path(os.environ.get("GOOGLE_APPLICATION_CREDENTIALS") or DEFAULT_SA_KEY)
    parser.add_argument("--sa-key", type=pathlib.Path, default=default_sa, help="Service account key file path")
    parser.add_argument("--dry-run", action="store_true", help="Dry run: list tracks and exit")
    return parser

def validate_inputs(aab_path: pathlib.Path, sa_key_path: pathlib.Path) -> None:
    if not sa_key_path.exists() or not sa_key_path.is_file():
        raise FileNotFoundError(f"Service account key not found: {sa_key_path}")
    if not aab_path.exists() or not aab_path.is_file():
        raise FileNotFoundError(f"AAB file not found: {aab_path}")
    if aab_path.suffix != ".aab" or aab_path.stat().st_size == 0:
        raise ValueError(f"Invalid AAB file: {aab_path}")

def build_service(sa_key_path: pathlib.Path):
    creds = service_account.Credentials.from_service_account_file(str(sa_key_path), scopes=PLAY_SCOPES)
    return build("androidpublisher", "v3", credentials=creds, cache_discovery=False)

def build_release_body(version_code: int, status: str, release_name: str | None = None, notes_ja: str | None = None, notes_en: str | None = None) -> dict:
    body = {
        "versionCodes": [str(version_code)],
        "status": status
    }
    if release_name:
        body["name"] = release_name
    if notes_ja:
        body["releaseNotes"] = [{"language": "ja-JP", "text": notes_ja}]
    if notes_en:
        if "releaseNotes" not in body:
            body["releaseNotes"] = []
        body["releaseNotes"].append({"language": "en-US", "text": notes_en})
    return body

def deploy(args, service=None) -> dict:
    validate_inputs(pathlib.Path(args.aab), pathlib.Path(args.sa_key))
    aab_path = pathlib.Path(args.aab)
    size = aab_path.stat().st_size
    sha256 = hashlib.sha256()
    with aab_path.open("rb") as f:
        while chunk := f.read(8192):
            sha256.update(chunk)
    print(f"Uploading AAB (size: {size} bytes, SHA256: {sha256.hexdigest()})")

    if service is None:
        service = build_service(pathlib.Path(args.sa_key))

    edit_id = None
    try:
        # Create edit
        edit = service.edits().insert(body={}, packageName=args.package).execute()
        edit_id = edit["id"]
        print(f"Created edit ID: {edit_id}")

        if args.dry_run:
            # Dry run: list tracks and delete edit
            tracks_resp = service.edits().tracks().list(packageName=args.package, editId=edit_id).execute()
            print("Current tracks:")
            for track in tracks_resp.get("tracks", []):
                print(f"  {track['track']} -> {track.get('releases', [])}")
            service.edits().delete(packageName=args.package, editId=edit_id).execute()
            return {"dry_run": True, "package": args.package, "tracks": tracks_resp.get("tracks", [])}

        # Upload bundle
        media = MediaFileUpload(str(aab_path), mimetype="application/octet-stream", resumable=True)
        bundle_resp = service.edits().bundles().upload(packageName=args.package, editId=edit_id, media_body=media).execute()
        version_code = bundle_resp["versionCode"]
        print(f"Uploaded bundle with version code: {version_code}")

        # Build release body
        release_body = build_release_body(version_code, args.status, args.release_name, args.release_notes_ja, args.release_notes_en)

        # Update track
        service.edits().tracks().update(
            packageName=args.package,
            editId=edit_id,
            track=args.track,
            body={"track": args.track, "releases": [release_body]}
        ).execute()

        # Commit
        commit_response = service.edits().commit(packageName=args.package, editId=edit_id).execute()
        print(f"Commit successful: {commit_response}")
        return {
            "package": args.package,
            "track": args.track,
            "version_code": version_code,
            "status": args.status,
            "sha256": sha256.hexdigest()
        }
    except Exception as e:
        # Cleanup on error
        if edit_id:
            try:
                service.edits().delete(packageName=args.package, editId=edit_id).execute()
            except Exception:
                pass
        raise e

def main(argv=None) -> int:
    parser = build_parser()
    try:
        args = parser.parse_args(argv)
    except SystemExit as exc:
        return exc.code if isinstance(exc.code, int) else 0

    # Check if required modules are installed
    try:
        import googleapiclient.discovery
        import google.oauth2.service_account
    except ImportError as e:
        print(f"Missing module: {e}", file=sys.stderr)
        print(f"Ensure you're using: /home/kirin/.hermes/hermes-agent/.venv/bin/python3", file=sys.stderr)
        return 1

    try:
        result = deploy(args)
        return 0 if result else 1
    except HttpError as e:
        status = getattr(getattr(e, "resp", None), "status", "unknown")
        print(f"HTTP Error {status}: {e}", file=sys.stderr)
        return 1
    except Exception as e:
        print(f"Error: {e}", file=sys.stderr)
        return 1

if __name__ == "__main__":
    sys.exit(main())