package com.agentinbox.app.data

/**
 * スレッド単位の実行権限ポリシー。bridge の exec_policy と値を揃える。
 * 未指定・未知の値は従来動作（yolo）にフォールバックする。
 */
const val EXEC_POLICY_YOLO = "yolo"
const val EXEC_POLICY_STANDARD = "standard"
const val EXEC_POLICY_READONLY = "readonly"

/** UI の選択肢（表示順）。 */
val execPolicyValues: List<String> = listOf(
    EXEC_POLICY_YOLO,
    EXEC_POLICY_STANDARD,
    EXEC_POLICY_READONLY
)

fun normalizeExecPolicy(raw: String?): String = when (raw?.trim()?.lowercase()) {
    EXEC_POLICY_STANDARD -> EXEC_POLICY_STANDARD
    EXEC_POLICY_READONLY -> EXEC_POLICY_READONLY
    else -> EXEC_POLICY_YOLO
}
