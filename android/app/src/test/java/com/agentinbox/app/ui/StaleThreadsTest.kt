package com.agentinbox.app.ui

import com.agentinbox.app.data.StaleThreadsResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleThreadsTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun formatStaleSummaryCount_handlesNullZeroNegativeAndPositive() {
        assertEquals("--", formatStaleSummaryCount(null))
        assertEquals("0", formatStaleSummaryCount(0))
        assertEquals("0", formatStaleSummaryCount(-5))
        assertEquals("12", formatStaleSummaryCount(12))
    }

    @Test
    fun staleThreadsResponse_deserializesPayload() {
        val raw = """{"days":30,"exclude_pinned":true,"exclude_starred":true,"total":3,"items":[]}"""
        val parsed = json.decodeFromString(StaleThreadsResponse.serializer(), raw)
        assertEquals(30, parsed.days)
        assertTrue(parsed.excludePinned)
        assertTrue(parsed.excludeStarred)
        assertEquals(3, parsed.total)
        assertEquals(0, parsed.items.size)
    }
}