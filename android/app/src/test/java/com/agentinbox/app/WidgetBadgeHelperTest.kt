package com.agentinbox.app

import com.agentinbox.app.data.ThreadStatsResponse
import com.agentinbox.app.data.ThreadSummary
import com.agentinbox.app.widget.WidgetBadgeCounts
import com.agentinbox.app.widget.applyOptimisticArchiveToStats
import com.agentinbox.app.widget.formatWidgetBadgeCount
import com.agentinbox.app.widget.resolveWidgetBadges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetBadgeHelperTest {

    private fun thread(
        id: String,
        unread: Boolean = false,
        status: String = "idle",
        archived: Boolean = false
    ) = ThreadSummary(
        id = id,
        agent = "agy",
        externalId = id,
        title = "Title $id",
        snippet = "",
        status = status,
        workspace = "/home/kirin/workspace/agent-inbox",
        updatedAt = "2026-12-11T00:00:00Z",
        unread = unread,
        starred = false,
        archived = archived
    )

    @Test
    fun resolveWidgetBadgesPrefersStatsWhenAvailable() {
        val stats = ThreadStatsResponse(
            total = 50,
            active = 40,
            archived = 10,
            unread = 12,
            running = 3
        )
        val fallback = listOf(thread("1", unread = true, status = "running"))
        assertEquals(
            WidgetBadgeCounts(unreadCount = 12, runningCount = 3),
            resolveWidgetBadges(stats = stats, fallbackThreads = fallback)
        )
    }

    @Test
    fun resolveWidgetBadgesFallsBackToActiveThreadsWhenStatsNull() {
        val threads = listOf(
            thread("1", unread = true, status = "running", archived = false),
            thread("2", unread = true, status = "idle", archived = false),
            thread("3", unread = false, status = "running", archived = false),
            thread("4", unread = true, status = "running", archived = true)
        )
        assertEquals(
            WidgetBadgeCounts(unreadCount = 2, runningCount = 2),
            resolveWidgetBadges(stats = null, fallbackThreads = threads)
        )
    }

    @Test
    fun resolveWidgetBadgesClampsNegativeStats() {
        val stats = ThreadStatsResponse(unread = -2, running = -1)
        assertEquals(
            WidgetBadgeCounts(unreadCount = 0, runningCount = 0),
            resolveWidgetBadges(stats = stats, fallbackThreads = emptyList())
        )
    }

    @Test
    fun applyOptimisticArchiveToStatsDecrementsUnreadAndRunningSafely() {
        val stats = ThreadStatsResponse(
            total = 10,
            active = 6,
            archived = 4,
            unread = 2,
            running = 1
        )
        val unreadRunning = thread("1", unread = true, status = "running", archived = false)
        val updated = applyOptimisticArchiveToStats(stats, unreadRunning)
        assertEquals(5, updated?.active)
        assertEquals(5, updated?.archived)
        assertEquals(1, updated?.unread)
        assertEquals(0, updated?.running)

        val alreadyArchived = thread("2", unread = true, status = "running", archived = true)
        assertEquals(stats, applyOptimisticArchiveToStats(stats, alreadyArchived))
        assertNull(applyOptimisticArchiveToStats(null, unreadRunning))
    }

    @Test
    fun formatWidgetBadgeCountFormatsBounds() {
        assertEquals("", formatWidgetBadgeCount(-1))
        assertEquals("", formatWidgetBadgeCount(0))
        assertEquals("1", formatWidgetBadgeCount(1))
        assertEquals("99", formatWidgetBadgeCount(99))
        assertEquals("99+", formatWidgetBadgeCount(100))
    }
}