package com.agentinbox.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadNoteModelTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Test
    fun deserializesThreadSummaryAndDetailWithNote() {
        val summaryPayload = """
            {
              "id": "agy:note-1",
              "agent": "antigravity",
              "external_id": "note-1",
              "title": "Demo",
              "snippet": "hello",
              "status": "idle",
              "workspace": "/tmp",
              "updated_at": "2026-12-11T00:00:00Z",
              "unread": false,
              "starred": false,
              "archived": false,
              "note": "Check PR #42 before merge"
            }
        """.trimIndent()
        val summary = json.decodeFromString(ThreadSummary.serializer(), summaryPayload)
        assertEquals("Check PR #42 before merge", summary.note)

        val detailPayload = """
            {
              "id": "agy:note-1",
              "agent": "antigravity",
              "external_id": "note-1",
              "title": "Demo",
              "snippet": "hello",
              "status": "idle",
              "workspace": "/tmp",
              "updated_at": "2026-12-11T00:00:00Z",
              "unread": false,
              "starred": false,
              "archived": false,
              "note": "Follow up tomorrow",
              "messages": []
            }
        """.trimIndent()
        val detail = json.decodeFromString(ThreadDetail.serializer(), detailPayload)
        assertEquals("Follow up tomorrow", detail.note)
    }

    @Test
    fun deserializesMissingNoteAsNull() {
        val summaryPayload = """
            {
              "id": "agy:note-2",
              "agent": "antigravity",
              "external_id": "note-2",
              "title": "No note",
              "snippet": "",
              "status": "idle",
              "workspace": "/tmp",
              "updated_at": "2026-12-11T00:00:00Z",
              "unread": false,
              "starred": false,
              "archived": false
            }
        """.trimIndent()
        val summary = json.decodeFromString(ThreadSummary.serializer(), summaryPayload)
        assertNull(summary.note)
    }

    @Test
    fun serializesThreadStatePatchForSaveAndClearNote() {
        val saveJson = json.encodeToString(
            ThreadStatePatch.serializer(),
            ThreadStatePatch(note = "Remember to rebase")
        )
        assertEquals("{\"note\":\"Remember to rebase\"}", saveJson)
        assertFalse(saveJson.contains("pinned"))

        val clearJson = json.encodeToString(
            ThreadStatePatch.serializer(),
            ThreadStatePatch(note = "")
        )
        assertEquals("{\"note\":\"\"}", clearJson)
    }
}