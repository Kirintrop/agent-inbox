package com.agentinbox.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("UploadItem")
data class UploadItem(
    val filename: String,
    val path: String = "",
    val size: Long = 0L,
    @SerialName("updated_at")
    val updatedAt: String = ""
)

@Serializable
@SerialName("UploadListResponse")
data class UploadListResponse(
    val items: List<UploadItem> = emptyList(),
    @SerialName("total_count")
    val totalCount: Int = 0,
    @SerialName("total_bytes")
    val totalBytes: Long = 0L
)

@Serializable
@SerialName("UploadDeleteResponse")
data class UploadDeleteResponse(
    val filename: String,
    val deleted: Boolean = false,
    @SerialName("freed_bytes")
    val freedBytes: Long = 0L
)

@Serializable
@SerialName("UploadCleanupResponse")
data class UploadCleanupResponse(
    @SerialName("dry_run")
    val dryRun: Boolean = false,
    @SerialName("older_than_days")
    val olderThanDays: Int = 30,
    @SerialName("deleted_files")
    val deletedFiles: List<String> = emptyList(),
    @SerialName("deleted_count")
    val deletedCount: Int = 0,
    @SerialName("freed_bytes")
    val freedBytes: Long = 0L
)