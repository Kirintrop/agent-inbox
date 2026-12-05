#!/usr/bin/env python3
"""Issue a one-time pairing token from Bridge API and print a scannable QR code to the terminal."""

import argparse
import json
import os
import sys

import httpx
import qrcode


def main() -> int:
    parser = argparse.ArgumentParser(description="Print Agent Inbox pairing QR code")
    parser.add_argument(
        "--api-url",
        default=os.environ.get("BRIDGE_API_URL", "http://127.0.0.1:8765"),
        help="Bridge API base URL (default: http://127.0.0.1:8765)",
    )
    args = parser.parse_args()
    url = args.api_url.rstrip("/") + "/api/v1/pair/create"

    try:
        resp = httpx.post(url, timeout=10.0)
        resp.raise_for_status()
        data = resp.json()
    except Exception as e:
        print(f"Error calling {url}: {e}", file=sys.stderr)
        return 1

    qr_payload = data["qr_payload"]
    parsed = json.loads(qr_payload)

    qr = qrcode.QRCode(border=2)
    qr.add_data(qr_payload)
    qr.make(fit=True)

    print("\n=== Agent Inbox Pairing QR Code ===\n")
    qr.print_ascii(invert=True)
    print("\n--- Manual Fallback ---")
    print(f"Bridge URL : {parsed.get('host')}")
    print(f"Pair Token : {data['pair_token']}")
    print(f"Expires At : {data['expires_at']}")
    print(f"Raw Payload: {qr_payload}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())