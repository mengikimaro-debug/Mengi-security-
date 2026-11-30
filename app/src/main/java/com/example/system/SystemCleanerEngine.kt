package com.example.system

import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.io.File

data class CleanupResult(
    val bytesFreed: Long,
    val filesRemoved: Int,
    val backgroundAppsTrimmed: Int,
    val ramBeforeBytes: Long,
    val ramAfterBytes: Long,
)

class SystemCleanerEngine(private val context: Context) {

    fun estimateLocalCacheBytes(): Long {
        var total = 0L
        total += dirSize(context.cacheDir)
        context.externalCacheDir?.let { total += dirSize(it) }
        total += dirSize(context.codeCacheDir)
        return total
    }

    /**
     * Performs real cleanup within Android's security model:
     * 1. Deletes temporary & cache files owned by this app (internal, external, code cache).
     * 2. Requests Android ActivityManager to trim idle background processes of other launchable apps.
     * 3. Measures real available RAM delta before and after trimming.
     */
    fun performCleanup(launchablePackages: List<String>): CleanupResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memBefore = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

        var bytesFreed = 0L
        var filesRemoved = 0

        listOfNotNull(context.cacheDir, context.externalCacheDir, context.codeCacheDir).forEach { dir ->
            val (freed, count) = clearDirectoryContents(dir)
            bytesFreed += freed
            filesRemoved += count
        }

        // Trim non-essential background processes safely
        var trimmedCount = 0
        val selfPkg = context.packageName
        for (pkg in launchablePackages) {
            if (pkg != selfPkg && !pkg.startsWith("com.android.systemui")) {
                try {
                    am.killBackgroundProcesses(pkg)
                    trimmedCount++
                } catch (_: SecurityException) {
                    // Ignored if system restricts specific package
                }
            }
        }

        val memAfter = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

        return CleanupResult(
            bytesFreed = bytesFreed,
            filesRemoved = filesRemoved,
            backgroundAppsTrimmed = trimmedCount,
            ramBeforeBytes = memBefore.availMem,
            ramAfterBytes = memAfter.availMem,
        )
    }

    fun hasUsageStatsPermission(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun openSystemStorageSettings() {
        launchSettingsIntent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
    }

    fun openBatterySaverSettings() {
        launchSettingsIntent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    }

    fun openDataSaverSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val intent = Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (!tryStart(intent)) {
                launchSettingsIntent(Settings.ACTION_WIRELESS_SETTINGS)
            }
        } else {
            launchSettingsIntent(Settings.ACTION_WIRELESS_SETTINGS)
        }
    }

    fun openUsageAccessSettings() {
        launchSettingsIntent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    fun openAppDetailsSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStart(intent)
    }

    fun openDisplaySettings() {
        launchSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS)
    }

    private fun launchSettingsIntent(action: String) {
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (!tryStart(intent)) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            tryStart(fallback)
        }
    }

    private fun tryStart(intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) dirSize(file) else file.length()
        }
        return size
    }

    private fun clearDirectoryContents(dir: File): Pair<Long, Int> {
        var freed = 0L
        var count = 0
        if (!dir.exists() || !dir.isDirectory) return 0L to 0
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                val (subFreed, subCount) = clearDirectoryContents(child)
                freed += subFreed
                count += subCount
                child.delete()
            } else {
                val len = child.length()
                if (child.delete()) {
                    freed += len
                    count++
                }
            }
        }
        return freed to count
    }
}
