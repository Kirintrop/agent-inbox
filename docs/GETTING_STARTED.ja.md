# 一般ユーザー向け導入ガイド

[English](GETTING_STARTED.md) | **日本語**

## 前提条件
- Python 3.10 以降
- 対応エージェント（`agy` または `hermes` のいずれか1つ以上）
- Tailscale（推奨：外出先からの安全な接続用）

## Step 1: Antigravity CLI (`agy`) の導入と初回ログイン

PC（Linux / macOS / Windows WSL2）のターミナルで以下を実行します：

```bash
curl -fsSL https://antigravity.google/cli/install.sh | bash
```

インストール後、ターミナルで `agy` を起動し、画面の案内に従って Google アカウントで初回ログインを完了してください（ログイン完了後は `/exit` で終了して構いません）。
※ すでに `hermes`（Hermes Agent）を導入済みの場合は、そのまま次のステップへ進めます。

## Step 2: Bridge のインストールと1コマンド起動

### `uvx` を使った方法
```bash
uvx --from "git+https://github.com/ethereal-kardia/agent-inbox#subdirectory=bridge" agent-inbox-bridge start
```

> ローカルクローンから起動する場合は `uvx --from ./bridge agent-inbox-bridge start` とします。

### `pipx` / `pip` を使う方法
```bash
pipx install "git+https://github.com/ethereal-kardia/agent-inbox#subdirectory=bridge"
agent-inbox-bridge start
```

## 環境診断 (`doctor`) とペアリング (`pair`)

1. `agent-inbox-bridge doctor` で導入済みエージェント・Tailscale IP・DB パスを確認
2. `agent-inbox-bridge start` 起動時にターミナルへ自動表示される QR コードを Android アプリでスキャン（または `--public-host http://100.64.0.10:8765` で明示指定、`--no-qr` で QR 出力を抑制）
3. 稼働中に再発行したい場合は `agent-inbox-bridge pair`

## OS 別セットアップのポイント

### Linux
`systemd --user` による常駐サービス例:
```ini
[Service]
ExecStart=agent-inbox-bridge start --no-qr
KillMode=process
```

### macOS
Homebrew で `uv` / `python` と `tailscale` を導入し、ターミナルから `agent-inbox-bridge start` を実行します。

### Windows (WSL2)
WSL2 内の Linux 環境でエージェントと Bridge を動かし、WSL 内または Windows ホストの Tailscale 経由で接続します。

## 主な環境変数一覧

- `AGENT_INBOX_PUBLIC_HOST`: QR に埋め込む公開 URL（未設定時は Tailscale IP を自動補完）
- `AGENT_INBOX_AGENTS`: 有効化するエージェントの明示指定（例: `hermes` / `agy,hermes`）
- `AGENT_INBOX_STATE_DB`: 状態 DB パス（既定: `~/.local/share/agent-inbox/bridge_state.db`）
- `AGENT_INBOX_UPLOAD_DIR`: 添付ファイル保存先（既定: `~/.local/share/agent-inbox/uploads`）