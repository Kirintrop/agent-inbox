package com.agentinbox.app.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.agentinbox.app.data.AuthConfig
import com.agentinbox.app.data.BridgeApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

private object UploadImageCache {
    private val cache = LruCache<String, ImageBitmap>(24)

    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    fun put(key: String, bitmap: ImageBitmap) {
        synchronized(cache) { cache.put(key, bitmap) }
    }
}

fun parseMessageAttachments(content: String): Pair<String, List<String>> {
    val marker = "[Attachments]"
    val idx = content.lastIndexOf(marker)
    if (idx < 0) return content to emptyList()

    val tail = content.substring(idx + marker.length).trim()
    val paths = tail.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith("- ") }
        .map { it.removePrefix("- ").trim() }
        .filter { it.isNotEmpty() }
        .toList()

    if (paths.isEmpty()) return content to emptyList()
    val body = content.substring(0, idx).trimEnd()
    return body to paths
}

private fun extractStoredFilename(path: String): String {
    return path.replace('\\', '/').substringAfterLast('/')
}

private fun displayAttachmentName(storedFilename: String): String {
    val parts = storedFilename.split("_", limit = 4)
    return if (parts.size == 4 && parts[0].length == 8 && parts[1].length == 6 && parts[2].length == 6) {
        parts[3]
    } else {
        storedFilename
    }
}

private fun isImageFilename(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in IMAGE_EXTENSIONS
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageAttachmentsView(
    attachmentPaths: List<String>,
    auth: AuthConfig?,
    modifier: Modifier = Modifier
) {
    if (attachmentPaths.isEmpty()) return

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var previewTitle by remember { mutableStateOf("") }

    if (previewBitmap != null) {
        Dialog(
            onDismissRequest = { previewBitmap = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewBitmap = null }
            ) {
                Image(
                    bitmap = previewBitmap!!,
                    contentDescription = previewTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { previewBitmap = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
            }
        }
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        attachmentPaths.forEach { rawPath ->
            val storedName = extractStoredFilename(rawPath)
            val label = displayAttachmentName(storedName)
            if (isImageFilename(storedName) && auth != null) {
                UploadThumbnailTile(
                    storedFilename = storedName,
                    label = label,
                    auth = auth,
                    onOpenPreview = { bmp ->
                        previewBitmap = bmp
                        previewTitle = label
                    }
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadThumbnailTile(
    storedFilename: String,
    label: String,
    auth: AuthConfig,
    onOpenPreview: (ImageBitmap) -> Unit
) {
    val cacheKey = "${auth.baseUrl}|$storedFilename"
    var bitmap by remember(cacheKey) { mutableStateOf(UploadImageCache.get(cacheKey)) }
    var failed by remember(cacheKey) { mutableStateOf(false) }

    LaunchedEffect(cacheKey) {
        if (bitmap != null) return@LaunchedEffect
        failed = false
        val loaded = runCatching {
            val bytes = BridgeApiClient.downloadUploadBytes(
                baseUrl = auth.baseUrl,
                accessToken = auth.accessToken,
                storedFilename = storedFilename
            )
            withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }.getOrNull()
        if (loaded != null) {
            UploadImageCache.put(cacheKey, loaded)
            bitmap = loaded
        } else {
            failed = true
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.width(128.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .width(128.dp)
                .height(96.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = bitmap != null) {
                    bitmap?.let(onOpenPreview)
                }
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                when {
                    bitmap != null -> {
                        Image(
                            bitmap = bitmap!!,
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    failed -> {
                        Icon(
                            imageVector = Icons.Default.BrokenImage,
                            contentDescription = label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}