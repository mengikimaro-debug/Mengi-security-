package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_logs")
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String, // "SECURITY", "CLEANUP", "THERMAL", "AUTO_CLEAN", "VPN", "DOWNLOAD"
    val title: String,
    val summary: String,
    val threatsFound: Int = 0,
    val cleanedBytes: Long = 0L,
    val temperatureC: Float = 0f,
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isDataBlocked: Boolean = false,
    val isBiometricLocked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "blocked_domains")
data class BlockedDomainEntity(
    @PrimaryKey val domain: String,
    val category: String = "Matangazo",
    val isCustom: Boolean = false,
    val enabled: Boolean = true,
    val blockedHits: Int = 0,
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val localPath: String = "",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val threadCount: Int = 8,
    val supportsResume: Boolean = false,
    val status: String = "QUEUED", // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
