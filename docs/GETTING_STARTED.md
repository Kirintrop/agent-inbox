# Getting Started Guide

**English** | [日本語](GETTING_STARTED.ja.md)

## Prerequisites
- Python 3.10 or later
- At least one supported CLI agent (`agy` or `hermes`)
- Tailscale (recommended for secure remote access)

## Step 1: Install Antigravity CLI (`agy`) and Sign In

Run the following command in your PC terminal (Linux / macOS / Windows WSL2):

```bash
curl -fsSL https://antigravity.google/cli/install.sh | bash
```

After installation, launch `agy` in your terminal and follow the on-screen instructions to complete initial Google account sign-in (you can exit with `/exit` once signed in).
*If you already have `hermes` (Hermes Agent) installed, you can proceed directly to the next step.*

## Step 2: Install and Start the Bridge (One Command)

### Using `uvx`
```bash
uvx --from "git+https://github.com/ethereal-kardia/agent-inbox#subdirectory=bridge" agent-inbox-bridge start
```

> To run from a local clone, use `uvx --from ./bridge agent-inbox-bridge start`.

### Using `pipx` / `pip`
```bash
pipx install "git+https://github.com/ethereal-kardia/agent-inbox#subdirectory=bridge"
agent-inbox-bridge start
```

## Diagnostics (`doctor`) and Pairing (`pair`)

1. Run `agent-inbox-bridge doctor` to verify installed agents, Tailscale IP, and database paths.
2. When you run `agent-inbox-bridge start`, scan the QR code displayed in the terminal using the Agent Inbox Android app (you can also specify `--public-host http://100.64.0.10:8765` explicitly, or suppress QR output with `--no-qr`).
3. To re-issue a pairing QR code while running, use `agent-inbox-bridge pair`.

## OS-Specific Setup Tips

### Linux
Example `systemd --user` service unit for background operation:
```ini
[Service]
ExecStart=agent-inbox-bridge start --no-qr
KillMode=process
```

### macOS
Install `uv` / `python` and `tailscale` via Homebrew, then run `agent-inbox-bridge start` in Terminal.

### Windows (WSL2)
Run the CLI agent and Bridge inside WSL2 (Linux), and connect via Tailscale running in WSL2 or on the Windows host.

## Environment Variables

- `AGENT_INBOX_PUBLIC_HOST`: Public URL embedded in the QR code (defaults to auto-detected Tailscale IP)
- `AGENT_INBOX_AGENTS`: Explicitly enable specific agents (e.g., `hermes` or `agy,hermes`)
- `AGENT_INBOX_STATE_DB`: State database path (default: `~/.local/share/agent-inbox/bridge_state.db`)
- `AGENT_INBOX_UPLOAD_DIR`: Attachment upload directory (default: `~/.local/share/agent-inbox/uploads`)