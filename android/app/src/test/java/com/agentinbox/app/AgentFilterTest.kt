package com.agentinbox.app

import com.agentinbox.app.data.AgentStat
import com.agentinbox.app.data.ThreadSummary
import com.agentinbox.app.data.agentDisplayName
import com.agentinbox.app.data.computeAgentStats
import com.agentinbox.app.data.formatAgentChipText
import com.agentinbox.app.data.normalizeAgentKey
import com.agentinbox.app.data.normalizeAgentName
import com.agentinbox.app.ui.InboxFilter
import com.agentinbox.app.ui.InboxUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentFilterTest {

    private fun thread(
        id: String,
        agent: String,
        workspace: String = "/home/kirin/workspace/agent-inbox",
        archived: Boolean = false
    ) = ThreadSummary(
        id = id,
        agent = agent,
        externalId = id,
        title = "Title $id",
        snippet = "",
        status = "idle",
        workspace = workspace,
        updatedAt = "2026-12-11T00:00:00Z",
        unread = false,
        starred = false,
        archived = archived
    )

    @Test
    fun normalizeAndDisplayNameMapKnownAndUnknownAgents() {
        assertEquals("agy", normalizeAgentKey("  AGY "))
        assertEquals("Antigravity", agentDisplayName("agy"))
        assertEquals("Antigravity", agentDisplayName("Antigravity"))
        assertEquals("Hermes", agentDisplayName("hermes"))
        assertEquals("OpenCode", agentDisplayName("opencode"))
        assertEquals("Claude", agentDisplayName("claude"))
        assertEquals("", agentDisplayName("   "))
    }

    @Test
    fun normalizeAgentNameKeepsSelectableHarnessesOnly() {
        assertEquals("agy", normalizeAgentName("agy"))
        assertEquals("hermes", normalizeAgentName(" Hermes "))
        assertEquals("opencode", normalizeAgentName("opencode"))
        assertEquals("agy", normalizeAgentName("codex"))
        assertEquals("agy", normalizeAgentName(null))
    }

    @Test
    fun computeAgentStatsAggregatesSortsAndRespectsArchived() {
        val threads = listOf(
            thread("1", "hermes"),
            thread("2", "agy"),
            thread("3", "AGY"),
            thread("4", "codex", archived = true),
            thread("5", "  ")
        )
        val activeStats = computeAgentStats(threads, includeArchived = false)
        assertEquals(2, activeStats.size)
        assertEquals("agy", activeStats[0].agent)
        assertEquals("Antigravity", activeStats[0].displayName)
        assertEquals(2, activeStats[0].count)
        assertEquals("hermes", activeStats[1].agent)
        assertEquals("Hermes", activeStats[1].displayName)
        assertEquals(1, activeStats[1].count)

        val allStats = computeAgentStats(threads, includeArchived = true)
        assertEquals(3, allStats.size)
    }

    @Test
    fun formatAgentChipTextIncludesCount() {
        assertEquals("Antigravity (4)", formatAgentChipText(AgentStat("agy", "Antigravity", 4)))
        assertEquals("Hermes (2)", formatAgentChipText(AgentStat("hermes", "Hermes", 2)))
    }

    @Test
    fun inboxUiStateFilteredThreadsAppliesSelectedAgent() {
        val threads = listOf(
            thread("1", "agy", workspace = "/w/a"),
            thread("2", "hermes", workspace = "/w/a"),
            thread("3", "hermes", workspace = "/w/b")
        )
        val hermesOnly = InboxUiState(
            threads = threads,
            filter = InboxFilter.ALL,
            selectedAgent = "hermes"
        ).filteredThreads()
        assertEquals(listOf("2", "3"), hermesOnly.map { it.id })

        val hermesInWorkspaceA = InboxUiState(
            threads = threads,
            filter = InboxFilter.ALL,
            selectedAgent = "hermes",
            selectedWorkspace = "/w/a"
        ).filteredThreads()
        assertEquals(listOf("2"), hermesInWorkspaceA.map { it.id })
    }
}