package com.agentinbox.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadStatsFormatTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun formatFilterChipLabel_omitsZeroAndNull() {
        assertEquals("Unread", formatFilterChipLabel("Unread", null))
        assertEquals("Unread", formatFilterChipLabel("Unread", 0))
        assertEquals("Unread", formatFilterChipLabel("Unread", -1))
    }

    @Test
    fun formatFilterChipLabel_appendsPositiveCount() {
        assertEquals("Unread (5)", formatFilterChipLabel("Unread", 5))
        assertEquals("ピン留め (2)", formatFilterChipLabel("ピン留め", 2))
    }

    @Test
    fun threadStatsResponse_deserializesBridgePayload() {
        val payload = """
            {"total":10,"active":7,"archived":3,"unread":2,"pinned":1,"starred":4,"running":1,"by_agent":{"agy":6,"hermes":4}}
        """.trimIndent()
        val parsed = json.decodeFromString(ThreadStatsResponse.serializer(), payload)
        assertEquals(10, parsed.total)
        assertEquals(7, parsed.active)
        assertEquals(3, parsed.archived)
        assertEquals(2, parsed.unread)
        assertEquals(1, parsed.pinned)
        assertEquals(4, parsed.starred)
        assertEquals(1, parsed.running)
        assertEquals(6, parsed.byAgent["agy"])
        assertEquals(4, parsed.byAgent["hermes"])
    }
}