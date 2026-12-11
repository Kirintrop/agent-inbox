package com.agentinbox.app.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.agentinbox.app.data.AppStore
import com.agentinbox.app.data.BridgeApiClient
import com.agentinbox.app.data.ThreadStatePatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class InboxWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = InboxWidget()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ARCHIVE_THREAD) {
            val threadId = intent.getStringExtra(EXTRA_THREAD_ID)
            if (!threadId.isNullOrBlank()) {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        archiveThreadFromWidget(appContext, threadId)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    private suspend fun archiveThreadFromWidget(context: Context, threadId: String) {
        val store = AppStore(context)
        val auth = store.getAuthOnce() ?: return
        val prevCached = store.getCachedThreadsOnce()
        val prevStats = store.getCachedThreadStatsOnce()
        val targetThread = prevCached.firstOrNull { it.id == threadId }

        val optimistic = prevCached.map {
            if (it.id == threadId) it.copy(archived = true) else it
        }
        store.saveCachedThreads(optimistic)
        applyOptimisticArchiveToStats(prevStats, targetThread)?.let {
            store.saveCachedThreadStats(it)
        }
        InboxWidget.refreshAll(context)

        val result = runCatching {
            BridgeApiClient.patchThreadState(
                baseUrl = auth.baseUrl,
                accessToken = auth.accessToken,
                threadId = threadId,
                patch = ThreadStatePatch(archived = true)
            )
        }

        result.onSuccess { updated ->
            val current = store.getCachedThreadsOnce()
            val synced = current.map {
                if (it.id == updated.id) updated else it
            }
            store.saveCachedThreads(synced)
            runCatching {
                BridgeApiClient.getThreadStats(
                    baseUrl = auth.baseUrl,
                    accessToken = auth.accessToken
                )
            }.getOrNull()?.let { freshStats ->
                store.saveCachedThreadStats(freshStats)
            }
            InboxWidget.refreshAll(context)
        }.onFailure {
            store.saveCachedThreads(prevCached)
            prevStats?.let { store.saveCachedThreadStats(it) }
            InboxWidget.refreshAll(context)
        }
    }



    companion object {
        const val ACTION_ARCHIVE_THREAD = "com.agentinbox.app.widget.ACTION_ARCHIVE_THREAD"
        const val EXTRA_THREAD_ID = "thread_id"
    }
}