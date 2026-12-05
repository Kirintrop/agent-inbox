package com.agentinbox.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.agentinbox.app.data.ThemeMode
import com.agentinbox.app.ui.InboxScreen
import com.agentinbox.app.ui.InboxViewModel
import com.agentinbox.app.ui.PairingScreen
import com.agentinbox.app.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val viewModel: InboxViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val useDarkTheme = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val colors = if (useDarkTheme) darkColorScheme() else lightColorScheme()
            var showSettings by rememberSaveable { mutableStateOf(false) }

            MaterialTheme(colorScheme = colors) {
                when {
                    state.isInitializing -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.auth == null -> {
                        showSettings = false
                        PairingScreen(
                            initialUrl = state.savedBaseUrl,
                            isLoading = state.isPairing,
                            errorMessage = state.errorMessage,
                            onQrScanned = { viewModel.pairWithQrPayload(it) },
                            onManualConnect = { url, token -> viewModel.pairManual(url, token) },
                            onStartDemo = { viewModel.enterDemoMode() }
                        )
                    }
                    showSettings -> {
                        SettingsScreen(
                            state = state,
                            onBack = { showSettings = false },
                            onThemeModeChange = { viewModel.updateThemeMode(it) },
                            onShowThreadAvatarsChange = { viewModel.updateShowThreadAvatars(it) },
                            onSnippetMaxLinesChange = { viewModel.updateSnippetMaxLines(it) },
                            onDefaultAgentChange = { viewModel.updateDefaultAgent(it) },
                            onDefaultWorkspaceChange = { viewModel.updateDefaultWorkspace(it) },
                            onBrowseWorkspaces = { viewModel.browseWorkspaces(it) },
                            onUpsertWorkspace = { path, alias, pinned, markUsed ->
                                viewModel.upsertSavedWorkspace(path, alias, pinned, markUsed)
                            },
                            onToggleWorkspacePin = { viewModel.toggleWorkspacePin(it) },
                            onRemoveWorkspace = { viewModel.removeSavedWorkspace(it) },
                            onShortcutsChange = { viewModel.updateReplyShortcuts(it) },
                            onShortcutsPerRowChange = { viewModel.updateShortcutsPerRow(it) },
                            onCheckUpdate = { viewModel.checkForUpdate(silent = false) },
                            onInstallUpdate = { viewModel.installUpdate() },
                            onDisconnect = {
                                showSettings = false
                                viewModel.disconnect()
                            },
                            onClearError = { viewModel.clearError() }
                        )
                    }
                    else -> {
                        InboxScreen(
                            state = state,
                            onRefresh = { viewModel.refreshThreads() },
                            onDisconnect = { viewModel.disconnect() },
                            onOpenSettings = { showSettings = true },
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onFilterChange = { viewModel.updateFilter(it) },
                            onSelectThread = { viewModel.selectThread(it) },
                            onToggleStar = { viewModel.toggleStar(it) },
                            onToggleUnread = { viewModel.toggleUnread(it) },
                            onToggleArchive = { viewModel.toggleArchive(it) },
                            onClearError = { viewModel.clearError() },
                            onCheckUpdate = { viewModel.checkForUpdate(silent = false) },
                            onInstallUpdate = { viewModel.installUpdate() },
                            onSendReply = { text, clearDraft -> viewModel.sendReply(text, clearDraft) },
                            onDraftChange = { threadId, text -> viewModel.updateDraft(threadId, text) },
                            onCancelRun = { viewModel.cancelActiveRun() },
                            onRewindMessage = { msgId, inclusive -> viewModel.rewindToMessage(msgId, inclusive) },
                            onReloadThread = { viewModel.refreshThreads() },
                            onLoadModels = { viewModel.loadModels(it) },
                            onOpenNewSession = { viewModel.openNewSession() },
                            onCreateSession = { agent, prompt, ws, model, ctxLen, reasoning, clearDraft ->
                                viewModel.createNewSession(agent, prompt, ws, model, ctxLen, reasoning, clearDraft)
                            },
                            onUpdateShortcuts = { viewModel.updateReplyShortcuts(it) },
                            onUploadAttachment = { viewModel.uploadAttachment(it) },
                            onRemoveAttachment = { viewModel.removeAttachment(it) },
                            onBrowseWorkspaces = { viewModel.browseWorkspaces(it) },
                            onUpsertWorkspace = { path, alias, pinned, markUsed ->
                                viewModel.upsertSavedWorkspace(path, alias, pinned, markUsed)
                            },
                            onToggleWorkspacePin = { viewModel.toggleWorkspacePin(it) },
                            onRemoveWorkspace = { viewModel.removeSavedWorkspace(it) }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.uiState.value.auth != null) {
            viewModel.refreshThreads()
            viewModel.syncPreferencesFromServer()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val threadId = intent?.getStringExtra("thread_id")
        if (!threadId.isNullOrBlank()) {
            viewModel.selectThread(threadId)
        }
    }
}