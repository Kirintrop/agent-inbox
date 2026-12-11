package com.agentinbox.app

import com.agentinbox.app.data.ThreadStatsResponse
import com.agentinbox.app.ui.SnoozePreset
import com.agentinbox.app.ui.computeSnoozeUntilIso
import com.agentinbox.app.ui.formatSnoozeUntilShort
import com.agentinbox.app.ui.isThreadSnoozed
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class ThreadSnoozeTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun isThreadSnoozedDetectsFutureVsPastAndInvalid() {
        val now = Instant.parse("2026-12-11T05:00:00Z")
        assertTrue(isThreadSnoozed("2026-12-11T06:00:00Z", now))
        assertFalse(isThreadSnoozed("2026-12-11T04:00:00Z", now))
        assertFalse(isThreadSnoozed("", now))
        assertFalse(isThreadSnoozed("not-a-timestamp", now))
    }

    @Test
    fun computeSnoozeUntilIsoProducesExpectedFutureInstants() {
        val now = Instant.parse("2026-12-11T05:00:00Z")
        assertEquals("2026-12-11T06:00:00Z", computeSnoozeUntilIso(SnoozePreset.ONE_HOUR, now, ZoneOffset.UTC))
        assertEquals("2026-12-11T08:00:00Z", computeSnoozeUntilIso(SnoozePreset.THREE_HOURS, now, ZoneOffset.UTC))
        assertEquals("2026-12-12T09:00:00Z", computeSnoozeUntilIso(SnoozePreset.TOMORROW_MORNING, now, ZoneOffset.UTC))
        assertEquals("2026-12-18T09:00:00Z", computeSnoozeUntilIso(SnoozePreset.NEXT_WEEK, now, ZoneOffset.UTC))
    }

    @Test
    fun formatSnoozeUntilShortAndStatsDeserializationWork() {
        assertEquals("12/11 06:30", formatSnoozeUntilShort("2026-12-11T06:30:00Z", ZoneOffset.UTC))
        val raw = """{"total":10,"active":8,"archived":2,"unread":3,"pinned":1,"starred":1,"running":0,"snoozed":2,"by_agent":{"agy":10}}"""
        val decoded = json.decodeFromString(ThreadStatsResponse.serializer(), raw)
        assertEquals(2, decoded.snoozed)
    }
}