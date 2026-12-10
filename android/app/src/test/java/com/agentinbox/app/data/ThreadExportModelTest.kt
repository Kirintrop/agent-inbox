package com.agentinbox.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadExportModelTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun deserializesThreadExportResponseFromBridgeJson() {
        val payload = """
            {
              "thread_id": "agy:abc-123",
              "filename": "agy_abc-123_demo.md",
              "markdown": "# Demo\n\n## User\n\nhello\n",
              "message_count": 1,
              "extra_ignored": true
            }
        """.trimIndent()
        val parsed = json.decodeFromString(ThreadExportResponse.serializer(), payload)
        assertEquals("agy:abc-123", parsed.threadId)
        assertEquals("agy_abc-123_demo.md", parsed.filename)
        assertEquals("# Demo\n\n## User\n\nhello\n", parsed.markdown)
        assertEquals(1, parsed.messageCount)
    }
}