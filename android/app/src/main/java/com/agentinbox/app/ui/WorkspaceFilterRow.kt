package com.agentinbox.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.WorkspaceStat
import com.agentinbox.app.data.formatWorkspaceChipText

@Composable
fun WorkspaceFilterRow(
    workspaces: List<WorkspaceStat>,
    selectedWorkspace: String?,
    onSelectWorkspace: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (workspaces.size < 2 && selectedWorkspace == null) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = stringResource(R.string.workspace_filter),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        if (selectedWorkspace != null) {
            FilterChip(
                selected = false,
                onClick = { onSelectWorkspace(null) },
                label = { Text(stringResource(R.string.workspace_filter_clear)) }
            )
        }
        workspaces.forEach { stat ->
            FilterChip(
                selected = selectedWorkspace == stat.path,
                onClick = { onSelectWorkspace(stat.path) },
                label = { Text(formatWorkspaceChipText(stat)) }
            )
        }
    }
}