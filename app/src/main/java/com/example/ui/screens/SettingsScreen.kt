package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppThemeStyle
import com.example.data.model.FacecamSettings
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.RecorderSettings
import com.example.data.model.ScreenshotSettings
import com.example.data.model.StorageStats
import com.example.ui.components.FormatUtils
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.TacticalGreen

@Composable
fun SettingsScreen(
    recorderSettings: RecorderSettings,
    screenshotSettings: ScreenshotSettings,
    facecamSettings: FacecamSettings,
    floatingConfig: FloatingControlsConfig,
    storageStats: StorageStats,
    themeStyle: AppThemeStyle,
    hapticsEnabled: Boolean,
    hasOverlayPermission: Boolean,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean,
    hasNotificationPermission: Boolean,
    onNavigateRecorder: () -> Unit,
    onNavigateScreenshot: () -> Unit,
    onNavigateFacecam: () -> Unit,
    onNavigateFloatingControls: () -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantMic: () -> Unit,
    onGrantCamera: () -> Unit,
    onGrantNotification: () -> Unit,
    onClearCache: () -> Unit,
    onThemeChange: (AppThemeStyle) -> Unit,
    onHapticsChange: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SrpdmtSubScreenHeader(
                title = "Settings",
                subtitle = "Preferences, Storage, Permissions & Privacy"
            )
        }

        // Quick Module Preferences Jump Cards
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Capture Module Preferences")
                Spacer(modifier = Modifier.height(8.dp))
                SettingLinkRow(
                    title = "Recording Preferences",
                    summary = "${recorderSettings.resolution.label} • ${recorderSettings.fps.label} • ${recorderSettings.bitrateMbps} Mbps • ${recorderSettings.audioMode.label}",
                    onClick = onNavigateRecorder
                )
                SettingLinkRow(
                    title = "Screenshot Preferences",
                    summary = "${screenshotSettings.format.label} • Preview Toast: ${if (screenshotSettings.showPreviewToast) "On" else "Off"}",
                    onClick = onNavigateScreenshot
                )
                SettingLinkRow(
                    title = "Facecam Settings",
                    summary = "${facecamSettings.lens.label} • ${facecamSettings.shape.label} • ${facecamSettings.sizeDp}dp",
                    onClick = onNavigateFacecam
                )
                SettingLinkRow(
                    title = "Floating Control Settings",
                    summary = "Size ${floatingConfig.buttonSizeDp}dp • Opacity ${(floatingConfig.opacity * 100).toInt()}%",
                    onClick = onNavigateFloatingControls
                )
            }
        }

        // Storage Management
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Local Storage Management", accentColor = CyberCyan)
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = CyberCyan)
                    Text(
                        text = "Device Free Space: ${FormatUtils.formatBytes(storageStats.deviceFreeBytes)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                StorageLine("Videos (Movies/SRPDMT/)", "${storageStats.videoCount} files • ${FormatUtils.formatBytes(storageStats.videoBytes)}")
                StorageLine("Photos (Pictures/SRPDMT/)", "${storageStats.photoCount} files • ${FormatUtils.formatBytes(storageStats.photoBytes)}")
                StorageLine("Temp Recording Cache", FormatUtils.formatBytes(storageStats.cacheBytes))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("clear_cache_btn"),
                    border = BorderStroke(1.dp, CyberCyan),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, tint = CyberCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CLEAR TEMP CACHE", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                }
            }
        }

        // Permissions Manager
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Permissions Center")
                Spacer(modifier = Modifier.height(8.dp))
                PermissionStatusRow("Display Over Other Apps", hasOverlayPermission, onGrantOverlay, "perm_overlay")
                PermissionStatusRow("Microphone Audio", hasMicPermission, onGrantMic, "perm_mic")
                PermissionStatusRow("Facecam Camera", hasCameraPermission, onGrantCamera, "perm_camera")
                PermissionStatusRow("Recording Notifications", hasNotificationPermission, onGrantNotification, "perm_notif")
            }
        }

        // Theme Settings
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Theme & Feedback")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeStyle.entries.forEach { style ->
                        val selected = themeStyle == style
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onThemeChange(style) }
                                .testTag("theme_${style.name}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonRed.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (selected) NeonRed else ObsidianBorder)
                        ) {
                            Box(modifier = Modifier.padding(12.dp)) {
                                Text(style.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tactile Haptic Feedback", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = onHapticsChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonRed)
                    )
                }
            }
        }

        // Privacy, Monetization & About SRPDMT
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp), accentBorder = true) {
                HudSectionTitle(title = "About SRPDMT & Privacy")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = TacticalGreen)
                    Text(
                        "100% Local Storage • Zero Cloud Upload • Zero Ads",
                        style = MaterialTheme.typography.titleSmall,
                        color = TacticalGreen
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SRPDMT v${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID}). All videos and screenshots stay exclusively on your device inside Movies/SRPDMT/ and Pictures/SRPDMT/. No subscriptions, no VIP paywalls, and no ads are ever shown over apps or games.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = AmberWarning)
                    Text(
                        text = "Android OS Notes: Internal game audio capture requires Android 10+ and respects apps that disallow audio capture. DRM-protected screens or apps setting FLAG_SECURE capture black frames by Android OS policy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingLinkRow(title: String, summary: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StorageLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) "Granted" else "Action Required",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) TacticalGreen else AmberWarning
            )
        }
        if (!granted) {
            Button(
                onClick = onGrant,
                modifier = Modifier.testTag(testTag),
                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("GRANT", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
