# B57 通知の精度と省電力（Android）

2026-12-12 / 対象: `android/app/src/main/java/com/agentinbox/app/notify/*`

## 変更点

| 項目 | 変更前 (B50) | 変更後 (B57) |
|---|---|---|
| 終了 run の取得 | `GET /runs`（実行中のみ）→ 前回実行中で消えたスレッドを `/threads/{id}/run` で確定 | `GET /runs?finished_only=true&since=<watermark>`（B51 の差分API）で終了 run を直接取得 |
| 取りこぼし | ポーリング間隔より短い run は観測できず通知されない | 差分APIなので短い run も次の観測で拾える |
| 重複抑止 | thread 単位の snapshot 差分 | `thread_id + finished_at(ms)` を一意キーにし、さらに watermark でも二重通知を防ぐ |
| 画面ON中 | アプリ前面のみ抑制 | アプリ前面 **または** `PowerManager.isInteractive`（画面点灯中）なら通知しない。抑制時も watermark は前進（遅れて通知しない） |
| ポーリング | 定期15分固定 | 待機時は定期15分のまま、実行中 run があるときだけ 120 秒後に単発ワーカー（`ExistingWorkPolicy.REPLACE` で1本に集約） |
| 同時実行 | 定期ワーカーのみ | 定期＋追いかけの2本が重なり得るため `Mutex` で `doWork` を直列化（snapshot の read-modify-write 競合防止） |
| 初回 | watermark 差分のみ | `baselineSet` を DataStore に永続化。初回観測は通知せず基準合わせだけ（インストール直後の一斉通知を防ぐ） |

純関数（`RunWatchLogic.kt`）: `runFinishedKey` / `dedupeFinishedRuns` / `watermarkSinceSeconds` /
`shouldPostRunNotification` / `fastFollowUpDelaySeconds`。判定はすべてユニットテストで固定。

## 実測（隔離 bridge :8766 / HERMES_BIN=1秒sleepする偽CLI）

`bridge_state.db` を sqlite backup API でコピーした DB を使用（実DBは読み取りのみ）。

| 観測 | t (s) | HTTP | raw runs | 通知対象 | レイテンシ | 応答サイズ |
|---|---|---|---|---|---|---|
| baseline（初回基準合わせ） | 0.00 | 200 | 0 | 0 | 2.8 ms | 21 B |
| 3本の短命 run（各約1秒）投入後の初回ポーリング | 9.76 | 200 | 3 | **3** | 2.2 ms | 1364 B |
| 同 watermark で再ポーリング（差分の取り直し） | 11.76 | 200 | 1 | **0** | 2.1 ms | 468 B |
| 再ポーリング | 13.77 | 200 | 1 | 0 | 2.2 ms | 468 B |
| 再ポーリング | 15.77 | 200 | 1 | 0 | 2.3 ms | 468 B |
| さらに同一 watermark で再ポーリング（重複抑止の確認） | 17.77 | 200 | 1 | 0 | 2.0 ms | 468 B |

- 3本とも **1回のポーリングで通知対象になった**（B54 の「15分間隔では中間 run を取りこぼす」制約を解消）。
- 2回目以降に `raw=1` が返るのは `since` を ms→秒に丸めるため最も新しい run が境界でもう一度返る仕様。
  アプリ側は watermark で `finished_at <= watermark` を落とすので通知は 0 件（表の「通知対象 0」）。
  これが「finished_at で一意化」の実測根拠。
- ポーリング1回のコストは 2 ms / 最大 1.4 KB。15分間隔なら 4 回/時（約 5.6 KB/時）、
  実行中のみ 120 秒間隔にしても 30 回/時（約 41 KB/時）で、通信・CPU への影響は無視できる規模。
- 実DB非破壊: `bridge_state.db` は thread_states **317行 / exec_policy 非NULL 0行 / run_queue 0行**（実測前後で同じ）。
  隔離 :8766 は測定後に停止（health 000）。本番 :8765 は active / health 200 のまま。

## Doze 中の挙動（未実測・B58 へ）

このサイクルでは実機が接続されていなかった（`adb devices` が 0 台）ため、
Doze の実測（`adb shell dumpsys deviceidle force-idle` 後に通知が遅延するか）は **B58 に送る**。
ここでは設計上の影響と対策だけ記録する（推測を実測として書かない）。

- WorkManager の定期ワーカーは Doze のメンテナンスウィンドウまで遅延する（最短15分は「最短」であって保証ではない）。
- 対策1: 終了 run は bridge 側 `_last_runs` に残り、watermark 差分で取るので、**遅延しても取りこぼさない**（通知が遅れるだけ）。
- 対策2: `NetworkType.CONNECTED` 制約により、Doze 中に通信できなければ走らず、復帰後にまとめて1回で済む。
- 対策3: 画面ON中は通知しないので、端末を手に取った直後に古い通知が並ぶことはない（watermark は前進済み）。
- 既知の限界: bridge を再起動すると `_last_runs` は消えるため、その間の終了 run は通知できない（従来どおり）。
- B58 で測る項目: Doze 突入→run 完了→通知到達までの遅延、画面ON抑制の実動作、追いかけワーカーの発火間隔。

## 検証コマンドと結果

```
# Android unit tests (Docker)
./gradlew testSideloadDebugUnitTest --no-daemon
→ BUILD SUCCESSFUL / 32 files, 123 tests, failures 0, errors 0, skipped 0
  （ベースライン 115 tests。新規 RunWatchAccuracyTest 8 件）

# APK
bash android/build_apk.sh
→ v0.1.89 (code=89) sha256=26a5ed31d0bfe7bd6484b82946f459037c4e1a4a9c9ab06ae0379013d38fd4fa
curl -s 127.0.0.1:8765/api/v1/app/version
→ version_code 89 / sha256 26a5ed31…d4fa（一致）
curl -s -o /dev/null -w "%{http_code}" 127.0.0.1:8765/api/v1/health
→ 200

# bridge は未変更だが回帰確認
cd bridge && .venv/bin/python3 -m pytest -q
→ 135 passed, 1 warning
```
