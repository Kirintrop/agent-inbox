package com.agentinbox.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.agentinbox.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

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
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(baseUrl: String): AppVersionInfo? = withContext(Dispatchers.IO) {
        val normalized = BridgeApiClient.normalizeBaseUrl(baseUrl)
        val request = Request.Builder()
            .url("$normalized/api/v1/app/version")
            .get()
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body?.string().orEmpty()
            val info = json.decodeFromString(AppVersionInfo.serializer(), body)
            if (info.versionCode > BuildConfig.VERSION_CODE) info else null
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isValidApkFile(file: File, info: AppVersionInfo): Boolean {
        if (!file.isFile || file.length() <= 0L) return false
        if (info.sizeBytes > 0L && file.length() != info.sizeBytes) return false
        if (info.sha256.isNotBlank()) {
            val actual = computeSha256(file)
            if (!actual.equals(info.sha256, ignoreCase = true)) return false
        }
        return true
    }

    suspend fun downloadApk(context: Context, baseUrl: String, info: AppVersionInfo): File =
        withContext(Dispatchers.IO) {
            val normalized = BridgeApiClient.normalizeBaseUrl(baseUrl)
            val fullUrl = if (info.apkUrl.startsWith("http://") || info.apkUrl.startsWith("https://")) {
                info.apkUrl
            } else {
                "$normalized${info.apkUrl}"
            }

            val fileName = "agent-inbox-v${info.versionCode}.apk"
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, fileName)
            val partFile = File(updatesDir, "$fileName.part")

            if (isValidApkFile(outFile, info)) {
                return@withContext outFile
            }
            if (outFile.exists()) outFile.delete()
            if (partFile.exists()) partFile.delete()

            val request = Request.Builder()
                .url(fullUrl)
                .header("Accept-Encoding", "identity")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw ApiException(resp.code, "APK download failed: HTTP ${resp.code}")
                }
                val body = resp.body ?: throw ApiException(0, "Empty APK response")
                body.byteStream().use { input ->
                    partFile.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
            }

            if (!isValidApkFile(partFile, info)) {
                val actualSize = if (partFile.exists()) partFile.length() else 0L
                partFile.delete()
                throw ApiException(
                    0,
                    "Downloaded APK verification failed (size=$actualSize, expected=${info.sizeBytes})"
                )
            }

            if (!partFile.renameTo(outFile)) {
                partFile.copyTo(outFile, overwrite = true)
                partFile.delete()
            }
            outFile
        }

    fun launchInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}