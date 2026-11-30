package com.example.ui

import android.app.Application
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppRuleEntity
import com.example.data.local.BlockedDomainEntity
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.ScanLogEntity
import com.example.data.preferences.NgaoSettings
import com.example.data.repository.NgaoRepository
import com.example.system.CleanupResult
import com.example.system.DeviceTelemetry
import com.example.system.MemoryMonitorService
import com.example.system.MemoryMonitorState
import com.example.system.NotificationHelper
import com.example.system.SecurityAuditReport
import com.example.system.SystemAuthorityManager
import com.example.system.SystemAuthorityState
import com.example.system.ThermalLevel
import com.example.system.TurboDownloadEngine
import com.example.system.formatBytes
import com.example.vpn.NgaoVpnService
import com.example.vpn.VpnRuntimeState
import com.example.vpn.VpnShieldMode
import com.example.worker.AutoCleanWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class NgaoTab(val route: String) {
    DASHBOARD("dashboard"),
    SECURITY("security"),
    THERMAL("thermal"),
    DOWNLOADS("downloads"),
    FIREWALL("firewall"),
    VAULT("vault"),
}

data class NgaoUiState(
    val selectedTab: NgaoTab = NgaoTab.DASHBOARD,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val healthScore: Int = 92,
    val settings: NgaoSettings = NgaoSettings(),
    val vpnState: VpnRuntimeState = VpnRuntimeState(),
    val securityReport: SecurityAuditReport = SecurityAuditReport(),
    val appRules: Map<String, AppRuleEntity> = emptyMap(),
    val blockedDomains: List<BlockedDomainEntity> = emptyList(),
    val recentLogs: List<ScanLogEntity> = emptyList(),
    val downloads: List<DownloadTaskEntity> = emptyList(),
    val incomingBrowserUrl: String? = null,
    val localCacheEstimateBytes: Long = 0L,
    val isCleaning: Boolean = false,
    val isScanningSecurity: Boolean = false,
    val isCooling: Boolean = false,
    val lastCleanupResult: CleanupResult? = null,
    val hasUsageStatsAccess: Boolean = false,
    val memoryMonitor: MemoryMonitorState = MemoryMonitorState(),
    val systemAuthority: SystemAuthorityState = SystemAuthorityState(),
    val isVaultUnlocked: Boolean = true,
    val statusBannerMessage: String? = null,
    val fullReportText: String? = null,
)

class NgaoViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val repository = NgaoRepository(appContext)
    val authorityManager = SystemAuthorityManager(appContext)

    private val _uiState = MutableStateFlow(NgaoUiState())
    val uiState: StateFlow<NgaoUiState> = _uiState.asStateFlow()

    private var lastThermalAlertTimestamp = 0L
    private var initialVaultLockApplied = false

    private val isEnglish: Boolean
        get() = _uiState.value.settings.languageCode == "en"

    init {
        try {
            NotificationHelper.ensureChannels(appContext)
        } catch (_: Throwable) {
        }

        viewModelScope.launch {
            try {
                repository.ensureSeededBlocklist()
            } catch (_: Throwable) {
            }
        }

        // Observe Room + DataStore + VPN runtime state reactively
        viewModelScope.launch {
            try {
                combine(
                    repository.settingsFlow,
                    repository.appRulesFlow,
                    repository.blockedDomainsFlow,
                    repository.recentLogsFlow,
                    NgaoVpnService.runtimeState,
                ) { settings, rules, domains, logs, vpnState ->
                    CombinedData(settings, rules, domains, logs, vpnState)
                }.collect { data ->
                    val ruleMap = data.rules.associateBy { it.packageName }
                    if (!initialVaultLockApplied) {
                        initialVaultLockApplied = true
                        if (data.settings.biometricAppLockEnabled) {
                            _uiState.update { it.copy(isVaultUnlocked = false) }
                        }
                        try {
                            AutoCleanWorker.schedule(
                                appContext,
                                data.settings.autoCleanEnabled || data.settings.backgroundGuardEnabled,
                                data.settings.autoCleanIntervalHours
                            )
                        } catch (_: Throwable) {
                        }
                        if (data.settings.backgroundGuardEnabled && !MemoryMonitorService.state.value.isServiceRunning) {
                            try {
                                MemoryMonitorService.startService(appContext)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    _uiState.update { state ->
                        val score = repository.telemetryEngine.calculateHealthScore(
                            telemetry = state.telemetry,
                            threatsFound = state.securityReport.highRiskCount,
                            vpnActive = data.vpnState.isRunning,
                            autoCleanEnabled = data.settings.autoCleanEnabled,
                        )
                        state.copy(
                            settings = data.settings,
                            appRules = ruleMap,
                            blockedDomains = data.domains,
                            recentLogs = data.logs,
                            vpnState = data.vpnState,
                            healthScore = score,
                        )
                    }
                }
            } catch (_: Throwable) {
            }
        }

        // Observe Turbo Download Manager queue reactively
        viewModelScope.launch {
            try {
                repository.downloadsFlow.collect { list ->
                    _uiState.update { it.copy(downloads = list) }
                }
            } catch (_: Throwable) {
            }
        }

        // Observe MemoryMonitorService live process memory state (ActivityManager.getProcessMemoryInfo)
        viewModelScope.launch {
            try {
                MemoryMonitorService.state.collect { memState ->
                    _uiState.update { it.copy(memoryMonitor = memState) }
                }
            } catch (_: Throwable) {
            }
        }

        // Initial security audit & initial process memory snapshot
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    MemoryMonitorService.inspectProcesses(appContext)
                }
                refreshSecurityAudit(silent = true)
            } catch (_: Throwable) {
            }
        }

        // Live telemetry & authority loop
        viewModelScope.launch {
            while (isActive) {
                try {
                    refreshTelemetry()
                } catch (_: Throwable) {
                }
                delay(2500L)
            }
        }
    }

    private data class CombinedData(
        val settings: NgaoSettings,
        val rules: List<AppRuleEntity>,
        val domains: List<BlockedDomainEntity>,
        val logs: List<ScanLogEntity>,
        val vpnState: VpnRuntimeState,
    )

    fun selectTab(tab: NgaoTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun dismissFullReport() {
        _uiState.update { it.copy(fullReportText = null) }
    }

    fun markVaultUnlocked() {
        _uiState.update { it.copy(isVaultUnlocked = true) }
    }

    fun lockVaultNow() {
        _uiState.update { it.copy(isVaultUnlocked = false) }
    }

    fun refreshUsageStatsStatus() {
        val granted = repository.cleanerEngine.hasUsageStatsPermission()
        _uiState.update { it.copy(hasUsageStatsAccess = granted) }
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.settings.languageCode == "sw") "en" else "sw"
        setLanguage(next)
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            repository.settingsStore.setLanguageCode(code)
        }
    }

    fun setDownloadThreads(threads: Int) {
        viewModelScope.launch {
            repository.settingsStore.setDownloadThreads(threads)
        }
    }

    fun handleIncomingBrowserUrl(rawText: String?, autoStart: Boolean = true) {
        val extracted = TurboDownloadEngine.extractFirstUrl(rawText) ?: return
        _uiState.update {
            it.copy(
                selectedTab = NgaoTab.DOWNLOADS,
                incomingBrowserUrl = extracted,
            )
        }
        if (autoStart) {
            startTurboDownload(extracted)
        }
    }

    fun clearIncomingBrowserUrl() {
        _uiState.update { it.copy(incomingBrowserUrl = null) }
    }

    fun startTurboDownload(rawInput: String) {
        val url = TurboDownloadEngine.extractFirstUrl(rawInput)
        if (url == null) {
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "Please enter a valid http/https URL."
                    else "Tafadhali weka link sahihi ya http au https."
                )
            }
            return
        }
        val threads = _uiState.value.settings.downloadThreads
        repository.downloadEngine.enqueueAndStart(url, threads)
        viewModelScope.launch {
            repository.insertLog(
                ScanLogEntity(
                    category = "DOWNLOAD",
                    title = if (isEnglish) "Turbo Download Started ($threads threads)" else "Upakuaji wa Haraka Umeanza (Njia $threads)",
                    summary = url.take(120),
                )
            )
        }
        _uiState.update {
            it.copy(
                incomingBrowserUrl = null,
                statusBannerMessage = if (isEnglish) "Turbo download started using $threads parallel connections."
                else "Upakuaji umeanza kwa kasi ya juu (miunganisho $threads).",
            )
        }
    }

    fun pauseDownload(taskId: Long) {
        repository.downloadEngine.pause(taskId)
    }

    fun resumeDownload(taskId: Long) {
        repository.downloadEngine.startOrResume(taskId)
    }

    fun deleteDownload(taskId: Long) {
        repository.downloadEngine.delete(taskId)
    }

    suspend fun refreshTelemetry() {
        val settings = _uiState.value.settings
        val snapshot = repository.readTelemetry(settings.overheatThresholdC)
        val cacheEst = repository.cleanerEngine.estimateLocalCacheBytes()
        val usageAccess = repository.cleanerEngine.hasUsageStatsPermission()
        val authority = authorityManager.readState(usageAccess)
        val score = repository.telemetryEngine.calculateHealthScore(
            telemetry = snapshot,
            threatsFound = _uiState.value.securityReport.highRiskCount,
            vpnActive = _uiState.value.vpnState.isRunning,
            autoCleanEnabled = settings.autoCleanEnabled,
        )

        _uiState.update {
            it.copy(
                telemetry = snapshot,
                healthScore = score,
                localCacheEstimateBytes = cacheEst,
                hasUsageStatsAccess = usageAccess,
                systemAuthority = authority,
            )
        }

        if (snapshot.thermalLevel == ThermalLevel.HOT || snapshot.thermalLevel == ThermalLevel.CRITICAL) {
            val now = System.currentTimeMillis()
            if (now - lastThermalAlertTimestamp > 120_000L) {
                lastThermalAlertTimestamp = now
                var throttled = false
                if (settings.autoThermalDataThrottle && VpnService.prepare(appContext) == null) {
                    val blockedPkgs = repository.getDataBlockedPackages()
                    val targetPkgs = blockedPkgs.ifEmpty {
                        _uiState.value.securityReport.apps
                            .filter { !it.isSystemApp && it.packageName != appContext.packageName }
                            .take(6)
                            .map { it.packageName }
                    }
                    if (targetPkgs.isNotEmpty() && _uiState.value.vpnState.mode != VpnShieldMode.APP_DATA_FIREWALL) {
                        NgaoVpnService.startAppFirewall(appContext, targetPkgs)
                        throttled = true
                    }
                }
                NotificationHelper.sendThermalAlert(appContext, snapshot.batteryTempC, throttled)
                repository.insertLog(
                    ScanLogEntity(
                        category = "THERMAL",
                        title = "Thermal Alert (${String.format("%.1f", snapshot.batteryTempC)}°C)",
                        summary = if (throttled) "Auto-thermal firewall engaged to reduce load."
                        else "High temperature alert sent with cooling recommendations.",
                        temperatureC = snapshot.batteryTempC,
                    )
                )
            }
        }
    }

    fun runSmartCleanAndBoost() {
        if (_uiState.value.isCleaning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCleaning = true) }
            delay(650L)
            val packages = _uiState.value.securityReport.apps.map { it.packageName }
            val result = repository.runCleanup(packages)
            val ramDelta = (result.ramAfterBytes - result.ramBeforeBytes).coerceAtLeast(0L)
            val message = if (isEnglish) {
                "Cleaned ${formatBytes(result.bytesFreed)} cache, trimmed ${result.backgroundAppsTrimmed} background apps" +
                    if (ramDelta > 0L) " (+${formatBytes(ramDelta)} RAM freed)." else "."
            } else {
                "Usafi umekamilika: Cache ${formatBytes(result.bytesFreed)} zimeondolewa, " +
                    "programu ${result.backgroundAppsTrimmed} zimepunguzwa" +
                    if (ramDelta > 0L) " (+${formatBytes(ramDelta)} RAM huru)." else "."
            }

            repository.insertLog(
                ScanLogEntity(
                    category = "CLEANUP",
                    title = if (isEnglish) "Cache & RAM Cleanup" else "Usafishaji wa Cache & RAM",
                    summary = message,
                    cleanedBytes = result.bytesFreed,
                    temperatureC = _uiState.value.telemetry.batteryTempC,
                )
            )
            refreshTelemetry()
            _uiState.update {
                it.copy(
                    isCleaning = false,
                    lastCleanupResult = result,
                    statusBannerMessage = message,
                )
            }
        }
    }

    fun runCpuCoolDown() {
        if (_uiState.value.isCooling) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCooling = true) }
            delay(750L)
            val packages = _uiState.value.securityReport.apps
                .filter { !it.isSystemApp }
                .map { it.packageName }
            val result = repository.runCleanup(packages)
            val tempNow = _uiState.value.telemetry.batteryTempC
            val msg = if (isEnglish) {
                "CPU Cooldown: Trimmed ${result.backgroundAppsTrimmed} background apps. Current temp: ${String.format("%.1f", tempNow)}°C."
            } else {
                "Upoozaji wa CPU: Programu ${result.backgroundAppsTrimmed} za background zimesimamishwa. Joto la sasa: ${String.format("%.1f", tempNow)}°C."
            }

            repository.insertLog(
                ScanLogEntity(
                    category = "THERMAL",
                    title = if (isEnglish) "CPU Thermal Cooldown" else "Upoozaji wa Processor (CPU)",
                    summary = msg,
                    cleanedBytes = result.bytesFreed,
                    temperatureC = tempNow,
                )
            )
            refreshTelemetry()
            _uiState.update {
                it.copy(
                    isCooling = false,
                    statusBannerMessage = msg,
                )
            }
        }
    }

    fun runSecurityScan() {
        if (_uiState.value.isScanningSecurity) return
        viewModelScope.launch {
            refreshSecurityAudit(silent = false)
        }
    }

    private suspend fun refreshSecurityAudit(silent: Boolean) {
        if (!silent) {
            _uiState.update { it.copy(isScanningSecurity = true) }
            delay(800L)
        }
        val report = repository.runSecurityAudit()
        val insecurePosture = report.postureChecks.count { !it.isSecure }

        if (!silent) {
            val summary = if (isEnglish) {
                "Audited ${report.apps.size} apps: ${report.highRiskCount} high risk, ${report.warningCount} warnings, $insecurePosture device items."
            } else {
                "Programu ${report.apps.size} zimekaguliwa: ${report.highRiskCount} hatari kubwa, ${report.warningCount} tahadhari, $insecurePosture mipangilio ya kifaa."
            }
            repository.insertLog(
                ScanLogEntity(
                    category = "SECURITY",
                    title = if (isEnglish) "Security & Privacy Scan" else "Ukaguzi wa Virusi & Usalama",
                    summary = summary,
                    threatsFound = report.highRiskCount,
                    temperatureC = _uiState.value.telemetry.batteryTempC,
                )
            )
            if (report.highRiskCount > 0 || insecurePosture > 0) {
                NotificationHelper.sendSecurityAlert(
                    context = appContext,
                    title = if (isEnglish) "Security Alert — Meng Security" else "Tahadhari ya Usalama — Meng Security",
                    message = summary,
                )
            }
            _uiState.update {
                it.copy(
                    securityReport = report,
                    isScanningSecurity = false,
                    statusBannerMessage = summary,
                )
            }
        } else {
            _uiState.update { it.copy(securityReport = report) }
        }
    }

    fun generateFullSecurityReport() {
        val state = _uiState.value
        val lockedCount = state.appRules.values.count { it.isBiometricLocked }
        val dataBlockedCount = state.appRules.values.count { it.isDataBlocked }
        val reportText = repository.securityEngine.buildShareableFullReport(
            telemetry = state.telemetry,
            audit = state.securityReport,
            totalBytesCleaned = state.settings.totalBytesCleaned,
            totalAdsBlocked = state.settings.totalAdsBlocked,
            vpnActive = state.vpnState.isRunning,
            lockedAppsCount = lockedCount,
            dataBlockedAppsCount = dataBlockedCount,
        )
        _uiState.update { it.copy(fullReportText = reportText) }
    }

    fun activateDnsAdBlocker() {
        NgaoVpnService.startAdBlocker(appContext)
        viewModelScope.launch {
            repository.insertLog(
                ScanLogEntity(
                    category = "VPN",
                    title = if (isEnglish) "DNS Ad Shield Enabled" else "Kizuia Matangazo (DNS Shield) Kimewashwa",
                    summary = if (isEnglish) "Local DNS shield is blocking ad & tracker domains."
                    else "Ngao ya ndani ya DNS inazuia matangazo na vifuatiliaji kwenye programu zote.",
                )
            )
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "DNS Ad Shield is now active."
                    else "Kizuia Matangazo (DNS Shield) kimewashwa."
                )
            }
        }
    }

    fun activateAppDataFirewall() {
        viewModelScope.launch {
            val blockedPkgs = repository.getDataBlockedPackages()
            if (blockedPkgs.isEmpty()) {
                _uiState.update {
                    it.copy(
                        statusBannerMessage = if (isEnglish) "Select at least one app to block data first."
                        else "Chagua angalau programu moja ya kuzuia data kwanza."
                    )
                }
                return@launch
            }
            NgaoVpnService.startAppFirewall(appContext, blockedPkgs)
            repository.insertLog(
                ScanLogEntity(
                    category = "VPN",
                    title = if (isEnglish) "Per-App Firewall Enabled" else "Kizuia Data kwa Programu Kimewashwa",
                    summary = if (isEnglish) "Blocked internet access for ${blockedPkgs.size} selected apps."
                    else "Programu ${blockedPkgs.size} zimezuiwa kutumia Wi-Fi na Data ya simu.",
                )
            )
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "Data firewall active for ${blockedPkgs.size} apps."
                    else "Kizuia Data kimewashwa kwa programu ${blockedPkgs.size}."
                )
            }
        }
    }

    fun stopVpnShield() {
        NgaoVpnService.stop(appContext)
        viewModelScope.launch {
            repository.settingsStore.setVpnFlags(adBlocker = false, appFirewall = false)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "VPN Shield turned off."
                    else "Ngao ya VPN imezimwa."
                )
            }
        }
    }

    fun toggleAppDataBlocked(packageName: String, appName: String, currentlyBlocked: Boolean) {
        viewModelScope.launch {
            repository.toggleAppDataBlocked(packageName, appName, !currentlyBlocked)
            if (_uiState.value.vpnState.mode == VpnShieldMode.APP_DATA_FIREWALL) {
                val updated = repository.getDataBlockedPackages()
                if (updated.isEmpty()) {
                    NgaoVpnService.stop(appContext)
                } else {
                    NgaoVpnService.startAppFirewall(appContext, updated)
                }
            }
        }
    }

    fun toggleAppBiometricLock(packageName: String, appName: String, currentlyLocked: Boolean) {
        viewModelScope.launch {
            repository.toggleAppBiometricLock(packageName, appName, !currentlyLocked)
        }
    }

    fun addCustomBlockedDomain(domain: String) {
        viewModelScope.launch {
            repository.addCustomBlockedDomain(domain)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "Domain added to blocklist."
                    else "Kikoa kimeongezwa kwenye orodha ya kuzuia."
                )
            }
            if (_uiState.value.vpnState.mode == VpnShieldMode.DNS_AD_BLOCKER) {
                NgaoVpnService.startAdBlocker(appContext)
            }
        }
    }

    fun toggleDomainEnabled(domain: BlockedDomainEntity) {
        viewModelScope.launch {
            repository.toggleDomainEnabled(domain)
        }
    }

    fun deleteCustomDomain(domain: String) {
        viewModelScope.launch {
            repository.deleteCustomDomain(domain)
        }
    }

    fun setOverheatThreshold(tempC: Float) {
        viewModelScope.launch {
            repository.settingsStore.setOverheatThreshold(tempC)
            refreshTelemetry()
        }
    }

    fun setAutoThermalDataThrottle(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setAutoThermalDataThrottle(enabled)
        }
    }

    fun setAutoClean(enabled: Boolean, intervalHours: Int? = null) {
        viewModelScope.launch {
            val hours = intervalHours ?: _uiState.value.settings.autoCleanIntervalHours
            repository.settingsStore.setAutoClean(enabled, hours)
            try {
                AutoCleanWorker.schedule(appContext, enabled, hours)
            } catch (_: Throwable) {
            }
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) {
                        if (enabled) "Background auto-clean enabled (every ${hours}h)." else "Background auto-clean disabled."
                    } else {
                        if (enabled) "Usafishaji wa kiotomatiki umewashwa (kila saa $hours)." else "Usafishaji wa kiotomatiki umezimwa."
                    }
                )
            }
        }
    }

    fun setBiometricAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setBiometricAppLock(enabled)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) {
                        if (enabled) "Biometric lock enabled." else "Biometric lock disabled."
                    } else {
                        if (enabled) "Kufuli ya alama ya kidole imewashwa." else "Kufuli ya alama ya kidole imezimwa."
                    }
                )
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setDarkTheme(enabled)
        }
    }

    fun clearActivityLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    // ---- RAM Monitor Service (ActivityManager.getProcessMemoryInfo) & RAM Boost ----

    fun toggleMemoryMonitorService(enable: Boolean) {
        if (enable) {
            MemoryMonitorService.startService(appContext, _uiState.value.memoryMonitor.highMemoryThresholdMb)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "Live RAM Monitor Service started in background."
                    else "Huduma ya ufuatiliaji wa RAM (getProcessMemoryInfo) imewashwa."
                )
            }
        } else {
            MemoryMonitorService.stopService(appContext)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "RAM Monitor Service stopped."
                    else "Huduma ya ufuatiliaji wa RAM imezimwa."
                )
            }
        }
    }

    fun scanProcessMemoryNow() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                MemoryMonitorService.inspectProcesses(appContext, _uiState.value.memoryMonitor.highMemoryThresholdMb)
            }
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) {
                        "Inspected ${result.processes.size} processes: ${result.highMemoryCount} above ${result.highMemoryThresholdMb} MB."
                    } else {
                        "Michakato ${result.processes.size} imepimwa: ${result.highMemoryCount} inazidi ${result.highMemoryThresholdMb} MB."
                    }
                )
            }
        }
    }

    fun setHighMemoryThresholdMb(thresholdMb: Int) {
        MemoryMonitorService.setThreshold(appContext, thresholdMb)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                MemoryMonitorService.inspectProcesses(appContext, thresholdMb)
            }
        }
    }

    fun boostRamNow() {
        if (_uiState.value.memoryMonitor.isBoosting) return
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                MemoryMonitorService.performRamBoost(appContext, _uiState.value.memoryMonitor.highMemoryThresholdMb)
            }
            refreshTelemetry()
            val msg = if (isEnglish) {
                "RAM Boost complete: +${formatBytes(outcome.reclaimedRamBytes)} reclaimed, ${outcome.killedBackgroundCount} background apps trimmed."
            } else {
                "RAM Boost imekamilika: ${formatBytes(outcome.reclaimedRamBytes)} zimeachiwa, programu ${outcome.killedBackgroundCount} za nyuma zimesimamishwa."
            }
            _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }

    // ---- Android System Authority Hub (Device Admin, Write Settings, DND) ----

    fun refreshSystemAuthority() {
        val usage = repository.cleanerEngine.hasUsageStatsPermission()
        val authority = authorityManager.readState(usage)
        _uiState.update { it.copy(hasUsageStatsAccess = usage, systemAuthority = authority) }
    }

    fun deactivateDeviceAdmin() {
        val ok = authorityManager.deactivateDeviceAdmin()
        refreshSystemAuthority()
        _uiState.update {
            it.copy(
                statusBannerMessage = if (ok) {
                    if (isEnglish) "Device Administrator authority revoked."
                    else "Mamlaka ya Device Administrator yameondolewa."
                } else {
                    if (isEnglish) "Device Admin is not active."
                    else "Device Admin haiko hewani."
                }
            )
        }
    }

    fun lockScreenImmediately() {
        val locked = authorityManager.lockDeviceNow()
        if (!locked) {
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) "Grant Device Administrator authority first to lock screen."
                    else "Washa mamlaka ya Device Administrator kwanza ili kufunga skrini."
                )
            }
        }
    }

    fun setSystemCameraDisabled(disabled: Boolean) {
        val ok = authorityManager.setSystemCameraDisabled(disabled)
        refreshSystemAuthority()
        _uiState.update {
            it.copy(
                statusBannerMessage = if (ok) {
                    if (isEnglish) {
                        if (disabled) "System hardware camera locked across all apps."
                        else "System hardware camera re-enabled."
                    } else {
                        if (disabled) "Kamera ya mfumo imefungwa kwa programu zote."
                        else "Kamera ya mfumo imefunguliwa tena."
                    }
                } else {
                    if (isEnglish) "Grant Device Administrator authority first."
                    else "Washa mamlaka ya Device Administrator kwanza."
                }
            )
        }
    }

    fun setSystemBrightness(value: Int) {
        if (authorityManager.setSystemBrightness(value)) {
            refreshSystemAuthority()
        } else {
            authorityManager.openWriteSettingsAccess()
        }
    }

    fun setScreenTimeoutMs(timeoutMs: Int) {
        val ok = authorityManager.setScreenTimeoutMs(timeoutMs)
        if (_uiState.value.systemAuthority.isDeviceAdminActive) {
            authorityManager.setMaxTimeToLock(timeoutMs.toLong())
        }
        refreshSystemAuthority()
        if (!ok) {
            authorityManager.openWriteSettingsAccess()
        }
    }

    fun setAutoRotate(enabled: Boolean) {
        if (authorityManager.setAutoRotate(enabled)) {
            refreshSystemAuthority()
        } else {
            authorityManager.openWriteSettingsAccess()
        }
    }

    fun setFullBackgroundGuard(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setBackgroundGuardEnabled(enabled)
            if (enabled) {
                repository.settingsStore.setAutoClean(true)
                try {
                    AutoCleanWorker.schedule(
                        appContext,
                        enabled = true,
                        intervalHours = _uiState.value.settings.autoCleanIntervalHours,
                    )
                } catch (_: Throwable) {
                }
                try {
                    MemoryMonitorService.startService(appContext, _uiState.value.memoryMonitor.highMemoryThresholdMb)
                } catch (_: Throwable) {
                }
            } else {
                try {
                    MemoryMonitorService.stopService(appContext)
                } catch (_: Throwable) {
                }
            }
            refreshSystemAuthority()
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (enabled) {
                        if (isEnglish) "24/7 Background System Guard activated (RAM Monitor + Auto-Clean + Auto-Boot)."
                        else "Ulinzi wa Background 24/7 umewashwa (RAM Monitor + Auto-Clean + Auto-Boot)."
                    } else {
                        if (isEnglish) "Continuous background service paused."
                        else "Huduma ya background ya moja kwa moja imesimamishwa."
                    }
                )
            }
        }
    }

    fun toggleDoNotDisturb(enable: Boolean) {
        val ok = authorityManager.toggleDoNotDisturb(enable)
        refreshSystemAuthority()
        if (ok) {
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (isEnglish) {
                        if (enable) "System Do Not Disturb Shield enabled." else "System Do Not Disturb disabled."
                    } else {
                        if (enable) "Hali ya Ukimya (Do Not Disturb) imewashwa." else "Hali ya Ukimya imezimwa."
                    }
                )
            }
        } else {
            authorityManager.openDndPolicyAccessSettings()
        }
    }
}
