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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.ThermalLevel
import com.example.system.formatBytes
import com.example.ui.NgaoUiState
import com.example.ui.components.NgaoCard
import com.example.ui.components.RamBoostMonitorCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNgaoColors
import kotlin.math.roundToInt

@Composable
fun ThermalCleanerScreen(
    state: NgaoUiState,
    onCoolCpuNow: () -> Unit,
    onRunCacheClean: () -> Unit,
    onToggleMemoryMonitorService: (Boolean) -> Unit,
    onBoostRamNow: () -> Unit,
    onScanProcessMemoryNow: () -> Unit,
    onSetHighMemoryThresholdMb: (Int) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onAutoThrottleToggle: (Boolean) -> Unit,
    onOpenStorageSettings: () -> Unit,
    onOpenBatterySaverSettings: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenDataSaverSettings: () -> Unit,
    onSwitchToSecurity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val isEn = strings.lang == AppLanguage.ENGLISH
    val telemetry = state.telemetry

    val (tempColor, tempBg) = when (telemetry.thermalLevel) {
        ThermalLevel.COOL -> ngaoColors.safe to ngaoColors.safeContainer
        ThermalLevel.WARM -> ngaoColors.warning to ngaoColors.warningContainer
        ThermalLevel.HOT, ThermalLevel.CRITICAL -> ngaoColors.danger to ngaoColors.dangerContainer
    }

    val recommendations = buildList {
        if (telemetry.isCharging && telemetry.batteryTempC >= 37f) {
            add(
                if (isEn) "Unplug the charger briefly — charging during heavy load raises battery and CPU heat."
                else "Ondoa chaja kwa muda mfupi — kuchaji wakati wa matumizi mazito huongeza joto la betri na CPU."
            )
        }
        if (telemetry.ramUsagePercent > 0.72f) {
            add(
                if (isEn) "RAM usage is high (${(telemetry.ramUsagePercent * 100).toInt()}%). Tap 'Cool Processor' to trim background apps."
                else "RAM iko juu (${(telemetry.ramUsagePercent * 100).toInt()}%). Bonyeza 'Pooza Processor' kusimamisha programu za nyuma."
            )
        }
        if (!telemetry.isPowerSaveMode) {
            add(
                if (isEn) "Enable Android Battery Saver to automatically lower CPU clock load and background sync."
                else "Washa Battery Saver ya Android kupunguza kasi ya processor na michakato ya nyuma kiotomatiki."
            )
        }
        add(
            if (isEn) "Lower screen brightness and avoid direct sunlight or heavy cases during gaming or video streaming."
            else "Punguza mwangaza wa skrini (Brightness) na epuka jua la moja kwa moja wakati wa michezo au video."
        )
        add(
            if (isEn) "Enable the VPN App Firewall to pause data-heavy apps heating up your mobile modem."
            else "Washa Kizuia Data cha VPN kupunguza programu nzito zinazovuta intaneti mfululizo."
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Segmented Switcher (Security | Thermal & CPU)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onSwitchToSecurity,
                    leadingIcon = { Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.navSecurity) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("switch_to_security_chip"),
                )
                FilterChip(
                    selected = true,
                    onClick = {},
                    leadingIcon = { Icon(Icons.Filled.DeviceThermostat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.thermalTitle) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Matte Android 16 CPU Thermal Hero Card (Zero neon image)
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                accentColor = tempColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            StatusPill(
                                label = telemetry.thermalLevel.labelSw.uppercase(),
                                color = tempColor,
                                containerColor = tempBg,
                                icon = Icons.Filled.DeviceThermostat,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${String.format("%.1f", telemetry.batteryTempC)}°C",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${strings.thermalHeroSub}: ${telemetry.powerThermalStatusSw} • Cores ${telemetry.cpuCores}" +
                                    (telemetry.cpuCurFreqMhz?.let { " ($it MHz)" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(tempBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AcUnit,
                                contentDescription = strings.thermalTitle,
                                tint = tempColor,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    Button(
                        onClick = onCoolCpuNow,
                        enabled = !state.isCooling,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cool_cpu_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (state.isCooling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.coolingCpu, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Filled.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.coolCpuBtn, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Live RAM Monitor Service (ActivityManager.getProcessMemoryInfo) & RAM Boost
        item {
            SectionHeader(
                title = strings.ramServiceTitle,
                subtitle = strings.ramServiceSub,
            )
        }

        item {
            RamBoostMonitorCard(
                memoryState = state.memoryMonitor,
                onToggleMonitorService = onToggleMemoryMonitorService,
                onBoostRamNow = onBoostRamNow,
                onScanProcessesNow = onScanProcessMemoryNow,
                onSetThresholdMb = onSetHighMemoryThresholdMb,
            )
        }

        // Automatic Overheat Guard Settings
        item {
            SectionHeader(
                title = strings.autoThermalTitle,
                subtitle = strings.autoThermalSub,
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.alertThresholdTitle,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = strings.alertThresholdSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${state.settings.overheatThresholdC.roundToInt()}°C",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = tempColor,
                        )
                    }

                    Slider(
                        value = state.settings.overheatThresholdC,
                        onValueChange = { onThresholdChange(it.roundToInt().toFloat()) },
                        valueRange = 38f..46f,
                        steps = 7,
                        modifier = Modifier.testTag("overheat_threshold_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.autoRestrictDataTitle,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = strings.autoRestrictDataSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = state.settings.autoThermalDataThrottle,
                            onCheckedChange = onAutoThrottleToggle,
                            modifier = Modifier.testTag("auto_thermal_throttle_switch"),
                        )
                    }
                }
            }
        }

        // Cooling Tips & System Shortcuts
        item {
            SectionHeader(
                title = strings.coolingTipsTitle,
                subtitle = strings.coolingTipsSub,
            )
        }

        item {
            NgaoCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    recommendations.forEach { tip ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TipsAndUpdates,
                                contentDescription = null,
                                tint = ngaoColors.warning,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp),
                            )
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenBatterySaverSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_battery_saver_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.batterySaverBtn, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onOpenDisplaySettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_display_settings_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.BrightnessMedium, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.brightnessBtn, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Cache, RAM & Junk File Cleaner
        item {
            SectionHeader(
                title = strings.cacheCleanerTitle,
                subtitle = strings.cacheCleanerSub,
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.ramTitle}: ${formatBytes(telemetry.ramUsedBytes)}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${strings.storageTitle} ${strings.freeLabel}: ${formatBytes(telemetry.storageAvailableBytes)} • ${strings.cacheLabel}: ${formatBytes(state.localCacheEstimateBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = null,
                            tint = ngaoColors.safe,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Button(
                        onClick = onRunCacheClean,
                        enabled = !state.isCleaning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cleaner_run_now_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isCleaning) strings.cleaningProgress else strings.cleanCacheRamBtn,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenStorageSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_storage_manager_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.FolderDelete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.systemStorageBtn, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenDataSaverSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_data_saver_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.DataSaverOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.dataSaverBtn, maxLines = 1)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
