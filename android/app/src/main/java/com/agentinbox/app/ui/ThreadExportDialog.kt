package com.agentinbox.app.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.ThreadExportResponse

@Composable
internal fun ThreadExportDialog(
    threadId: String,
    onDismiss: () -> Unit,
    onExportThread: (threadId: String, includeThinking: Boolean, includeTools: Boolean, onExported: (ThreadExportResponse) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var includeThinking by remember(threadId) { mutableStateOf(false) }
    var includeTools by remember(threadId) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_thread_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeThinking = !includeThinking }
                ) {
                    Checkbox(
                        checked = includeThinking,
                        onCheckedChange = { includeThinking = it }
                    )
                    Text(stringResource(R.string.export_include_thinking))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeTools = !includeTools }
                ) {
                    Checkbox(
                        checked = includeTools,
                        onCheckedChange = { includeTools = it }
                    )
                    Text(stringResource(R.string.export_include_tools))
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = {
                        onDismiss()
                        onExportThread(threadId, includeThinking, includeTools) { res ->
                            clipboard.setText(AnnotatedString(res.markdown))
                            Toast.makeText(
                                context,
                                context.getString(R.string.export_copied_toast, res.messageCount),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text(stringResource(R.string.export_copy_markdown))
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onExportThread(threadId, includeThinking, includeTools) { res ->
                            shareExportedThreadMarkdown(context, res.filename, res.markdown)
                        }
                    }
                ) {
                    Text(stringResource(R.string.export_share))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

internal fun shareExportedThreadMarkdown(
    context: Context,
    filename: String,
    markdown: String
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/markdown"
        putExtra(Intent.EXTRA_SUBJECT, filename)
        putExtra(Intent.EXTRA_TEXT, markdown)
    }
    val chooser = Intent.createChooser(intent, context.getString(R.string.export_thread))
    runCatching {
        context.startActivity(chooser)
    }
}