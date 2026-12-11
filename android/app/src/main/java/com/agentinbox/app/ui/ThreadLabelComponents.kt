package com.agentinbox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.LabelStat
import com.agentinbox.app.data.addThreadLabel
import com.agentinbox.app.data.formatLabelChipText
import com.agentinbox.app.data.removeThreadLabel

@Composable
fun LabelFilterRow(
    labels: List<LabelStat>,
    selectedLabel: String?,
    onSelectLabel: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (labels.isEmpty() && selectedLabel == null) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Label,
            contentDescription = stringResource(R.string.thread_labels),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        if (selectedLabel != null) {
            FilterChip(
                selected = false,
                onClick = { onSelectLabel(null) },
                label = { Text(stringResource(R.string.label_filter_clear)) }
            )
        }
        labels.forEach { stat ->
            FilterChip(
                selected = selectedLabel == stat.name,
                onClick = { onSelectLabel(stat.name) },
                label = { Text(formatLabelChipText(stat)) }
            )
        }
    }
}

@Composable
fun ThreadLabelsBar(
    labels: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (labels.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Label,
                contentDescription = stringResource(R.string.thread_labels),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            labels.forEach { lbl ->
                AssistChip(
                    onClick = onClick,
                    label = { Text("#$lbl", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
fun ThreadLabelsDialog(
    currentLabels: List<String>,
    availableLabels: List<LabelStat>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var draftLabels by remember(currentLabels) { mutableStateOf(currentLabels) }
    var newLabelInput by remember { mutableStateOf("") }
    val suggestions = remember(availableLabels, draftLabels) {
        availableLabels.map { it.name }.filterNot { draftLabels.contains(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.thread_labels_dialog_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (draftLabels.isEmpty()) {
                    Text(
                        text = stringResource(R.string.thread_labels_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        draftLabels.forEach { lbl ->
                            InputChip(
                                selected = true,
                                onClick = { draftLabels = removeThreadLabel(draftLabels, lbl) },
                                label = { Text("#$lbl") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.remove_label),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newLabelInput,
                        onValueChange = { newLabelInput = it },
                        placeholder = { Text(stringResource(R.string.thread_labels_input_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            draftLabels = addThreadLabel(draftLabels, newLabelInput)
                            newLabelInput = ""
                        },
                        enabled = newLabelInput.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.add_label)
                        )
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.thread_labels_suggestions),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { sug ->
                            AssistChip(
                                onClick = { draftLabels = addThreadLabel(draftLabels, sug) },
                                label = { Text("+$sug") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalLabels = if (newLabelInput.isNotBlank()) {
                        addThreadLabel(draftLabels, newLabelInput)
                    } else {
                        draftLabels
                    }
                    onSave(finalLabels)
                }
            ) {
                Text(stringResource(R.string.thread_labels_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}