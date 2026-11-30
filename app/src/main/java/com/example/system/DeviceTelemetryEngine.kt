package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import androidx.core.content.ContextCompat
import java.io.File

enum class ThermalLevel(val labelSw: String, val severity: Int) {
    COOL("Baridi / Kawaida", 0),
    WARM("Vuguvugu", 1),
    HOT("Joto Kali", 2),
    CRITICAL("Hatari ya Joto!", 3),
}

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val isCharging: Boolean = false,
    val batteryHealthSw: String = "Nzuri",
    val batteryTechnology: String = "Li-ion",
    val ramTotalBytes: Long = 0L,
    val ramAvailableBytes: Long = 0L,
    val ramUsedBytes: Long = 0L,
    val ramUsagePercent: Float = 0f,
    val isLowMemory: Boolean = false,
    val storageTotalBytes: Long = 0L,
    val storageAvailableBytes: Long = 0L,
    val storageUsedBytes: Long = 0L,
    val storageUsagePercent: Float = 0f,
    val cpuCores: Int = 1,
    val cpuCurFreqMhz: Int? = null,
    val thermalLevel: ThermalLevel = ThermalLevel.COOL,
    val powerThermalStatusSw: String = "Kawaida",
    val isPowerSaveMode: Boolean = false,
    val networkTypeSw: String = "Hakuna Mtandao",
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val securityPatch: String = Build.VERSION.SECURITY_PATCH,
)

class DeviceTelemetryEngine(private val context: Context) {

    fun snapshot(overheatThresholdC: Float = 42.0f): DeviceTelemetry {
        val batteryIntent = try {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Throwable) {
            null
        }
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val batteryHealthSw = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Nzuri Sana"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Joto Kupita Kiasi"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Imedhoofika"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Volti Kubwa"
            BatteryManager.BATTERY_HEALTH_COLD -> "Baridi Sana"
            else -> "Kawaida"
        }
        val technology = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"

        // Real RAM stats via ActivityManager
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val ramTotal = memInfo.totalMem.coerceAtLeast(1L)
        val ramAvail = memInfo.availMem.coerceIn(0L, ramTotal)
        val ramUsed = (ramTotal - ramAvail).coerceAtLeast(0L)
        val ramPct = (ramUsed.toFloat() / ramTotal.toFloat()).coerceIn(0f, 1f)

        // Real Storage stats via StatFs
        val (storageTotal, storageAvail) = try {
            val statFs = StatFs(Environment.getDataDirectory().path)
            val total = statFs.totalBytes.coerceAtLeast(1L)
            val avail = statFs.availableBytes.coerceIn(0L, total)
            total to avail
        } catch (_: Throwable) {
            1L to 0L
        }
        val storageUsed = (storageTotal - storageAvail).coerceAtLeast(0L)
        val storagePct = (storageUsed.toFloat() / storageTotal.toFloat()).coerceIn(0f, 1f)

        // Real CPU & PowerManager thermal info
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cpuFreqMhz = readCpuFrequencyMhz()
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode ?: false

        val (osThermalSeverity, powerThermalSw) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> 0 to "Kawaida"
                PowerManager.THERMAL_STATUS_LIGHT -> 1 to "Joto Kidogo"
                PowerManager.THERMAL_STATUS_MODERATE -> 2 to "Joto la Wastani"
                PowerManager.THERMAL_STATUS_SEVERE -> 2 to "Joto Kali"
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> 3 to "Hatari ya Joto!"
                else -> 0 to "Kawaida"
            }
        } else {
            0 to "Kawaida"
        }

        val tempSeverity = when {
            tempC >= overheatThresholdC + 4f -> 3
            tempC >= overheatThresholdC -> 2
            tempC >= overheatThresholdC - 4f -> 1
            else -> 0
        }
        val combinedSeverity = maxOf(osThermalSeverity, tempSeverity)
        val thermalLevel = when (combinedSeverity) {
            3 -> ThermalLevel.CRITICAL
            2 -> ThermalLevel.HOT
            1 -> ThermalLevel.WARM
            else -> ThermalLevel.COOL
        }

        val networkTypeSw = readNetworkTypeSw()

        return DeviceTelemetry(
            batteryPercent = batteryPct,
            batteryTempC = tempC,
            batteryVoltageMv = voltageMv,
            isCharging = isCharging,
            batteryHealthSw = batteryHealthSw,
            batteryTechnology = technology,
            ramTotalBytes = ramTotal,
            ramAvailableBytes = ramAvail,
            ramUsedBytes = ramUsed,
            ramUsagePercent = ramPct,
            isLowMemory = memInfo.lowMemory,
            storageTotalBytes = storageTotal,
            storageAvailableBytes = storageAvail,
            storageUsedBytes = storageUsed,
            storageUsagePercent = storagePct,
            cpuCores = cpuCores,
            cpuCurFreqMhz = cpuFreqMhz,
            thermalLevel = thermalLevel,
            powerThermalStatusSw = powerThermalSw,
            isPowerSaveMode = isPowerSave,
            networkTypeSw = networkTypeSw,
        )
    }

    fun calculateHealthScore(
        telemetry: DeviceTelemetry,
        threatsFound: Int,
        vpnActive: Boolean,
        autoCleanEnabled: Boolean,
    ): Int {
        var score = 100
        if (telemetry.ramUsagePercent > 0.85f) score -= 18
        else if (telemetry.ramUsagePercent > 0.72f) score -= 10
        if (telemetry.storageUsagePercent > 0.90f) score -= 16
        else if (telemetry.storageUsagePercent > 0.80f) score -= 8
        when (telemetry.thermalLevel) {
            ThermalLevel.CRITICAL -> score -= 25
            ThermalLevel.HOT -> score -= 15
            ThermalLevel.WARM -> score -= 5
            ThermalLevel.COOL -> Unit
        }
        score -= (threatsFound * 8).coerceAtMost(32)
        if (!vpnActive) score -= 4
        if (!autoCleanEnabled) score -= 3
        return score.coerceIn(15, 100)
    }

    private fun readCpuFrequencyMhz(): Int? {
        return try {
            val file = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
            if (file.exists() && file.canRead()) {
                val khz = file.readText().trim().toLongOrNull() ?: return null
                (khz / 1000L).toInt()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readNetworkTypeSw(): String {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "Hakuna Mtandao"
            val network = cm.activeNetwork ?: return "Hakuna Mtandao"
            val caps = cm.getNetworkCapabilities(network) ?: return "Hakuna Mtandao"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "Meng Security VPN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Data ya Simu"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Imeunganishwa"
            }
        } catch (_: Throwable) {
            "Kawaida"
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format("%.2f GB", bytes / gb)
        bytes >= mb -> String.format("%.1f MB", bytes / mb)
        bytes >= kb -> String.format("%.1f KB", bytes / kb)
        else -> "$bytes B"
    }
}
