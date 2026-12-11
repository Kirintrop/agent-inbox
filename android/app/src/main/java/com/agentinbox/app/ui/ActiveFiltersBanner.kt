package com.agentinbox.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R

fun countActiveFilters(
    filter: InboxFilter,
    searchQuery: String,
    selectedLabel: String?,
    selectedWorkspace: String?,
    selectedAgent: String?
): Int {
    var count = 0
    if (filter != InboxFilter.ALL) count++
    if (searchQuery.isNotBlank()) count++
    if (!selectedLabel.isNullOrBlank()) count++
    if (!selectedWorkspace.isNullOrBlank()) count++
    if (!selectedAgent.isNullOrBlank()) count++
    return count
}

@Composable
fun ActiveFiltersBanner(
    activeFilterCount: Int,
    matchedCount: Int,
    onClearAllFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeFilterCount <= 0) return
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.active_filters_summary, activeFilterCount, matchedCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(onClick = onClearAllFilters) {
                Icon(
                    imageVector = Icons.Default.FilterAltOff,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.clear_all_filters))
            }
        }
    }
}