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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.SystemAuthorityState
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.LocalNgaoColors

@Composable
fun FullPermissionsBackgroundCard(
    authority: SystemAuthorityState,
    backgroundGuardEnabled: Boolean,
    isRamMonitorRunning: Boolean,
    isAutoCleanEnabled: Boolean,
    onToggleBackgroundGuard: (Boolean) -> Unit,
    onActivateAllNow: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestWriteSettings: () -> Unit,
    onRequestDndAccess: () -> Unit,
    onRequestVpnConsent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val isEn = strings.lang == AppLanguage.ENGLISH

    val granted = authority.totalGrantedPermissions
    val total = authority.totalPermissionsCount
    val allGranted = granted == total
    val progress = (granted.toFloat() / total.toFloat()).coerceIn(0.05f, 1f)

    val headerAccent = if (allGranted) ngaoColors.safe else ngaoColors.info
    val headerBg = if (allGranted) ngaoColors.safeContainer else ngaoColors.infoContainer

    NgaoCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        accentColor = headerAccent,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        .background(headerBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = strings.fullPermTitle,
                        tint = headerAccent,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.fullPermTitle,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            label = "$granted/$total ON",
                            color = headerAccent,
                            containerColor = headerBg,
                        )
                    }
                    Text(
                        text = strings.fullPermSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = headerAccent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            // Master Background System Guard Switch (Auto-Boot + Live RAM Service + AutoClean Worker)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = null,
                    tint = if (backgroundGuardEnabled) ngaoColors.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.bgGuardMasterTitle,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (isEn) {
                            "RAM Service: ${if (isRamMonitorRunning) "ON" else "OFF"} • Auto-Clean: ${if (isAutoCleanEnabled) "ON" else "OFF"} • Auto-Boot: ON"
                        } else {
                            "Huduma ya RAM: ${if (isRamMonitorRunning) "ON" else "OFF"} • Auto-Clean: ${if (isAutoCleanEnabled) "ON" else "OFF"} • Auto-Boot: ON"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = backgroundGuardEnabled,
                    onCheckedChange = onToggleBackgroundGuard,
                    modifier = Modifier.testTag("full_bg_guard_switch"),
                )
            }

            // One-tap Activate All Permissions & Start All Background Services
            Button(
                onClick = onActivateAllNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("activate_all_permissions_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (allGranted) strings.fullPermAllActiveBtn else strings.fullPermActivateNextBtn,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Individual real Android permission checklist
            PermissionToggleRow(
                icon = Icons.Filled.NotificationsActive,
                title = if (isEn) "Background Alerts (Notifications)" else "Arifa za Background (Notifications)",
                granted = authority.canPostNotifications,
                onGrant = onRequestNotifications,
                testTag = "perm_row_notifications",
            )
            PermissionToggleRow(
                icon = Icons.Filled.BatteryChargingFull,
                title = if (isEn) "Unrestricted Background Battery" else "Background Bila Kikomo (Battery)",
                granted = authority.isBatteryOptimizationIgnored,
                onGrant = onRequestBatteryUnrestricted,
                testTag = "perm_row_battery",
            )
            PermissionToggleRow(
                icon = Icons.Filled.AdminPanelSettings,
                title = if (isEn) "Android Device Administrator" else "Mamlaka ya Device Administrator",
                granted = authority.isDeviceAdminActive,
                onGrant = onRequestDeviceAdmin,
                testTag = "perm_row_admin",
            )
            PermissionToggleRow(
                icon = Icons.Filled.Visibility,
                title = if (isEn) "App Usage & Background Monitor" else "Ufuatiliaji wa Programu (Usage Access)",
                granted = authority.hasUsageStatsAccess,
                onGrant = onRequestUsageAccess,
                testTag = "perm_row_usage",
            )
            PermissionToggleRow(
                icon = Icons.Filled.Tune,
                title = if (isEn) "Modify Android System Settings" else "Badili Mipangilio ya Mfumo (Write Settings)",
                granted = authority.canWriteSystemSettings,
                onGrant = onRequestWriteSettings,
                testTag = "perm_row_write_settings",
            )
            PermissionToggleRow(
                icon = Icons.Filled.DoNotDisturbOn,
                title = if (isEn) "Do Not Disturb System Policy" else "Mamlaka ya Ukimya (Do Not Disturb)",
                granted = authority.hasDndPolicyAccess,
                onGrant = onRequestDndAccess,
                testTag = "perm_row_dnd",
            )
            PermissionToggleRow(
                icon = Icons.Filled.VpnLock,
                title = if (isEn) "Background VPN Shield (Ads & Data)" else "Ngao ya VPN ya Background (Ads & Data)",
                granted = authority.isVpnPrepared,
                onGrant = onRequestVpnConsent,
                testTag = "perm_row_vpn",
            )
        }
    }
}

@Composable
private fun PermissionToggleRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    onGrant: () -> Unit,
    testTag: String,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) ngaoColors.safe else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (granted) {
            StatusPill(
                label = "ON",
                color = ngaoColors.safe,
                containerColor = ngaoColors.safeContainer,
                icon = Icons.Filled.CheckCircle,
            )
        } else {
            FilledTonalButton(
                onClick = onGrant,
                modifier = Modifier.testTag(testTag),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(strings.turnOnBtn)
            }
        }
    }
}
