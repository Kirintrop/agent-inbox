package com.agentinbox.app.ui

import com.agentinbox.app.data.ThreadSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilterTest {

    private fun thread(
        id: String,
        title: String,
        archived: Boolean = false,
        starred: Boolean = false,
        unread: Boolean = false,
        pinned: Boolean = false,
        status: String = "idle"
    ) = ThreadSummary(
        id = id,
        agent = "agy",
        externalId = id,
        title = title,
        snippet = title,
        status = status,
        workspace = "/tmp",
        updatedAt = "2026-12-10T00:00:00Z",
        unread = unread,
        starred = starred,
        archived = archived,
        pinned = pinned
    )

    @Test
    fun allFilterExcludesArchivedWhenNotSearching() {
        val t1 = thread("1", "Active thread", archived = false)
        val t2 = thread("2", "Archived wireless thread", archived = true)
        val state = InboxUiState(
            threads = listOf(t1, t2),
            searchQuery = "",
            filter = InboxFilter.ALL
        )
        assertEquals(listOf("1"), state.filteredThreads().map { it.id })
    }

    @Test
    fun allFilterIncludesArchivedWhenSearching() {
        val t1 = thread("1", "Active wireless thread", archived = false)
        val t2 = thread("2", "Archived wireless thread", archived = true)
        val state = InboxUiState(
            threads = listOf(t1, t2),
            searchResults = listOf(t1, t2),
            searchQuery = "wireless",
            filter = InboxFilter.ALL
        )
        assertEquals(listOf("1", "2"), state.filteredThreads().map { it.id })
    }

    @Test
    fun pinnedFilterWorksCorrectly() {
        val t1 = thread("1", "Pinned thread", pinned = true)
        val t2 = thread("2", "Unpinned thread", pinned = false)
        val state = InboxUiState(
            threads = listOf(t1, t2),
            searchQuery = "",
            filter = InboxFilter.PINNED
        )
        assertEquals(listOf("1"), state.filteredThreads().map { it.id })
    }

    @Test
    fun runningFilterWorksCorrectly() {
        val t1 = thread("1", "Running thread", status = "running")
        val t2 = thread("2", "Idle thread", status = "idle")
        val state = InboxUiState(
            threads = listOf(t1, t2),
            searchQuery = "",
            filter = InboxFilter.RUNNING
        )
        assertEquals(listOf("1"), state.filteredThreads().map { it.id })
    }

    @Test
    fun archivedAndStarredFiltersStillApplyWhenSearching() {
        val t1 = thread("1", "Active starred", archived = false, starred = true)
        val t2 = thread("2", "Archived starred", archived = true, starred = true)
        val stateArchived = InboxUiState(
            threads = listOf(t1, t2),
            searchResults = listOf(t1, t2),
            searchQuery = "starred",
            filter = InboxFilter.ARCHIVED
        )
        assertEquals(listOf("2"), stateArchived.filteredThreads().map { it.id })

        val stateStarred = stateArchived.copy(filter = InboxFilter.STARRED)
        assertEquals(listOf("1"), stateStarred.filteredThreads().map { it.id })
    }
}