package com.agentinbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRepositoryTest {

    @Test
    fun initialThreadsContainActiveAndArchivedSamples() {
        val repo = DemoRepository()
        val threads = repo.listThreads()
        assertEquals(4, threads.size)
        assertTrue(threads.any { it.agent == "agy" && !it.archived })
        assertTrue(threads.any { it.agent == "hermes" && it.archived })
    }

    @Test
    fun sendReplyAppendsUserAndAssistantMessages() {
        val repo = DemoRepository()
        val before = repo.getThreadDetail("demo-1")
        assertNotNull(before)
        val updated = repo.sendReply("demo-1", "Run integration tests too")
        assertNotNull(updated)
        assertEquals(before!!.messages.size + 2, updated!!.messages.size)
        assertEquals("user", updated.messages[updated.messages.size - 2].role)
        assertEquals("assistant", updated.messages.last().role)
        assertFalse(updated.unread)
    }

    @Test
    fun patchStateUpdatesStarAndArchiveFlags() {
        val repo = DemoRepository()
        val patched = repo.patchState("demo-2", ThreadStatePatch(starred = true, archived = true, unread = false))
        assertNotNull(patched)
        assertTrue(patched!!.starred)
        assertTrue(patched.archived)
        assertFalse(patched.unread)
    }

    @Test
    fun createSessionPrependsNewThread() {
        val repo = DemoRepository()
        val created = repo.createSession("hermes", "Explain coroutine dispatchers", "~/workspace/app")
        assertEquals("hermes", created.agent)
        assertEquals(2, created.messages.size)
        assertEquals(created.id, repo.listThreads().first().id)
    }
}