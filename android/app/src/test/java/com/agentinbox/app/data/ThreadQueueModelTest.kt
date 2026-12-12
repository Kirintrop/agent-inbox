package com.agentinbox.app.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** B53: 実行中キューUI（bridge B52 の API 形と、送信/取り消しの分岐）。 */
class ThreadQueueModelTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val encodeJson = Json { encodeDefaults = false }

    @Test
    fun parsesQueueResponseFromBridge() {
        val payload = """
            {"thread_id":"hermes:t1","total":2,"running":true,
             "items":[
               {"id":"item-1","thread_id":"hermes:t1","message":"run tests","created_at":"2026-12-12T10:00:01+00:00","position":1},
               {"id":"item-2","thread_id":"hermes:t1","message":"then commit","created_at":"2026-12-12T10:00:02+00:00","position":2}
             ]}
        """.trimIndent()
        val queue = json.decodeFromString(ThreadQueueResponse.serializer(), payload)
        assertEquals("hermes:t1", queue.threadId)
        assertEquals(2, queue.total)
        assertTrue(queue.running)
        assertEquals(listOf("item-1", "item-2"), queue.items.map { it.id })
        assertEquals("run tests", queue.items.first().message)
        assertEquals(2, queue.items.last().position)
        assertEquals("2026-12-12T10:00:01+00:00", queue.items.first().createdAt)
    }

    @Test
    fun emptyQueuePayloadDefaultsToZeroItems() {
        val queue = json.decodeFromString(
            ThreadQueueResponse.serializer(),
            """{"thread_id":"agy:t1","items":[],"total":0,"running":false}"""
        )
        assertEquals(0, queue.total)
        assertTrue(queue.items.isEmpty())
        assertFalse(queue.running)
    }

    @Test
    fun parsesAddAndDeleteResponses() {
        val added = json.decodeFromString(
            ThreadQueueAddResponse.serializer(),
            """{"thread_id":"hermes:t1","item_id":"item-9","status":"queued","pid":null,"position":3,"total":3}"""
        )
        assertEquals("item-9", added.itemId)
        assertEquals("queued", added.status)
        assertNull(added.pid)
        assertEquals(3, added.position)
        assertEquals(3, added.total)

        val removed = json.decodeFromString(
            ThreadQueueDeleteResponse.serializer(),
            """{"thread_id":"hermes:t1","item_id":"item-9","removed":false,"status":"not_found","remaining":2}"""
        )
        assertFalse(removed.removed)
        assertEquals("not_found", removed.status)
        assertEquals(2, removed.remaining)
    }

    @Test
    fun addRequestSerializesMessageOnly() {
        val body = encodeJson.encodeToString(
            ThreadQueueAddRequest.serializer(),
            ThreadQueueAddRequest(message = "keep going")
        )
        assertEquals("""{"message":"keep going"}""", body)
    }

    @Test
    fun runningReplyGoesToQueueAndIdleReplySendsNow() {
        assertEquals(ReplyRoute.ENQUEUE, resolveReplyRoute(isRunActive = true))
        assertEquals(ReplyRoute.SEND_NOW, resolveReplyRoute(isRunActive = false))
    }

    @Test
    fun pollingContinuesWhileRunOrQueueRemains() {
        assertTrue(shouldKeepPolling(running = true, queuedCount = 0))
        assertTrue(shouldKeepPolling(running = false, queuedCount = 2))
        assertFalse(shouldKeepPolling(running = false, queuedCount = 0))
    }

    @Test
    fun queuePreviewCollapsesWhitespaceAndTruncates() {
        assertEquals("a b c", queuePreview("  a\n\n b\tc  "))
        assertEquals("abc", queuePreview("abc", limit = 5))
        assertEquals("abcde…", queuePreview("abcdefgh", limit = 5))
        assertEquals(61, queuePreview("x".repeat(200)).length)
    }
}
