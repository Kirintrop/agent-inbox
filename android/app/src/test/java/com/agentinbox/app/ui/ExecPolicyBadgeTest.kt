package com.agentinbox.app

import com.agentinbox.app.data.EXEC_POLICY_READONLY
import com.agentinbox.app.data.EXEC_POLICY_STANDARD
import com.agentinbox.app.ui.execPolicyBadgeKind
import com.agentinbox.app.ui.execPolicyBadgeLabelRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExecPolicyBadgeTest {
    @Test
    fun yoloAndUnknownPoliciesDrawNoBadge() {
        assertNull(execPolicyBadgeKind(null))
        assertNull(execPolicyBadgeKind(""))
        assertNull(execPolicyBadgeKind("yolo"))
        assertNull(execPolicyBadgeKind("YOLO"))
        assertNull(execPolicyBadgeKind("godmode"))
    }

    @Test
    fun restrictedPoliciesProduceTheirOwnBadgeKind() {
        assertEquals(EXEC_POLICY_STANDARD, execPolicyBadgeKind("standard"))
        assertEquals(EXEC_POLICY_STANDARD, execPolicyBadgeKind(" Standard "))
        assertEquals(EXEC_POLICY_READONLY, execPolicyBadgeKind("readonly"))
        assertEquals(EXEC_POLICY_READONLY, execPolicyBadgeKind("READONLY"))
    }

    @Test
    fun badgeKindsMapToDistinctStringResources() {
        assertEquals(
            R.string.exec_policy_badge_standard,
            execPolicyBadgeLabelRes(EXEC_POLICY_STANDARD)
        )
        assertEquals(
            R.string.exec_policy_badge_readonly,
            execPolicyBadgeLabelRes(EXEC_POLICY_READONLY)
        )
        // バッジは「制限」「読取専用」を出すので、選択UI本体の文言とは別リソースであること
        assertEquals(false, R.string.exec_policy_badge_standard == R.string.exec_policy_standard)
    }
}
