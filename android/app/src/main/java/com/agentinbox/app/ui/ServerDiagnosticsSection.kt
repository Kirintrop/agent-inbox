package com.agentinbox.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.BridgeHealthResponse
import java.util.Locale

@Composable
fun ServerDiagnosticsCard(
    health: BridgeHealthResponse?,
    isLoading: Boolean,
    isRebuilding: Boolean,
    onRefresh: () -> Unit,
    onRebuildIndex: () -> Unit,
    onClearLocalCache: () -> Unit = {}
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                isLoading && health == null -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.diagnostics_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                health != null -> {
                    DiagnosticsMetricRow(
                        label = stringResource(R.string.diagnostics_bridge_version),
                        value = "v${health.version.ifBlank { "-" }}"
                    )
                    DiagnosticsMetricRow(
                        label = stringResource(R.string.diagnostics_uptime),
                        value = formatUptimeSeconds(health.uptimeSeconds)
                    )
                    val agentBreakdown = health.agents.entries
                        .sortedBy { it.key }
                        .joinToString(", ") { "${it.key}: ${it.value}" }
                    val threadsText = if (agentBreakdown.isNotEmpty()) {
                        "${health.totalThreads} ($agentBreakdown)"
                    } else {
                        "${health.totalThreads}"
                    }
                    DiagnosticsMetricRow(
                        label = stringResource(R.string.diagnostics_threads),
                        value = threadsText
                    )
                    val searchIdx = health.searchIndex
                    if (searchIdx != null) {
                        DiagnosticsMetricRow(
                            label = stringResource(R.string.diagnostics_search_index),
                            value = stringResource(
                                R.string.diagnostics_search_index_value,
                                searchIdx.indexedConversations,
                                searchIdx.indexedDocuments,
                                formatByteSize(searchIdx.dbSizeBytes)
                            )
                        )
                    }
                    val stateDbBytes = health.stateDbSizeBytes
                    if (stateDbBytes != null && stateDbBytes > 0L) {
                        DiagnosticsMetricRow(
                            label = stringResource(R.string.diagnostics_state_db),
                            value = formatByteSize(stateDbBytes)
                        )
                    }
                    val diskText = formatDiskFree(health.diskFreeBytes, health.diskTotalBytes)
                    if (diskText.isNotEmpty()) {
                        DiagnosticsMetricRow(
                            label = stringResource(R.string.diagnostics_disk_free),
                            value = diskText
                        )
                    }
                    val activeDevices = health.activeDevices
                    if (activeDevices != null) {
                        DiagnosticsMetricRow(
                            label = stringResource(R.string.diagnostics_active_devices),
                            value = "$activeDevices"
                        )
                    }
                }
                else -> {
                    Text(
                        text = stringResource(R.string.diagnostics_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isLoading && !isRebuilding,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.diagnostics_refresh))
                }
                OutlinedButton(
                    onClick = onRebuildIndex,
                    enabled = !isRebuilding,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isRebuilding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (isRebuilding) {
                                R.string.diagnostics_rebuilding
                            } else {
                                R.string.diagnostics_rebuild_index
                            }
                        )
                    )
                }
            }

            OutlinedButton(
                onClick = onClearLocalCache,
                enabled = !isLoading && !isRebuilding,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.diagnostics_clear_cache))
            }
        }
    }
}

fun formatDiskFree(freeBytes: Long?, totalBytes: Long?): String {
    if (freeBytes == null || freeBytes < 0L) return ""
    val freeText = formatByteSize(freeBytes)
    if (totalBytes == null || totalBytes <= 0L) return freeText
    return "$freeText / ${formatByteSize(totalBytes)}"
}

@Composable
private fun DiagnosticsMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun formatUptimeSeconds(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val days = safe / 86400L
    val hours = (safe % 86400L) / 3600L
    val minutes = (safe % 3600L) / 60L
    val secs = safe % 60L
    return when {
        days > 0L -> "${days}d ${hours}h ${minutes}m"
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${secs}s"
        else -> "${secs}s"
    }
}

internal fun formatByteSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe B"
        safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
        safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.1f GB", safe / (1024.0 * 1024.0 * 1024.0))
    }
}