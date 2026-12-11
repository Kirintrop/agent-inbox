package com.agentinbox.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.ThreadSummary

fun visibleRowLabels(
    labels: List<String>,
    maxVisible: Int = 3
): Pair<List<String>, Int> {
    val cleaned = labels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (cleaned.size <= maxVisible) return cleaned to 0
    return cleaned.take(maxVisible) to (cleaned.size - maxVisible)
}

@Composable
fun ThreadRowMetaBadges(
    thread: ThreadSummary,
    modifier: Modifier = Modifier
) {
    val activeSnooze = thread.snoozeUntil?.takeIf { isThreadSnoozed(it) }
    val hasNote = !thread.note.isNullOrBlank()
    val (shownLabels, extraLabels) = remember(thread.labels) { visibleRowLabels(thread.labels) }

    if (activeSnooze == null && !hasNote && shownLabels.isEmpty()) return

    Spacer(modifier = Modifier.height(4.dp))
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (activeSnooze != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Snooze,
                        contentDescription = stringResource(R.string.thread_snooze),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = formatSnoozeUntilShort(activeSnooze),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
        if (hasNote) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                contentDescription = stringResource(R.string.thread_note),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
        shownLabels.forEach { lbl ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "#$lbl",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        if (extraLabels > 0) {
            Text(
                text = "+$extraLabels",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}