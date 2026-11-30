package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.example.data.local.NgaoDatabase
import com.example.data.local.ScanLogEntity
import com.example.data.preferences.SettingsDataStore
import com.example.vpn.NgaoVpnService
import com.example.worker.AutoCleanWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Automatically resumes Meng Security background services (AutoCleanWorker,
 * MemoryMonitorService, and previously consented VPN Shield) after Android boots
 * or when the app is updated.
 */
class BootAutoStartReceiver : BroadcastReceiver() {

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                NotificationHelper.ensureChannels(appContext)
                val settings = SettingsDataStore(appContext).settingsFlow.first()

                // 1. Re-schedule WorkManager background auto-clean & thermal/security guard
                if (settings.autoCleanEnabled || settings.backgroundGuardEnabled) {
                    AutoCleanWorker.schedule(
                        appContext,
                        enabled = true,
                        intervalHours = settings.autoCleanIntervalHours,
                    )
                }

                // 2. Restart RAM Process Monitor Foreground Service if background guard is enabled
                if (settings.backgroundGuardEnabled) {
                    try {
                        MemoryMonitorService.startService(appContext)
                    } catch (_: Throwable) {
                    }
                }

                // 3. Resume VPN Shield if previously enabled and user already granted VPN consent
                if (VpnService.prepare(appContext) == null) {
                    if (settings.adBlockerEnabled) {
                        try {
                            NgaoVpnService.startAdBlocker(appContext)
                        } catch (_: Throwable) {
                        }
                    } else if (settings.appFirewallEnabled) {
                        val blocked = NgaoDatabase.getInstance(appContext)
                            .appRuleDao()
                            .getDataBlockedApps()
                            .map { it.packageName }
                        if (blocked.isNotEmpty()) {
                            try {
                                NgaoVpnService.startAppFirewall(appContext, blocked)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }

                NgaoDatabase.getInstance(appContext).scanLogDao().insertLog(
                    ScanLogEntity(
                        category = "AUTO_CLEAN",
                        title = "Background Guard Auto-Started",
                        summary = "Meng Security background protection resumed automatically on Android system startup.",
                    )
                )
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
