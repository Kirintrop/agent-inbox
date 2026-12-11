package com.agentinbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryTest {

    @Test
    fun addSearchHistoryEntry_ignoresBlankAndSingleChar() {
        val initial = listOf("kotlin")
        assertEquals(initial, addSearchHistoryEntry(initial, ""))
        assertEquals(initial, addSearchHistoryEntry(initial, "   "))
        assertEquals(initial, addSearchHistoryEntry(initial, "a"))
    }

    @Test
    fun addSearchHistoryEntry_deduplicatesCaseInsensitiveAndMovesToFront() {
        val initial = listOf("docker", "Bridge", "pytest")
        val updated = addSearchHistoryEntry(initial, "  bridge ")
        assertEquals(listOf("bridge", "docker", "pytest"), updated)
    }

    @Test
    fun addSearchHistoryEntry_enforcesMaxItems() {
        val initial = (1..10).map { "term$it" }
        val updated = addSearchHistoryEntry(initial, "newest", maxItems = 10)
        assertEquals(10, updated.size)
        assertEquals("newest", updated.first())
        assertEquals("term9", updated.last())
    }

    @Test
    fun removeSearchHistoryEntry_removesMatchingCaseInsensitive() {
        val initial = listOf("Android", "Bridge", "Compose")
        val updated = removeSearchHistoryEntry(initial, "bridge")
        assertEquals(listOf("Android", "Compose"), updated)
    }
}