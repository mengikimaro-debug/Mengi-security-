package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.MemoryMonitorState
import com.example.system.ProcessMemoryRecord
import com.example.system.formatBytes
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNgaoColors

@Composable
fun RamBoostMonitorCard(
    memoryState: MemoryMonitorState,
    onToggleMonitorService: (Boolean) -> Unit,
    onBoostRamNow: () -> Unit,
    onScanProcessesNow: () -> Unit,
    onSetThresholdMb: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val isEn = strings.lang == AppLanguage.ENGLISH

    val usagePct = (memoryState.ramUsagePercent * 100).toInt()
    val accent = when {
        memoryState.ramUsagePercent >= 0.85f || memoryState.highMemoryCount > 0 -> ngaoColors.danger
        memoryState.ramUsagePercent >= 0.70f -> ngaoColors.warning
        else -> ngaoColors.safe
    }
    val containerTint = when {
        memoryState.ramUsagePercent >= 0.85f || memoryState.highMemoryCount > 0 -> ngaoColors.dangerContainer
        memoryState.ramUsagePercent >= 0.70f -> ngaoColors.warningContainer
        else -> ngaoColors.safeContainer
    }

    NgaoCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        accentColor = accent,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Live Service Status Pill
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
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(containerTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = strings.ramServiceTitle,
                            tint = accent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        StatusPill(
                            label = if (memoryState.isServiceRunning) strings.ramServiceRunning else strings.ramServiceStopped,
                            color = if (memoryState.isServiceRunning) ngaoColors.safe else ngaoColors.info,
                            containerColor = if (memoryState.isServiceRunning) ngaoColors.safeContainer else ngaoColors.infoContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${strings.ramTitle}: $usagePct%",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Text(
                    text = formatBytes(memoryState.availRamBytes),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }

            LinearProgressIndicator(
                progress = { memoryState.ramUsagePercent.coerceIn(0.02f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            Text(
                text = if (isEn) {
                    "Used ${formatBytes(memoryState.usedRamBytes)} of ${formatBytes(memoryState.totalRamBytes)} • " +
                        "${memoryState.processes.size} processes inspected • ${memoryState.backgroundTrimCandidatesCount} trim candidates"
                } else {
                    "Imetumika ${formatBytes(memoryState.usedRamBytes)} kati ya ${formatBytes(memoryState.totalRamBytes)} • " +
                        "Michakato ${memoryState.processes.size} imepimwa • App ${memoryState.backgroundTrimCandidatesCount} za nyuma"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Foreground Service Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = strings.ramServiceToggleLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = memoryState.isServiceRunning,
                    onCheckedChange = onToggleMonitorService,
                    modifier = Modifier.testTag("ram_monitor_service_switch"),
                )
            }

            // Threshold Selector Chips (32 / 64 / 128 MB)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${strings.ramThresholdLabel}: ${memoryState.highMemoryThresholdMb} MB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(32, 64, 128, 256).forEach { mb ->
                        FilterChip(
                            selected = memoryState.highMemoryThresholdMb == mb,
                            onClick = { onSetThresholdMb(mb) },
                            label = { Text("$mb MB") },
                            modifier = Modifier.testTag("ram_threshold_${mb}mb"),
                        )
                    }
                }
            }

            // Last Boost Summary Banner
            if (memoryState.lastBoostTimestamp > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ngaoColors.safeContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${strings.ramLastBoostPrefix}: +${formatBytes(memoryState.lastBoostReclaimedBytes)} RAM • ${memoryState.lastBoostKilledCount} apps",
                        style = MaterialTheme.typography.labelMedium,
                        color = ngaoColors.safe,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Primary Boost RAM & Inspect Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onBoostRamNow,
                    enabled = !memoryState.isBoosting,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("boost_ram_now_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    if (memoryState.isBoosting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.ramBoostingLabel, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.ramBoostBtn, fontWeight = FontWeight.SemiBold)
                    }
                }

                FilledTonalButton(
                    onClick = onScanProcessesNow,
                    enabled = !memoryState.isScanning,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scan_process_memory_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.ramScanProcessesBtn, maxLines = 1)
                }
            }

            // Detected Processes from ActivityManager.getProcessMemoryInfo
            if (memoryState.processes.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = strings.ramDetectedProcessesTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    memoryState.processes.take(8).forEach { proc ->
                        ProcessMemoryRow(proc = proc)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessMemoryRow(proc: ProcessMemoryRecord) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val badgeColor = if (proc.isHighMemory) ngaoColors.danger else ngaoColors.safe
    val badgeBg = if (proc.isHighMemory) ngaoColors.dangerContainer else ngaoColors.safeContainer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = proc.appLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "PID ${proc.pid} • ${proc.importanceLabel} • Dirty ${formatBytes(proc.privateDirtyBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatBytes(proc.totalPssBytes),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
            )
            StatusPill(
                label = if (proc.isHighMemory) strings.ramHighMemLabel else strings.ramNormalMemLabel,
                color = badgeColor,
                containerColor = badgeBg,
            )
        }
    }
}
