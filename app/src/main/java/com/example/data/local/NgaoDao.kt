package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanLogDao {
    @Query("SELECT * FROM scan_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentLogs(): Flow<List<ScanLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ScanLogEntity)

    @Query("DELETE FROM scan_logs")
    suspend fun clearAllLogs()
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE isDataBlocked = 1")
    suspend fun getDataBlockedApps(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE isBiometricLocked = 1")
    suspend fun getBiometricLockedApps(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :pkg LIMIT 1")
    suspend fun getRule(pkg: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)
}

@Dao
interface BlockedDomainDao {
    @Query("SELECT * FROM blocked_domains ORDER BY isCustom DESC, blockedHits DESC, domain ASC")
    fun observeAllDomains(): Flow<List<BlockedDomainEntity>>

    @Query("SELECT domain FROM blocked_domains WHERE enabled = 1")
    suspend fun getEnabledDomains(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDomains(domains: List<BlockedDomainEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDomain(domain: BlockedDomainEntity)

    @Query("UPDATE blocked_domains SET blockedHits = blockedHits + 1 WHERE domain = :domain")
    suspend fun incrementHit(domain: String)

    @Query("DELETE FROM blocked_domains WHERE domain = :domain AND isCustom = 1")
    suspend fun deleteCustomDomain(domain: String)
}

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: DownloadTaskEntity): Long

    @Query(
        """
        UPDATE download_tasks
        SET fileName = :fileName,
            mimeType = :mimeType,
            localPath = :localPath,
            totalBytes = :totalBytes,
            downloadedBytes = :downloadedBytes,
            speedBytesPerSec = :speedBytesPerSec,
            supportsResume = :supportsResume,
            status = :status,
            errorMessage = :errorMessage
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        fileName: String,
        mimeType: String,
        localPath: String,
        totalBytes: Long,
        downloadedBytes: Long,
        speedBytesPerSec: Long,
        supportsResume: Boolean,
        status: String,
        errorMessage: String?,
    )

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
