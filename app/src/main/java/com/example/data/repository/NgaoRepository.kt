package com.example.data.repository

import android.content.Context
import com.example.data.local.AppRuleEntity
import com.example.data.local.BlockedDomainEntity
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.NgaoDatabase
import com.example.data.local.ScanLogEntity
import com.example.data.preferences.NgaoSettings
import com.example.data.preferences.SettingsDataStore
import com.example.system.CleanupResult
import com.example.system.DeviceTelemetry
import com.example.system.DeviceTelemetryEngine
import com.example.system.SecurityAuditEngine
import com.example.system.SecurityAuditReport
import com.example.system.SystemCleanerEngine
import com.example.system.TurboDownloadEngine
import com.example.vpn.AdBlockList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class NgaoRepository(private val context: Context) {

    private val database = NgaoDatabase.getInstance(context)
    private val scanLogDao = database.scanLogDao()
    private val appRuleDao = database.appRuleDao()
    private val blockedDomainDao = database.blockedDomainDao()
    private val downloadTaskDao = database.downloadTaskDao()

    val settingsStore = SettingsDataStore(context)
    val telemetryEngine = DeviceTelemetryEngine(context)
    val cleanerEngine = SystemCleanerEngine(context)
    val securityEngine = SecurityAuditEngine(context)
    val downloadEngine = TurboDownloadEngine(context, downloadTaskDao)

    val settingsFlow: Flow<NgaoSettings> = settingsStore.settingsFlow
    val recentLogsFlow: Flow<List<ScanLogEntity>> = scanLogDao.observeRecentLogs()
    val appRulesFlow: Flow<List<AppRuleEntity>> = appRuleDao.observeAllRules()
    val blockedDomainsFlow: Flow<List<BlockedDomainEntity>> = blockedDomainDao.observeAllDomains()
    val downloadsFlow: Flow<List<DownloadTaskEntity>> = downloadTaskDao.observeDownloads()

    suspend fun ensureSeededBlocklist() = withContext(Dispatchers.IO) {
        val entities = AdBlockList.defaultBlockedDomains.map { (domain, category) ->
            BlockedDomainEntity(
                domain = domain,
                category = category,
                isCustom = false,
                enabled = true,
            )
        }
        blockedDomainDao.insertDomains(entities)
    }

    suspend fun readTelemetry(overheatThresholdC: Float): DeviceTelemetry =
        withContext(Dispatchers.IO) {
            telemetryEngine.snapshot(overheatThresholdC)
        }

    suspend fun runSecurityAudit(): SecurityAuditReport = withContext(Dispatchers.IO) {
        val report = securityEngine.runFullSecurityAudit()
        settingsStore.recordSecurityScanTimestamp()
        report
    }

    suspend fun runCleanup(packages: List<String>): CleanupResult = withContext(Dispatchers.IO) {
        val result = cleanerEngine.performCleanup(packages)
        settingsStore.addCleanedBytes(result.bytesFreed)
        result
    }

    suspend fun insertLog(log: ScanLogEntity) = withContext(Dispatchers.IO) {
        scanLogDao.insertLog(log)
    }

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        scanLogDao.clearAllLogs()
    }

    suspend fun toggleAppDataBlocked(packageName: String, appName: String, blocked: Boolean) =
        withContext(Dispatchers.IO) {
            val existing = appRuleDao.getRule(packageName)
            appRuleDao.upsertRule(
                AppRuleEntity(
                    packageName = packageName,
                    appName = appName,
                    isDataBlocked = blocked,
                    isBiometricLocked = existing?.isBiometricLocked ?: false,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }

    suspend fun toggleAppBiometricLock(packageName: String, appName: String, locked: Boolean) =
        withContext(Dispatchers.IO) {
            val existing = appRuleDao.getRule(packageName)
            appRuleDao.upsertRule(
                AppRuleEntity(
                    packageName = packageName,
                    appName = appName,
                    isDataBlocked = existing?.isDataBlocked ?: false,
                    isBiometricLocked = locked,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }

    suspend fun addCustomBlockedDomain(rawDomain: String) = withContext(Dispatchers.IO) {
        val cleaned = rawDomain.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .trim()
        if (cleaned.contains(".") && cleaned.length >= 4) {
            blockedDomainDao.upsertDomain(
                BlockedDomainEntity(
                    domain = cleaned,
                    category = "Custom",
                    isCustom = true,
                    enabled = true,
                )
            )
        }
    }

    suspend fun toggleDomainEnabled(domain: BlockedDomainEntity) = withContext(Dispatchers.IO) {
        blockedDomainDao.upsertDomain(domain.copy(enabled = !domain.enabled))
    }

    suspend fun deleteCustomDomain(domain: String) = withContext(Dispatchers.IO) {
        blockedDomainDao.deleteCustomDomain(domain)
    }

    suspend fun getDataBlockedPackages(): List<String> = withContext(Dispatchers.IO) {
        appRuleDao.getDataBlockedApps().map { it.packageName }
    }
}
