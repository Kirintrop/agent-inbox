package com.agentinbox.app

import com.agentinbox.app.data.LabelDeleteResponse
import com.agentinbox.app.data.LabelListResponse
import com.agentinbox.app.data.LabelRenameResponse
import com.agentinbox.app.data.LabelStat
import com.agentinbox.app.data.addThreadLabel
import com.agentinbox.app.data.canRenameLabel
import com.agentinbox.app.data.formatLabelChipText
import com.agentinbox.app.data.normalizeLabelName
import com.agentinbox.app.data.removeThreadLabel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadLabelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun normalizeLabelNameTrimsAndCollapsesWhitespace() {
        assertEquals("bug fix", normalizeLabelName("  bug   fix  "))
        assertEquals("", normalizeLabelName("   "))
    }

    @Test
    fun addAndRemoveThreadLabelsAvoidDuplicatesAndBlanks() {
        val initial = listOf("bug")
        assertEquals(listOf("bug"), addThreadLabel(initial, "   "))
        assertEquals(listOf("bug"), addThreadLabel(initial, " bug "))
        val added = addThreadLabel(initial, "urgent")
        assertEquals(listOf("bug", "urgent"), added)
        assertEquals(listOf("urgent"), removeThreadLabel(added, "bug"))
    }

    @Test
    fun formatLabelChipTextFormatsHashAndCount() {
        assertEquals("#ops (4)", formatLabelChipText(LabelStat(name = "ops", count = 4)))
    }

    @Test
    fun deserializesLabelListResponse() {
        val encoded = json.encodeToString(
            LabelListResponse.serializer(),
            LabelListResponse(listOf(LabelStat("bug", 3), LabelStat("release", 1)))
        )
        val decoded = json.decodeFromString(LabelListResponse.serializer(), encoded)
        assertEquals(2, decoded.labels.size)
        assertEquals("bug", decoded.labels[0].name)
        assertEquals(3, decoded.labels[0].count)
        assertEquals("release", decoded.labels[1].name)
        assertEquals(1, decoded.labels[1].count)
    }

    @Test
    fun canRenameLabelAndBulkResponsesRoundTrip() {
        assertTrue(canRenameLabel("bug", "defect"))
        assertFalse(canRenameLabel("bug", "  bug  "))
        assertFalse(canRenameLabel("bug", "   "))

        val renamedRaw = json.encodeToString(
            LabelRenameResponse.serializer(),
            LabelRenameResponse(oldName = "bug", newName = "defect", updatedCount = 4)
        )
        val renamed = json.decodeFromString(LabelRenameResponse.serializer(), renamedRaw)
        assertEquals("bug", renamed.oldName)
        assertEquals("defect", renamed.newName)
        assertEquals(4, renamed.updatedCount)

        val deletedRaw = json.encodeToString(
            LabelDeleteResponse.serializer(),
            LabelDeleteResponse(name = "old", updatedCount = 2)
        )
        val deleted = json.decodeFromString(LabelDeleteResponse.serializer(), deletedRaw)
        assertEquals("old", deleted.name)
        assertEquals(2, deleted.updatedCount)
    }
}