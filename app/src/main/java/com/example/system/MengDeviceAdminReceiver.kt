package com.example.system

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.NgaoDatabase
import com.example.data.local.ScanLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Android Device Administrator Receiver granting Meng Security system-level authority:
 * - Instant screen lock enforcement (lockNow)
 * - System-wide camera hardware privacy lock
 * - Failed unlock attempt detection & security alerting
 */
class MengDeviceAdminReceiver : DeviceAdminReceiver() {

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        logEvent(
            context = context,
            title = "Mamlaka ya Mfumo Imewashwa / Device Admin Enabled",
            summary = "Meng Security sasa ina mamlaka ya Device Administrator kwenye Android.",
        )
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        logEvent(
            context = context,
            title = "Mamlaka ya Mfumo Imezimwa / Device Admin Disabled",
            summary = "Mamlaka ya Device Administrator ya Meng Security yameondolewa.",
        )
    }

    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        NotificationHelper.sendSecurityAlert(
            context = context,
            title = "Tahadhari ya Kufungua Simu — Meng Security",
            message = "Jaribio lisilofanikiwa la kufungua skrini limegunduliwa kwenye kifaa hiki.",
        )
        logEvent(
            context = context,
            title = "Jaribio la Nenosiri Lililoshindwa",
            summary = "Mtu alijaribu kufungua simu kwa PIN/nenosiri lisilo sahihi.",
            threatsFound = 1,
        )
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent) {
        super.onPasswordSucceeded(context, intent)
    }

    private fun logEvent(
        context: Context,
        title: String,
        summary: String,
        threatsFound: Int = 0,
    ) {
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                NgaoDatabase.getInstance(context.applicationContext).scanLogDao().insertLog(
                    ScanLogEntity(
                        category = "SECURITY",
                        title = title,
                        summary = summary,
                        threatsFound = threatsFound,
                    )
                )
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
