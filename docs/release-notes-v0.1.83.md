# Agent Inbox v0.1.83 (build 83)

## What's New (EN)
Release automation. `android/release_github.sh` builds the sideload APK, tags the commit, pushes `main`, creates the GitHub Release, and re-downloads the published asset to verify its SHA-256.

- One command: `bash android/release_github.sh`
- Options: `--notes-file`, `--draft`, `--skip-build`, `--dry-run`
- Build stays delegated to `android/build_apk.sh` (single source of truth for versionCode / latest.json)

App functionality is identical to v0.1.82 (OpenCode harness support, last-used default harness).

## 更新内容 (JA)
リリース自動化を追加しました。`android/release_github.sh` が sideload APK のビルド → タグ → main push → GitHub Release 作成 → 公開物の SHA-256 検証までを通しで行います。

- 1コマンド: `bash android/release_github.sh`
- オプション: `--notes-file` / `--draft` / `--skip-build` / `--dry-run`
- ビルド本体は `android/build_apk.sh` に委譲（versionCode と latest.json の二重管理をしない）

アプリの機能は v0.1.82 と同一です（OpenCode 対応・最後に使ったハーネスを既定化）。

## Install / Sideload
- APK: `agent-inbox-v0.1.83-sideload.apk` (`io.github.kirintrop.agentinbox.sideload`)
- Compatible with [Obtainium](https://github.com/ImranR98/Obtainium) via this repository URL.
- Bridge 側も `git pull` → `systemctl --user restart agent-inbox-bridge` で更新してください。
