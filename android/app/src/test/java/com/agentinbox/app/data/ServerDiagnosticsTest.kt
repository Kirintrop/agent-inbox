package com.agentinbox.app.data

import com.agentinbox.app.ui.formatByteSize
import com.agentinbox.app.ui.formatUptimeSeconds
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ServerDiagnosticsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun deserializesBridgeHealthResponseWithUnknownFields() {
        val payload = """
            {
              "status": "ok",
              "version": "0.1.0",
              "started_at": "2026-12-10T22:00:11.393125+00:00",
              "uptime_seconds": 3665,
              "agents": {"agy": 1168, "hermes": 1223},
              "detected_agents": {"agy": {"available": true}},
              "enabled_agents": ["agy", "hermes"],
              "total_threads": 2391,
              "search_index": {
                "indexed_conversations": 606,
                "indexed_documents": 12955,
                "db_size_bytes": 69951488
              }
            }
        """.trimIndent()
        val health = json.decodeFromString(BridgeHealthResponse.serializer(), payload)
        assertEquals("ok", health.status)
        assertEquals("0.1.0", health.version)
        assertEquals(3665L, health.uptimeSeconds)
        assertEquals(2391, health.totalThreads)
        assertEquals(1168, health.agents["agy"])
        assertEquals(1223, health.agents["hermes"])
        val idx = health.searchIndex
        assertNotNull(idx)
        assertEquals(606, idx?.indexedConversations)
        assertEquals(12955, idx?.indexedDocuments)
        assertEquals(69951488L, idx?.dbSizeBytes)
    }

    @Test
    fun deserializesSearchIndexRebuildResponse() {
        val payload = """
            {
              "status": "ok",
              "indexed": 12,
              "skipped": 594,
              "removed": 2,
              "indexed_conversations": 606,
              "indexed_documents": 12955,
              "db_size_bytes": 69951488
            }
        """.trimIndent()
        val res = json.decodeFromString(SearchIndexRebuildResponse.serializer(), payload)
        assertEquals("ok", res.status)
        assertEquals(12, res.indexed)
        assertEquals(594, res.skipped)
        assertEquals(2, res.removed)
        assertEquals(606, res.indexedConversations)
        assertEquals(12955, res.indexedDocuments)
        assertEquals(69951488L, res.dbSizeBytes)
    }

    @Test
    fun formatsUptimeSecondsAcrossRanges() {
        assertEquals("0s", formatUptimeSeconds(-10L))
        assertEquals("0s", formatUptimeSeconds(0L))
        assertEquals("24s", formatUptimeSeconds(24L))
        assertEquals("1m 5s", formatUptimeSeconds(65L))
        assertEquals("1h 1m", formatUptimeSeconds(3661L))
        assertEquals("1d 1h 1m", formatUptimeSeconds(90061L))
    }

    @Test
    fun formatsByteSizeAcrossUnits() {
        assertEquals("0 B", formatByteSize(-1L))
        assertEquals("0 B", formatByteSize(0L))
        assertEquals("512 B", formatByteSize(512L))
        assertEquals("1.0 KB", formatByteSize(1024L))
        assertEquals("1.0 MB", formatByteSize(1024L * 1024L))
        assertEquals("66.7 MB", formatByteSize(69951488L))
        assertEquals("1.0 GB", formatByteSize(1024L * 1024L * 1024L))
    }
}