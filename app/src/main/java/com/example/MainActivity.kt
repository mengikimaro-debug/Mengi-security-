package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.system.BiometricAuthHelper
import com.example.system.NotificationHelper
import com.example.ui.NgaoTab
import com.example.ui.NgaoViewModel
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.i18n.SwahiliStrings
import com.example.ui.screens.AppLockSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DownloadManagerScreen
import com.example.ui.screens.FirewallAdBlockScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.ThermalCleanerScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNgaoColors
import com.example.ui.theme.NgaoGuardTheme

class MainActivity : FragmentActivity() {

    private val ngaoViewModel: NgaoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleBrowserIntent(intent)
        setContent {
            NgaoGuardApp(activity = this, viewModel = ngaoViewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        ngaoViewModel.refreshSystemAuthority()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleBrowserIntent(intent)
    }

    private fun handleBrowserIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return
        when (incomingIntent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = incomingIntent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    ngaoViewModel.handleIncomingBrowserUrl(sharedText, autoStart = true)
                }
            }
            Intent.ACTION_VIEW -> {
                val uriStr = incomingIntent.dataString
                if (!uriStr.isNullOrBlank() && (uriStr.startsWith("http://") || uriStr.startsWith("https://"))) {
                    ngaoViewModel.handleIncomingBrowserUrl(uriStr, autoStart = true)
                }
            }
        }
    }
}

private data class NavItemSpec(
    val tab: NgaoTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
fun NgaoGuardApp(
    activity: FragmentActivity,
    viewModel: NgaoViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val biometricAvailable = remember { BiometricAuthHelper.isAvailable(context) }

    val activeLanguage = AppLanguage.fromCode(state.settings.languageCode)
    val strings = if (activeLanguage == AppLanguage.ENGLISH) EnglishStrings else SwahiliStrings

    var pendingVpnAction by remember { mutableStateOf<String?>(null) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.canPostNotifications(context)
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            when (pendingVpnAction) {
                "AD_BLOCK" -> viewModel.activateDnsAdBlocker()
                "APP_FIREWALL" -> viewModel.activateAppDataFirewall()
            }
        }
        pendingVpnAction = null
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemAuthority()
    }

    fun launchWithVpnConsent(actionType: String) {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingVpnAction = actionType
            vpnConsentLauncher.launch(prepareIntent)
        } else {
            if (actionType == "AD_BLOCK") viewModel.activateDnsAdBlocker()
            else viewModel.activateAppDataFirewall()
        }
    }

    fun requestNotificationsAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.canPostNotifications(context)
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.authorityManager.openNotificationSettings()
        }
    }

    fun activateAllPermissionsAndBackground() {
        viewModel.setFullBackgroundGuard(true)
        val auth = state.systemAuthority
        when {
            !auth.canPostNotifications -> requestNotificationsAccess()
            !auth.isBatteryOptimizationIgnored -> viewModel.authorityManager.openBatteryOptimizationSettings()
            !auth.isDeviceAdminActive -> {
                val adminIntent = viewModel.authorityManager.buildEnableDeviceAdminIntent(
                    strings.deviceAdminInactive
                )
                deviceAdminLauncher.launch(adminIntent)
            }
            !auth.hasUsageStatsAccess -> viewModel.repository.cleanerEngine.openUsageAccessSettings()
            !auth.canWriteSystemSettings -> viewModel.authorityManager.openWriteSettingsAccess()
            !auth.hasDndPolicyAccess -> viewModel.authorityManager.openDndPolicyAccessSettings()
            !auth.isVpnPrepared -> launchWithVpnConsent("AD_BLOCK")
            else -> {
                if (!state.vpnState.isRunning) {
                    launchWithVpnConsent("AD_BLOCK")
                }
            }
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    BackHandler(enabled = state.selectedTab != NgaoTab.DASHBOARD) {
        viewModel.selectTab(NgaoTab.DASHBOARD)
    }

    val navItems = remember(strings) {
        listOf(
            NavItemSpec(NgaoTab.DASHBOARD, strings.navHome, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavItemSpec(NgaoTab.SECURITY, strings.navSecurity, Icons.Filled.Security, Icons.Outlined.Security),
            NavItemSpec(NgaoTab.DOWNLOADS, strings.navDownloads, Icons.Filled.Download, Icons.Outlined.Download),
            NavItemSpec(NgaoTab.FIREWALL, strings.navShield, Icons.Filled.VpnLock, Icons.Outlined.VpnLock),
            NavItemSpec(NgaoTab.VAULT, strings.navVault, Icons.Filled.Fingerprint, Icons.Outlined.Fingerprint),
        )
    }

    CompositionLocalProvider(LocalNgaoStrings provides strings) {
        NgaoGuardTheme(darkTheme = state.settings.darkTheme) {
            if (state.settings.biometricAppLockEnabled && !state.isVaultUnlocked) {
                BiometricLockGateScreen(
                    biometricAvailable = biometricAvailable,
                    onAuthenticate = {
                        if (biometricAvailable) {
                            BiometricAuthHelper.authenticate(
                                activity = activity,
                                title = strings.lockScreenTitle,
                                subtitle = strings.lockScreenSub,
                                onSuccess = { viewModel.markVaultUnlocked() },
                                onError = { },
                            )
                        } else {
                            viewModel.markVaultUnlocked()
                        }
                    }
                )
                return@NgaoGuardTheme
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                navItems.forEach { item ->
                                    val selected = state.selectedTab == item.tab ||
                                        (item.tab == NgaoTab.SECURITY && state.selectedTab == NgaoTab.THERMAL)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_${item.tab.route}"),
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                navItems.forEach { item ->
                                    val selected = state.selectedTab == item.tab ||
                                        (item.tab == NgaoTab.SECURITY && state.selectedTab == NgaoTab.THERMAL)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_${item.tab.route}"),
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            when (state.selectedTab) {
                                NgaoTab.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onSmartCleanClick = { viewModel.runSmartCleanAndBoost() },
                                    onBoostRamClick = { viewModel.boostRamNow() },
                                    onNavigateTab = { viewModel.selectTab(it) },
                                    onToggleDarkTheme = { viewModel.setDarkTheme(!state.settings.darkTheme) },
                                    onToggleLanguage = { viewModel.toggleLanguage() },
                                    onOpenFullReport = { viewModel.generateFullSecurityReport() },
                                )
                                NgaoTab.SECURITY -> SecurityScreen(
                                    state = state,
                                    onRunScan = { viewModel.runSecurityScan() },
                                    onOpenFullReport = { viewModel.generateFullSecurityReport() },
                                    onOpenAppSettings = { pkg ->
                                        viewModel.repository.cleanerEngine.openAppDetailsSettings(pkg)
                                    },
                                    onSwitchToThermal = { viewModel.selectTab(NgaoTab.THERMAL) },
                                )
                                NgaoTab.THERMAL -> ThermalCleanerScreen(
                                    state = state,
                                    onCoolCpuNow = { viewModel.runCpuCoolDown() },
                                    onRunCacheClean = { viewModel.runSmartCleanAndBoost() },
                                    onToggleMemoryMonitorService = { viewModel.toggleMemoryMonitorService(it) },
                                    onBoostRamNow = { viewModel.boostRamNow() },
                                    onScanProcessMemoryNow = { viewModel.scanProcessMemoryNow() },
                                    onSetHighMemoryThresholdMb = { viewModel.setHighMemoryThresholdMb(it) },
                                    onThresholdChange = { viewModel.setOverheatThreshold(it) },
                                    onAutoThrottleToggle = { viewModel.setAutoThermalDataThrottle(it) },
                                    onOpenStorageSettings = { viewModel.repository.cleanerEngine.openSystemStorageSettings() },
                                    onOpenBatterySaverSettings = { viewModel.repository.cleanerEngine.openBatterySaverSettings() },
                                    onOpenDisplaySettings = { viewModel.repository.cleanerEngine.openDisplaySettings() },
                                    onOpenDataSaverSettings = { viewModel.repository.cleanerEngine.openDataSaverSettings() },
                                    onSwitchToSecurity = { viewModel.selectTab(NgaoTab.SECURITY) },
                                )
                                NgaoTab.DOWNLOADS -> DownloadManagerScreen(
                                    state = state,
                                    onStartDownload = { url -> viewModel.startTurboDownload(url) },
                                    onPauseDownload = { id -> viewModel.pauseDownload(id) },
                                    onResumeDownload = { id -> viewModel.resumeDownload(id) },
                                    onDeleteDownload = { id -> viewModel.deleteDownload(id) },
                                    onSetThreads = { count -> viewModel.setDownloadThreads(count) },
                                    onClearIncomingUrl = { viewModel.clearIncomingBrowserUrl() },
                                )
                                NgaoTab.FIREWALL -> FirewallAdBlockScreen(
                                    state = state,
                                    onRequestStartAdBlocker = { launchWithVpnConsent("AD_BLOCK") },
                                    onRequestStartAppFirewall = { launchWithVpnConsent("APP_FIREWALL") },
                                    onStopVpn = { viewModel.stopVpnShield() },
                                    onToggleAppDataBlock = { pkg, name, blocked ->
                                        viewModel.toggleAppDataBlocked(pkg, name, blocked)
                                    },
                                    onAddCustomDomain = { viewModel.addCustomBlockedDomain(it) },
                                    onToggleDomain = { viewModel.toggleDomainEnabled(it) },
                                    onDeleteCustomDomain = { viewModel.deleteCustomDomain(it) },
                                )
                                NgaoTab.VAULT -> AppLockSettingsScreen(
                                    state = state,
                                    biometricAvailable = biometricAvailable,
                                    onRequestToggleBiometricLock = { wantEnabled ->
                                        if (biometricAvailable) {
                                            BiometricAuthHelper.authenticate(
                                                activity = activity,
                                                title = strings.bioLockTitle,
                                                subtitle = strings.lockScreenSub,
                                                onSuccess = { viewModel.setBiometricAppLockEnabled(wantEnabled) },
                                                onError = { },
                                            )
                                        } else {
                                            viewModel.setBiometricAppLockEnabled(wantEnabled)
                                        }
                                    },
                                    onLockVaultNow = {
                                        viewModel.setBiometricAppLockEnabled(true)
                                        viewModel.lockVaultNow()
                                    },
                                    onToggleAppBiometricLock = { pkg, name, locked ->
                                        viewModel.toggleAppBiometricLock(pkg, name, locked)
                                    },
                                    onSetAutoClean = { enabled, hours -> viewModel.setAutoClean(enabled, hours) },
                                    onToggleBackgroundGuard = { enabled -> viewModel.setFullBackgroundGuard(enabled) },
                                    onActivateAllPermissions = { activateAllPermissionsAndBackground() },
                                    onRequestNotifications = { requestNotificationsAccess() },
                                    onRequestVpnConsent = { launchWithVpnConsent("AD_BLOCK") },
                                    onRunCleanNow = { viewModel.runSmartCleanAndBoost() },
                                    onSetLanguage = { code -> viewModel.setLanguage(code) },
                                    onSetDarkTheme = { enabled -> viewModel.setDarkTheme(enabled) },
                                    onOpenUsageAccessSettings = {
                                        viewModel.repository.cleanerEngine.openUsageAccessSettings()
                                        viewModel.refreshUsageStatsStatus()
                                    },
                                    onRequestDeviceAdmin = {
                                        val adminIntent = viewModel.authorityManager.buildEnableDeviceAdminIntent(
                                            strings.deviceAdminInactive
                                        )
                                        deviceAdminLauncher.launch(adminIntent)
                                    },
                                    onRevokeDeviceAdmin = { viewModel.deactivateDeviceAdmin() },
                                    onLockScreenNow = { viewModel.lockScreenImmediately() },
                                    onToggleCameraLock = { viewModel.setSystemCameraDisabled(it) },
                                    onRequestWriteSettings = { viewModel.authorityManager.openWriteSettingsAccess() },
                                    onSetSystemBrightness = { viewModel.setSystemBrightness(it) },
                                    onSetScreenTimeoutMs = { viewModel.setScreenTimeoutMs(it) },
                                    onSetAutoRotate = { viewModel.setAutoRotate(it) },
                                    onToggleDnd = { viewModel.toggleDoNotDisturb(it) },
                                    onRequestDndAccess = { viewModel.authorityManager.openDndPolicyAccessSettings() },
                                    onOpenStorageSettings = { viewModel.repository.cleanerEngine.openSystemStorageSettings() },
                                    onOpenBatterySaverSettings = { viewModel.repository.cleanerEngine.openBatterySaverSettings() },
                                    onOpenSecuritySettings = { viewModel.authorityManager.openSecuritySettings() },
                                    onOpenVpnSettings = { viewModel.authorityManager.openVpnSystemSettings() },
                                    onOpenBatteryOptSettings = { viewModel.authorityManager.openBatteryOptimizationSettings() },
                                    onOpenAppSettings = {
                                        viewModel.repository.cleanerEngine.openAppDetailsSettings(context.packageName)
                                    },
                                    onClearLogs = { viewModel.clearActivityLogs() },
                                )
                            }
                        }
                    }
                }

                // Full Shareable Security Report Dialog
                state.fullReportText?.let { reportText ->
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissFullReport() },
                        title = {
                            Text(
                                text = strings.fullReport,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        text = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(360.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(12.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = reportText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Meng Security Report")
                                        putExtra(Intent.EXTRA_TEXT, reportText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, strings.shareReport))
                                },
                                modifier = Modifier.testTag("share_report_button"),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shareReport)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.dismissFullReport() }) {
                                Text(strings.closeBtn)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricLockGateScreen(
    biometricAvailable: Boolean,
    onAuthenticate: () -> Unit,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current

    LaunchedEffect(Unit) {
        onAuthenticate()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(ngaoColors.safeContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = strings.lockScreenTitle,
                    tint = ngaoColors.safe,
                    modifier = Modifier.size(48.dp),
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = strings.lockScreenTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (biometricAvailable) strings.lockScreenSub else strings.bioLockNotReady,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = onAuthenticate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("unlock_biometric_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.unlockWithBioBtn, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
