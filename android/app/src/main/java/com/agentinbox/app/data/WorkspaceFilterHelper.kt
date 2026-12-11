package com.agentinbox.app.data

data class WorkspaceStat(
    val path: String,
    val displayName: String,
    val count: Int
)

fun normalizeWorkspacePath(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed == "/") return "/"
    return trimmed.trimEnd('/')
}

fun workspaceDisplayName(path: String): String {
    val normalized = normalizeWorkspacePath(path)
    if (normalized.isEmpty() || normalized == "/") return normalized
    val idx = normalized.lastIndexOf('/')
    return if (idx >= 0 && idx < normalized.lastIndex) {
        normalized.substring(idx + 1)
    } else {
        normalized
    }
}

fun computeWorkspaceStats(
    threads: List<ThreadSummary>,
    includeArchived: Boolean = false
): List<WorkspaceStat> {
    val counts = LinkedHashMap<String, Int>()
    for (t in threads) {
        if (!includeArchived && t.archived) continue
        val norm = normalizeWorkspacePath(t.workspace)
        if (norm.isEmpty()) continue
        counts[norm] = (counts[norm] ?: 0) + 1
    }
    return counts.entries
        .map { (path, count) ->
            WorkspaceStat(
                path = path,
                displayName = workspaceDisplayName(path),
                count = count
            )
        }
        .sortedWith(
            compareByDescending<WorkspaceStat> { it.count }
                .thenBy { it.displayName.lowercase() }
        )
}

fun formatWorkspaceChipText(stat: WorkspaceStat): String {
    return "${stat.displayName} (${stat.count})"
}