package com.example.system

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RiskSeverity(val labelSw: String) {
    SAFE("Salama"),
    WARNING("Tahadhari"),
    HIGH("Hatari"),
}

data class AuditedAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val isDebuggable: Boolean,
    val installerSource: String,
    val riskSeverity: RiskSeverity,
    val riskScore: Int,
    val riskReasons: List<String>,
    val sensitivePermissionsCount: Int,
)

data class DevicePostureCheck(
    val id: String,
    val titleSw: String,
    val detailSw: String,
    val isSecure: Boolean,
)

data class SecurityAuditReport(
    val scannedAt: Long = System.currentTimeMillis(),
    val apps: List<AuditedAppInfo> = emptyList(),
    val postureChecks: List<DevicePostureCheck> = emptyList(),
    val highRiskCount: Int = 0,
    val warningCount: Int = 0,
    val safeCount: Int = 0,
)

class SecurityAuditEngine(private val context: Context) {

    private val highRiskPermissions = mapOf(
        "android.permission.READ_SMS" to "Kusoma SMS",
        "android.permission.SEND_SMS" to "Kutuma SMS",
        "android.permission.RECEIVE_SMS" to "Kupokea SMS",
        "android.permission.READ_CALL_LOG" to "Historia ya Simu",
        "android.permission.PROCESS_OUTGOING_CALLS" to "Kudhibiti Simu",
        "android.permission.SYSTEM_ALERT_WINDOW" to "Kuchora Juu ya Programu Nyingine",
        "android.permission.REQUEST_INSTALL_PACKAGES" to "Kusakinisha APK Nyingine",
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to "Huduma ya Ufikiaji (Accessibility)",
        "android.permission.ACCESS_BACKGROUND_LOCATION" to "Mahali Kwenye Background",
    )

    private val sensitivePermissions = mapOf(
        "android.permission.CAMERA" to "Kamera",
        "android.permission.RECORD_AUDIO" to "Maikrofoni",
        "android.permission.ACCESS_FINE_LOCATION" to "Mahali Sahihi (GPS)",
        "android.permission.READ_CONTACTS" to "Anwani za Simu",
        "android.permission.READ_EXTERNAL_STORAGE" to "Faili za Kifaa",
        "android.permission.WRITE_EXTERNAL_STORAGE" to "Kuandika Faili",
    )

    fun runFullSecurityAudit(): SecurityAuditReport {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolvedActivities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val uniquePackages = resolvedActivities
            .map { it.activityInfo.packageName }
            .distinct()

        val auditedApps = uniquePackages.mapNotNull { pkg ->
            inspectPackage(pm, pkg)
        }.sortedWith(compareByDescending<AuditedAppInfo> { it.riskScore }.thenBy { it.appName })

        val postureChecks = runDevicePostureChecks()

        return SecurityAuditReport(
            scannedAt = System.currentTimeMillis(),
            apps = auditedApps,
            postureChecks = postureChecks,
            highRiskCount = auditedApps.count { it.riskSeverity == RiskSeverity.HIGH },
            warningCount = auditedApps.count { it.riskSeverity == RiskSeverity.WARNING },
            safeCount = auditedApps.count { it.riskSeverity == RiskSeverity.SAFE },
        )
    }

    private fun inspectPackage(pm: PackageManager, packageName: String): AuditedAppInfo? {
        return try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }

            val appInfo = pkgInfo.applicationInfo ?: return null
            val appName = pm.getApplicationLabel(appInfo).toString()
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isDebuggable = (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            val requestedPerms = pkgInfo.requestedPermissions?.toList().orEmpty()
            val installer = getInstallerName(pm, packageName)

            val reasons = mutableListOf<String>()
            var score = 0

            if (isDebuggable && !isSystem && packageName != context.packageName) {
                score += 40
                reasons += "Hali ya Debug (FLAG_DEBUGGABLE) iko wazi"
            }

            val hasInternet = requestedPerms.contains("android.permission.INTERNET")
            val foundHighRisk = requestedPerms.mapNotNull { highRiskPermissions[it] }
            val foundSensitive = requestedPerms.mapNotNull { sensitivePermissions[it] }

            if (!isSystem && foundHighRisk.isNotEmpty()) {
                score += (foundHighRisk.size * 18).coerceAtMost(55)
                reasons += "Ruhusa nyeti: ${foundHighRisk.take(3).joinToString(", ")}"
            }

            if (!isSystem && hasInternet && requestedPerms.contains("android.permission.READ_SMS")) {
                score += 25
                reasons += "Inaweza kusoma SMS na kutumia intaneti kwa pamoja"
            }

            if (!isSystem && foundSensitive.size >= 4) {
                score += 18
                reasons += "Inaomba ruhusa ${foundSensitive.size} za faragha (${foundSensitive.take(3).joinToString(", ")})"
            }

            if (!isSystem && installer == "Chanzo Kisichojulikana (Sideload)" && packageName != context.packageName) {
                score += 20
                reasons += "Imesakinishwa nje ya Google Play Store"
            }

            val severity = when {
                score >= 45 -> RiskSeverity.HIGH
                score >= 20 -> RiskSeverity.WARNING
                else -> RiskSeverity.SAFE
            }

            AuditedAppInfo(
                packageName = packageName,
                appName = appName,
                versionName = pkgInfo.versionName ?: "1.0",
                isSystemApp = isSystem,
                isDebuggable = isDebuggable,
                installerSource = installer,
                riskSeverity = severity,
                riskScore = score.coerceIn(0, 100),
                riskReasons = reasons,
                sensitivePermissionsCount = foundHighRisk.size + foundSensitive.size,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun getInstallerName(pm: PackageManager, packageName: String): String {
        val installerPkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        } catch (_: Exception) {
            null
        }
        return when (installerPkg) {
            "com.android.vending" -> "Google Play Store"
            "com.google.android.packageinstaller", "com.android.packageinstaller" -> "Kisakinishi cha Kifaa"
            null -> "Mfumo / Chanzo Kisichojulikana (Sideload)"
            else -> installerPkg
        }
    }

    private fun runDevicePostureChecks(): List<DevicePostureCheck> {
        val checks = mutableListOf<DevicePostureCheck>()

        // 1. Root binary check
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/app/Superuser.apk"
        )
        val rootDetected = suPaths.any { File(it).exists() } ||
            (Build.TAGS?.contains("test-keys") == true)
        checks += DevicePostureCheck(
            id = "root",
            titleSw = "Ukaguzi wa Root / Mfumo Halisi",
            detailSw = if (rootDetected) "Tahadhari: Ishara za Root au test-keys zimegundulika."
            else "Mfumo uko salama — hakuna faili za Root zilizogundulika.",
            isSecure = !rootDetected,
        )

        // 2. USB Debugging (ADB) check
        val adbEnabled = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        checks += DevicePostureCheck(
            id = "adb",
            titleSw = "USB Debugging (ADB)",
            detailSw = if (adbEnabled) "USB Debugging iko wazi. Zima ikiwa huitumii kwa usalama zaidi."
            else "USB Debugging imezimwa (Salama).",
            isSecure = !adbEnabled,
        )

        // 3. Keyguard / Screen Lock check
        val isDeviceSecure = try {
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguard?.isDeviceSecure ?: false
        } catch (_: Throwable) {
            false
        }
        checks += DevicePostureCheck(
            id = "lockscreen",
            titleSw = "Kufuli ya Skrini (PIN / Alama ya Kidole)",
            detailSw = if (isDeviceSecure) "Simu imelindwa kwa nenosiri au bayometriki."
            else "Hatari: Skrini haina kufuli. Weka PIN au Alama ya Kidole sasa.",
            isSecure = isDeviceSecure,
        )

        // 4. Biometric hardware readiness
        val bioReady = BiometricAuthHelper.isAvailable(context)
        checks += DevicePostureCheck(
            id = "biometric",
            titleSw = "Uthibitishaji wa Alama ya Kidole",
            detailSw = if (bioReady) "Kihisi cha alama ya kidole / bayometriki kiko tayari kutumika."
            else "Ongeza alama ya kidole au PIN kwenye Mipangilio ya Android.",
            isSecure = bioReady,
        )

        return checks
    }

    fun buildShareableFullReport(
        telemetry: DeviceTelemetry,
        audit: SecurityAuditReport,
        totalBytesCleaned: Long,
        totalAdsBlocked: Long,
        vpnActive: Boolean,
        lockedAppsCount: Int,
        dataBlockedAppsCount: Int,
    ): String {
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            .format(Date(audit.scannedAt))
        val insecurePostures = audit.postureChecks.filter { !it.isSecure }
        val flaggedApps = audit.apps.filter { it.riskSeverity != RiskSeverity.SAFE }

        return buildString {
            appendLine("=== RIPOTI KAMILI YA USALAMA — MENG SECURITY ===")
            appendLine("Tarehe: $dateStr")
            appendLine("Kifaa: ${telemetry.deviceModel}")
            appendLine("Mfumo: ${telemetry.androidVersion}")
            appendLine("Kiraka cha Usalama: ${telemetry.securityPatch}")
            appendLine()
            appendLine("-- 1. HALI YA KIFAA NA BETRI --")
            appendLine("Betri: ${telemetry.batteryPercent}% (${telemetry.batteryHealthSw}, ${telemetry.batteryVoltageMv} mV)")
            appendLine("Joto la Simu: ${String.format("%.1f", telemetry.batteryTempC)}°C (${telemetry.thermalLevel.labelSw})")
            appendLine("RAM: ${formatBytes(telemetry.ramUsedBytes)} / ${formatBytes(telemetry.ramTotalBytes)} (${(telemetry.ramUsagePercent * 100).toInt()}%)")
            appendLine("Uhifadhi: ${formatBytes(telemetry.storageUsedBytes)} / ${formatBytes(telemetry.storageTotalBytes)} (${(telemetry.storageUsagePercent * 100).toInt()}%)")
            appendLine("CPU: Cores ${telemetry.cpuCores}" + (telemetry.cpuCurFreqMhz?.let { " @ $it MHz" } ?: ""))
            appendLine()
            appendLine("-- 2. ULINZI WA MFUMO NA MTANDAO --")
            appendLine("Ngao ya VPN (Ads/Data): ${if (vpnActive) "INAFANYA KAZI" else "IMEZIMWA"}")
            appendLine("Matangazo Yaliyozuiwa: $totalAdsBlocked")
            appendLine("Programu Zilizozuiwa Data: $dataBlockedAppsCount")
            appendLine("Programu Zilizofungwa kwa Kidole: $lockedAppsCount")
            appendLine("Cache/Faili Zilizosafishwa: ${formatBytes(totalBytesCleaned)}")
            appendLine()
            appendLine("-- 3. UKAGUZI WA USALAMA WA KIFAA --")
            audit.postureChecks.forEach { check ->
                val mark = if (check.isSecure) "[SALAMA]" else "[TAHADHARI]"
                appendLine("$mark ${check.titleSw}: ${check.detailSw}")
            }
            appendLine()
            appendLine("-- 4. UKAGUZI WA PROGRAMU (${audit.apps.size} ZILIZOKAGULIWA) --")
            appendLine("Hatari Kubwa: ${audit.highRiskCount} | Tahadhari: ${audit.warningCount} | Salama: ${audit.safeCount}")
            if (flaggedApps.isEmpty() && insecurePostures.isEmpty()) {
                appendLine("Hongera! Hakuna programu yenye hatari kubwa iliyogundulika.")
            } else {
                flaggedApps.take(10).forEach { app ->
                    appendLine("- ${app.appName} (${app.riskSeverity.labelSw}): ${app.riskReasons.joinToString("; ")}")
                }
            }
            appendLine("==========================================")
        }
    }
}
