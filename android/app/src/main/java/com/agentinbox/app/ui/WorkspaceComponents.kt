package com.agentinbox.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R
import com.agentinbox.app.data.SavedWorkspace
import com.agentinbox.app.data.WorkspaceBrowseResponse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceDropdownField(
    selectedPath: String,
    savedWorkspaces: List<SavedWorkspace>,
    threadRecentPaths: List<String>,
    browseState: WorkspaceBrowseResponse?,
    isLoadingBrowse: Boolean,
    browseError: String?,
    onSelectPath: (String) -> Unit,
    onBrowse: (String?) -> Unit,
    onUpsertWorkspace: (path: String, alias: String, pinned: Boolean, markUsed: Boolean) -> Unit,
    onTogglePin: (String) -> Unit,
    onRemoveWorkspace: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var showBrowserDialog by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<SavedWorkspace?>(null) }

    val homePath = browseState?.homePath.orEmpty().trimEnd('/')
    val cleanSelected = selectedPath.trim().trimEnd('/')

    // Merge savedWorkspaces with threadRecentPaths (excluding home and duplicates)
    val savedByPath = remember(savedWorkspaces) {
        savedWorkspaces.associateBy { it.path.trimEnd('/') }
    }
    val pinnedItems = remember(savedWorkspaces) {
        savedWorkspaces.filter { it.pinned }.sortedByDescending { it.lastUsedAt }
    }
    val recentItems = remember(savedWorkspaces, threadRecentPaths, homePath) {
        val savedRecent = savedWorkspaces.filterNot { it.pinned }.sortedByDescending { it.lastUsedAt }
        val seen = savedWorkspaces.map { it.path.trimEnd('/') }.toMutableSet()
        if (homePath.isNotEmpty()) seen.add(homePath)
        val extra = threadRecentPaths
            .map { it.trim().trimEnd('/') }
            .filter { it.isNotEmpty() && seen.add(it) }
            .take(8)
            .map { SavedWorkspace(path = it, alias = "", pinned = false, lastUsedAt = 0L) }
        (savedRecent + extra).take(12)
    }

    val selectedEntry = savedByPath[cleanSelected]
    val displayValue = when {
        cleanSelected.isEmpty() || (homePath.isNotEmpty() && cleanSelected == homePath) ->
            stringResource(R.string.workspace_home_default)
        selectedEntry != null -> {
            val alias = selectedEntry.alias.trim()
            if (alias.isNotEmpty()) "$alias (${selectedEntry.shortPath(homePath)})"
            else selectedEntry.shortPath(homePath)
        }
        else -> SavedWorkspace(path = cleanSelected).shortPath(homePath)
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = displayValue,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = if (label != null) ({ Text(label) }) else null,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 360.dp)
        ) {
            // Default Home item
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.workspace_home_default),
                        fontWeight = if (cleanSelected.isEmpty() || (homePath.isNotEmpty() && cleanSelected == homePath)) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        }
                    )
                },
                onClick = {
                    onSelectPath("")
                    expanded = false
                }
            )

            // Pinned section
            if (pinnedItems.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.workspace_section_pinned),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                pinnedItems.forEach { item ->
                    WorkspaceDropdownRow(
                        item = item,
                        homePath = homePath,
                        isSelected = item.path.trimEnd('/') == cleanSelected,
                        onClick = {
                            onSelectPath(item.path)
                            expanded = false
                        },
                        onTogglePin = {
                            onTogglePin(item.path)
                        },
                        onEdit = {
                            expanded = false
                            editingWorkspace = item
                        }
                    )
                }
            }

            // Recent section
            if (recentItems.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.workspace_section_recent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                recentItems.forEach { item ->
                    WorkspaceDropdownRow(
                        item = item,
                        homePath = homePath,
                        isSelected = item.path.trimEnd('/') == cleanSelected,
                        onClick = {
                            onSelectPath(item.path)
                            expanded = false
                        },
                        onTogglePin = {
                            if (savedByPath.containsKey(item.path.trimEnd('/'))) {
                                onTogglePin(item.path)
                            } else {
                                onUpsertWorkspace(item.path, item.alias, true, false)
                            }
                        },
                        onEdit = {
                            expanded = false
                            editingWorkspace = item
                        }
                    )
                }
            }

            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.workspace_browse_add),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    expanded = false
                    showBrowserDialog = true
                }
            )
        }
    }

    if (showBrowserDialog) {
        WorkspaceBrowserDialog(
            initialPath = cleanSelected.ifBlank { null },
            savedByPath = savedByPath,
            browseState = browseState,
            isLoading = isLoadingBrowse,
            error = browseError,
            onBrowse = onBrowse,
            onDismiss = { showBrowserDialog = false },
            onConfirm = { path, alias, pinned ->
                onUpsertWorkspace(path, alias, pinned, true)
                onSelectPath(path)
                showBrowserDialog = false
            }
        )
    }

    editingWorkspace?.let { target ->
        WorkspaceAliasDialog(
            workspace = target,
            homePath = homePath,
            canDelete = savedByPath.containsKey(target.path.trimEnd('/')),
            onDismiss = { editingWorkspace = null },
            onSave = { alias, pinned ->
                onUpsertWorkspace(target.path, alias, pinned, false)
                editingWorkspace = null
            },
            onDelete = {
                onRemoveWorkspace(target.path)
                if (cleanSelected == target.path.trimEnd('/')) {
                    onSelectPath("")
                }
                editingWorkspace = null
            }
        )
    }
}

@Composable
private fun WorkspaceDropdownRow(
    item: SavedWorkspace,
    homePath: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit
) {
    val short = item.shortPath(homePath)
    val hasAlias = item.alias.trim().isNotEmpty()

    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasAlias) item.alias.trim() else short,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasAlias) {
                        Text(
                            text = short,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (item.pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.workspace_pin_toggle),
                        tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.workspace_edit_alias),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        onClick = onClick
    )
}

@Composable
fun WorkspaceBrowserDialog(
    initialPath: String?,
    savedByPath: Map<String, SavedWorkspace>,
    browseState: WorkspaceBrowseResponse?,
    isLoading: Boolean,
    error: String?,
    onBrowse: (String?) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (path: String, alias: String, pinned: Boolean) -> Unit
) {
    var aliasText by remember { mutableStateOf("") }
    var pinChecked by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        onBrowse(initialPath)
    }

    val currentPath = browseState?.currentPath.orEmpty()
    LaunchedEffect(currentPath) {
        if (currentPath.isNotEmpty()) {
            val existing = savedByPath[currentPath.trimEnd('/')]
            aliasText = existing?.alias.orEmpty()
            pinChecked = existing?.pinned ?: true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.workspace_browser_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Current location + navigation buttons
                Text(
                    text = browseState?.currentLabel ?: (initialPath ?: "~"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onBrowse(null) },
                        enabled = !isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("~")
                    }
                    OutlinedButton(
                        onClick = { browseState?.parentPath?.let { onBrowse(it) } },
                        enabled = !isLoading && browseState?.parentPath != null
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("..")
                    }
                }

                HorizontalDivider()

                // Directory listing
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(28.dp)
                            )
                        }
                        !error.isNullOrBlank() -> {
                            Text(
                                text = error,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        browseState == null || browseState.directories.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.workspace_no_subdirs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        else -> {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                items(browseState.directories, key = { it.path }) { dir ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onBrowse(dir.path) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = dir.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = aliasText,
                    onValueChange = { aliasText = it },
                    label = { Text(stringResource(R.string.workspace_alias_label)) },
                    placeholder = { Text(stringResource(R.string.workspace_alias_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { pinChecked = !pinChecked }
                ) {
                    Checkbox(
                        checked = pinChecked,
                        onCheckedChange = { pinChecked = it }
                    )
                    Text(
                        text = stringResource(R.string.workspace_pin_checkbox),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (currentPath.isNotEmpty()) {
                        onConfirm(currentPath, aliasText.trim(), pinChecked)
                    }
                },
                enabled = currentPath.isNotEmpty() && !isLoading
            ) {
                Text(stringResource(R.string.workspace_select_this))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun WorkspaceAliasDialog(
    workspace: SavedWorkspace,
    homePath: String,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (alias: String, pinned: Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var aliasText by remember(workspace) { mutableStateOf(workspace.alias) }
    var pinChecked by remember(workspace) { mutableStateOf(workspace.pinned) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.workspace_edit_alias)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = workspace.shortPath(homePath),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = aliasText,
                    onValueChange = { aliasText = it },
                    label = { Text(stringResource(R.string.workspace_alias_label)) },
                    placeholder = { Text(stringResource(R.string.workspace_alias_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { pinChecked = !pinChecked }
                ) {
                    Checkbox(
                        checked = pinChecked,
                        onCheckedChange = { pinChecked = it }
                    )
                    Text(
                        text = stringResource(R.string.workspace_pin_checkbox),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (canDelete) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.shortcut_delete))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(aliasText.trim(), pinChecked) }) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}