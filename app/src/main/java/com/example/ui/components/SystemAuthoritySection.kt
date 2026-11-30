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
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.example.system.SystemAuthorityState
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalNgaoStrings
import com.example.ui.theme.LocalNgaoColors
import kotlin.math.roundToInt

@Composable
fun SystemAuthorityCard(
    authority: SystemAuthorityState,
    onRequestDeviceAdmin: () -> Unit,
    onRevokeDeviceAdmin: () -> Unit,
    onLockScreenNow: () -> Unit,
    onToggleCameraLock: (Boolean) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onSetBrightness: (Int) -> Unit,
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
    modifier: Modifier = Modifier,
) {
    val ngaoColors = LocalNgaoColors.current
    val strings = LocalNgaoStrings.current
    val isEn = strings.lang == AppLanguage.ENGLISH

    val activeCount = authority.activeAuthorityCount
    val adminAccent = if (authority.isDeviceAdminActive) ngaoColors.safe else ngaoColors.warning
    val adminBg = if (authority.isDeviceAdminActive) ngaoColors.safeContainer else ngaoColors.warningContainer

    NgaoCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        accentColor = adminAccent,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Device Administrator Authority Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(adminBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = strings.deviceAdminTitle,
                        tint = adminAccent,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.deviceAdminTitle,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            label = "$activeCount/4",
                            color = adminAccent,
                            containerColor = adminBg,
                        )
                    }
                    Text(
                        text = if (authority.isDeviceAdminActive) strings.deviceAdminActive else strings.deviceAdminInactive,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Device Admin Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (authority.isDeviceAdminActive) {
                    Button(
                        onClick = onLockScreenNow,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("authority_lock_screen_now_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.lockDeviceNowBtn, maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onRevokeDeviceAdmin,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(46.dp)
                            .testTag("authority_revoke_admin_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(strings.deactivateAdminBtn, maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onRequestDeviceAdmin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("authority_grant_admin_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.activateAdminBtn, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Hardware Camera Privacy Lock (DevicePolicyManager)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.NoPhotography,
                    contentDescription = null,
                    tint = if (authority.isCameraDisabledByAdmin) ngaoColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.cameraHardwareLockTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        strings.cameraHardwareLockSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = authority.isCameraDisabledByAdmin,
                    enabled = authority.isDeviceAdminActive,
                    onCheckedChange = onToggleCameraLock,
                    modifier = Modifier.testTag("authority_camera_lock_switch"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Write System Settings Authority (Brightness, Timeout, Auto-Rotate)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = ngaoColors.info,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = strings.writeSettingsTitle,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                if (authority.canWriteSystemSettings) {
                    StatusPill(
                        label = strings.writeSettingsGranted,
                        color = ngaoColors.safe,
                        containerColor = ngaoColors.safeContainer,
                    )
                } else {
                    FilledTonalButton(
                        onClick = onRequestWriteSettings,
                        modifier = Modifier.testTag("authority_write_settings_btn"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(strings.writeSettingsGrantBtn)
                    }
                }
            }

            // Brightness slider (real Settings.System.SCREEN_BRIGHTNESS)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Brightness6,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(strings.systemBrightnessLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${((authority.currentBrightness / 255f) * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = ngaoColors.info,
                    )
                }
                Slider(
                    value = authority.currentBrightness.toFloat(),
                    onValueChange = { onSetBrightness(it.roundToInt()) },
                    valueRange = 15f..255f,
                    modifier = Modifier.testTag("authority_brightness_slider"),
                )
            }

            // Screen Timeout chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.screenTimeoutLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val options = listOf(
                        15_000 to "15s",
                        30_000 to "30s",
                        60_000 to if (isEn) "1m" else "Dk 1",
                        300_000 to if (isEn) "5m" else "Dk 5",
                    )
                    options.forEach { (ms, label) ->
                        FilterChip(
                            selected = authority.currentScreenTimeoutMs == ms,
                            onClick = { onSetScreenTimeoutMs(ms) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("authority_timeout_$ms"),
                        )
                    }
                }
            }

            // Auto-Rotate Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenRotation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(strings.autoRotateLabel, style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = authority.isAutoRotateEnabled,
                    onCheckedChange = onSetAutoRotate,
                    modifier = Modifier.testTag("authority_autorotate_switch"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. Do Not Disturb System Authority
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.DoNotDisturbOn,
                    contentDescription = null,
                    tint = if (authority.isDndActive) ngaoColors.info else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.dndShieldTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        strings.dndShieldSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (authority.hasDndPolicyAccess) {
                    Switch(
                        checked = authority.isDndActive,
                        onCheckedChange = onToggleDnd,
                        modifier = Modifier.testTag("authority_dnd_switch"),
                    )
                } else {
                    FilledTonalButton(
                        onClick = onRequestDndAccess,
                        modifier = Modifier.testTag("authority_dnd_grant_btn"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(strings.dndGrantBtn)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 4. Native Android OS Control Center Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenStorageSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.systemStorageBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenBatterySaverSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.batterySaverBtn, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenSecuritySettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.systemSecuritySettingsBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenVpnSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.systemVpnSettingsBtn, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenBatteryOptSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(strings.batteryOptSettingsBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isEn) "Permissions" else "Ruhusa", maxLines = 1)
                }
            }
        }
    }
}
