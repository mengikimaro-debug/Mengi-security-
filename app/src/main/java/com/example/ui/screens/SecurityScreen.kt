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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.system.AuditedAppInfo
import com.example.system.RiskSeverity
import com.example.ui.NgaoUiState
import com.example.ui.components.NgaoCard
import com.example.ui.components.RadarScanVisualizer
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.LocalNgaoColors

private enum class AppFilter {
    ALL,
    RISKY,
    SAFE,
}

@Composable
fun SecurityScreen(
    state: NgaoUiState,
    onRunScan: () -> Unit,
    onOpenFullReport: () -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onSwitchToThermal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val report = state.securityReport
    var selectedFilter by remember { mutableStateOf(AppFilter.ALL) }

    val filteredApps = remember(report.apps, selectedFilter) {
        when (selectedFilter) {
            AppFilter.ALL -> report.apps
            AppFilter.RISKY -> report.apps.filter { it.riskSeverity != RiskSeverity.SAFE }
            AppFilter.SAFE -> report.apps.filter { it.riskSeverity == RiskSeverity.SAFE }
        }
    }

    val scanAccent = when {
        report.highRiskCount > 0 -> ngaoColors.danger
        report.warningCount > 0 -> ngaoColors.warning
        else -> ngaoColors.safe
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Android 16 Segmented Section Switcher (Security | Thermal & CPU)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = true,
                    onClick = {},
                    leadingIcon = { Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.navSecurity) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = false,
                    onClick = onSwitchToThermal,
                    leadingIcon = { Icon(Icons.Filled.DeviceThermostat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.thermalTitle) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("switch_to_thermal_chip"),
                )
            }
        }

        // Security Audit Hero Card
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                accentColor = scanAccent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        RadarScanVisualizer(
                            isScanning = state.isScanningSecurity,
                            accentColor = scanAccent,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = strings.securityHeroTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (state.isScanningSecurity) {
                                    strings.securityScanningSub
                                } else {
                                    "${report.apps.size} ${strings.appsScannedLabel}: " +
                                        "${report.highRiskCount} ${strings.highRiskTag} • ${report.warningCount} ${strings.warningTag} • ${report.safeCount} ${strings.safeTag}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onRunScan,
                            enabled = !state.isScanningSecurity,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("security_scan_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.isScanningSecurity) strings.scanning else strings.scanNow,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        FilledTonalButton(
                            onClick = onOpenFullReport,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_full_report_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.fullReport)
                        }
                    }
                }
            }
        }

        // Device Security Posture
        item {
            SectionHeader(
                title = strings.devicePostureTitle,
                subtitle = strings.devicePostureSub,
            )
        }

        items(report.postureChecks, key = { it.id }) { check ->
            val color = if (check.isSecure) ngaoColors.safe else ngaoColors.warning
            val bg = if (check.isSecure) ngaoColors.safeContainer else ngaoColors.warningContainer
            NgaoCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (check.isSecure) Icons.Filled.GppGood else Icons.Filled.GppMaybe,
                        contentDescription = check.titleSw,
                        tint = color,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = check.titleSw,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = check.detailSw,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(
                        label = if (check.isSecure) strings.safeTag else strings.checkTag,
                        color = color,
                        containerColor = bg,
                    )
                }
            }
        }

        // Installed Applications Audit List
        item {
            SectionHeader(
                title = "${strings.installedAppsTitle} (${filteredApps.size})",
                subtitle = strings.installedAppsSub,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    AppFilter.ALL to strings.filterAll,
                    AppFilter.RISKY to strings.filterRisky,
                    AppFilter.SAFE to strings.filterSafe,
                ).forEach { (filter, label) ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(label) },
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = strings.safeTag,
                            tint = ngaoColors.safe,
                            modifier = Modifier.size(38.dp),
                        )
                        Text(
                            text = strings.noAppsInCategory,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = strings.noRisksSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                AuditedAppRow(
                    app = app,
                    onOpenSettings = { onOpenAppSettings(app.packageName) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AuditedAppRow(
    app: AuditedAppInfo,
    onOpenSettings: () -> Unit,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val (color, bg, icon, tagLabel) = when (app.riskSeverity) {
        RiskSeverity.HIGH -> Quadruple(ngaoColors.danger, ngaoColors.dangerContainer, Icons.Filled.Error, strings.highRiskTag)
        RiskSeverity.WARNING -> Quadruple(ngaoColors.warning, ngaoColors.warningContainer, Icons.Filled.Warning, strings.warningTag)
        RiskSeverity.SAFE -> Quadruple(ngaoColors.safe, ngaoColors.safeContainer, Icons.Filled.CheckCircle, strings.safeTag)
    }

    NgaoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tagLabel,
                    tint = color,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(
                        label = tagLabel,
                        color = color,
                        containerColor = bg,
                    )
                }
                Text(
                    text = "${app.installerSource} • v${app.versionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (app.riskReasons.isNotEmpty()) {
                    Text(
                        text = app.riskReasons.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = color,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("inspect_app_${app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenInNew,
                    contentDescription = app.appName,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
