package com.agentinbox.app.data

import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Offline demo data repository used when exploring the app without a Bridge server
 * (also enables Google Play reviewers to test all screens offline).
 */
class DemoRepository {
    private val details = linkedMapOf<String, ThreadDetail>()
    private var seq = 100

    init {
        reset()
    }

    fun reset() {
        details.clear()
        seq = 100
        val samples = listOf(
            ThreadDetail(
                id = "demo-1",
                agent = "agy",
                externalId = "demo-ext-1",
                title = "Refactor API retry policy & unit tests",
                snippet = "All 24 unit tests passed after adding exponential backoff with jitter.",
                status = "idle",
                workspace = "~/workspace/demo-api",
                updatedAt = "2026-12-05T09:15:00Z",
                unread = true,
                starred = true,
                archived = false,
                labels = listOf("backend", "tests"),
                messageCount = 3,
                messages = listOf(
                    ThreadMessage(
                        id = "demo-1-m1",
                        role = "user",
                        content = "Please review the HTTP retry helper and add unit tests for 429 and 503 responses.",
                        timestamp = "2026-12-05T09:10:00Z"
                    ),
                    ThreadMessage(
                        id = "demo-1-m2",
                        role = "tool",
                        content = "pytest tests/test_retry.py -> 24 passed in 0.42s",
                        toolName = "run_command",
                        timestamp = "2026-12-05T09:14:20Z"
                    ),
                    ThreadMessage(
                        id = "demo-1-m3",
                        role = "assistant",
                        content = "All 24 unit tests passed after adding exponential backoff with jitter.\n\n```kotlin\nval delayMs = minOf(maxDelayMs, baseDelayMs * (1L shl attempt))\n```\n\nReady for your review!",
                        timestamp = "2026-12-05T09:15:00Z"
                    )
                )
            ),
            ThreadDetail(
                id = "demo-2",
                agent = "hermes",
                externalId = "demo-ext-2",
                title = "Summarize nightly build logs",
                snippet = "Build #418 succeeded with 0 warnings. Docker image size reduced by 18%.",
                status = "waiting",
                workspace = "~/workspace/infra",
                updatedAt = "2026-12-05T08:40:00Z",
                unread = true,
                starred = false,
                archived = false,
                labels = listOf("ci"),
                messageCount = 2,
                messages = listOf(
                    ThreadMessage(
                        id = "demo-2-m1",
                        role = "user",
                        content = "Check the nightly build output and highlight any regressions.",
                        timestamp = "2026-12-05T08:38:00Z"
                    ),
                    ThreadMessage(
                        id = "demo-2-m2",
                        role = "assistant",
                        content = "Build #418 succeeded with 0 warnings. Docker image size reduced by 18% after multi-stage layer cleanup.",
                        timestamp = "2026-12-05T08:40:00Z"
                    )
                )
            ),
            ThreadDetail(
                id = "demo-3",
                agent = "agy",
                externalId = "demo-ext-3",
                title = "Draft release notes for v0.2.0",
                snippet = "Prepared bilingual release notes covering CLI packaging and Android demo mode.",
                status = "idle",
                workspace = "~/workspace/agent-inbox",
                updatedAt = "2026-12-04T22:10:00Z",
                unread = false,
                starred = false,
                archived = false,
                labels = listOf("docs"),
                messageCount = 2,
                messages = listOf(
                    ThreadMessage(
                        id = "demo-3-m1",
                        role = "user",
                        content = "Draft concise release notes for v0.2.0.",
                        timestamp = "2026-12-04T22:05:00Z"
                    ),
                    ThreadMessage(
                        id = "demo-3-m2",
                        role = "assistant",
                        content = "Prepared bilingual release notes covering CLI packaging, automatic agent detection, and offline Android demo mode.",
                        timestamp = "2026-12-04T22:10:00Z"
                    )
                )
            ),
            ThreadDetail(
                id = "demo-4",
                agent = "hermes",
                externalId = "demo-ext-4",
                title = "Archive: Initial Tailscale setup checklist",
                snippet = "Verified peer discovery and zero-token Tailscale authentication.",
                status = "idle",
                workspace = "~/workspace/homelab",
                updatedAt = "2026-12-03T19:00:00Z",
                unread = false,
                starred = false,
                archived = true,
                labels = listOf("network"),
                messageCount = 2,
                messages = listOf(
                    ThreadMessage(
                        id = "demo-4-m1",
                        role = "user",
                        content = "Verify Tailscale connectivity checklist.",
                        timestamp = "2026-12-03T18:55:00Z"
                    ),
                    ThreadMessage(
                        id = "demo-4-m2",
                        role = "assistant",
                        content = "Verified peer discovery and zero-token Tailscale authentication.",
                        timestamp = "2026-12-03T19:00:00Z"
                    )
                )
            )
        )
        samples.forEach { details[it.id] = it }
    }

    private fun nowIso(): String = DateTimeFormatter.ISO_INSTANT.format(Instant.now())

    private fun ThreadDetail.toSummary(): ThreadSummary = ThreadSummary(
        id = id,
        agent = agent,
        externalId = externalId,
        title = title,
        snippet = snippet,
        status = status,
        workspace = workspace,
        updatedAt = updatedAt,
        unread = unread,
        starred = starred,
        archived = archived,
        labels = labels,
        messageCount = messages.size
    )

    fun listThreads(): List<ThreadSummary> {
        return details.values.map { it.toSummary() }
    }

    fun getThreadDetail(threadId: String): ThreadDetail? {
        return details[threadId]
    }

    fun getModels(agent: String): List<ModelOption> {
        return when (agent) {
            "hermes" -> listOf(
                ModelOption(
                    id = "demo-local-coder",
                    label = "Local Coder (Demo)",
                    defaultContextLength = 32768,
                    maxContextLength = 65536,
                    contextOptions = listOf(16384, 32768, 65536),
                    defaultReasoning = "medium",
                    reasoningOptions = listOf("low", "medium", "high")
                )
            )
            else -> listOf(
                ModelOption(
                    id = "demo-pro",
                    label = "Demo Pro",
                    defaultContextLength = 128000,
                    maxContextLength = 128000
                )
            )
        }
    }

    fun patchState(threadId: String, patch: ThreadStatePatch): ThreadSummary? {
        val current = details[threadId] ?: return null
        val updated = current.copy(
            unread = patch.unread ?: current.unread,
            starred = patch.starred ?: current.starred,
            archived = patch.archived ?: current.archived,
            labels = patch.labels ?: current.labels
        )
        details[threadId] = updated
        return updated.toSummary()
    }

    fun sendReply(threadId: String, userMessage: String): ThreadDetail? {
        val current = details[threadId] ?: return null
        val tsUser = nowIso()
        val userMsg = ThreadMessage(
            id = "${threadId}-m${++seq}",
            role = "user",
            content = userMessage,
            timestamp = tsUser
        )
        val replyText = "[Demo Mode] Received your message: \"${userMessage.take(80)}\".\n\nIn a live session connected to your Bridge server, the ${current.agent} agent would execute tools in `${current.workspace}` and stream the result here."
        val assistantMsg = ThreadMessage(
            id = "${threadId}-m${++seq}",
            role = "assistant",
            content = replyText,
            timestamp = nowIso()
        )
        val newMessages = current.messages + userMsg + assistantMsg
        val updated = current.copy(
            snippet = replyText.lineSequence().firstOrNull().orEmpty(),
            status = "idle",
            updatedAt = assistantMsg.timestamp,
            unread = false,
            messageCount = newMessages.size,
            messages = newMessages
        )
        details.remove(threadId)
        val reordered = linkedMapOf<String, ThreadDetail>()
        reordered[threadId] = updated
        reordered.putAll(details)
        details.clear()
        details.putAll(reordered)
        return updated
    }

    fun createSession(agent: String, prompt: String, workspace: String?): ThreadDetail {
        val id = "demo-new-${++seq}"
        val ws = workspace?.takeIf { it.isNotBlank() } ?: "~/workspace/demo"
        val ts = nowIso()
        val userMsg = ThreadMessage(
            id = "$id-m1",
            role = "user",
            content = prompt,
            timestamp = ts
        )
        val replyText = "[Demo Mode] Started a simulated $agent session in `$ws`.\n\nPrompt received: \"${prompt.take(100)}\""
        val assistantMsg = ThreadMessage(
            id = "$id-m2",
            role = "assistant",
            content = replyText,
            timestamp = nowIso()
        )
        val detail = ThreadDetail(
            id = id,
            agent = agent,
            externalId = id,
            title = prompt.lineSequence().firstOrNull().orEmpty().take(48).ifBlank { "Demo Session" },
            snippet = replyText.lineSequence().firstOrNull().orEmpty(),
            status = "idle",
            workspace = ws,
            updatedAt = assistantMsg.timestamp,
            unread = false,
            starred = false,
            archived = false,
            labels = listOf("demo"),
            messageCount = 2,
            messages = listOf(userMsg, assistantMsg)
        )
        val reordered = linkedMapOf<String, ThreadDetail>()
        reordered[id] = detail
        reordered.putAll(details)
        details.clear()
        details.putAll(reordered)
        return detail
    }
}