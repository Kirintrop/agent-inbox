package com.agentinbox.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareIntentHelperTest {

    @Test
    fun buildSharedDraftText_handlesSubjectAndTextCombinations() {
        assertEquals("", buildSharedDraftText(null, null))
        assertEquals("", buildSharedDraftText("  ", ""))
        assertEquals("Only text", buildSharedDraftText(null, "  Only text  "))
        assertEquals("Only subject", buildSharedDraftText("Only subject", null))
        assertEquals("Title\nhttps://example.com", buildSharedDraftText("Title", "https://example.com"))
        assertEquals("Title: details", buildSharedDraftText("Title", "Title: details"))
    }

    @Test
    fun mergeSharedDraft_appendsToExistingOrUsesShared() {
        assertEquals("Shared note", mergeSharedDraft("", "Shared note"))
        assertEquals("Existing\n\nShared note", mergeSharedDraft("Existing  ", "Shared note"))
        assertEquals("Existing", mergeSharedDraft("Existing", "   "))
    }

    @Test
    fun buildSharePreviewSummary_normalizesWhitespaceAndTruncates() {
        assertEquals("", buildSharePreviewSummary(null))
        assertEquals("", buildSharePreviewSummary("   \n\t  "))
        assertEquals("Hello world", buildSharePreviewSummary("  Hello\n   world  ", maxLength = 50))
        assertEquals("abcdefghi…", buildSharePreviewSummary("abcdefghijklmno", maxLength = 10))
    }
}