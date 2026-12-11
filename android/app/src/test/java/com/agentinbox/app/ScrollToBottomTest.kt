package com.agentinbox.app

import com.agentinbox.app.ui.computeNewMessagesWhileScrolledUp
import com.agentinbox.app.ui.formatScrollToBottomBadge
import com.agentinbox.app.ui.isNearBottom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollToBottomTest {

    @Test
    fun isNearBottomDetectsScrolledUpVsBottom() {
        assertTrue(isNearBottom(lastVisibleIndex = null, totalItems = 0))
        assertTrue(isNearBottom(lastVisibleIndex = 9, totalItems = 10))
        assertTrue(isNearBottom(lastVisibleIndex = 7, totalItems = 10, threshold = 2))
        assertFalse(isNearBottom(lastVisibleIndex = 6, totalItems = 10, threshold = 2))
    }

    @Test
    fun computeNewMessagesWhileScrolledUpAccumulatesAndClearsAtBottom() {
        assertEquals(2, computeNewMessagesWhileScrolledUp(previousCount = 10, currentCount = 12, isAtBottom = false, currentPendingNew = 0))
        assertEquals(5, computeNewMessagesWhileScrolledUp(previousCount = 12, currentCount = 15, isAtBottom = false, currentPendingNew = 2))
        assertEquals(0, computeNewMessagesWhileScrolledUp(previousCount = 12, currentCount = 15, isAtBottom = true, currentPendingNew = 5))
    }

    @Test
    fun formatScrollToBottomBadgeCapsAt99() {
        assertEquals("", formatScrollToBottomBadge(0))
        assertEquals("+3", formatScrollToBottomBadge(3))
        assertEquals("+99", formatScrollToBottomBadge(99))
        assertEquals("+99", formatScrollToBottomBadge(150))
    }
}