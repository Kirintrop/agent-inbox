# Agent Inbox Architecture

## システム全体フロー図（Mermaid `flowchart TB`）

```mermaid
flowchart TB
    subgraph PC
        direction LR
        A["空のPC（Windows / Mac / Linux）"]
        A --> B["Bridge API"]
        A --> C["公式エージェント群"]
        A --> D["Tailscale/将来トンネル"]
    end
    
    subgraph Android
        direction LR
        E["Androidアプリ"]
        F["QR認証"]
        G["Roomキャッシュ"]
        H["Gmail風受信トレイ"]
        I["スクロールウィジェット"]
        
        E --> F
        F --> G
        G --> H
        H --> I
    end
    
    B --> E
    C --> B
    D --> B
```

## データソース実測仕様（ローカル環境確認済み）

- **Hermes** (`~/.hermes/state.db`):
  - `sessions` テーブル（`id`, `title`, `display_name`, `model`, `cwd`, `started_at`, `ended_at`, `last_activity_at`, `last_activity_description`, `message_count`, `archived`, `pinned`, `hidden`, `last_read_at`, `git_branch`）
  - `messages` テーブル（`session_id`, `role`, `content`, `tool_name`, `timestamp`）

- **agy** (`~/.gemini/antigravity-cli/conversation_summaries.db`):
  - `conversation_summaries` テーブル（`conversation_id`, `title`, `preview`, `step_count`, `last_modified_time`, `workspace_uris`, `status`, `not_fully_idle`, `last_user_input_time`）
  - `~/.gemini/antigravity-cli/brain/<conversation_id>/.system_generated/logs/transcript.jsonl`

- **将来アダプタ**:
  - **Codex CLI** (`~/.codex/sessions/.../*.jsonl`)
  - **Claude Code** (`~/.claude/projects/.../*.jsonl`)

## 統一 Thread スキーマ（JSON 定義例）

```json
{
  "id": "thread_id",
  "agent": "agy"|"hermes"|"codex"|"claude_code",
  "external_id": "external_id",
  "title": "title",
  "snippet": "snippet",
  "status": "running"|"waiting_input"|"idle"|"error",
  "workspace": "workspace_uri",
  "updated_at": "datetime",
  "unread": true,
  "starred": false,
  "archived": false,
  "labels": ["label1", "label2"]
}
```

## Bridge REST / WebSocket API 案（Phase 1）

- `GET /api/v1/health`
- `POST /api/v1/pair/exchange`（QRコードのワンタイムトークンを長期セッションJWTに交換）
- `GET /api/v1/threads`（フィルタ: `agent`, `status`, `q`, `unread_only`, `include_archived`, `limit`, `cursor`）
- `GET /api/v1/threads/{id}`（スレッド詳細＋メッセージ一覧）
- `PATCH /api/v1/threads/{id}/state`（`unread`, `starred`, `archived`, `labels` 更新）
- `POST /api/v1/threads/{id}/reply`（Phase 1後半〜2: メッセージ送信・再開）
- `POST /api/v1/threads/{id}/cancel`（実行中エージェントの停止）
- `GET /api/v1/threads/{id}/run`（実行中ジョブのライブ状態: `running` / `elapsed_seconds` / `exit_code` / ログ末尾 `tail`。未実行でも 200 + `running=false`）
- `GET /api/v1/runs`（同時に走っている全実行の一覧）

## セキュリティ＆利用規約（ToS）絶対遵守ルール

- Google AI Pro / Ultra 等の個人サブスク OAuth トークンをサードパーティアプリやプロキシで流用すること（OAuth piggybacking）は **厳禁**（Antigravity / Gemini CLI 追加利用規約 Section 6 違反、`403 ToS Violation` によるアカウント停止リスク）。
- ユーザー自身のPCに公式CLIを公式手順で導入・正規ログインさせ、Bridge はローカルDB読み取り・公式CLI連携に徹する。直接推論が必要な場合は正規の開発者 API キー（BYOK: Google AI Studio / OpenRouter 等）またはローカルLLMのみを使用する。
- SSH サーバー・鍵設定は必須にせず、Bridge の HTTPS / WebSocket + QRペアリング認証で完結させる。接続はまず Tailscale ベース（維持費0円）、Phase 2 で `tsnet` 内蔵または Cloudflare Tunnel オプションを追加する。
