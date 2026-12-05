package com.agentinbox.app.data

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class AppVersionInfo(
    @SerialName("version_code")
    val versionCode: Int,
    @SerialName("version_name")
    val versionName: String,
    @SerialName("apk_url")
    val apkUrl: String = "/api/v1/app/apk",
    @SerialName("size_bytes")
    val sizeBytes: Long = 0,
    val sha256: String = ""
)

object AppUpdater {
    suspend fun checkForUpdate(baseUrl: String): AppVersionInfo? = null

    suspend fun downloadApk(context: Context, baseUrl: String, info: AppVersionInfo): File {
        throw UnsupportedOperationException("Self-update is disabled in Play build")
    }

    fun launchInstaller(context: Context, apkFile: File) {
        // No-op in Play flavor
    }
}