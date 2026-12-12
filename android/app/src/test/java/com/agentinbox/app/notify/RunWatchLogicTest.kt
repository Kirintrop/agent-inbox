package com.agentinbox.app.notify

import com.agentinbox.app.data.ThreadRunStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RunWatchLogicTest {

    private fun run(
        id: String,
        finishedAt: String? = null,
        running: Boolean = false,
        exitCode: Int? = 0
    ) = ThreadRunStatus(
        threadId = id,
        agent = "hermes",
        running = running,
        finishedAt = finishedAt,
        exitCode = exitCode
    )

    @Test
    fun candidatesAreThreadsThatDisappearedFromActiveRuns() {
        val previous = setOf("a", "b", "c")
        val current = setOf("b", "d")
        assertEquals(setOf("a", "c"), finishedRunCandidates(previous, current))
    }

    @Test
    fun firstObservationHasNoCandidates() {
        assertTrue(finishedRunCandidates(emptySet(), setOf("a", "b")).isEmpty())
        assertTrue(finishedRunCandidates(setOf("a"), setOf("a")).isEmpty())
    }

    @Test
    fun runsToNotifySkipsRunsWithoutFinishedAt() {
        val finished = listOf(
            run("a", finishedAt = null),
            run("b", finishedAt = "2026-12-13T01:00:00+00:00")
        )
        val picked = runsToNotify(finished, watermarkMillis = 0L)
        assertEquals(listOf("b"), picked.map { it.threadId })
    }

    @Test
    fun runsToNotifySkipsRunsAtOrBeforeWatermark() {
        val finished = listOf(
            run("old", finishedAt = "2026-12-13T00:00:00+00:00"),
            run("equal", finishedAt = "2026-12-13T01:00:00+00:00"),
            run("new", finishedAt = "2026-12-13T02:00:00+00:00")
        )
        val watermark = 1_797_123_600_000L // 2026-12-13T01:00:00Z
        val picked = runsToNotify(finished, watermark).map { it.threadId }
        assertEquals(listOf("new"), picked)
    }

    @Test
    fun runsToNotifySortsNewestFirst() {
        val finished = listOf(
            run("early", finishedAt = "2026-12-13T01:00:00+00:00"),
            run("late", finishedAt = "2026-12-13T03:00:00+00:00"),
            run("middle", finishedAt = "2026-12-13T02:00:00+00:00")
        )
        val picked = runsToNotify(finished, watermarkMillis = 0L).map { it.threadId }
        assertEquals(listOf("late", "middle", "early"), picked)
    }

    @Test
    fun advanceWatermarkMovesForwardOnly() {
        val finished = listOf(
            run("a", finishedAt = "2026-12-13T01:00:00+00:00"),
            run("b", finishedAt = "2026-12-13T05:00:00+00:00"),
            run("c", finishedAt = null)
        )
        val advanced = advanceWatermark(finished, watermarkMillis = 0L)
        assertEquals(1_797_138_000_000L, advanced) // 2026-12-13T05:00:00Z

        val untouched = advanceWatermark(emptyList(), watermarkMillis = 42L)
        assertEquals(42L, untouched)
    }

    @Test
    fun notificationIdIsStablePerThread() {
        assertEquals(notificationIdFor("hermes:abc"), notificationIdFor("hermes:abc"))
        assertEquals(
            "hermes:abc".hashCode(),
            notificationIdFor("hermes:abc")
        )
    }
}
