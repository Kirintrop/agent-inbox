package com.agentinbox.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.agentinbox.app.R
import java.util.regex.Matcher
import java.util.regex.Pattern

private val CODE_FENCE = Char(96).toString().repeat(3)
private val FENCED_CODE_BLOCK_PATTERN = Pattern.compile(CODE_FENCE + "([a-zA-Z0-9_+-]*)\\r?\\n([\\s\\S]*?)" + CODE_FENCE)


internal fun extractCodeBlocks(content: String): List<String> {
    val result = mutableListOf<String>()
    val matcher = FENCED_CODE_BLOCK_PATTERN.matcher(content)
    while (matcher.find()) {
        val code = matcher.group(2)?.trimEnd('\r', '\n').orEmpty()
        if (code.isNotBlank()) {
            result.add(code)
        }
    }
    return result
}

internal fun formatCodeBlocksForCopy(content: String): String? {
    val blocks = extractCodeBlocks(content)
    return if (blocks.isEmpty()) null else blocks.joinToString("\n\n")
}

internal fun stripMarkdownForPlainText(content: String): String {
    if (content.isBlank()) return ""
    val matcher = FENCED_CODE_BLOCK_PATTERN.matcher(content)
    val sb = StringBuffer()
    while (matcher.find()) {
        val inner = matcher.group(2)?.trimEnd('\r', '\n').orEmpty()
        matcher.appendReplacement(sb, Matcher.quoteReplacement(inner))
    }
    matcher.appendTail(sb)
    var text = sb.toString()
    // Markdown links [label](url) -> label (url)
    text = text.replace(Regex("\\[([^\\]]+)]\\((https?://[^)]+)\\)"), "$1 ($2)")
    // Inline code `code` -> code
    text = text.replace(Regex("`([^`]+)`"), "$1")
    // Bold/strikethrough **text**, __text__, ~~text~~
    text = text.replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
    text = text.replace(Regex("__([^_]+)__"), "$1")
    text = text.replace(Regex("~~([^~]+)~~"), "$1")
    // Headings at line start: ### Heading -> Heading
    text = text.replace(Regex("(?m)^#{1,6}\\s+"), "")
    // Blockquote prefix >
    text = text.replace(Regex("(?m)^>\\s?"), "")
    return text.trim()
}

internal fun shareMessageText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(intent, context.getString(R.string.share_message))
    runCatching {
        context.startActivity(chooser)
    }
}

@Composable
internal fun MessageActionMenuButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    tint: Color,
    iconButtonSize: Dp,
    iconSize: Dp,
    codeBlockCount: Int,
    onCopyMarkdown: () -> Unit,
    onCopyPlainText: () -> Unit,
    onShareText: () -> Unit,
    onCopyCodeBlocks: () -> Unit
) {
    Box {
        IconButton(
            onClick = { onExpandedChange(true) },
            modifier = Modifier.size(iconButtonSize)
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.message_actions),
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.copy_markdown)) },
                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                onClick = {
                    onExpandedChange(false)
                    onCopyMarkdown()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.copy_plain_text)) },
                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                onClick = {
                    onExpandedChange(false)
                    onCopyPlainText()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_message)) },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                onClick = {
                    onExpandedChange(false)
                    onShareText()
                }
            )
            if (codeBlockCount > 0) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_code_blocks, codeBlockCount)) },
                    leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                    onClick = {
                        onExpandedChange(false)
                        onCopyCodeBlocks()
                    }
                )
            }
        }
    }
}