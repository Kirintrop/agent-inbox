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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.DeviceInfo

fun formatDeviceTimestampShort(iso: String?): String {
    if (iso.isNullOrBlank()) return "--"
    val normalized = iso.trim().replace("T", " ")
    return if (normalized.length >= 16) normalized.substring(0, 16) else normalized
}

fun activeDevicesCount(devices: List<DeviceInfo>): Int {
    return devices.count { !it.revoked }
}

@Composable
fun PairedDevicesCard(
    devices: List<DeviceInfo>,
    isLoading: Boolean,
    revokingDeviceId: String?,
    onRefresh: () -> Unit,
    onRevokeDevice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingRevokeDevice by remember { mutableStateOf<DeviceInfo?>(null) }

    pendingRevokeDevice?.let { device ->
        val bodyText = if (device.isCurrent) {
            stringResource(R.string.devices_revoke_confirm_current, device.deviceName)
        } else {
            stringResource(R.string.devices_revoke_confirm_other, device.deviceName)
        }
        AlertDialog(
            onDismissRequest = { pendingRevokeDevice = null },
            title = { Text(stringResource(R.string.devices_revoke_confirm_title)) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = device.deviceId
                        pendingRevokeDevice = null
                        onRevokeDevice(targetId)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.devices_revoke_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevokeDevice = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.devices_active_count, activeDevicesCount(devices)),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isLoading && revokingDeviceId == null
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.diagnostics_refresh))
                }
            }

            if (!isLoading && devices.isEmpty()) {
                Text(
                    text = stringResource(R.string.devices_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                devices.forEachIndexed { index, device ->
                    if (index > 0) {
                        HorizontalDivider()
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Smartphone,
                            contentDescription = null,
                            tint = if (device.isCurrent) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = device.deviceName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (device.isCurrent) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = stringResource(R.string.devices_current_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(
                                    R.string.devices_last_seen,
                                    formatDeviceTimestampShort(device.lastSeenAt ?: device.createdAt)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!device.revoked) {
                            IconButton(
                                onClick = { pendingRevokeDevice = device },
                                enabled = revokingDeviceId == null
                            ) {
                                if (revokingDeviceId == device.deviceId) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.devices_revoke_action),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}