package com.agentinbox.app.data

import androidx.activity.ComponentActivity

data class PlayUpdateUiState(
    val isSupported: Boolean = false,
    val availableVersionCode: Int? = null,
    val isDownloading: Boolean = false,
    val isDownloaded: Boolean = false,
    val message: String? = null
)

class PlayUpdateController(
    @Suppress("UNUSED_PARAMETER") activity: ComponentActivity,
    @Suppress("UNUSED_PARAMETER") onStateChanged: (PlayUpdateUiState) -> Unit
) {
    fun checkForUpdate(@Suppress("UNUSED_PARAMETER") silent: Boolean) {}
    fun onResume() {}
    fun startOrCompleteUpdate() {}
    fun clearMessage() {}
    fun destroy() {}
}