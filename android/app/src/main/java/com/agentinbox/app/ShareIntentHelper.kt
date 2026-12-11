package com.agentinbox.app

import android.content.Intent
import android.net.Uri
import android.os.Build

data class IncomingShare(
    val text: String? = null,
    val imageUri: Uri? = null
)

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

@Suppress("DEPRECATION")
fun extractIncomingShare(intent: Intent?): IncomingShare? {
    if (intent == null || intent.action != Intent.ACTION_SEND) return null
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
    val rawText = intent.getStringExtra(Intent.EXTRA_TEXT)
    val draftText = buildSharedDraftText(subject, rawText).ifBlank { null }
    val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
    }
    if (draftText == null && streamUri == null) return null
    return IncomingShare(text = draftText, imageUri = streamUri)
}