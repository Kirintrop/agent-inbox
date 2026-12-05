import json

from agent_inbox_bridge import cli


def test_cli_parse_start_args():
    parser = cli.build_parser()
    args = parser.parse_args(["start", "--host", "127.0.0.1", "--port", "9999", "--no-qr"])
    assert args.command == "start"
    assert args.host == "127.0.0.1"
    assert args.port == 9999
    assert args.no_qr is True


def test_cli_doctor_outputs_summary(capsys):
    rc = cli.main(["doctor"])
    assert rc == 0
    out = capsys.readouterr().out
    assert "Agent Inbox Bridge" in out
    assert "State DB" in out
    assert "agy:" in out
    assert "hermes:" in out


def test_cli_print_pairing_qr(monkeypatch, capsys):
    class FakeResp:
        def raise_for_status(self):
            return None

        def json(self):
            payload = json.dumps({"host": "http://127.0.0.1:8765", "token": "tok_test"})
            return {
                "pair_token": "tok_test",
                "expires_at": "2026-12-05T00:00:00Z",
                "qr_payload": payload,
            }

    monkeypatch.setattr(cli.httpx, "post", lambda url, timeout=10.0: FakeResp())
    rc = cli.main(["pair", "--api-url", "http://127.0.0.1:8765"])
    assert rc == 0
    out = capsys.readouterr().out
    assert "Agent Inbox Pairing QR Code" in out
    assert "tok_test" in out
    assert "http://127.0.0.1:8765" in out