package com.agentinbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.ReplyShortcut
import com.agentinbox.app.data.ShortcutActionType
import com.agentinbox.app.data.UploadResponse
import com.agentinbox.app.data.defaultReplyShortcuts

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortcutGridBar(
    shortcuts: List<ReplyShortcut>,
    columns: Int,
    enabled: Boolean,
    onShortcutTap: (ReplyShortcut) -> Unit,
    onShortcutLongPress: (ReplyShortcut) -> Unit,
    onAddShortcut: () -> Unit
) {
    val safeCols = columns.coerceIn(2, 8)
    val rows = if (shortcuts.isEmpty()) emptyList() else shortcuts.chunked(safeCols)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (rows.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(
                            enabled = enabled,
                            onClick = onAddShortcut,
                            onLongClick = onAddShortcut
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.shortcut_add),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowItems.forEach { item ->
                        val isSend = item.action == ShortcutActionType.SEND_TEXT
                        val isSessionNav = item.action == ShortcutActionType.PREV_SESSION ||
                            item.action == ShortcutActionType.NEXT_SESSION ||
                            item.action == ShortcutActionType.ARCHIVE
                        val containerColor = when {
                            isSend -> MaterialTheme.colorScheme.secondaryContainer
                            isSessionNav -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val contentColor = when {
                            isSend -> MaterialTheme.colorScheme.onSecondaryContainer
                            isSessionNav -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val fallbackLabel = when (item.action) {
                            ShortcutActionType.PREV_SESSION -> stringResource(R.string.shortcut_action_prev_session_short)
                            ShortcutActionType.NEXT_SESSION -> stringResource(R.string.shortcut_action_next_session_short)
                            ShortcutActionType.ARCHIVE -> stringResource(R.string.shortcut_action_archive_short)
                            else -> item.text
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = containerColor,
                            contentColor = contentColor,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    enabled = enabled,
                                    onClick = { onShortcutTap(item) },
                                    onLongClick = { onShortcutLongPress(item) }
                                )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = item.label.ifBlank { fallbackLabel },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSend || isSessionNav) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat((safeCols - rowItems.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortcutEditDialog(
    initial: ReplyShortcut?,
    onDismiss: () -> Unit,
    onSave: (ReplyShortcut) -> Unit,
    onDelete: (() -> Unit)? = null,
    onRequestAddNew: (() -> Unit)? = null
) {
    var label by remember(initial) { mutableStateOf(initial?.label.orEmpty()) }
    var text by remember(initial) { mutableStateOf(initial?.text.orEmpty()) }
    var action by remember(initial) { mutableStateOf(initial?.action ?: ShortcutActionType.INPUT_TEXT) }
    val isActionOnly = action == ShortcutActionType.PREV_SESSION ||
        action == ShortcutActionType.NEXT_SESSION ||
        action == ShortcutActionType.ARCHIVE
    val defaultPrevLabel = stringResource(R.string.shortcut_action_prev_session_short)
    val defaultNextLabel = stringResource(R.string.shortcut_action_next_session_short)
    val defaultArchiveLabel = stringResource(R.string.shortcut_action_archive_short)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initial == null) R.string.shortcut_add else R.string.shortcut_edit
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.shortcut_field_label)) },
                    placeholder = if (isActionOnly) {
                        {
                            Text(
                                when (action) {
                                    ShortcutActionType.PREV_SESSION -> defaultPrevLabel
                                    ShortcutActionType.NEXT_SESSION -> defaultNextLabel
                                    else -> defaultArchiveLabel
                                }
                            )
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isActionOnly) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.shortcut_field_text)) },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = stringResource(R.string.shortcut_field_action),
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = action == ShortcutActionType.INPUT_TEXT,
                        onClick = { action = ShortcutActionType.INPUT_TEXT },
                        label = { Text(stringResource(R.string.shortcut_action_input)) }
                    )
                    FilterChip(
                        selected = action == ShortcutActionType.SEND_TEXT,
                        onClick = { action = ShortcutActionType.SEND_TEXT },
                        label = { Text(stringResource(R.string.shortcut_action_send)) }
                    )
                    FilterChip(
                        selected = action == ShortcutActionType.PREV_SESSION,
                        onClick = { action = ShortcutActionType.PREV_SESSION },
                        label = { Text(stringResource(R.string.shortcut_action_prev_session)) }
                    )
                    FilterChip(
                        selected = action == ShortcutActionType.NEXT_SESSION,
                        onClick = { action = ShortcutActionType.NEXT_SESSION },
                        label = { Text(stringResource(R.string.shortcut_action_next_session)) }
                    )
                    FilterChip(
                        selected = action == ShortcutActionType.ARCHIVE,
                        onClick = { action = ShortcutActionType.ARCHIVE },
                        label = { Text(stringResource(R.string.shortcut_action_archive)) }
                    )
                }
                if (onRequestAddNew != null) {
                    OutlinedButton(
                        onClick = onRequestAddNew,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.shortcut_add))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanText = if (isActionOnly) "" else text.trim()
                    val fallbackLabel = when (action) {
                        ShortcutActionType.PREV_SESSION -> defaultPrevLabel
                        ShortcutActionType.NEXT_SESSION -> defaultNextLabel
                        ShortcutActionType.ARCHIVE -> defaultArchiveLabel
                        else -> cleanText
                    }
                    val cleanLabel = label.trim().ifBlank { fallbackLabel }
                    if (isActionOnly || cleanText.isNotEmpty()) {
                        val updated = ReplyShortcut(
                            id = initial?.id ?: "sc-${System.currentTimeMillis()}",
                            label = cleanLabel,
                            text = cleanText,
                            action = action
                        )
                        onSave(updated)
                    }
                },
                enabled = isActionOnly || text.isNotBlank()
            ) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(
                            text = stringResource(R.string.shortcut_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttachmentChipsRow(
    attachments: List<UploadResponse>,
    isUploading: Boolean,
    onRemove: (String) -> Unit
) {
    if (attachments.isEmpty() && !isUploading) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        attachments.forEach { att ->
            val isImage = att.mimeType.startsWith("image/")
            InputChip(
                selected = false,
                onClick = { onRemove(att.path) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isImage) Icons.Default.Image else Icons.Default.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.shortcut_delete),
                        modifier = Modifier.size(14.dp)
                    )
                },
                label = {
                    Text(
                        text = att.filename,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )
        }
        if (isUploading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp
                )
                Text(
                    text = stringResource(R.string.uploading_attachment),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortcutSettingsSection(
    shortcuts: List<ReplyShortcut>,
    shortcutsPerRow: Int,
    onShortcutsChange: (List<ReplyShortcut>) -> Unit,
    onShortcutsPerRowChange: (Int) -> Unit
) {
    var editingTarget by remember { mutableStateOf<ReplyShortcut?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }

    if (isAddingNew || editingTarget != null) {
        val current = editingTarget
        ShortcutEditDialog(
            initial = current,
            onDismiss = {
                editingTarget = null
                isAddingNew = false
            },
            onSave = { updated ->
                val next = if (current == null) {
                    shortcuts + updated
                } else {
                    shortcuts.map { if (it.id == current.id) updated else it }
                }
                onShortcutsChange(next)
                editingTarget = null
                isAddingNew = false
            },
            onDelete = if (current != null) {
                {
                    onShortcutsChange(shortcuts.filterNot { it.id == current.id })
                    editingTarget = null
                }
            } else null
        )
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_shortcuts_per_row),
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(3, 4, 5, 6, 7, 8).forEach { cols ->
                        FilterChip(
                            selected = shortcutsPerRow == cols,
                            onClick = { onShortcutsPerRowChange(cols) },
                            label = { Text("$cols") }
                        )
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.settings_shortcuts_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            shortcuts.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val actionLabelRes = when (item.action) {
                        ShortcutActionType.SEND_TEXT -> R.string.shortcut_action_send
                        ShortcutActionType.PREV_SESSION -> R.string.shortcut_action_prev_session
                        ShortcutActionType.NEXT_SESSION -> R.string.shortcut_action_next_session
                        ShortcutActionType.ARCHIVE -> R.string.shortcut_action_archive
                        ShortcutActionType.INPUT_TEXT -> R.string.shortcut_action_input
                    }
                    val badgeColor = when (item.action) {
                        ShortcutActionType.SEND_TEXT -> MaterialTheme.colorScheme.secondaryContainer
                        ShortcutActionType.PREV_SESSION,
                        ShortcutActionType.NEXT_SESSION,
                        ShortcutActionType.ARCHIVE -> MaterialTheme.colorScheme.tertiaryContainer
                        ShortcutActionType.INPUT_TEXT -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor,
                        modifier = Modifier.width(56.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = item.label.ifBlank { stringResource(actionLabelRes) },
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.text.ifBlank { stringResource(actionLabelRes) },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(actionLabelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingTarget = item }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.shortcut_edit),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onShortcutsChange(shortcuts.filterNot { it.id == item.id }) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.shortcut_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { isAddingNew = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.shortcut_add))
                }
                OutlinedButton(
                    onClick = {
                        onShortcutsChange(defaultReplyShortcuts())
                        onShortcutsPerRowChange(6)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.shortcut_reset))
                }
            }
        }
    }
}