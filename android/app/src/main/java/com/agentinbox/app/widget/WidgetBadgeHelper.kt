package com.agentinbox.app.widget

import com.agentinbox.app.data.ThreadStatsResponse
import com.agentinbox.app.data.ThreadSummary

data class WidgetBadgeCounts(
    val unreadCount: Int,
    val runningCount: Int
)

fun resolveWidgetBadges(
    stats: ThreadStatsResponse?,
    fallbackThreads: List<ThreadSummary>
): WidgetBadgeCounts {
    if (stats != null) {
        return WidgetBadgeCounts(
            unreadCount = stats.unread.coerceAtLeast(0),
            runningCount = stats.running.coerceAtLeast(0)
        )
    }
    val active = fallbackThreads.filter { !it.archived }
    return WidgetBadgeCounts(
        unreadCount = active.count { it.unread },
        runningCount = active.count { it.status == "running" }
    )
}

fun applyOptimisticArchiveToStats(
    stats: ThreadStatsResponse?,
    archivedThread: ThreadSummary?
): ThreadStatsResponse? {
    if (stats == null || archivedThread == null || archivedThread.archived) {
        return stats
    }
    return stats.copy(
        active = (stats.active - 1).coerceAtLeast(0),
        archived = stats.archived + 1,
        unread = if (archivedThread.unread) (stats.unread - 1).coerceAtLeast(0) else stats.unread,
        running = if (archivedThread.status == "running") (stats.running - 1).coerceAtLeast(0) else stats.running
    )
}

fun formatWidgetBadgeCount(count: Int): String = when {
    count <= 0 -> ""
    count > 99 -> "99+"
    else -> count.toString()
}