package com.agentinbox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class SnoozePreset { ONE_HOUR, THREE_HOURS, TOMORROW_MORNING, NEXT_WEEK }

fun isThreadSnoozed(
    snoozeUntil: String?,
    now: Instant = Instant.now()
): Boolean {
    val cleaned = snoozeUntil?.trim().orEmpty()
    if (cleaned.isEmpty()) return false
    val target = runCatching { OffsetDateTime.parse(cleaned).toInstant() }
        .getOrElse { runCatching { Instant.parse(cleaned) }.getOrNull() }
        ?: return false
    return target.isAfter(now)
}

fun computeSnoozeUntilIso(
    preset: SnoozePreset,
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val target: Instant = when (preset) {
        SnoozePreset.ONE_HOUR -> now.plusSeconds(3600)
        SnoozePreset.THREE_HOURS -> now.plusSeconds(3600 * 3)
        SnoozePreset.TOMORROW_MORNING -> now.atZone(zoneId)
            .plusDays(1)
            .withHour(9)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
            .toInstant()
        SnoozePreset.NEXT_WEEK -> now.atZone(zoneId)
            .plusDays(7)
            .withHour(9)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
            .toInstant()
    }
    return target.toString()
}

fun formatSnoozeUntilShort(
    snoozeUntil: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val cleaned = snoozeUntil?.trim().orEmpty()
    if (cleaned.isEmpty()) return ""
    val instant = runCatching { OffsetDateTime.parse(cleaned).toInstant() }
        .getOrElse { runCatching { Instant.parse(cleaned) }.getOrNull() }
        ?: return cleaned
    val formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(zoneId)
    return formatter.format(instant)
}

@Composable
fun ThreadSnoozeBanner(
    snoozeUntil: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Snooze,
                contentDescription = stringResource(R.string.thread_snooze),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.thread_snooze_banner, formatSnoozeUntilShort(snoozeUntil)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
fun ThreadSnoozeDialog(
    currentSnoozeUntil: String?,
    onDismiss: () -> Unit,
    onSelectSnoozeUntil: (String) -> Unit,
    onClearSnooze: () -> Unit
) {
    val isCurrentlySnoozed = isThreadSnoozed(currentSnoozeUntil)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.thread_snooze_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSelectSnoozeUntil(computeSnoozeUntilIso(SnoozePreset.ONE_HOUR)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.snooze_1h))
                }
                OutlinedButton(
                    onClick = { onSelectSnoozeUntil(computeSnoozeUntilIso(SnoozePreset.THREE_HOURS)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.snooze_3h))
                }
                OutlinedButton(
                    onClick = { onSelectSnoozeUntil(computeSnoozeUntilIso(SnoozePreset.TOMORROW_MORNING)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.snooze_tomorrow))
                }
                OutlinedButton(
                    onClick = { onSelectSnoozeUntil(computeSnoozeUntilIso(SnoozePreset.NEXT_WEEK)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.snooze_next_week))
                }
            }
        },
        confirmButton = {
            if (isCurrentlySnoozed) {
                TextButton(onClick = onClearSnooze) {
                    Text(stringResource(R.string.snooze_clear))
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