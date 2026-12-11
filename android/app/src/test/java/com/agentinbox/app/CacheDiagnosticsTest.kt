package com.agentinbox.app

import com.agentinbox.app.data.BridgeHealthResponse
import com.agentinbox.app.ui.formatDiskFree
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheDiagnosticsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun formatDiskFreeHandlesValidAndMissingValues() {
        assertEquals("", formatDiskFree(null, null))
        assertEquals("", formatDiskFree(-1L, 1000L))
        val formatted = formatDiskFree(2L * 1024L * 1024L, 10L * 1024L * 1024L)
        assertTrue(formatted.contains("/"))
    }

    @Test
    fun deserializesExtendedHealthDiagnostics() {
        val raw = """{"status":"ok","version":"0.1.0","uptime_seconds":120,"total_threads":50,"state_db_size_bytes":122880,"active_devices":3,"disk_free_bytes":50000000000,"disk_total_bytes":100000000000}"""
        val decoded = json.decodeFromString(BridgeHealthResponse.serializer(), raw)
        assertEquals(122880L, decoded.stateDbSizeBytes)
        assertEquals(3, decoded.activeDevices)
        assertEquals(50000000000L, decoded.diskFreeBytes)
        assertEquals(100000000000L, decoded.diskTotalBytes)
    }
}