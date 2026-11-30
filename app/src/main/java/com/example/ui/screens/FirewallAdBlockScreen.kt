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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BlockedDomainEntity
import com.example.ui.NgaoUiState
import com.example.ui.components.NgaoCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNgaoColors
import com.example.vpn.VpnShieldMode

private enum class FirewallSubTab {
    APP_DATA,
    AD_DOMAINS,
}

@Composable
fun FirewallAdBlockScreen(
    state: NgaoUiState,
    onRequestStartAdBlocker: () -> Unit,
    onRequestStartAppFirewall: () -> Unit,
    onStopVpn: () -> Unit,
    onToggleAppDataBlock: (packageName: String, appName: String, currentlyBlocked: Boolean) -> Unit,
    onAddCustomDomain: (String) -> Unit,
    onToggleDomain: (BlockedDomainEntity) -> Unit,
    onDeleteCustomDomain: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val vpn = state.vpnState
    var activeSubTab by remember { mutableStateOf(FirewallSubTab.APP_DATA) }
    var searchQuery by remember { mutableStateOf("") }
    var newDomainInput by remember { mutableStateOf("") }

    val blockedAppsCount = remember(state.appRules) {
        state.appRules.values.count { it.isDataBlocked }
    }
    val filteredApps = remember(state.securityReport.apps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.securityReport.apps.filter { app ->
            q.isEmpty() || app.appName.lowercase().contains(q) || app.packageName.lowercase().contains(q)
        }
    }
    val displayedDomains = remember(state.blockedDomains, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.blockedDomains
            .filter { q.isEmpty() || it.domain.contains(q) || it.category.lowercase().contains(q) }
            .take(40)
    }

    val (accent, accentBg) = when (vpn.mode) {
        VpnShieldMode.DNS_AD_BLOCKER -> ngaoColors.safe to ngaoColors.safeContainer
        VpnShieldMode.APP_DATA_FIREWALL -> ngaoColors.info to ngaoColors.infoContainer
        VpnShieldMode.OFF -> ngaoColors.warning to ngaoColors.warningContainer
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Android 16 Matte VPN Master Card
        item {
            NgaoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                accentColor = accent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(accentBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VpnLock,
                                    contentDescription = strings.vpnTitle,
                                    tint = accent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = strings.vpnTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = vpn.mode.labelSw,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        StatusPill(
                            label = if (vpn.isRunning) "ON" else "OFF",
                            color = accent,
                            containerColor = accentBg,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatMiniBox(
                            label = strings.adsBlockedLabel,
                            value = "${state.settings.totalAdsBlocked}",
                            color = ngaoColors.safe,
                            container = ngaoColors.safeContainer,
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniBox(
                            label = strings.blockedAppsLabel,
                            value = "$blockedAppsCount",
                            color = ngaoColors.info,
                            container = ngaoColors.infoContainer,
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniBox(
                            label = strings.blockedPacketsLabel,
                            value = "${vpn.sessionBlockedPackets}",
                            color = ngaoColors.warning,
                            container = ngaoColors.warningContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (vpn.mode == VpnShieldMode.DNS_AD_BLOCKER) {
                            Button(
                                onClick = onRequestStartAdBlocker,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_adblock_vpn_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startAdBlockBtn, maxLines = 1)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onRequestStartAdBlocker,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_adblock_vpn_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startAdBlockBtn, maxLines = 1)
                            }
                        }

                        if (vpn.mode == VpnShieldMode.APP_DATA_FIREWALL) {
                            Button(
                                onClick = onRequestStartAppFirewall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_app_firewall_vpn_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.WifiOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startAppFirewallBtn, maxLines = 1)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onRequestStartAppFirewall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_app_firewall_vpn_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.WifiOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startAppFirewallBtn, maxLines = 1)
                            }
                        }
                    }

                    if (vpn.isRunning) {
                        OutlinedButton(
                            onClick = onStopVpn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("stop_vpn_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.stopVpnBtn)
                        }
                    }

                    Text(
                        text = strings.vpnExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (vpn.recentBlockedEvents.isNotEmpty()) {
            item {
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = strings.recentBlockedTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = ngaoColors.safe,
                        )
                        vpn.recentBlockedEvents.take(5).forEach { event ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = event.domain,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = strings.blockedBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ngaoColors.danger,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeSubTab == FirewallSubTab.APP_DATA,
                    onClick = { activeSubTab = FirewallSubTab.APP_DATA },
                    label = { Text(strings.subTabAppData) },
                    modifier = Modifier.testTag("firewall_tab_app_data"),
                )
                FilterChip(
                    selected = activeSubTab == FirewallSubTab.AD_DOMAINS,
                    onClick = { activeSubTab = FirewallSubTab.AD_DOMAINS },
                    label = { Text(strings.subTabAdDomains) },
                    modifier = Modifier.testTag("firewall_tab_ad_domains"),
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (activeSubTab == FirewallSubTab.APP_DATA) strings.searchAppsHint
                        else strings.searchDomainsHint
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firewall_search_input"),
            )
        }

        if (activeSubTab == FirewallSubTab.APP_DATA) {
            item {
                SectionHeader(
                    title = "${strings.appDataControlTitle} (${filteredApps.size})",
                    subtitle = strings.appDataControlSub,
                )
            }

            items(filteredApps, key = { it.packageName }) { app ->
                val isBlocked = state.appRules[app.packageName]?.isDataBlocked == true
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (isBlocked) Icons.Filled.WifiOff else Icons.Filled.Block,
                            contentDescription = null,
                            tint = if (isBlocked) ngaoColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                text = if (isBlocked) strings.dataBlockedLabel else app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBlocked) ngaoColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = isBlocked,
                            onCheckedChange = {
                                onToggleAppDataBlock(app.packageName, app.appName, isBlocked)
                            },
                            modifier = Modifier.testTag("data_block_switch_${app.packageName}"),
                        )
                    }
                }
            }
        } else {
            item {
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newDomainInput,
                            onValueChange = { newDomainInput = it },
                            placeholder = { Text(strings.customDomainHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_domain_input"),
                        )
                        Button(
                            onClick = {
                                if (newDomainInput.isNotBlank()) {
                                    onAddCustomDomain(newDomainInput)
                                    newDomainInput = ""
                                }
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("add_custom_domain_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "${strings.domainsListTitle} (${state.blockedDomains.size})",
                    subtitle = strings.domainsListSub,
                )
            }

            items(displayedDomains, key = { it.domain }) { domainItem ->
                NgaoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = domainItem.domain,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${domainItem.category} • ${strings.blockedTimesPrefix} ${domainItem.blockedHits}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (domainItem.isCustom) {
                            IconButton(onClick = { onDeleteCustomDomain(domainItem.domain) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = domainItem.domain,
                                    tint = ngaoColors.danger,
                                )
                            }
                        }
                        Switch(
                            checked = domainItem.enabled,
                            onCheckedChange = { onToggleDomain(domainItem) },
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatMiniBox(
    label: String,
    value: String,
    color: Color,
    container: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = color,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
