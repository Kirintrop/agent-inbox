package com.agentinbox.app

import com.agentinbox.app.data.ThreadSummary
import com.agentinbox.app.data.WorkspaceStat
import com.agentinbox.app.data.computeWorkspaceStats
import com.agentinbox.app.data.formatWorkspaceChipText
import com.agentinbox.app.data.normalizeWorkspacePath
import com.agentinbox.app.data.workspaceDisplayName
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceFilterTest {

    private fun thread(id: String, workspace: String, archived: Boolean = false) = ThreadSummary(
        id = id,
        agent = "agy",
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
    fun normalizeAndDisplayNameHandleTrailingSlashes() {
        assertEquals("/home/kirin/workspace/agent-inbox", normalizeWorkspacePath("  /home/kirin/workspace/agent-inbox/  "))
        assertEquals("/", normalizeWorkspacePath("/"))
        assertEquals("agent-inbox", workspaceDisplayName("/home/kirin/workspace/agent-inbox/"))
        assertEquals("local", workspaceDisplayName("local"))
    }

    @Test
    fun computeWorkspaceStatsAggregatesSortsAndRespectsArchived() {
        val threads = listOf(
            thread("1", "/home/kirin/workspace/radio"),
            thread("2", "/home/kirin/workspace/agent-inbox/"),
            thread("3", "/home/kirin/workspace/agent-inbox"),
            thread("4", "/home/kirin/workspace/old", archived = true),
            thread("5", "   ")
        )
        val activeStats = computeWorkspaceStats(threads, includeArchived = false)
        assertEquals(2, activeStats.size)
        assertEquals("agent-inbox", activeStats[0].displayName)
        assertEquals(2, activeStats[0].count)
        assertEquals("radio", activeStats[1].displayName)
        assertEquals(1, activeStats[1].count)

        val allStats = computeWorkspaceStats(threads, includeArchived = true)
        assertEquals(3, allStats.size)
    }

    @Test
    fun formatWorkspaceChipTextIncludesCount() {
        assertEquals("agent-inbox (5)", formatWorkspaceChipText(WorkspaceStat("/home/kirin/workspace/agent-inbox", "agent-inbox", 5)))
    }
}