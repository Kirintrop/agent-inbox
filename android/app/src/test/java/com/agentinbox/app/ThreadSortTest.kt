package com.agentinbox.app

import com.agentinbox.app.data.ThreadSortOrder
import com.agentinbox.app.data.ThreadSummary
import com.agentinbox.app.data.nextSortOrder
import com.agentinbox.app.data.sortThreads
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadSortTest {

    private fun thread(
        id: String,
        updatedAt: String,
        unread: Boolean = false,
        pinned: Boolean = false,
        messageCount: Int = 1
    ) = ThreadSummary(
        id = id,
        agent = "agy",
        externalId = id,
        title = "T-$id",
        snippet = "",
        status = "idle",
        workspace = "/home/kirin/workspace/agent-inbox",
        updatedAt = updatedAt,
        unread = unread,
        starred = false,
        archived = false,
        messageCount = messageCount,
        pinned = pinned
    )

    @Test
    fun sortThreadsAlwaysKeepsPinnedFirstAcrossAllModes() {
        val items = listOf(
            thread("old-unread-big", "2026-12-10T01:00:00Z", unread = true, messageCount = 50),
            thread("new-read-small", "2026-12-11T05:00:00Z", unread = false, messageCount = 2),
            thread("pinned-old", "2026-12-09T01:00:00Z", unread = false, pinned = true, messageCount = 1)
        )
        assertEquals(
            listOf("pinned-old", "new-read-small", "old-unread-big"),
            sortThreads(items, ThreadSortOrder.RECENT).map { it.id }
        )
        assertEquals(
            listOf("pinned-old", "old-unread-big", "new-read-small"),
            sortThreads(items, ThreadSortOrder.UNREAD_FIRST).map { it.id }
        )
        assertEquals(
            listOf("pinned-old", "old-unread-big", "new-read-small"),
            sortThreads(items, ThreadSortOrder.MOST_MESSAGES).map { it.id }
        )
    }

    @Test
    fun nextSortOrderCyclesCleanly() {
        assertEquals(ThreadSortOrder.UNREAD_FIRST, nextSortOrder(ThreadSortOrder.RECENT))
        assertEquals(ThreadSortOrder.MOST_MESSAGES, nextSortOrder(ThreadSortOrder.UNREAD_FIRST))
        assertEquals(ThreadSortOrder.RECENT, nextSortOrder(ThreadSortOrder.MOST_MESSAGES))
    }
}