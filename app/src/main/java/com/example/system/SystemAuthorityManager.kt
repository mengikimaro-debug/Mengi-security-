package com.example.system

import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

data class SystemAuthorityState(
    val isDeviceAdminActive: Boolean = false,
    val isCameraDisabledByAdmin: Boolean = false,
    val isPasswordSufficient: Boolean = false,
    val canWriteSystemSettings: Boolean = false,
    val hasDndPolicyAccess: Boolean = false,
    val isDndActive: Boolean = false,
    val hasUsageStatsAccess: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = false,
    val canPostNotifications: Boolean = false,
    val isVpnPrepared: Boolean = false,
    val currentBrightness: Int = 128,
    val currentScreenTimeoutMs: Int = 60_000,
    val isAutoRotateEnabled: Boolean = true,
) {
    val activeAuthorityCount: Int
        get() = listOf(
            isDeviceAdminActive,
            canWriteSystemSettings,
            hasDndPolicyAccess,
            hasUsageStatsAccess,
        ).count { it }

    val totalPermissionsCount: Int get() = 7

    val totalGrantedPermissions: Int
        get() = listOf(
            canPostNotifications,
            isBatteryOptimizationIgnored,
            isDeviceAdminActive,
            hasUsageStatsAccess,
            canWriteSystemSettings,
            hasDndPolicyAccess,
            isVpnPrepared,
        ).count { it }
}

/**
 * Manages legitimate Android System Authority capabilities:
 * 1. DevicePolicyManager (Device Administrator): Lock screen immediately, disable/enable hardware camera,
 *    enforce max screen lock timeout, verify password policy compliance.
 * 2. Settings.System (WRITE_SETTINGS): Directly control system screen brightness, screen timeout, auto-rotate.
 * 3. NotificationManager (ACCESS_NOTIFICATION_POLICY): Toggle Android Do Not Disturb / Quiet Shield.
 * 4. PowerManager / UsageStatsManager: Check battery optimization & usage access authority.
 */
class SystemAuthorityManager(private val context: Context) {

    private val dpm: DevicePolicyManager? =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    private val notificationManager: NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private val powerManager: PowerManager? =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    val adminComponent: ComponentName =
        ComponentName(context, MengDeviceAdminReceiver::class.java)

    fun readState(hasUsageStats: Boolean): SystemAuthorityState {
        val adminActive = try {
            dpm?.isAdminActive(adminComponent) == true
        } catch (_: Throwable) {
            false
        }

        val cameraDisabled = try {
            if (adminActive) dpm?.getCameraDisabled(adminComponent) == true else false
        } catch (_: Throwable) {
            false
        }

        val passwordOk = try {
            if (adminActive) dpm?.isActivePasswordSufficient == true else false
        } catch (_: Throwable) {
            false
        }

        val canWrite = try {
            Settings.System.canWrite(context)
        } catch (_: Throwable) {
            false
        }

        val dndAccess = try {
            notificationManager?.isNotificationPolicyAccessGranted == true
        } catch (_: Throwable) {
            false
        }

        val dndOn = try {
            if (dndAccess) {
                val filter = notificationManager?.currentInterruptionFilter
                    ?: NotificationManager.INTERRUPTION_FILTER_ALL
                filter != NotificationManager.INTERRUPTION_FILTER_ALL
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }

        val batteryIgnored = try {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        } catch (_: Throwable) {
            false
        }

        val brightness = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                .coerceIn(10, 255)
        } catch (_: Throwable) {
            128
        }

        val screenTimeout = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
        } catch (_: Throwable) {
            60_000
        }

        val autoRotate = try {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1
        } catch (_: Throwable) {
            true
        }

        val canNotify = try {
            NotificationHelper.canPostNotifications(context)
        } catch (_: Throwable) {
            false
        }

        val vpnReady = try {
            VpnService.prepare(context) == null
        } catch (_: Throwable) {
            false
        }

        return SystemAuthorityState(
            isDeviceAdminActive = adminActive,
            isCameraDisabledByAdmin = cameraDisabled,
            isPasswordSufficient = passwordOk,
            canWriteSystemSettings = canWrite,
            hasDndPolicyAccess = dndAccess,
            isDndActive = dndOn,
            hasUsageStatsAccess = hasUsageStats,
            isBatteryOptimizationIgnored = batteryIgnored,
            canPostNotifications = canNotify,
            isVpnPrepared = vpnReady,
            currentBrightness = brightness,
            currentScreenTimeoutMs = screenTimeout,
            isAutoRotateEnabled = autoRotate,
        )
    }

    fun buildEnableDeviceAdminIntent(explanation: String): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, explanation)
        }
    }

    fun deactivateDeviceAdmin(): Boolean {
        return try {
            if (dpm?.isAdminActive(adminComponent) == true) {
                dpm.removeActiveAdmin(adminComponent)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun lockDeviceNow(): Boolean {
        return try {
            if (dpm?.isAdminActive(adminComponent) == true) {
                dpm.lockNow()
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun setSystemCameraDisabled(disabled: Boolean): Boolean {
        return try {
            if (dpm?.isAdminActive(adminComponent) == true) {
                dpm.setCameraDisabled(adminComponent, disabled)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun setMaxTimeToLock(timeoutMs: Long): Boolean {
        return try {
            if (dpm?.isAdminActive(adminComponent) == true) {
                dpm.setMaximumTimeToLock(adminComponent, timeoutMs)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun setSystemBrightness(value: Int): Boolean {
        if (!Settings.System.canWrite(context)) return false
        return try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value.coerceIn(10, 255)
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun setScreenTimeoutMs(timeoutMs: Int): Boolean {
        if (!Settings.System.canWrite(context)) return false
        return try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_OFF_TIMEOUT,
                timeoutMs
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun setAutoRotate(enabled: Boolean): Boolean {
        if (!Settings.System.canWrite(context)) return false
        return try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (enabled) 1 else 0
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun toggleDoNotDisturb(enable: Boolean): Boolean {
        val nm = notificationManager ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        return try {
            nm.setInterruptionFilter(
                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openWriteSettingsAccess() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStart(intent)
    }

    fun openDndPolicyAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStart(intent)
    }

    fun openSecuritySettings() {
        val intent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStart(intent)
    }

    fun openVpnSystemSettings() {
        val intent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStart(intent)
    }

    fun openBatteryOptimizationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        tryStart(intent)
    }

    fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        tryStart(intent)
    }

    private fun tryStart(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Throwable) {
            }
        }
    }
}
