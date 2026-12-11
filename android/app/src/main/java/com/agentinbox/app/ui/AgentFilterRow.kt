package com.agentinbox.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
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
import com.agentinbox.app.data.AgentStat
import com.agentinbox.app.data.formatAgentChipText

@Composable
fun AgentFilterRow(
    agents: List<AgentStat>,
    selectedAgent: String?,
    onSelectAgent: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (agents.size < 2 && selectedAgent == null) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.SmartToy,
            contentDescription = stringResource(R.string.agent_filter),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        FilterChip(
            selected = selectedAgent == null,
            onClick = { onSelectAgent(null) },
            label = { Text(stringResource(R.string.agent_filter_all)) }
        )
        agents.forEach { stat ->
            FilterChip(
                selected = selectedAgent == stat.agent,
                onClick = { onSelectAgent(stat.agent) },
                label = { Text(formatAgentChipText(stat)) }
            )
        }
    }
}