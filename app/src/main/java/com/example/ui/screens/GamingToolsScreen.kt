package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ControlLayoutEntity
import com.example.data.local.GameProfileEntity
import com.example.data.local.InstalledAppShortcut
import com.example.data.model.AudioSourceMode
import com.example.data.model.DeviceTelemetry
import com.example.data.model.VideoResolution
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalGreen

@Composable
fun GamingToolsScreen(
    profiles: List<GameProfileEntity>,
    layouts: List<ControlLayoutEntity>,
    installedApps: List<InstalledAppShortcut>,
    telemetry: DeviceTelemetry?,
    isGameInstalled: (String) -> Boolean,
    onApplyAndLaunch: (GameProfileEntity) -> Unit,
    onSaveProfile: (GameProfileEntity) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onSaveCurrentLayout: (String) -> Unit,
    onActivateLayout: (ControlLayoutEntity) -> Unit,
    onDeleteLayout: (Long) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onApplyRecommendedPreset: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var showSaveLayoutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("gaming_tools_screen")
    ) {
        SrpdmtSubScreenHeader(
            title = "Gaming Tools",
            subtitle = "Game Profiles, HUD Layouts & Real Device Telemetry"
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = NeonRed,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = NeonRed
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("tools_tab_profiles"),
                text = { Text("PROFILES", style = MaterialTheme.typography.labelLarge) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("tools_tab_layouts"),
                text = { Text("HUD LAYOUTS", style = MaterialTheme.typography.labelLarge) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                modifier = Modifier.testTag("tools_tab_telemetry"),
                text = { Text("TELEMETRY", style = MaterialTheme.typography.labelLarge) }
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = { showAddProfileDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_game_profile_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ADD GAME PROFILE / SHORTCUT", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    items(profiles, key = { it.id }) { profile ->
                        val installed = isGameInstalled(profile.packageName)
                        HudPanel(accentBorder = profile.isPinned) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(NeonRed.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Gamepad, contentDescription = null, tint = NeonRed)
                                    }
                                    Column {
                                        Text(
                                            text = profile.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${profile.resolution} • ${profile.fps} FPS • ${profile.bitrateMbps} Mbps",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberCyan
                                        )
                                        Text(
                                            text = if (installed) "Installed • Ready to launch" else "Preset ready (${profile.packageName})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (installed) TacticalGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteProfile(profile.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete profile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onApplyAndLaunch(profile) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("launch_profile_${profile.id}"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (installed) TacticalGreen else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (installed) ObsidianVoid else Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (installed) "APPLY PRESET & LAUNCH" else "APPLY RECORDING PRESET",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = { showSaveLayoutDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_current_layout_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAVE CURRENT OVERLAY AS LAYOUT", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    items(layouts, key = { it.id }) { layout ->
                        HudPanel(accentBorder = layout.isActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(layout.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Size ${layout.buttonSizeDp}dp • Opacity ${(layout.opacity * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (layout.isActive) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = TacticalGreen, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = TacticalGreen)
                                    }
                                } else {
                                    Row {
                                        OutlinedButton(
                                            onClick = { onActivateLayout(layout) },
                                            border = BorderStroke(1.dp, NeonRed)
                                        ) {
                                            Text("APPLY", style = MaterialTheme.typography.labelMedium, color = NeonRed)
                                        }
                                        IconButton(onClick = { onDeleteLayout(layout.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete layout", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        HudPanel(accentBorder = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HudSectionTitle(title = "Live Hardware Telemetry", accentColor = CyberCyan)
                                IconButton(onClick = onRefreshTelemetry) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh telemetry", tint = CyberCyan)
                                }
                            }
                            if (telemetry != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                TelemetryRow("Available / Total RAM", "${telemetry.availableRamMb} MB / ${telemetry.totalRamMb} MB")
                                TelemetryRow("Memory Class", if (telemetry.isLowRamDevice) "Low-RAM (3–4 GB Optimized)" else "Standard / Flagship")
                                TelemetryRow("CPU Architecture", "${telemetry.cpuCores} Cores (${telemetry.primaryAbi})")
                                TelemetryRow("Display & Refresh", "${telemetry.displayWidth}x${telemetry.displayHeight} @ ${telemetry.refreshRateHz.toInt()} Hz")
                                TelemetryRow("Free Storage", "${telemetry.freeStorageMb} MB free")
                                TelemetryRow("Battery & Thermal", "${telemetry.batteryPercent}% • ${telemetry.batteryTempC}°C (${telemetry.thermalStatusLabel})")
                                TelemetryRow("H.264 60 FPS Support", if (telemetry.supports60Fps) "Hardware Supported" else "Use 30 FPS")
                                TelemetryRow("H.264 1080p Support", if (telemetry.supports1080p) "Supported (Max ${telemetry.maxBitrateMbps} Mbps)" else "720p Max")

                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = TacticalGreen.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, TacticalGreen.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.Memory, contentDescription = null, tint = TacticalGreen)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Recommended Preset", style = MaterialTheme.typography.labelSmall, color = TacticalGreen)
                                            Text(telemetry.recommendedPresetLabel, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onApplyRecommendedPreset,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("apply_recommended_preset_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("APPLY RECOMMENDED PRESET", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddProfileDialog) {
        AddGameProfileDialog(
            installedApps = installedApps,
            onDismiss = { showAddProfileDialog = false },
            onSave = { profile ->
                onSaveProfile(profile)
                showAddProfileDialog = false
            }
        )
    }

    if (showSaveLayoutDialog) {
        var layoutName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveLayoutDialog = false },
            title = { Text("Save Floating HUD Layout") },
            text = {
                OutlinedTextField(
                    value = layoutName,
                    onValueChange = { layoutName = it },
                    label = { Text("Layout Name (e.g., 4-Finger Claw)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (layoutName.isNotBlank()) {
                            onSaveCurrentLayout(layoutName)
                            showSaveLayoutDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveLayoutDialog = false }) { Text("CANCEL") }
            }
        )
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun AddGameProfileDialog(
    installedApps: List<InstalledAppShortcut>,
    onDismiss: () -> Unit,
    onSave: (GameProfileEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var selectedRes by remember { mutableStateOf(VideoResolution.P720) }
    var selectedFps by remember { mutableIntStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Game Profile", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Game Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Package Name (optional)") },
                    singleLine = true
                )
                if (installedApps.isNotEmpty()) {
                    Text("Or tap an installed app:", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    LazyColumn(modifier = Modifier.height(120.dp)) {
                        items(installedApps.take(15), key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        name = app.label
                                        packageName = app.packageName
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(app.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (app.isLikelyGame) {
                                    Text("GAME", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoResolution.entries.forEach { res ->
                        OutlinedButton(
                            onClick = { selectedRes = res },
                            border = BorderStroke(1.dp, if (selectedRes == res) NeonRed else ObsidianBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(res.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60).forEach { fps ->
                        OutlinedButton(
                            onClick = { selectedFps = fps },
                            border = BorderStroke(1.dp, if (selectedFps == fps) NeonRed else ObsidianBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("$fps FPS", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            GameProfileEntity(
                                name = name.trim(),
                                packageName = packageName.trim(),
                                resolution = selectedRes.name,
                                fps = selectedFps,
                                bitrateMbps = selectedRes.defaultBitrateMbps,
                                audioMode = AudioSourceMode.MICROPHONE.name
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
            ) {
                Text("SAVE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}
