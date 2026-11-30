package com.example.worker

import android.content.Context
import android.net.VpnService
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.NgaoDatabase
import com.example.data.local.ScanLogEntity
import com.example.data.preferences.SettingsDataStore
import com.example.system.DeviceTelemetryEngine
import com.example.system.NotificationHelper
import com.example.system.SecurityAuditEngine
import com.example.system.SystemCleanerEngine
import com.example.system.formatBytes
import com.example.vpn.NgaoVpnService
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AutoCleanWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val settingsStore = SettingsDataStore(context)
        val settings = settingsStore.settingsFlow.first()
        val db = NgaoDatabase.getInstance(context)

        val telemetryEngine = DeviceTelemetryEngine(context)
        val cleanerEngine = SystemCleanerEngine(context)
        val securityEngine = SecurityAuditEngine(context)

        val telemetry = telemetryEngine.snapshot(settings.overheatThresholdC)
        val audit = securityEngine.runFullSecurityAudit()
        val cleanup = cleanerEngine.performCleanup(audit.apps.map { it.packageName })

        settingsStore.addCleanedBytes(cleanup.bytesFreed)

        // Check overheating condition and trigger auto-protection + alert
        var dataThrottled = false
        if (telemetry.batteryTempC >= settings.overheatThresholdC) {
            if (settings.autoThermalDataThrottle && VpnService.prepare(context) == null) {
                val blockedApps = db.appRuleDao().getDataBlockedApps().map { it.packageName }
                if (blockedApps.isNotEmpty()) {
                    NgaoVpnService.startAppFirewall(context, blockedApps)
                    dataThrottled = true
                }
            }
            NotificationHelper.sendThermalAlert(context, telemetry.batteryTempC, dataThrottled)
        }

        // Send security alert if high-risk apps or insecure device posture detected
        val insecureChecks = audit.postureChecks.count { !it.isSecure }
        if (audit.highRiskCount > 0 || insecureChecks > 0) {
            NotificationHelper.sendSecurityAlert(
                context = context,
                title = "Tahadhari ya Usalama — Meng Security",
                message = "Imegundua programu ${audit.highRiskCount} zenye hatari na mipangilio $insecureChecks ya kukagua."
            )
        } else {
            NotificationHelper.sendAutoCleanSummary(
                context = context,
                bytesFreed = cleanup.bytesFreed,
                trimmedApps = cleanup.backgroundAppsTrimmed,
            )
        }

        db.scanLogDao().insertLog(
            ScanLogEntity(
                category = "AUTO_CLEAN",
                title = "Usafishaji Kiotomatiki (Background)",
                summary = "Cache ${formatBytes(cleanup.bytesFreed)} zimesafishwa, programu ${cleanup.backgroundAppsTrimmed} zimepunguzwa, joto ${String.format("%.1f", telemetry.batteryTempC)}°C.",
                threatsFound = audit.highRiskCount,
                cleanedBytes = cleanup.bytesFreed,
                temperatureC = telemetry.batteryTempC,
            )
        )

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "ngaoguard_periodic_autoclean"

        fun schedule(context: Context, enabled: Boolean, intervalHours: Int) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val safeHours = intervalHours.coerceAtLeast(1).toLong()
            val request = PeriodicWorkRequestBuilder<AutoCleanWorker>(safeHours, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
