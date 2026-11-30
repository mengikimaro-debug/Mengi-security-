package com.example.system

import android.app.ActivityManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Process
import androidx.core.content.ContextCompat
import com.example.data.local.NgaoDatabase
import com.example.data.local.ScanLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ProcessMemoryRecord(
    val pid: Int,
    val processName: String,
    val packageName: String,
    val appLabel: String,
    val totalPssKb: Int,
    val privateDirtyKb: Int,
    val sharedDirtyKb: Int,
    val isHighMemory: Boolean,
    val isBackground: Boolean,
    val importanceLabel: String,
) {
    val totalPssBytes: Long get() = totalPssKb.toLong() * 1024L
    val privateDirtyBytes: Long get() = privateDirtyKb.toLong() * 1024L
}

data class MemoryMonitorState(
    val isServiceRunning: Boolean = false,
    val isScanning: Boolean = false,
    val isBoosting: Boolean = false,
    val totalRamBytes: Long = 0L,
    val availRamBytes: Long = 0L,
    val usedRamBytes: Long = 0L,
    val ramUsagePercent: Float = 0f,
    val highMemoryThresholdMb: Int = 64,
    val processes: List<ProcessMemoryRecord> = emptyList(),
    val highMemoryCount: Int = 0,
    val backgroundTrimCandidatesCount: Int = 0,
    val lastBoostReclaimedBytes: Long = 0L,
    val lastBoostKilledCount: Int = 0,
    val lastBoostTimestamp: Long = 0L,
    val lastScanTimestamp: Long = 0L,
)

/**
 * Foreground Android Service using ActivityManager.getProcessMemoryInfo(IntArray)
 * to inspect active/background process memory footprints (PSS, Private Dirty, Shared Dirty),
 * detect high-memory consumers, and execute RAM Boost to reclaim memory safely.
 */
class MemoryMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var lastAlertTimestamp = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                return START_NOT_STICKY
            }
            ACTION_BOOST_NOW -> {
                val thresholdMb = intent.getIntExtra(EXTRA_THRESHOLD_MB, _state.value.highMemoryThresholdMb)
                val wasRunning = _state.value.isServiceRunning
                if (wasRunning) {
                    promoteForeground(buildStatusLine())
                }
                serviceScope.launch {
                    performRamBoost(applicationContext, thresholdMb)
                    if (wasRunning) {
                        updateForegroundNotification()
                    } else {
                        stopSelf()
                    }
                }
                return if (wasRunning) START_STICKY else START_NOT_STICKY
            }
            ACTION_SET_THRESHOLD -> {
                val thresholdMb = intent.getIntExtra(EXTRA_THRESHOLD_MB, 64).coerceIn(16, 512)
                _state.update { it.copy(highMemoryThresholdMb = thresholdMb) }
                if (_state.value.isServiceRunning) {
                    serviceScope.launch {
                        inspectProcesses(applicationContext, thresholdMb)
                        updateForegroundNotification()
                    }
                }
                return if (_state.value.isServiceRunning) START_STICKY else START_NOT_STICKY
            }
            ACTION_START, null -> {
                val thresholdMb = intent?.getIntExtra(EXTRA_THRESHOLD_MB, _state.value.highMemoryThresholdMb)
                    ?: _state.value.highMemoryThresholdMb
                _state.update { it.copy(isServiceRunning = true, highMemoryThresholdMb = thresholdMb) }
                promoteForeground(buildStatusLine())
                startMonitorLoop()
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                try {
                    val threshold = _state.value.highMemoryThresholdMb
                    val snapshot = inspectProcesses(applicationContext, threshold)
                    updateForegroundNotification()

                    val now = System.currentTimeMillis()
                    if ((snapshot.highMemoryCount > 0 || snapshot.ramUsagePercent >= 0.85f) &&
                        now - lastAlertTimestamp > 180_000L
                    ) {
                        lastAlertTimestamp = now
                        NotificationHelper.sendHighMemoryAlert(
                            context = applicationContext,
                            ramPercent = (snapshot.ramUsagePercent * 100).toInt(),
                            highMemProcesses = snapshot.highMemoryCount,
                            availBytes = snapshot.availRamBytes,
                        )
                    }
                } catch (_: Throwable) {
                }
                delay(4000L)
            }
        }
    }

    private fun promoteForeground(subtitle: String) {
        NotificationHelper.ensureChannels(this)
        val notification = NotificationHelper.buildMemoryMonitorNotification(this, subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_MEMORY_MONITOR,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_MEMORY_MONITOR, notification)
        }
    }

    private fun updateForegroundNotification() {
        if (!_state.value.isServiceRunning) return
        promoteForeground(buildStatusLine())
    }

    private fun buildStatusLine(): String {
        val s = _state.value
        val pct = (s.ramUsagePercent * 100).toInt()
        val avail = formatBytes(s.availRamBytes)
        return "RAM $pct% • Huru $avail • Michakato ya juu: ${s.highMemoryCount}"
    }

    private fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        _state.update { it.copy(isServiceRunning = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        _state.update { it.copy(isServiceRunning = false) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.MEMORY_MONITOR_START"
        const val ACTION_STOP = "com.example.action.MEMORY_MONITOR_STOP"
        const val ACTION_BOOST_NOW = "com.example.action.MEMORY_BOOST_NOW"
        const val ACTION_SET_THRESHOLD = "com.example.action.MEMORY_SET_THRESHOLD"
        const val EXTRA_THRESHOLD_MB = "extra_threshold_mb"

        private val _state = MutableStateFlow(MemoryMonitorState())
        val state: StateFlow<MemoryMonitorState> = _state.asStateFlow()

        fun startService(context: Context, thresholdMb: Int = _state.value.highMemoryThresholdMb) {
            val intent = Intent(context, MemoryMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_THRESHOLD_MB, thresholdMb)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, MemoryMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {
                _state.update { it.copy(isServiceRunning = false) }
            }
        }

        fun setThreshold(context: Context, thresholdMb: Int) {
            val clamped = thresholdMb.coerceIn(16, 512)
            _state.update { it.copy(highMemoryThresholdMb = clamped) }
            if (_state.value.isServiceRunning) {
                val intent = Intent(context, MemoryMonitorService::class.java).apply {
                    action = ACTION_SET_THRESHOLD
                    putExtra(EXTRA_THRESHOLD_MB, clamped)
                }
                try {
                    context.startService(intent)
                } catch (_: Throwable) {
                }
            }
        }

        /**
         * Inspects running processes via ActivityManager.getProcessMemoryInfo(pids)
         * and correlates system RAM + background candidates. Safe to call from IO dispatcher.
         */
        fun inspectProcesses(
            context: Context,
            thresholdMb: Int = _state.value.highMemoryThresholdMb,
        ): MemoryMonitorState {
            _state.update { it.copy(isScanning = true, highMemoryThresholdMb = thresholdMb) }
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val pm = context.packageManager

            val sysMem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val totalRam = sysMem.totalMem.coerceAtLeast(1L)
            val availRam = sysMem.availMem.coerceAtLeast(0L)
            val usedRam = (totalRam - availRam).coerceAtLeast(0L)
            val usagePct = (usedRam.toFloat() / totalRam.toFloat()).coerceIn(0f, 1f)

            val thresholdKb = thresholdMb * 1024

            // Collect PIDs from runningAppProcesses and runningServices
            val pidMetaMap = linkedMapOf<Int, PidMetadata>()
            try {
                am.runningAppProcesses?.forEach { proc ->
                    val pkg = proc.pkgList?.firstOrNull() ?: proc.processName.substringBefore(":")
                    val isBg = proc.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE ||
                        proc.processName != context.packageName
                    pidMetaMap[proc.pid] = PidMetadata(
                        pid = proc.pid,
                        processName = proc.processName,
                        packageName = pkg,
                        isBackground = isBg,
                        importanceLabel = importanceToLabel(proc.importance),
                    )
                }
            } catch (_: Throwable) {
            }

            try {
                @Suppress("DEPRECATION")
                am.getRunningServices(100)?.forEach { svc ->
                    if (svc.pid > 0 && !pidMetaMap.containsKey(svc.pid)) {
                        val pkg = svc.service.packageName
                        pidMetaMap[svc.pid] = PidMetadata(
                            pid = svc.pid,
                            processName = svc.process ?: pkg,
                            packageName = pkg,
                            isBackground = true,
                            importanceLabel = "Background Service",
                        )
                    }
                }
            } catch (_: Throwable) {
            }

            // Ensure current process is always represented if OS sandbox hides other PIDs
            val myPid = Process.myPid()
            if (!pidMetaMap.containsKey(myPid)) {
                pidMetaMap[myPid] = PidMetadata(
                    pid = myPid,
                    processName = context.packageName,
                    packageName = context.packageName,
                    isBackground = false,
                    importanceLabel = "Foreground",
                )
            }

            val pids = pidMetaMap.keys.toIntArray()
            val records = mutableListOf<ProcessMemoryRecord>()

            if (pids.isNotEmpty()) {
                try {
                    val memoryInfos = am.getProcessMemoryInfo(pids)
                    for (i in pids.indices) {
                        val pid = pids[i]
                        val meta = pidMetaMap[pid] ?: continue
                        val info = memoryInfos.getOrNull(i) ?: continue
                        val pssKb = info.totalPss.coerceAtLeast(0)
                        val privateDirtyKb = info.totalPrivateDirty.coerceAtLeast(0)
                        val sharedDirtyKb = info.totalSharedDirty.coerceAtLeast(0)
                        val appLabel = resolveAppLabel(pm, meta.packageName, meta.processName)
                        val isHigh = pssKb >= thresholdKb

                        records.add(
                            ProcessMemoryRecord(
                                pid = pid,
                                processName = meta.processName,
                                packageName = meta.packageName,
                                appLabel = appLabel,
                                totalPssKb = pssKb,
                                privateDirtyKb = privateDirtyKb,
                                sharedDirtyKb = sharedDirtyKb,
                                isHighMemory = isHigh,
                                isBackground = meta.isBackground,
                                importanceLabel = meta.importanceLabel,
                            )
                        )
                    }
                } catch (_: Throwable) {
                }
            }

            val sortedRecords = records.sortedByDescending { it.totalPssKb }
            val highCount = sortedRecords.count { it.isHighMemory }
            val trimCandidates = collectBackgroundTrimPackages(context, sortedRecords)

            val updated = _state.value.copy(
                isScanning = false,
                totalRamBytes = totalRam,
                availRamBytes = availRam,
                usedRamBytes = usedRam,
                ramUsagePercent = usagePct,
                highMemoryThresholdMb = thresholdMb,
                processes = sortedRecords,
                highMemoryCount = highCount,
                backgroundTrimCandidatesCount = trimCandidates.size,
                lastScanTimestamp = System.currentTimeMillis(),
            )
            _state.value = updated
            return updated
        }

        /**
         * Executes RAM Boost: kills idle/high-memory background processes via ActivityManager,
         * trims local app caches, and measures actual RAM reclaimed using MemoryInfo + getProcessMemoryInfo.
         */
        suspend fun performRamBoost(
            context: Context,
            thresholdMb: Int = _state.value.highMemoryThresholdMb,
        ): BoostOutcome {
            _state.update { it.copy(isBoosting = true) }
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memBefore = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

            val preScan = inspectProcesses(context, thresholdMb)
            val packagesToTrim = collectBackgroundTrimPackages(context, preScan.processes)

            var killedCount = 0
            for (pkg in packagesToTrim) {
                if (pkg == context.packageName || pkg.startsWith("com.android.systemui")) continue
                try {
                    am.killBackgroundProcesses(pkg)
                    killedCount++
                } catch (_: SecurityException) {
                }
            }

            // Reclaim own temporary cache & hint JVM garbage collector
            val cleaner = SystemCleanerEngine(context)
            val cacheBytes = try {
                cleaner.performCleanup(emptyList()).bytesFreed
            } catch (_: Throwable) {
                0L
            }
            System.gc()
            delay(380L)

            val memAfter = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val ramDelta = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L)
            val postScan = inspectProcesses(context, thresholdMb)

            val now = System.currentTimeMillis()
            _state.value = postScan.copy(
                isBoosting = false,
                lastBoostReclaimedBytes = ramDelta,
                lastBoostKilledCount = killedCount,
                lastBoostTimestamp = now,
            )

            // Persist boost event in Room log
            try {
                NgaoDatabase.getInstance(context.applicationContext).scanLogDao().insertLog(
                    ScanLogEntity(
                        category = "CLEANUP",
                        title = "RAM Boost Service (${killedCount} processes)",
                        summary = "Reclaimed ${formatBytes(ramDelta)} RAM, trimmed $killedCount background packages, cleared ${formatBytes(cacheBytes)} cache.",
                        cleanedBytes = ramDelta + cacheBytes,
                    )
                )
            } catch (_: Throwable) {
            }

            return BoostOutcome(
                reclaimedRamBytes = ramDelta,
                cacheClearedBytes = cacheBytes,
                killedBackgroundCount = killedCount,
                availRamAfterBytes = memAfter.availMem,
            )
        }

        private fun collectBackgroundTrimPackages(
            context: Context,
            detectedRecords: List<ProcessMemoryRecord>,
        ): Set<String> {
            val result = linkedSetOf<String>()
            val selfPkg = context.packageName

            // 1. Background processes returned by getProcessMemoryInfo
            detectedRecords
                .filter { it.isBackground && it.packageName != selfPkg }
                .forEach { result.add(it.packageName) }

            // 2. Recently active background packages via UsageStatsManager (when Usage Access granted)
            try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                val end = System.currentTimeMillis()
                val start = end - 30 * 60 * 1000L
                usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                    ?.filter { it.lastTimeUsed > 0L && it.packageName != selfPkg }
                    ?.forEach { result.add(it.packageName) }
            } catch (_: Throwable) {
            }

            // 3. Launchable third-party / non-critical packages declared via <queries>
            try {
                val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val pm = context.packageManager
                val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, 0)
                }
                activities.forEach { ri ->
                    val pkg = ri.activityInfo?.packageName
                    if (!pkg.isNullOrBlank() && pkg != selfPkg && !pkg.startsWith("com.android.systemui")) {
                        result.add(pkg)
                    }
                }
            } catch (_: Throwable) {
            }

            return result
        }

        private fun resolveAppLabel(pm: PackageManager, pkg: String, fallback: String): String {
            return try {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
                pm.getApplicationLabel(info).toString().ifBlank { fallback }
            } catch (_: Throwable) {
                fallback.substringAfterLast('.')
            }
        }

        private fun importanceToLabel(importance: Int): String {
            return when (importance) {
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "Active Service"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "Perceptible"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "Background Service"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "Cached / Background"
                else -> "Background"
            }
        }

        private data class PidMetadata(
            val pid: Int,
            val processName: String,
            val packageName: String,
            val isBackground: Boolean,
            val importanceLabel: String,
        )
    }
}

data class BoostOutcome(
    val reclaimedRamBytes: Long,
    val cacheClearedBytes: Long,
    val killedBackgroundCount: Int,
    val availRamAfterBytes: Long,
)
