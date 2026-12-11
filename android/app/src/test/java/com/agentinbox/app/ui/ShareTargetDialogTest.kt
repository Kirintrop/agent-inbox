package com.agentinbox.app.ui

import com.agentinbox.app.data.ThreadSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareTargetDialogTest {

    private fun thread(
        id: String,
        title: String = "Thread $id",
        archived: Boolean = false
    ) = ThreadSummary(
        id = id,
        agent = "agy",
        externalId = id,
        title = title,
        snippet = title,
        status = "idle",
        workspace = "/tmp",
        updatedAt = "2026-12-11T00:00:00Z",
        unread = false,
        starred = false,
        archived = archived,
        pinned = false
    )

    @Test
    fun selectShareTargetThreads_excludesArchivedPendingAndBlankAndRespectsLimit() {
        val list = listOf(
            thread("t1"),
            thread("t2", archived = true),
            thread("pending-new-123"),
            thread(""),
            thread("t3"),
            thread("t4"),
            thread("t5")
        )
        val result = selectShareTargetThreads(list, maxCount = 3)
        assertEquals(listOf("t1", "t3", "t4"), result.map { it.id })
    }

    @Test
    fun selectShareTargetThreads_handlesEmptyAndNonPositiveLimit() {
        assertEquals(emptyList<ThreadSummary>(), selectShareTargetThreads(emptyList()))
        assertEquals(emptyList<ThreadSummary>(), selectShareTargetThreads(listOf(thread("t1")), maxCount = 0))
    }
}