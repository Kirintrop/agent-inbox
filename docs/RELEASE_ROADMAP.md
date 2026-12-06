# Agent Inbox 公開ロードマップ（Bridge 公開 + Google Play ストア配信）

本ドキュメントは、`Agent Inbox` を個人運用フェーズから一般公開（GitHub / PyPI での Bridge 配布 ＋ Google Play ストアでの Android アプリ配信）へ移行するための全体フロー・関所（Gatekeeper）・チェックリストを定義する。

---

## 1. 全体リリースフロー

```mermaid
flowchart TD
    P0["Phase 0: セキュリティ監査・履歴クリーン化"] --> G0{"関所0: gitleaks 0件\n公開履歴に個人情報ゼロ"}
    G0 -->|NG| P0
    G0 -->|OK| P1["Phase 1: Bridge パッケージ化・公開\n(pyproject.toml + CLI + GitHub)"]
    G0 -->|OK| P2["Phase 2: Android Play ストア対応\n(playフレーバー + AAB + デモモード)"]
    P1 --> G1{"関所1: クリーン環境で\n1コマンド起動・QR接続成功"}
    G1 -->|NG| P1
    P2 --> G2{"関所2: play版AABビルド成功\nREQUEST_INSTALL_PACKAGES不在\nデモモード単体動作確認"}
    G2 -->|NG| P2
    G1 -->|OK| P3["Phase 3: Google Play 内部テスト\n(Console登録・プライバシーポリシー・実機配信)"]
    G2 -->|OK| P3
    P3 --> G3{"関所3: 実機でストア経由\nインストール・更新確認"}
    G3 -->|NG| P3
    G3 -->|OK| P4["Phase 4: クローズドテスト (12人x14日)\n→ 本番公開 (Production)"]
    P4 --> DONE["一般公開完了"]
```

---

## 2. フェーズ別タスクと完了条件

### Phase 0: 公開前セキュリティ＆履歴クリーン化
- [x] コード・テスト・ビルドスクリプトからの個人メールアドレス・ホームパス・実IP除去
- [x] Android `PairingScreen.kt` プレースホルダーからの実IP断片除去
- [x] `.gitleaks.toml`（公開安全汎用ルール）およびローカル `pre-commit` フック導入
- [x] ドキュメント内（`README.md`, `docs/ARCHITECTURE.md`）の個人環境呼称の一般化
- [x] Git 過去履歴のクリーン化（公開用クリーンブランチ `main` を新規作成し、`master` はローカル開発履歴として保持）
- **関所（Done 条件）**: `gitleaks git` および `gitleaks dir` がともに `no leaks found` であること。

### Phase 1: Bridge 一般公開（まずは Python パッケージ版）
- [x] `bridge/pyproject.toml` 作成（依存関係・Python 3.10+・CLI エントリーポイント `agent-inbox-bridge` 定義）
- [x] CLI サブコマンド整備（`agent-inbox-bridge start` / `pair` / `doctor`、`--host` / `--port` / `--public-host` / `--no-qr` 対応）
- [x] 導入済みエージェントの自動検出（`agy` / `hermes` 等、存在するアダプタのみ有効化・`AGENT_INBOX_AGENTS` 指定対応）
- [x] 一般ユーザー向け導入ガイド作成（`docs/GETTING_STARTED.md`: Linux / macOS / Windows WSL + Tailscale 連携手順）
- [x] ライセンス選定（MIT 確定・`LICENSE` 追加済み）・GitHub Public リポジトリ公開（`https://github.com/ethereal-kardia/agent-inbox`）・公開 URL での `uvx` 1コマンド起動検証完了
- **関所（Done 条件）**: 別環境（またはクリーンな仮想環境）で `uvx` / `pip` 1コマンドからサーバー起動→ペアリング→メッセージ送受信が通ること。
- *(将来拡張)*: `Claude Code` / `Codex CLI` / `Gemini CLI` アダプタ追加、Go 単一バイナリ化（Phase 2 構想）。

### Phase 2: Android Play ストア対応
- [x] Gradle Product Flavors 分離（`play` / `sideload`）
  - `play`: `REQUEST_INSTALL_PACKAGES` 権限および自前 APK アップデーター UI を完全除外
  - `sideload`: 従来の自前 APK 更新機能を維持
- [x] リリース署名設定（アップロード用 keystore 生成・環境変数経由の安全な読み込み・リポ外 `~/.config/agent-inbox/android-signing/` 配置）
- [x] `bundlePlayRelease`（`.aab` 生成）スクリプト整備（`android/build_aab.sh`、署名検証済み）
- [x] `applicationId` 確定（`io.github.kirintrop.agentinbox` / sideload は `.sideload`）および `targetSdk = 36`（Android 16）対応
- [x] **審査突破用オフライン「デモモード」実装**（`DemoRepository` ＋ JUnit 4/4 PASS）
  - ペアリング画面から「デモを試す（Demo Mode）」で入れるモック受信トレイ＆サンプル会話
  - ローカル PC に Bridge を立てられない Google Play 審査員でも全画面の動作確認を可能にする
- **関所（Done 条件）**:
  - `playRelease` のマージ済み `AndroidManifest.xml` に `REQUEST_INSTALL_PACKAGES` が含まれないこと
  - 署名済み `.aab` がビルド成功すること
  - デモモード単体でスレッド一覧・詳細・返信UIがクラッシュせず動作すること

### Phase 3: Google Play 内部テスト（Internal Testing）
- [ ] Google Play Console デベロッパーアカウント登録（初回 $25・本人確認）
- [x] プライバシーポリシー公開（GitHub Pages: `https://ethereal-kardia.github.io/agent-inbox/privacy-policy.html`、HTTP 200 確認済み・`docs/PLAY_STORE_SUBMISSION.md` 作成済み）
- [ ] ストア最小アセット準備（アイコン 512x512、フィーチャーグラフィック 1024x500、スマホ＆タブレットスクリーンショット）
- [ ] データセーフティ・コンテンツレーティング・アプリアクセス権（デモモード手順）の申告
- [ ] 内部テストトラックへ `.aab` アップロード → 自分端末へ Play ストア経由インストール＆更新検証
- **関所（Done 条件）**: 自分の Android 端末で Play ストア経由のインストールおよびバージョンアップが成功すること。

### Phase 4: クローズドテスト → 本番公開（Production）
- [ ] クローズドテスト（Closed Testing）開始：個人アカウント要件 **12人以上のテスター×14日間連続オプトイン** を達成
- [ ] テスターからのフィードバック反映（クラッシュ・UI崩れ・Bridge 接続導線改善）
- [ ] 本番公開（Production）申請・審査通過
- [ ] *(任意・後続リリース)*: Google Play Billing（500円買い切り IAP Pro 解放）の組み込み

---

## 3. リジェクト防止チェックリスト（審査の落とし穴）

| リスク項目 | 対策 |
| :--- | :--- |
| `REQUEST_INSTALL_PACKAGES` 権限による即時リジェクト | `play` フレーバーのマニフェストおよびコードから完全除外する |
| BYO 母艦のため審査員がログインできず「機能テスト不可」 | オフライン動作する「デモモード」を実装し、Play Console のアプリアクセス欄に手順を明記する |
| プライバシーポリシー未設定・データセーフティ不整合 | GitHub Pages 等にプライバシーポリシーを公開し、通信先（ユーザー自身がホストする Bridge のみ）を明記する |
| Git 過去履歴への個人情報残存 | 公開リポ作成時はクリーンな履歴で出し直し、`gitleaks git` 0件を確認してから Public 化する |