package com.agentinbox.app.ui

import com.agentinbox.app.data.DeviceListResponse
import com.agentinbox.app.data.DeviceRevokeResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairedDevicesTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun deviceListResponseDeserializesBridgePayload() {
        val raw = """
            {
              "total": 2,
              "items": [
                {
                  "device_id": "dev-1",
                  "device_name": "Pixel 9",
                  "sub": "mobile",
                  "created_at": "2026-12-11T10:00:00+00:00",
                  "expires_at": "2027-12-11T10:00:00+00:00",
                  "last_seen_at": "2026-12-11T11:05:18+00:00",
                  "revoked": false,
                  "revoked_at": null,
                  "is_current": true
                },
                {
                  "device_id": "dev-2",
                  "device_name": "Old Tablet",
                  "sub": "mobile",
                  "created_at": "2026-12-01T08:00:00+00:00",
                  "expires_at": "2027-12-01T08:00:00+00:00",
                  "last_seen_at": null,
                  "revoked": true,
                  "revoked_at": "2026-12-10T09:00:00+00:00",
                  "is_current": false
                }
              ]
            }
        """.trimIndent()

        val parsed = json.decodeFromString(DeviceListResponse.serializer(), raw)
        assertEquals(2, parsed.total)
        assertEquals(2, parsed.items.size)
        assertTrue(parsed.items[0].isCurrent)
        assertFalse(parsed.items[0].revoked)
        assertEquals(1, activeDevicesCount(parsed.items))
    }

    @Test
    fun deviceRevokeResponseDeserializesBridgePayload() {
        val raw = """
            {
              "device_id": "dev-2",
              "device_name": "Old Tablet",
              "revoked": true,
              "revoked_at": "2026-12-11T12:00:00+00:00"
            }
        """.trimIndent()

        val parsed = json.decodeFromString(DeviceRevokeResponse.serializer(), raw)
        assertEquals("dev-2", parsed.deviceId)
        assertEquals("Old Tablet", parsed.deviceName)
        assertTrue(parsed.revoked)
    }

    @Test
    fun formatDeviceTimestampShortHandlesValidAndEmptyValues() {
        assertEquals("2026-12-11 11:05", formatDeviceTimestampShort("2026-12-11T11:05:18+00:00"))
        assertEquals("--", formatDeviceTimestampShort(null))
        assertEquals("--", formatDeviceTimestampShort("   "))
    }
}