# Agent Inbox（仮称）

## 世界にエージェントを。

「空のPC（Windows / Mac / Linux）」と「Androidスマートフォン」だけで、誰でも自分だけのエージェント母艦を構築し、Gmail風の受信トレイ＆Androidホーム画面スクロールウィジェットから `agy` / `Hermes` / `Codex` / `Claude` を横断管理できるオールインワン基盤。

### 構成ディレクトリ

- `bridge/`: ローカル Bridge API と QR 認証機能
- `android/`: Android アプリ開発用のプロジェクトフォルダ
- `installer/`: エージェントインストーラー関連のファイル
- `docs/`: ドキュメント類

### ビジネスモデル概要

- BYO母艦（Bring Your Own Host）・無料ダウンロード＋1回500円買い切り（IAP Pro解放: ウィジェット・マルチエージェント統合・検索/ラベル）

### 3フェーズロードマップ

#### Phase 1: ローカルホスト（`agy` + `Hermes`）をリファレンス環境として Bridge API + QR認証 + Android Gmail風アプリ＆スクロールウィジェット構築

#### Phase 2: 空のPC（Windows / Mac / Linux）向け単一バイナリ（Goクロスコンパイル）＋公式エージェント全自動インストーラー（`winget` / `uv` / Node.js 等）＋スリープ抑止・自動起動

#### Phase 3: Google Play ストア公開（内部テスト → 500円買い切り IAP → 本番公開）
