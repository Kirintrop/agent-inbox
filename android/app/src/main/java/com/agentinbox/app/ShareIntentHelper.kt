package com.agentinbox.app

import android.content.Intent
import android.net.Uri
import android.os.Build

data class IncomingShare(
    val text: String? = null,
    val imageUris: List<Uri> = emptyList()
) {
    val hasContent: Boolean
        get() = !text.isNullOrBlank() || imageUris.isNotEmpty()
}

fun buildSharedDraftText(subject: String?, text: String?): String {
    val cleanSubject = subject?.trim().orEmpty()
    val cleanText = text?.trim().orEmpty()
    return when {
        cleanSubject.isEmpty() && cleanText.isEmpty() -> ""
        cleanSubject.isEmpty() -> cleanText
        cleanText.isEmpty() -> cleanSubject
        cleanText.startsWith(cleanSubject, ignoreCase = true) -> cleanText
        else -> "$cleanSubject\n$cleanText"
    }
}

fun mergeSharedDraft(existingDraft: String, sharedText: String): String {
    val cleanExisting = existingDraft.trimEnd()
    val cleanShared = sharedText.trim()
    if (cleanShared.isEmpty()) return existingDraft
    if (cleanExisting.isEmpty()) return cleanShared
    return "$cleanExisting\n\n$cleanShared"
}

fun buildSharePreviewSummary(text: String?, maxLength: Int = 120): String {
    val normalized = text
        ?.trim()
        ?.replace(Regex("\\s+"), " ")
        .orEmpty()
    if (normalized.isEmpty()) return ""
    if (maxLength <= 3 || normalized.length <= maxLength) return normalized
    return normalized.take(maxLength - 1).trimEnd() + "…"
}

@Suppress("DEPRECATION")
fun extractIncomingShare(intent: Intent?): IncomingShare? {
    if (intent == null) return null
    val action = intent.action
    if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null

    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
    val rawText = intent.getStringExtra(Intent.EXTRA_TEXT)
    val draftText = buildSharedDraftText(subject, rawText).ifBlank { null }

    val uris: List<Uri> = when (action) {
        Intent.ACTION_SEND -> {
            val single: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            }
            listOfNotNull(single)
        }
        Intent.ACTION_SEND_MULTIPLE -> {
            val list: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }
            list?.filterNotNull().orEmpty()
        }
        else -> emptyList()
    }

    if (draftText == null && uris.isEmpty()) return null
    return IncomingShare(text = draftText, imageUris = uris)
}