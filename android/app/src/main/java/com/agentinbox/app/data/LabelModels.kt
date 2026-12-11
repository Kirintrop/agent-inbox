package com.agentinbox.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("LabelStat")
data class LabelStat(
    val name: String,
    val count: Int = 0
)

@Serializable
@SerialName("LabelListResponse")
data class LabelListResponse(
    val labels: List<LabelStat> = emptyList()
)

fun normalizeLabelName(raw: String): String {
    return raw.trim().replace(Regex("\\s+"), " ")
}

fun addThreadLabel(current: List<String>, raw: String): List<String> {
    val normalized = normalizeLabelName(raw)
    if (normalized.isEmpty()) return current
    if (current.any { it == normalized }) return current
    return current + normalized
}

fun removeThreadLabel(current: List<String>, target: String): List<String> {
    return current.filterNot { it == target }
}

fun formatLabelChipText(stat: LabelStat): String {
    return "#${stat.name} (${stat.count})"
}