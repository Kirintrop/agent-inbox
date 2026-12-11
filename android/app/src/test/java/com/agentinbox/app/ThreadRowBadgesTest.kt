package com.agentinbox.app

import com.agentinbox.app.ui.visibleRowLabels
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadRowBadgesTest {

    @Test
    fun visibleRowLabelsCleansDedupsAndCapsOverflow() {
        assertEquals(emptyList<String>() to 0, visibleRowLabels(listOf("", "   ")))
        assertEquals(listOf("bug", "ops") to 0, visibleRowLabels(listOf(" bug ", "ops", "bug")))
        assertEquals(
            listOf("a", "b", "c") to 2,
            visibleRowLabels(listOf("a", "b", "c", "d", "e"), maxVisible = 3)
        )
    }
}