package com.agentinbox.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadStorageModelTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun uploadListResponse_deserializesBridgePayload() {
        val payload = "{\"items\":[{\"filename\":\"20261211_img.png\",\"path\":\"/tmp/20261211_img.png\",\"size\":2048,\"updated_at\":\"2026-12-11T09:00:00Z\"}],\"total_count\":1,\"total_bytes\":2048}"
        val parsed = json.decodeFromString(UploadListResponse.serializer(), payload)
        assertEquals(1, parsed.totalCount)
        assertEquals(2048L, parsed.totalBytes)
        assertEquals(1, parsed.items.size)
        assertEquals("20261211_img.png", parsed.items[0].filename)
        assertEquals(2048L, parsed.items[0].size)
        assertEquals("2026-12-11T09:00:00Z", parsed.items[0].updatedAt)
    }

    @Test
    fun uploadDeleteResponse_deserializesBridgePayload() {
        val payload = "{\"filename\":\"old.png\",\"deleted\":true,\"freed_bytes\":4096}"
        val parsed = json.decodeFromString(UploadDeleteResponse.serializer(), payload)
        assertEquals("old.png", parsed.filename)
        assertTrue(parsed.deleted)
        assertEquals(4096L, parsed.freedBytes)
    }

    @Test
    fun uploadCleanupResponse_deserializesBridgePayload() {
        val payload = "{\"dry_run\":false,\"older_than_days\":30,\"deleted_files\":[\"a.png\",\"b.jpg\"],\"deleted_count\":2,\"freed_bytes\":8192}"
        val parsed = json.decodeFromString(UploadCleanupResponse.serializer(), payload)
        assertEquals(false, parsed.dryRun)
        assertEquals(30, parsed.olderThanDays)
        assertEquals(listOf("a.png", "b.jpg"), parsed.deletedFiles)
        assertEquals(2, parsed.deletedCount)
        assertEquals(8192L, parsed.freedBytes)
    }
}