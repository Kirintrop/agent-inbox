package com.agentinbox.app.data

import android.app.Activity
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

data class PlayUpdateUiState(
    val isSupported: Boolean = true,
    val availableVersionCode: Int? = null,
    val isDownloading: Boolean = false,
    val isDownloaded: Boolean = false,
    val message: String? = null
)

class PlayUpdateController(
    activity: ComponentActivity,
    private val onStateChanged: (PlayUpdateUiState) -> Unit
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(activity)
    private var latestUpdateInfo: AppUpdateInfo? = null
    private var state = PlayUpdateUiState(isSupported = true)

    private val updateLauncher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                updateState(state.copy(isDownloading = false))
            }
        }

    private val installStateListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.DOWNLOADING,
            InstallStatus.PENDING -> {
                updateState(state.copy(isDownloading = true, isDownloaded = false))
            }
            InstallStatus.DOWNLOADED -> {
                updateState(state.copy(isDownloading = false, isDownloaded = true))
            }
            InstallStatus.FAILED,
            InstallStatus.CANCELED -> {
                updateState(state.copy(isDownloading = false))
            }
            InstallStatus.INSTALLED -> {
                latestUpdateInfo = null
                updateState(PlayUpdateUiState(isSupported = true))
            }
            else -> Unit
        }
    }

    init {
        appUpdateManager.registerListener(installStateListener)
    }

    fun checkForUpdate(silent: Boolean) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                handleUpdateInfo(info, silent)
            }
            .addOnFailureListener { err ->
                Log.w(TAG, "Play in-app update check failed", err)
                if (!silent) {
                    updateState(state.copy(message = "Update check failed"))
                }
            }
    }

    fun onResume() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    latestUpdateInfo = info
                    updateState(
                        state.copy(
                            availableVersionCode = info.availableVersionCode(),
                            isDownloading = false,
                            isDownloaded = true
                        )
                    )
                }
            }
            .addOnFailureListener { err ->
                Log.d(TAG, "Play update resume check ignored: ${err.message}")
            }
    }

    fun startOrCompleteUpdate() {
        if (state.isDownloaded) {
            appUpdateManager.completeUpdate()
            return
        }
        val info = latestUpdateInfo
        if (info == null) {
            checkForUpdate(silent = false)
            return
        }
        val options = AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
        val started = runCatching {
            appUpdateManager.startUpdateFlowForResult(info, updateLauncher, options)
        }.onFailure { err ->
            Log.w(TAG, "Failed to start Play update flow", err)
            updateState(state.copy(isDownloading = false, message = "Failed to start update"))
        }.getOrDefault(false)
        if (started) {
            updateState(state.copy(isDownloading = true, message = null))
        }
    }

    fun clearMessage() {
        if (state.message != null) {
            updateState(state.copy(message = null))
        }
    }

    fun destroy() {
        appUpdateManager.unregisterListener(installStateListener)
    }

    private fun handleUpdateInfo(info: AppUpdateInfo, silent: Boolean) {
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            latestUpdateInfo = info
            updateState(
                state.copy(
                    availableVersionCode = info.availableVersionCode(),
                    isDownloading = false,
                    isDownloaded = true,
                    message = null
                )
            )
            return
        }
        val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
        if (available) {
            latestUpdateInfo = info
            updateState(
                state.copy(
                    availableVersionCode = info.availableVersionCode(),
                    isDownloading = false,
                    isDownloaded = false,
                    message = null
                )
            )
        } else {
            latestUpdateInfo = null
            updateState(
                state.copy(
                    availableVersionCode = null,
                    isDownloading = false,
                    isDownloaded = false,
                    message = if (!silent) "Already up to date" else state.message
                )
            )
        }
    }

    private fun updateState(next: PlayUpdateUiState) {
        state = next
        onStateChanged(next)
    }

    companion object {
        private const val TAG = "PlayUpdateController"
    }
}