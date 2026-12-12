package com.agentinbox.app.notify

import com.agentinbox.app.data.ThreadRunStatus
import com.agentinbox.app.data.parseIsoMillis

/**
 * 前回観測時に走っていて、今回の観測で消えたスレッド＝終了した可能性のある run。
 * 初回観測（previous が空）では何も返さない（起動直後の一斉通知を防ぐ）。
 */
fun finishedRunCandidates(
    previousActiveIds: Set<String>,
    currentActiveIds: Set<String>
): Set<String> = previousActiveIds - currentActiveIds

/**
 * 通知すべき run を選ぶ。
 * - finished_at が無い（未実行・実行中）ものは対象外
 * - watermark（前回までに処理した終了時刻）以前に終わった run は二重通知防止で除外
 * - 新しい順に並べる
 */
fun runsToNotify(
    finishedRuns: List<ThreadRunStatus>,
    watermarkMillis: Long
): List<ThreadRunStatus> = finishedRuns
    .mapNotNull { run ->
        val finishedAt = run.finishedAt?.let(::parseIsoMillis) ?: return@mapNotNull null
        if (finishedAt <= watermarkMillis) null else run to finishedAt
    }
    .sortedByDescending { it.second }
    .map { it.first }

/** 観測した終了時刻の最大値。watermark は前進のみ。 */
fun advanceWatermark(
    finishedRuns: List<ThreadRunStatus>,
    watermarkMillis: Long
): Long = finishedRuns
    .mapNotNull { it.finishedAt?.let(::parseIsoMillis) }
    .fold(watermarkMillis) { acc, value -> maxOf(acc, value) }

/** スレッドごとに安定した通知 ID（同じスレッドの通知は上書きされる）。 */
fun notificationIdFor(threadId: String): Int = threadId.hashCode()
