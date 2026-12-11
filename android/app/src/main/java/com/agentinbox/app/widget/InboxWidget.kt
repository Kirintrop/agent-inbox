package com.agentinbox.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.agentinbox.app.MainActivity
import com.agentinbox.app.R
import com.agentinbox.app.data.AppStore
import com.agentinbox.app.data.BridgeApiClient
import com.agentinbox.app.data.ThreadStatsResponse
import com.agentinbox.app.data.ThreadSummary
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class InboxWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = AppStore(context)
        val initialThreads = runCatching {
            store.getCachedThreadsOnce()
        }.getOrDefault(emptyList())
        val initialStats = runCatching {
            store.getCachedThreadStatsOnce()
        }.getOrNull()
        val freshStats = runCatching {
            val auth = store.getAuthOnce() ?: return@runCatching null
            BridgeApiClient.getThreadStats(
                baseUrl = auth.baseUrl,
                accessToken = auth.accessToken
            )
        }.getOrNull()
        if (freshStats != null) {
            runCatching { store.saveCachedThreadStats(freshStats) }
        }
        val resolvedInitialStats = freshStats ?: initialStats

        provideContent {
            val allThreadsState = store.cachedThreadsFlow.collectAsState(initial = initialThreads)
            val statsState = store.cachedThreadStatsFlow.collectAsState(initial = resolvedInitialStats)
            val threads = allThreadsState.value.filter { !it.archived }.take(20)
            GlanceTheme {
                WidgetContent(
                    context = context,
                    threads = threads,
                    stats = statsState.value,
                    allThreads = allThreadsState.value
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        context: Context,
        threads: List<ThreadSummary>,
        stats: ThreadStatsResponse?,
        allThreads: List<ThreadSummary>
    ) {
        val badges = resolveWidgetBadges(stats = stats, fallbackThreads = allThreads)
        val runningBadgeText = formatWidgetBadgeCount(badges.runningCount)
        val unreadBadgeText = formatWidgetBadgeCount(badges.unreadCount)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(20.dp)
        ) {
            // Gmail-style Material You header bar with custom AI icon
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(GlanceTheme.colors.primaryContainer)
                    .clickable(actionStartActivity(openAppIntent))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_ai),
                    contentDescription = context.getString(R.string.widget_title),
                    modifier = GlanceModifier.size(24.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = context.getString(R.string.widget_title),
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                if (runningBadgeText.isNotEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .background(GlanceTheme.colors.tertiaryContainer)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = context.getString(R.string.widget_running_badge, runningBadgeText),
                            style = TextStyle(
                                color = GlanceTheme.colors.onTertiaryContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
                if (runningBadgeText.isNotEmpty() && unreadBadgeText.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }
                if (unreadBadgeText.isNotEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .background(GlanceTheme.colors.primary)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = unreadBadgeText,
                            style = TextStyle(
                                color = GlanceTheme.colors.onPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            if (threads.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openAppIntent))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = context.getString(R.string.widget_empty),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    )
                }
            } else {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    items(threads, itemId = { it.id.hashCode().toLong() }) { thread ->
                        val itemIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("thread_id", thread.id)
                        }
                        val archiveIntent = Intent(context, InboxWidgetReceiver::class.java).apply {
                            action = InboxWidgetReceiver.ACTION_ARCHIVE_THREAD
                            data = Uri.parse("agentinbox://archive/${Uri.encode(thread.id)}")
                            putExtra(InboxWidgetReceiver.EXTRA_THREAD_ID, thread.id)
                        }
                        val badgeColor = agentBadgeColor(thread.agent)
                        val badgeInitial = agentInitial(thread.agent)
                        val timeText = formatWidgetTime(thread.updatedAt)

                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .clickable(actionStartActivity(itemIntent)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Circular agent avatar badge
                                    Box(
                                        modifier = GlanceModifier
                                            .size(34.dp)
                                            .background(ColorProvider(badgeColor))
                                            .cornerRadius(17.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = badgeInitial,
                                            style = TextStyle(
                                                color = ColorProvider(Color.White),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    Spacer(modifier = GlanceModifier.width(10.dp))
                                    Column(modifier = GlanceModifier.defaultWeight()) {
                                        Row(
                                            modifier = GlanceModifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = thread.title.ifBlank { thread.id },
                                                maxLines = 1,
                                                modifier = GlanceModifier.defaultWeight(),
                                                style = TextStyle(
                                                    color = GlanceTheme.colors.onSurface,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (thread.unread) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                            if (timeText.isNotEmpty()) {
                                                Spacer(modifier = GlanceModifier.width(6.dp))
                                                Text(
                                                    text = timeText,
                                                    maxLines = 1,
                                                    style = TextStyle(
                                                        color = GlanceTheme.colors.onSurfaceVariant,
                                                        fontSize = 11.sp
                                                    )
                                                )
                                            }
                                        }
                                        if (thread.snippet.isNotBlank()) {
                                            Spacer(modifier = GlanceModifier.height(2.dp))
                                            Text(
                                                text = thread.snippet,
                                                maxLines = 1,
                                                style = TextStyle(
                                                    color = GlanceTheme.colors.onSurfaceVariant,
                                                    fontSize = 12.sp
                                                )
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = GlanceModifier.width(4.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .size(40.dp)
                                        .cornerRadius(20.dp)
                                        .clickable(actionSendBroadcast(archiveIntent)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_archive),
                                        contentDescription = context.getString(R.string.archive),
                                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                                        modifier = GlanceModifier.size(20.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(GlanceTheme.colors.surfaceVariant)
                            ) {}
                        }
                    }
                }
            }
        }
    }

    private fun agentBadgeColor(agent: String): Color = when (agent) {
        "agy" -> Color(0xFF2563EB)
        "hermes" -> Color(0xFF7C3AED)
        "opencode" -> Color(0xFF00897B)
        "codex" -> Color(0xFF059669)
        "claude_code" -> Color(0xFFD97706)
        else -> Color(0xFF475569)
    }

    private fun agentInitial(agent: String): String = when (agent) {
        "agy" -> "A"
        "hermes" -> "H"
        "opencode" -> "O"
        "codex" -> "X"
        "claude_code" -> "C"
        else -> agent.firstOrNull()?.uppercase() ?: "?"
    }

    private fun formatWidgetTime(iso: String): String {
        if (iso.isBlank()) return ""
        val instant = runCatching { OffsetDateTime.parse(iso).toInstant() }
            .recoverCatching { Instant.parse(iso) }
            .getOrNull()
        if (instant != null) {
            return instant.atZone(ZoneId.systemDefault()).format(widgetTimeFormatter)
        }
        return if (iso.length >= 16) iso.substring(11, 16) else ""
    }

    companion object {
        private val widgetTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd HH:mm")

        suspend fun refreshAll(context: Context) {
            runCatching {
                InboxWidget().updateAll(context)
            }
        }
    }
}