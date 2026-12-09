package com.agentinbox.app.ui

import com.agentinbox.app.data.ThreadSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionNavigationTest {

    private fun thread(id: String): ThreadSummary = ThreadSummary(
        id = id,
        agent = "agy",
        externalId = id,
        title = "Title $id",
        snippet = "",
        status = "idle",
        workspace = "/home/test",
        updatedAt = "2026-12-09T00:00:00Z",
        unread = false,
        starred = false,
        archived = false
    )

    @Test
    fun emptyListReturnsNull() {
        assertNull(resolveAdjacentThreadId(emptyList(), "t1", -1))
        assertNull(resolveAdjacentThreadId(emptyList(), "t1", 1))
    }

    @Test
    fun movesToPreviousAndNextSessionInMiddle() {
        val list = listOf(thread("t1"), thread("t2"), thread("t3"))
        assertEquals("t1", resolveAdjacentThreadId(list, "t2", -1))
        assertEquals("t3", resolveAdjacentThreadId(list, "t2", 1))
    }

    @Test
    fun stopsAtBoundaries() {
        val list = listOf(thread("t1"), thread("t2"))
        assertNull(resolveAdjacentThreadId(list, "t1", -1))
        assertNull(resolveAdjacentThreadId(list, "t2", 1))
    }

    @Test
    fun fallsBackToFirstWhenCurrentNotInListOrNewSession() {
        val list = listOf(thread("t1"), thread("t2"))
        assertEquals("t1", resolveAdjacentThreadId(list, null, -1))
        assertEquals("t1", resolveAdjacentThreadId(list, NEW_SESSION_THREAD_ID, 1))
        assertEquals("t1", resolveAdjacentThreadId(list, "missing", -1))
    }
}