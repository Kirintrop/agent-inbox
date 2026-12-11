package com.agentinbox.app.data

data class AgentStat(
    val agent: String,
    val displayName: String,
    val count: Int
)

fun normalizeAgentKey(raw: String): String {
    return raw.trim().lowercase()
}

fun agentDisplayName(agent: String): String {
    val normalized = normalizeAgentKey(agent)
    return when (normalized) {
        "" -> ""
        "agy", "antigravity" -> "Antigravity"
        "hermes" -> "Hermes"
        else -> normalized.replaceFirstChar { it.uppercase() }
    }
}

fun computeAgentStats(
    threads: List<ThreadSummary>,
    includeArchived: Boolean = false
): List<AgentStat> {
    val counts = LinkedHashMap<String, Int>()
    for (t in threads) {
        if (!includeArchived && t.archived) continue
        val key = normalizeAgentKey(t.agent)
        if (key.isEmpty()) continue
        counts[key] = (counts[key] ?: 0) + 1
    }
    return counts.entries
        .map { (agent, count) ->
            AgentStat(
                agent = agent,
                displayName = agentDisplayName(agent),
                count = count
            )
        }
        .sortedWith(
            compareByDescending<AgentStat> { it.count }
                .thenBy { it.displayName.lowercase() }
        )
}

fun formatAgentChipText(stat: AgentStat): String {
    return "${stat.displayName} (${stat.count})"
}