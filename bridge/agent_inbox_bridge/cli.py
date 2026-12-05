"""CLI entrypoint for Agent Inbox Bridge (start / pair / doctor)."""

import argparse
import json
import os
import shutil
import subprocess
import sys
import threading
import time
from typing import List, Optional

import httpx
import qrcode
import uvicorn

from . import __version__
from .detector import detect_agents
from .state_store import default_state_db_path
from .uploads import get_upload_dir


def print_pairing_qr(api_url: str) -> int:
    url = api_url.rstrip("/") + "/api/v1/pair/create"
    try:
        resp = httpx.post(url, timeout=10.0)
        resp.raise_for_status()
        data = resp.json()
    except Exception as exc:
        print(f"Error calling {url}: {exc}", file=sys.stderr)
        return 1

    qr_payload = data["qr_payload"]
    parsed = json.loads(qr_payload)

    qr = qrcode.QRCode(border=2)
    qr.add_data(qr_payload)
    qr.make(fit=True)

    print("\n=== Agent Inbox Pairing QR Code ===\n", flush=True)
    qr.print_ascii(invert=True)
    print("\n--- Manual Fallback ---", flush=True)
    print(f"Bridge URL : {parsed.get('host')}", flush=True)
    print(f"Pair Token : {data['pair_token']}", flush=True)
    print(f"Expires At : {data['expires_at']}", flush=True)
    print(f"Raw Payload: {qr_payload}\n", flush=True)
    return 0


def _wait_and_print_qr(port: int, timeout_sec: float = 15.0) -> None:
    api_url = f"http://127.0.0.1:{port}"
    health_url = f"{api_url}/api/v1/health"
    deadline = time.time() + timeout_sec
    while time.time() < deadline:
        try:
            resp = httpx.get(health_url, timeout=1.0)
            if resp.status_code == 200:
                print_pairing_qr(api_url)
                return
        except Exception:
            pass
        time.sleep(0.3)
    print(
        f"Warning: Bridge health check timed out at {health_url}; run 'agent-inbox-bridge pair' manually.",
        file=sys.stderr,
        flush=True,
    )


def _detect_tailscale_ip() -> Optional[str]:
    ts_bin = shutil.which("tailscale")
    if not ts_bin:
        return None
    try:
        res = subprocess.run(
            [ts_bin, "ip", "-4"],
            capture_output=True,
            text=True,
            timeout=3,
            check=False,
        )
        if res.returncode == 0:
            first_line = res.stdout.strip().splitlines()[0].strip() if res.stdout.strip() else ""
            return first_line or None
    except Exception:
        return None
    return None


def cmd_start(args: argparse.Namespace) -> int:
    if args.public_host:
        os.environ["AGENT_INBOX_PUBLIC_HOST"] = args.public_host

    detected = detect_agents()
    enabled = [name for name, info in detected.items() if info["enabled"]]
    print(f"Agent Inbox Bridge v{__version__}", flush=True)
    print(f"Listening on http://{args.host}:{args.port}", flush=True)
    if enabled:
        print(f"Enabled agents: {', '.join(enabled)}", flush=True)
    else:
        print(
            "Enabled agents: none (install agy or hermes, or set AGENT_INBOX_AGENTS)",
            flush=True,
        )

    if not args.no_qr:
        t = threading.Thread(
            target=_wait_and_print_qr,
            args=(args.port,),
            daemon=True,
            name="startup-pair-qr",
        )
        t.start()

    uvicorn.run("agent_inbox_bridge.main:app", host=args.host, port=args.port)
    return 0


def cmd_pair(args: argparse.Namespace) -> int:
    return print_pairing_qr(args.api_url)


def cmd_doctor(_args: argparse.Namespace) -> int:
    print(f"Agent Inbox Bridge v{__version__}")
    print(f"Python       : {sys.version.split()[0]}")
    print(f"State DB     : {default_state_db_path()}")
    print(f"Upload Dir   : {get_upload_dir()}")

    ts_ip = _detect_tailscale_ip()
    print(f"Tailscale IP : {ts_ip or 'not detected'}")

    print("\nDetected Agents:")
    detected = detect_agents()
    for name, info in detected.items():
        status = "enabled" if info["enabled"] else ("available" if info["available"] else "not found")
        print(
            f"  - {name}: {status} "
            f"(cli={info['cli_path'] or 'none'}, db={'found' if info['db_exists'] else 'missing'})"
        )
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="agent-inbox-bridge",
        description="Agent Inbox Bridge API server and pairing CLI",
    )
    parser.add_argument(
        "--version",
        action="version",
        version=f"%(prog)s {__version__}",
    )
    subparsers = parser.add_subparsers(dest="command", required=True)

    p_start = subparsers.add_parser("start", help="Start Bridge API server and display pairing QR")
    p_start.add_argument("--host", default="0.0.0.0", help="Bind host (default: 0.0.0.0)")
    p_start.add_argument("--port", type=int, default=8765, help="Bind port (default: 8765)")
    p_start.add_argument(
        "--public-host",
        default=None,
        help="Public Bridge URL embedded in pairing QR (sets AGENT_INBOX_PUBLIC_HOST)",
    )
    p_start.add_argument(
        "--no-qr",
        action="store_true",
        help="Do not print pairing QR code on startup",
    )
    p_start.set_defaults(func=cmd_start)

    p_pair = subparsers.add_parser("pair", help="Print pairing QR code for a running Bridge server")
    p_pair.add_argument(
        "--api-url",
        default=os.environ.get("BRIDGE_API_URL", "http://127.0.0.1:8765"),
        help="Bridge API base URL (default: http://127.0.0.1:8765)",
    )
    p_pair.set_defaults(func=cmd_pair)

    p_doctor = subparsers.add_parser("doctor", help="Check local environment and detected agents")
    p_doctor.set_defaults(func=cmd_doctor)

    return parser


def main(argv: Optional[List[str]] = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return int(args.func(args))


if __name__ == "__main__":
    raise SystemExit(main())