package com.agentinbox.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.agentinbox.app.data.AppStore
import com.agentinbox.app.data.BridgeApiClient
import kotlinx.coroutines.flow.first

/**
 * 15分ごとに GET /api/v1/runs を叩き、前回観測時には走っていて今回消えた run を
 * GET /threads/{id}/run で確定させ、完了/失敗を通知する。
 * アプリが前面のときは通知せず watermark だけ進める（後から遅れて通知しない）。
 */
class RunWatchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = AppStore(applicationContext)
        val settings = store.appSettingsFlow.first()
        if (!settings.notifyOnRunFinished) return Result.success()
        val auth = store.authFlow.first() ?: return Result.success()
        val snapshot = store.runWatchSnapshotFlow.first()

        val active = runCatching {
            BridgeApiClient.getActiveRuns(auth.baseUrl, auth.accessToken)
        }.getOrElse { return Result.retry() }
        val currentIds = active.runs.map { it.threadId }.toSet()

        val finished = finishedRunCandidates(snapshot.activeThreadIds, currentIds)
            .mapNotNull { threadId ->
                runCatching {
                    BridgeApiClient.getThreadRun(
                        baseUrl = auth.baseUrl,
                        accessToken = auth.accessToken,
                        threadId = threadId,
                        tailLines = 0
                    )
                }.getOrNull()
            }
            .filter { !it.running && it.finishedAt != null }

        val toNotify = runsToNotify(finished, snapshot.finishedWatermark)
        if (!AppForegroundTracker.isForeground) {
            toNotify.forEach { RunNotifications.post(applicationContext, it) }
        }
        store.saveRunWatchSnapshot(
            activeThreadIds = currentIds,
            finishedWatermark = advanceWatermark(finished, snapshot.finishedWatermark)
        )
        return Result.success()
    }
}
