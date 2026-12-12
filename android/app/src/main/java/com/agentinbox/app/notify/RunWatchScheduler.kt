package com.agentinbox.app.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * 通知ワーカーの登録/解除。
 * - 定期: WorkManager の最短周期15分（待機時の消費を最小化）
 * - 追いかけ: 実行中 run があるときだけ 2 分後に単発で回す（B57 省電力と精度の両立）
 */
object RunWatchScheduler {
    const val WORK_NAME = "run-watch-periodic"
    const val FAST_WORK_NAME = "run-watch-fast"
    const val INTERVAL_MINUTES = 15L

    fun sync(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            workManager.cancelUniqueWork(FAST_WORK_NAME)
            return
        }
        RunNotifications.ensureChannel(context)
        val request = PeriodicWorkRequestBuilder<RunWatchWorker>(
            INTERVAL_MINUTES,
            TimeUnit.MINUTES
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /** 実行中があるときだけ、次回観測を前倒しする（重複登録は REPLACE で1本に保つ）。 */
    fun scheduleFastFollowUp(context: Context, delaySeconds: Long) {
        val request = OneTimeWorkRequestBuilder<RunWatchWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            FAST_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
