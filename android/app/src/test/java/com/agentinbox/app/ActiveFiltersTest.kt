package com.agentinbox.app

import com.agentinbox.app.ui.InboxFilter
import com.agentinbox.app.ui.countActiveFilters
import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveFiltersTest {

    @Test
    fun countActiveFiltersCountsOnlyNonDefaultDimensions() {
        assertEquals(0, countActiveFilters(InboxFilter.ALL, "   ", null, null, null))
        assertEquals(1, countActiveFilters(InboxFilter.UNREAD, "", null, null, null))
        assertEquals(2, countActiveFilters(InboxFilter.ALL, "bug", "urgent", null, null))
        assertEquals(
            5,
            countActiveFilters(
                filter = InboxFilter.SNOOZED,
                searchQuery = "deploy",
                selectedLabel = "ops",
                selectedWorkspace = "/home/kirin/workspace/agent-inbox",
                selectedAgent = "agy"
            )
        )
    }
}