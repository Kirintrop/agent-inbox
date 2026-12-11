package com.agentinbox.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeviceInfo(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("device_name")
    val deviceName: String,
    val sub: String = "mobile",
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("expires_at")
    val expiresAt: String,
    @SerialName("last_seen_at")
    val lastSeenAt: String? = null,
    val revoked: Boolean = false,
    @SerialName("revoked_at")
    val revokedAt: String? = null,
    @SerialName("is_current")
    val isCurrent: Boolean = false
)

@Serializable
data class DeviceListResponse(
    val items: List<DeviceInfo> = emptyList(),
    val total: Int = 0
)

@Serializable
data class DeviceRevokeResponse(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("device_name")
    val deviceName: String,
    val revoked: Boolean = true,
    @SerialName("revoked_at")
    val revokedAt: String = ""
)