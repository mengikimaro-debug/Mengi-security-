package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.ThermalLevel
import com.example.system.formatBytes
import com.example.ui.NgaoTab
import com.example.ui.NgaoUiState
import com.example.ui.components.HealthScoreGauge
import com.example.ui.components.NgaoCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryMetricTile
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.LocalNgaoColors

@Composable
fun DashboardScreen(
    state: NgaoUiState,
    onSmartCleanClick: () -> Unit,
    onBoostRamClick: () -> Unit,
    onNavigateTab: (NgaoTab) -> Unit,
    onToggleDarkTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenFullReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val telemetry = state.telemetry
    val isHot = telemetry.thermalLevel == ThermalLevel.HOT || telemetry.thermalLevel == ThermalLevel.CRITICAL
    val lockedCount = state.appRules.values.count { it.isBiometricLocked }
    val blockedAppsCount = state.appRules.values.count { it.isDataBlocked }
    val activeDownloads = state.downloads.count { it.status == "DOWNLOADING" || it.status == "QUEUED" }
    val isEn = strings.lang == AppLanguage.ENGLISH

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Android 16 Clean Top Bar with Language Pill (SW/EN) & Theme Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Meng Security",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Meng Security",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${telemetry.deviceModel} • ${telemetry.networkTypeSw}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.testTag("toggle_language_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = strings.languageTitle,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = strings.lang.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleDarkTheme,
                        modifier = Modifier.testTag("toggle_theme_button"),
                    ) {
                        Icon(
                            imageVector = if (state.settings.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = strings.appearanceTitle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Urgent Overheat Alert Banner (Matte Android 16 Tonal Banner)
        item {
            AnimatedVisibility(visible = isHot) {
                NgaoCard(
                    containerColor = ngaoColors.dangerContainer,
                    accentColor = ngaoColors.danger,
                    onClick = { onNavigateTab(NgaoTab.THERMAL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overheat_warning_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = strings.overheatBannerTitle,
                            tint = ngaoColors.danger,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.overheatBannerTitle} (${String.format("%.1f", telemetry.batteryTempC)}°C)",
                                style = MaterialTheme.typography.titleMedium,
                                color = ngaoColors.danger,
                            )
                            Text(
                                text = strings.overheatBannerBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Android 16 Expressive Tonal Hero Health Card (Zero Neon, Clean Flat Surface)
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusPill(
                                label = if (state.vpnState.isRunning) strings.shieldActive else strings.basicProtection,
                                color = if (state.vpnState.isRunning) ngaoColors.safe else ngaoColors.info,
                                containerColor = if (state.vpnState.isRunning) ngaoColors.safeContainer else ngaoColors.infoContainer,
                                icon = Icons.Filled.Shield,
                            )
                            Text(
                                text = strings.systemHealth,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${strings.cacheLabel} ${formatBytes(state.localCacheEstimateBytes)} • " +
                                    "${state.securityReport.apps.size} ${strings.appsScannedLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${strings.totalCleanedLabel}: ${formatBytes(state.settings.totalBytesCleaned)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ngaoColors.safe,
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        HealthScoreGauge(
                            score = state.healthScore,
                            isBusy = state.isCleaning || state.isScanningSecurity,
                            size = 122.dp,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onSmartCleanClick,
                            enabled = !state.isCleaning,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("smart_clean_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            if (state.isCleaning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.cleaningProgress, fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.smartCleanBoost, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenFullReport,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("dashboard_report_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(strings.fullReportBtn, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Live Telemetry 2x2 Grid
        item {
            SectionHeader(
                title = strings.telemetryTitle,
                subtitle = strings.telemetrySub,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TelemetryMetricTile(
                        title = strings.batteryTitle,
                        primaryValue = "${telemetry.batteryPercent}%",
                        secondaryValue = "${telemetry.batteryVoltageMv} mV • ${if (telemetry.isCharging) strings.chargingLabel else telemetry.batteryTechnology}",
                        progress = telemetry.batteryPercent / 100f,
                        icon = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        accentColor = if (telemetry.batteryPercent <= 20) ngaoColors.danger else ngaoColors.safe,
                        containerTint = if (telemetry.batteryPercent <= 20) ngaoColors.dangerContainer else ngaoColors.safeContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                        title = strings.ramTitle,
                        primaryValue = "${(telemetry.ramUsagePercent * 100).toInt()}%",
                        secondaryValue = "${formatBytes(telemetry.ramAvailableBytes)} ${strings.freeLabel}",
                        progress = telemetry.ramUsagePercent,
                        icon = Icons.Filled.Memory,
                        accentColor = if (telemetry.ramUsagePercent > 0.82f) ngaoColors.warning else ngaoColors.info,
                        containerTint = if (telemetry.ramUsagePercent > 0.82f) ngaoColors.warningContainer else ngaoColors.infoContainer,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TelemetryMetricTile(
                        title = strings.storageTitle,
                        primaryValue = "${(telemetry.storageUsagePercent * 100).toInt()}%",
                        secondaryValue = "${formatBytes(telemetry.storageAvailableBytes)} ${strings.freeLabel}",
                        progress = telemetry.storageUsagePercent,
                        icon = Icons.Filled.Storage,
                        accentColor = if (telemetry.storageUsagePercent > 0.85f) ngaoColors.danger else ngaoColors.info,
                        containerTint = if (telemetry.storageUsagePercent > 0.85f) ngaoColors.dangerContainer else ngaoColors.infoContainer,
                        modifier = Modifier.weight(1f),
                    )
                    val (tempAccent, tempBg) = when (telemetry.thermalLevel) {
                        ThermalLevel.COOL -> ngaoColors.safe to ngaoColors.safeContainer
                        ThermalLevel.WARM -> ngaoColors.warning to ngaoColors.warningContainer
                        ThermalLevel.HOT, ThermalLevel.CRITICAL -> ngaoColors.danger to ngaoColors.dangerContainer
                    }
                    TelemetryMetricTile(
                        title = strings.thermalTitle,
                        primaryValue = "${String.format("%.1f", telemetry.batteryTempC)}°C",
                        secondaryValue = "Cores ${telemetry.cpuCores} • ${telemetry.thermalLevel.labelSw}",
                        progress = ((telemetry.batteryTempC - 20f) / 35f).coerceIn(0.1f, 1f),
                        icon = Icons.Filled.DeviceThermostat,
                        accentColor = tempAccent,
                        containerTint = tempBg,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Protection & Control Quick Modules
        item {
            SectionHeader(
                title = strings.modulesTitle,
                subtitle = strings.modulesSub,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickModuleRow(
                    icon = Icons.Filled.Bolt,
                    title = strings.ramServiceTitle,
                    subtitle = if (isEn) {
                        "RAM ${(telemetry.ramUsagePercent * 100).toInt()}% • ${state.memoryMonitor.highMemoryCount} high-mem processes • Service ${if (state.memoryMonitor.isServiceRunning) "Live" else "Standby"}"
                    } else {
                        "RAM ${(telemetry.ramUsagePercent * 100).toInt()}% • Michakato ya juu: ${state.memoryMonitor.highMemoryCount} • Huduma ${if (state.memoryMonitor.isServiceRunning) "Inawaka" else "Imesimama"}"
                    },
                    badge = if (state.memoryMonitor.isBoosting) "..." else if (state.memoryMonitor.isServiceRunning) "LIVE" else "BOOST",
                    badgeColor = if (state.memoryMonitor.highMemoryCount > 0) ngaoColors.danger else ngaoColors.safe,
                    badgeContainer = if (state.memoryMonitor.highMemoryCount > 0) ngaoColors.dangerContainer else ngaoColors.safeContainer,
                    onClick = {
                        onBoostRamClick()
                        onNavigateTab(NgaoTab.THERMAL)
                    },
                    testTag = "quick_module_ram_boost",
                )
                QuickModuleRow(
                    icon = Icons.Filled.AdminPanelSettings,
                    title = strings.fullPermTitle,
                    subtitle = if (isEn) {
                        "Permissions ${state.systemAuthority.totalGrantedPermissions}/${state.systemAuthority.totalPermissionsCount} ON • 24/7 Background: ${if (state.settings.backgroundGuardEnabled) "Active" else "Off"} • Device Admin: ${if (state.systemAuthority.isDeviceAdminActive) "ON" else "OFF"}"
                    } else {
                        "Ruhusa ${state.systemAuthority.totalGrantedPermissions}/${state.systemAuthority.totalPermissionsCount} ON • Background 24/7: ${if (state.settings.backgroundGuardEnabled) "Inawaka" else "Imezimwa"} • Device Admin: ${if (state.systemAuthority.isDeviceAdminActive) "ON" else "OFF"}"
                    },
                    badge = "${state.systemAuthority.totalGrantedPermissions}/${state.systemAuthority.totalPermissionsCount} ON",
                    badgeColor = if (state.systemAuthority.totalGrantedPermissions == state.systemAuthority.totalPermissionsCount) ngaoColors.safe else ngaoColors.warning,
                    badgeContainer = if (state.systemAuthority.totalGrantedPermissions == state.systemAuthority.totalPermissionsCount) ngaoColors.safeContainer else ngaoColors.warningContainer,
                    onClick = { onNavigateTab(NgaoTab.VAULT) },
                    testTag = "quick_module_authority",
                )
                QuickModuleRow(
                    icon = Icons.Filled.Download,
                    title = strings.dlTitle,
                    subtitle = if (isEn) "Multi-thread (${state.settings.downloadThreads}x) • Browser connected • ${state.downloads.size} files"
                    else "Kasi ya juu (${state.settings.downloadThreads}x) • Imeunganishwa na Browser • Faili ${state.downloads.size}",
                    badge = if (activeDownloads > 0) "$activeDownloads LIVE" else "${state.settings.downloadThreads}x",
                    badgeColor = ngaoColors.info,
                    badgeContainer = ngaoColors.infoContainer,
                    onClick = { onNavigateTab(NgaoTab.DOWNLOADS) },
                    testTag = "quick_module_downloads",
                )
                QuickModuleRow(
                    icon = Icons.Filled.Security,
                    title = strings.securityHeroTitle,
                    subtitle = if (isEn) "High risk: ${state.securityReport.highRiskCount} • Warnings: ${state.securityReport.warningCount}"
                    else "Hatari kubwa: ${state.securityReport.highRiskCount} • Tahadhari: ${state.securityReport.warningCount}",
                    badge = if (state.securityReport.highRiskCount == 0) strings.safeTag else strings.checkTag,
                    badgeColor = if (state.securityReport.highRiskCount == 0) ngaoColors.safe else ngaoColors.danger,
                    badgeContainer = if (state.securityReport.highRiskCount == 0) ngaoColors.safeContainer else ngaoColors.dangerContainer,
                    onClick = { onNavigateTab(NgaoTab.SECURITY) },
                    testTag = "quick_module_security",
                )
                QuickModuleRow(
                    icon = Icons.Outlined.Speed,
                    title = strings.thermalTitle,
                    subtitle = if (isEn) "Alert at ${state.settings.overheatThresholdC.toInt()}°C • Auto data restrict: ${if (state.settings.autoThermalDataThrottle) "On" else "Off"}"
                    else "Onyo: ${state.settings.overheatThresholdC.toInt()}°C • Zuia data kiotomatiki: ${if (state.settings.autoThermalDataThrottle) "Ndiyo" else "Hapana"}",
                    badge = "${String.format("%.1f", telemetry.batteryTempC)}°C",
                    badgeColor = if (isHot) ngaoColors.danger else ngaoColors.info,
                    badgeContainer = if (isHot) ngaoColors.dangerContainer else ngaoColors.infoContainer,
                    onClick = { onNavigateTab(NgaoTab.THERMAL) },
                    testTag = "quick_module_thermal",
                )
                QuickModuleRow(
                    icon = Icons.Filled.VpnLock,
                    title = strings.vpnTitle,
                    subtitle = if (isEn) "Ads blocked: ${state.settings.totalAdsBlocked} • Apps blocked: $blockedAppsCount"
                    else "Matangazo yaliyozuiwa: ${state.settings.totalAdsBlocked} • Programu zilizozuiwa: $blockedAppsCount",
                    badge = if (state.vpnState.isRunning) "ON" else "OFF",
                    badgeColor = if (state.vpnState.isRunning) ngaoColors.safe else ngaoColors.warning,
                    badgeContainer = if (state.vpnState.isRunning) ngaoColors.safeContainer else ngaoColors.warningContainer,
                    onClick = { onNavigateTab(NgaoTab.FIREWALL) },
                    testTag = "quick_module_firewall",
                )
                QuickModuleRow(
                    icon = Icons.Filled.Fingerprint,
                    title = strings.bioLockTitle,
                    subtitle = if (isEn) "Locked apps: $lockedCount • Auto-Clean: ${if (state.settings.autoCleanEnabled) "Every ${state.settings.autoCleanIntervalHours}h" else "Off"}"
                    else "Programu zilizofungwa: $lockedCount • Auto-Clean: ${if (state.settings.autoCleanEnabled) "Kila saa ${state.settings.autoCleanIntervalHours}" else "Imezimwa"}",
                    badge = if (state.settings.autoCleanEnabled) "AUTO" else "OFF",
                    badgeColor = if (state.settings.autoCleanEnabled) ngaoColors.safe else ngaoColors.warning,
                    badgeContainer = if (state.settings.autoCleanEnabled) ngaoColors.safeContainer else ngaoColors.warningContainer,
                    onClick = { onNavigateTab(NgaoTab.VAULT) },
                    testTag = "quick_module_vault",
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickModuleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    badgeContainer: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    NgaoCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPill(
                label = badge,
                color = badgeColor,
                containerColor = badgeContainer,
            )
        }
    }
}
