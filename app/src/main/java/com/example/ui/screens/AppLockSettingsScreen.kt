package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.NgaoUiState
import com.example.ui.components.FullPermissionsBackgroundCard
import com.example.ui.components.NgaoCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SystemAuthorityCard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.LocalNgaoColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppLockSettingsScreen(
    state: NgaoUiState,
    biometricAvailable: Boolean,
    onRequestToggleBiometricLock: (Boolean) -> Unit,
    onLockVaultNow: () -> Unit,
    onToggleAppBiometricLock: (packageName: String, appName: String, currentlyLocked: Boolean) -> Unit,
    onSetAutoClean: (enabled: Boolean, intervalHours: Int?) -> Unit,
    onToggleBackgroundGuard: (Boolean) -> Unit,
    onActivateAllPermissions: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestVpnConsent: () -> Unit,
    onRunCleanNow: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onRevokeDeviceAdmin: () -> Unit,
    onLockScreenNow: () -> Unit,
    onToggleCameraLock: (Boolean) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onSetSystemBrightness: (Int) -> Unit,
    onSetScreenTimeoutMs: (Int) -> Unit,
    onSetAutoRotate: (Boolean) -> Unit,
    onToggleDnd: (Boolean) -> Unit,
    onRequestDndAccess: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onOpenBatterySaverSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onOpenBatteryOptSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val isEn = strings.lang == AppLanguage.ENGLISH
    val lockedCount = remember(state.appRules) {
        state.appRules.values.count { it.isBiometricLocked }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Language & Android 16 Appearance Card
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            tint = ngaoColors.info,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.languageTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                strings.languageSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilterChip(
                            selected = state.settings.languageCode == "sw",
                            onClick = { onSetLanguage("sw") },
                            label = { Text("Kiswahili") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lang_sw_chip"),
                        )
                        FilterChip(
                            selected = state.settings.languageCode == "en",
                            onClick = { onSetLanguage("en") },
                            label = { Text("English") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lang_en_chip"),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = ngaoColors.safe,
                        )
                        Text(
                            text = strings.appearanceTitle,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = !state.settings.darkTheme,
                            onClick = { onSetDarkTheme(false) },
                            label = { Text(strings.lightModeLabel) },
                        )
                        FilterChip(
                            selected = state.settings.darkTheme,
                            onClick = { onSetDarkTheme(true) },
                            label = { Text(strings.darkModeLabel) },
                        )
                    }
                }
            }
        }

        // Full Permissions & 24/7 Background System Guard
        item {
            SectionHeader(
                title = strings.fullPermTitle,
                subtitle = strings.fullPermSub,
            )
        }

        item {
            FullPermissionsBackgroundCard(
                authority = state.systemAuthority,
                backgroundGuardEnabled = state.settings.backgroundGuardEnabled,
                isRamMonitorRunning = state.memoryMonitor.isServiceRunning,
                isAutoCleanEnabled = state.settings.autoCleanEnabled,
                onToggleBackgroundGuard = onToggleBackgroundGuard,
                onActivateAllNow = onActivateAllPermissions,
                onRequestNotifications = onRequestNotifications,
                onRequestBatteryUnrestricted = onOpenBatteryOptSettings,
                onRequestDeviceAdmin = onRequestDeviceAdmin,
                onRequestUsageAccess = onOpenUsageAccessSettings,
                onRequestWriteSettings = onRequestWriteSettings,
                onRequestDndAccess = onRequestDndAccess,
                onRequestVpnConsent = onRequestVpnConsent,
            )
        }

        // Android System Authority Hub (Mamlaka ya Kutawala Mfumo wa Android)
        item {
            SectionHeader(
                title = strings.authorityTitle,
                subtitle = strings.authoritySub,
            )
        }

        item {
            SystemAuthorityCard(
                authority = state.systemAuthority,
                onRequestDeviceAdmin = onRequestDeviceAdmin,
                onRevokeDeviceAdmin = onRevokeDeviceAdmin,
                onLockScreenNow = onLockScreenNow,
                onToggleCameraLock = onToggleCameraLock,
                onRequestWriteSettings = onRequestWriteSettings,
                onSetBrightness = onSetSystemBrightness,
                onSetScreenTimeoutMs = onSetScreenTimeoutMs,
                onSetAutoRotate = onSetAutoRotate,
                onToggleDnd = onToggleDnd,
                onRequestDndAccess = onRequestDndAccess,
                onOpenStorageSettings = onOpenStorageSettings,
                onOpenBatterySaverSettings = onOpenBatterySaverSettings,
                onOpenSecuritySettings = onOpenSecuritySettings,
                onOpenVpnSettings = onOpenVpnSettings,
                onOpenBatteryOptSettings = onOpenBatteryOptSettings,
                onOpenAppSettings = onOpenAppSettings,
            )
        }

        // Biometric App Lock Card
        item {
            NgaoCard(
                accentColor = if (state.settings.biometricAppLockEnabled) ngaoColors.safe else ngaoColors.info,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(ngaoColors.safeContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = strings.bioLockTitle,
                                tint = ngaoColors.safe,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.bioLockTitle,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = if (biometricAvailable) {
                                    "${strings.bioLockReady}: $lockedCount"
                                } else {
                                    strings.bioLockNotReady
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.settings.biometricAppLockEnabled,
                            onCheckedChange = onRequestToggleBiometricLock,
                            modifier = Modifier.testTag("biometric_lock_master_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onLockVaultNow,
                            enabled = biometricAvailable,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("lock_vault_now_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.testLockBtn, fontWeight = FontWeight.SemiBold)
                        }

                        FilledTonalButton(
                            onClick = onOpenUsageAccessSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("open_usage_access_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (state.hasUsageStatsAccess) strings.usageGranted else strings.usageRequest,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Background Auto-Clean Card
        item {
            SectionHeader(
                title = strings.autoCleanTitle,
                subtitle = strings.autoCleanSub,
            )
        }

        item {
            NgaoCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoMode,
                                contentDescription = null,
                                tint = ngaoColors.info,
                                modifier = Modifier.size(24.dp),
                            )
                            Column {
                                Text(strings.autoCleanSwitchTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strings.autoCleanSwitchSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = state.settings.autoCleanEnabled,
                            onCheckedChange = { onSetAutoClean(it, null) },
                            modifier = Modifier.testTag("auto_clean_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1, 6, 12, 24).forEach { hours ->
                            FilterChip(
                                selected = state.settings.autoCleanIntervalHours == hours,
                                onClick = { onSetAutoClean(true, hours) },
                                label = { Text(if (isEn) "${hours}h" else "Saa $hours") },
                                modifier = Modifier.testTag("autoclean_interval_${hours}h"),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRunCleanNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_run_clean_now"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.runCleanNowBtn)
                    }
                }
            }
        }

        // Sensitive Apps Protected by Biometric Lock
        item {
            SectionHeader(
                title = "${strings.sensitiveAppsTitle} (${state.securityReport.apps.size})",
                subtitle = strings.sensitiveAppsSub,
            )
        }

        items(state.securityReport.apps.take(20), key = { "lock_${it.packageName}" }) { app ->
            val isLocked = state.appRules[app.packageName]?.isBiometricLocked == true
            NgaoCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = if (isLocked) ngaoColors.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isLocked) strings.lockedByBio else strings.unlockedLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isLocked) ngaoColors.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isLocked,
                        onCheckedChange = {
                            onToggleAppBiometricLock(app.packageName, app.appName, isLocked)
                        },
                        modifier = Modifier.testTag("applock_switch_${app.packageName}"),
                    )
                }
            }
        }

        // Activity Logs
        item {
            SectionHeader(
                title = strings.logsTitle,
                subtitle = strings.logsSub,
                trailing = {
                    if (state.recentLogs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.clearLogsBtn)
                        }
                    }
                }
            )
        }

        if (state.recentLogs.isEmpty()) {
            item {
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = strings.noLogsYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(state.recentLogs.take(15), key = { it.id }) { log ->
                val (catColor, catBg) = when (log.category) {
                    "SECURITY" -> ngaoColors.safe to ngaoColors.safeContainer
                    "THERMAL" -> ngaoColors.danger to ngaoColors.dangerContainer
                    "VPN", "DOWNLOAD" -> ngaoColors.info to ngaoColors.infoContainer
                    else -> ngaoColors.warning to ngaoColors.warningContainer
                }
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = log.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                label = dateFormat.format(Date(log.timestamp)),
                                color = catColor,
                                containerColor = catBg,
                            )
                        }
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
