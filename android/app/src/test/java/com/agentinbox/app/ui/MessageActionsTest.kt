package com.agentinbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageActionsTest {

    private val fence = "`".repeat(3)
    private val d = "$"

    @Test
    fun extractCodeBlocksReturnsEmptyWhenNoCodeBlocks() {
        val result = extractCodeBlocks("No code blocks here")
        assertEquals(0, result.size)
    }

    @Test
    fun extractCodeBlocksExtractsMultipleAndIgnoresBlank() {
        val content = listOf(
            "Some text",
            "$fence" + "bash",
            "echo hello",
            fence,
            "More text",
            "$fence" + "python",
            "print('hello')",
            fence,
            fence,
            "   ",
            fence
        ).joinToString("\n")
        val result = extractCodeBlocks(content)
        assertEquals(2, result.size)
        assertEquals("echo hello", result[0])
        assertEquals("print('hello')", result[1])
    }

    @Test
    fun formatCodeBlocksForCopyJoinsWithBlankLineOrReturnsNull() {
        assertNull(formatCodeBlocksForCopy("Plain text only"))
        val content = listOf(
            "$fence" + "bash",
            "echo hello",
            fence,
            "$fence" + "python",
            "print('hello')",
            fence
        ).joinToString("\n")
        assertEquals("echo hello\n\nprint('hello')", formatCodeBlocksForCopy(content))
    }

    @Test
    fun stripMarkdownForPlainTextHandlesFormattingAndDollarSigns() {
        val content = listOf(
            "### Title",
            "",
            "**bold**",
            "`inline`",
            "[Docs](https://example.com)",
            "> quote",
            "",
            "$fence" + "bash",
            "echo $d" + "HOME $d" + "1",
            fence
        ).joinToString("\n")
        val result = stripMarkdownForPlainText(content)
        assertTrue(result.contains("Title"))
        assertTrue(result.contains("bold"))
        assertTrue(result.contains("inline"))
        assertTrue(result.contains("Docs (https://example.com)"))
        assertTrue(result.contains("quote"))
        assertTrue(result.contains("echo $d" + "HOME $d" + "1"))
    }
}