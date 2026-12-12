package com.agentinbox.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExecPolicyTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Test
    fun normalizeFallsBackToYolo() {
        assertEquals("yolo", normalizeExecPolicy(null))
        assertEquals("yolo", normalizeExecPolicy(""))
        assertEquals("yolo", normalizeExecPolicy("  "))
        assertEquals("yolo", normalizeExecPolicy("godmode"))
        assertEquals("yolo", normalizeExecPolicy("YOLO"))
    }

    @Test
    fun normalizeAcceptsKnownValues() {
        assertEquals("standard", normalizeExecPolicy("standard"))
        assertEquals("standard", normalizeExecPolicy(" Standard "))
        assertEquals("readonly", normalizeExecPolicy("READONLY"))
        assertEquals("yolo", normalizeExecPolicy("yolo"))
    }

    @Test
    fun selectorValuesAreTheThreePoliciesInOrder() {
        assertEquals(listOf("yolo", "standard", "readonly"), execPolicyValues)
    }

    @Test
    fun threadSummaryDefaultsToYoloAndReadsExecPolicy() {
        val base = """
            "id": "hermes:t1",
            "agent": "hermes",
            "external_id": "t1",
            "title": "Demo",
            "snippet": "hi",
            "status": "idle",
            "workspace": "/tmp",
            "updated_at": "2026-12-12T00:00:00Z",
            "unread": false,
            "starred": false,
            "archived": false
        """.trimIndent()

        val withoutPolicy = json.decodeFromString(
            ThreadSummary.serializer(),
            "{$base}"
        )
        assertEquals("yolo", withoutPolicy.execPolicy)

        val withPolicy = json.decodeFromString(
            ThreadSummary.serializer(),
            "{${base.trimEnd()},\"exec_policy\":\"readonly\"}"
        )
        assertEquals("readonly", withPolicy.execPolicy)
    }

    @Test
    fun threadStatePatchOmitsNullPolicyAndSendsSelectedOne() {
        val untouched = json.encodeToString(
            ThreadStatePatch.serializer(),
            ThreadStatePatch(pinned = true)
        )
        assertFalse(untouched.contains("exec_policy"))

        val changed = json.encodeToString(
            ThreadStatePatch.serializer(),
            ThreadStatePatch(execPolicy = "standard")
        )
        assertTrue(changed.contains("\"exec_policy\":\"standard\""))
    }

    @Test
    fun threadCreateRequestOnlySendsNonDefaultPolicy() {
        val yolo = json.encodeToString(
            ThreadCreateRequest.serializer(),
            ThreadCreateRequest(agent = "hermes", prompt = "hi")
        )
        assertFalse(yolo.contains("exec_policy"))

        val readonly = json.encodeToString(
            ThreadCreateRequest.serializer(),
            ThreadCreateRequest(agent = "hermes", prompt = "hi", execPolicy = "readonly")
        )
        assertTrue(readonly.contains("\"exec_policy\":\"readonly\""))
    }
}
