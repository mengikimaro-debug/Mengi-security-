package com.example.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_SECURITY = "ngaoguard_security_alerts"
    const val CHANNEL_THERMAL = "ngaoguard_thermal_alerts"
    const val CHANNEL_VPN = "ngaoguard_vpn_shield"
    const val CHANNEL_MEMORY = "meng_memory_monitor"

    const val NOTIF_ID_SECURITY = 1001
    const val NOTIF_ID_THERMAL = 1002
    const val NOTIF_ID_AUTOCLEAN = 1003
    const val NOTIF_ID_VPN = 1004
    const val NOTIF_ID_MEMORY_MONITOR = 1005
    const val NOTIF_ID_MEMORY_ALERT = 1006

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val securityChannel = NotificationChannel(
                CHANNEL_SECURITY,
                context.getString(R.string.notif_channel_security),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Tahadhari za papo hapo endapo hatari ya kiusalama itagundulika."
            }

            val thermalChannel = NotificationChannel(
                CHANNEL_THERMAL,
                context.getString(R.string.notif_channel_thermal),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Onyo la joto kali la processor na mapendekezo ya kupoza simu."
            }

            val vpnChannel = NotificationChannel(
                CHANNEL_VPN,
                context.getString(R.string.notif_channel_vpn),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hali ya Ngao ya VPN ya kuzuia matangazo na data."
            }

            val memoryChannel = NotificationChannel(
                CHANNEL_MEMORY,
                context.getString(R.string.notif_channel_memory),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ufuatiliaji wa moja kwa moja wa RAM na kitufe cha Boost."
            }

            nm.createNotificationChannel(securityChannel)
            nm.createNotificationChannel(thermalChannel)
            nm.createNotificationChannel(vpnChannel)
            nm.createNotificationChannel(memoryChannel)
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendSecurityAlert(context: Context, title: String, message: String) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_SECURITY)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(launchMainPendingIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_SECURITY, notification)
    }

    fun sendThermalAlert(context: Context, tempC: Float, dataThrottled: Boolean) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val actionMsg = if (dataThrottled) {
            "Kizuia data cha dharura kimewashwa kiotomatiki. Punguza mwangaza na acha simu ipumzike."
        } else {
            "Funga programu nzito, ondoa chaja, na punguza mwangaza ili kupoza processor haraka."
        }
        val body = "Joto la simu limefikia ${String.format("%.1f", tempC)}°C! $actionMsg"
        val notification = NotificationCompat.Builder(context, CHANNEL_THERMAL)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Onyo la Joto Kali — Meng Security")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(launchMainPendingIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_THERMAL, notification)
    }

    fun sendHighMemoryAlert(
        context: Context,
        ramPercent: Int,
        highMemProcesses: Int,
        availBytes: Long,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val boostIntent = Intent(context, MemoryMonitorService::class.java).apply {
            action = MemoryMonitorService.ACTION_BOOST_NOW
        }
        val boostPending = PendingIntent.getService(
            context,
            2002,
            boostIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = "RAM imefikia $ramPercent% (Huru ${formatBytes(availBytes)}). Michakato $highMemProcesses inatumia kumbukumbu kubwa. Gusa Boost RAM kuachia kumbukumbu."
        val notification = NotificationCompat.Builder(context, CHANNEL_SECURITY)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Onyo la RAM Kubwa — Meng Security")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(launchMainPendingIntent(context))
            .addAction(android.R.drawable.ic_menu_rotate, "Boost RAM", boostPending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_MEMORY_ALERT, notification)
    }

    fun sendAutoCleanSummary(context: Context, bytesFreed: Long, trimmedApps: Int) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val body = "Usafishaji wa kiotomatiki umekamilika: ${formatBytes(bytesFreed)} zimeondolewa na programu $trimmedApps zimepunguzwa."
        val notification = NotificationCompat.Builder(context, CHANNEL_SECURITY)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Meng Security Auto-Clean")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(launchMainPendingIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_AUTOCLEAN, notification)
    }

    fun buildVpnForegroundNotification(context: Context, subtitle: String) =
        NotificationCompat.Builder(context, CHANNEL_VPN)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Meng Security Ngao ya Mtandao")
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(launchMainPendingIntent(context))
            .build()

    fun buildMemoryMonitorNotification(context: Context, subtitle: String): android.app.Notification {
        val boostIntent = Intent(context, MemoryMonitorService::class.java).apply {
            action = MemoryMonitorService.ACTION_BOOST_NOW
        }
        val boostPending = PendingIntent.getService(
            context,
            2001,
            boostIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_MEMORY)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Meng Security RAM Monitor")
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(launchMainPendingIntent(context))
            .addAction(android.R.drawable.ic_menu_rotate, "Boost RAM", boostPending)
            .build()
    }

    private fun launchMainPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
