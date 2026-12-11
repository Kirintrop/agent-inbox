package com.agentinbox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agentinbox.app.IncomingShare
import com.agentinbox.app.R
import com.agentinbox.app.buildSharePreviewSummary
import com.agentinbox.app.data.ThreadSummary

internal fun selectShareTargetThreads(
    threads: List<ThreadSummary>,
    maxCount: Int = 8
): List<ThreadSummary> {
    if (maxCount <= 0) return emptyList()
    return threads
        .filter { !it.archived && it.id.isNotBlank() && !it.id.startsWith("pending-new-") }
        .take(maxCount)
}

@Composable
fun ShareTargetDialog(
    share: IncomingShare,
    threads: List<ThreadSummary>,
    onSelectNewSession: () -> Unit,
    onSelectThread: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val targetThreads = selectShareTargetThreads(threads)
    val previewText = buildSharePreviewSummary(share.text, maxLength = 120)
    val imageCount = share.imageUris.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.share_target_title))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (previewText.isNotEmpty()) {
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (imageCount > 0) {
                            Text(
                                text = stringResource(R.string.share_target_images_count, imageCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Button(
                    onClick = onSelectNewSession,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = stringResource(R.string.share_target_new_session))
                }

                if (targetThreads.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.share_target_existing_threads),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        targetThreads.forEachIndexed { index, thread ->
                            if (index > 0) {
                                HorizontalDivider()
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectThread(thread.id) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = thread.title.ifBlank { thread.id },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = thread.agent,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (thread.snippet.isNotBlank()) {
                                        Text(
                                            text = thread.snippet,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.share_target_cancel))
            }
        }
    )
}