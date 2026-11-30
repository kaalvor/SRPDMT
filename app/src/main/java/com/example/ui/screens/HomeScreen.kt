package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.data.model.VideoMediaItem
import com.example.ui.components.FormatUtils
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.LiveRecordingPill
import com.example.ui.components.ToolShortcutCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalGreen

@Composable
fun HomeScreen(
    recordingState: RecordingState,
    recorderSettings: RecorderSettings,
    floatingConfig: FloatingControlsConfig,
    isOverlayRunning: Boolean,
    isFacecamRunning: Boolean,
    recentVideos: List<VideoMediaItem>,
    videoThumbnails: Map<Long, Bitmap>,
    onStartRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onStopRecording: () -> Unit,
    onNavigateRecorder: () -> Unit,
    onNavigateFloatingControls: () -> Unit,
    onNavigateScreenshot: () -> Unit,
    onNavigateFacecam: () -> Unit,
    onNavigateGallery: () -> Unit,
    onNavigateGamingTools: () -> Unit,
    onNavigateSettings: () -> Unit,
    onOpenVideo: (VideoMediaItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. SRPDMT Esports Hero Command Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, NeonRed.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_esports_hero_banner),
                    contentDescription = "SRPDMT esports command banner",
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianVoid.copy(alpha = 0.50f),
                                    ObsidianVoid.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "SRPDMT",
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White
                            )
                            Text(
                                text = "ULTIMATE GAMING RECORDER & TOOLKIT",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonRed
                            )
                        }
                        LiveRecordingPill(recordingState = recordingState)
                    }

                    // Active Preset Summary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${recorderSettings.resolution.label} • ${recorderSettings.fps.label} • ${recorderSettings.bitrateMbps} Mbps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = recorderSettings.audioMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan
                        )
                    }

                    // Primary Recording Actions
                    when (recordingState) {
                        is RecordingState.Idle, is RecordingState.Error -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onStartRecording,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("home_start_record_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FiberManualRecord,
                                        contentDescription = "Start recording",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "START REC",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                OutlinedButton(
                                    onClick = onNavigateFloatingControls,
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("home_overlay_btn"),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isOverlayRunning) TacticalGreen else ObsidianBorder
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureInPictureAlt,
                                        contentDescription = "Floating Controls",
                                        tint = if (isOverlayRunning) TacticalGreen else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isOverlayRunning) "HUD ON" else "FLOAT HUD",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isOverlayRunning) TacticalGreen else Color.White
                                    )
                                }
                            }
                        }
                        is RecordingState.Recording -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onPauseResume,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("home_pause_resume_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (recordingState.isPaused) TacticalGreen else AmberWarning,
                                        contentColor = ObsidianVoid
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (recordingState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = if (recordingState.isPaused) "Resume" else "Pause"
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (recordingState.isPaused) "RESUME" else "PAUSE",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Button(
                                    onClick = onStopRecording,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("home_stop_record_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = "Stop recording"
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "STOP & SAVE",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                        is RecordingState.Countdown -> {
                            Button(
                                onClick = onStopRecording,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianVoid),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "STARTING IN ${recordingState.secondsRemaining}s — TAP TO CANCEL",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        is RecordingState.Stopping -> {
                            HudPanel {
                                Text(
                                    text = "Finalizing MP4 and saving to Movies/SRPDMT/...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberCyan
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Quick Shortcuts to All Tools
        item {
            HudSectionTitle(title = "Tactical Toolkit Shortcuts", trailingText = "LOCAL • ZERO ADS")
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolShortcutCard(
                        title = "Screen Recorder",
                        subtitle = "480p–1080p • 60 FPS • Audio Mix",
                        icon = Icons.Default.Videocam,
                        accentColor = NeonRed,
                        badgeText = recorderSettings.resolution.label.substringBefore(" "),
                        testTag = "shortcut_recorder",
                        onClick = onNavigateRecorder,
                        modifier = Modifier.weight(1f)
                    )
                    ToolShortcutCard(
                        title = "Floating Controls",
                        subtitle = "Movable HUD buttons over games",
                        icon = Icons.Default.PictureInPictureAlt,
                        accentColor = if (isOverlayRunning) TacticalGreen else CyberCyan,
                        badgeText = if (isOverlayRunning) "ACTIVE" else if (floatingConfig.enabled) "ON" else "OFF",
                        testTag = "shortcut_floating",
                        onClick = onNavigateFloatingControls,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolShortcutCard(
                        title = "Screenshot Tool",
                        subtitle = "Instant PNG/JPEG gameplay capture",
                        icon = Icons.Default.CameraAlt,
                        accentColor = CyberCyan,
                        badgeText = "PNG/JPG",
                        testTag = "shortcut_screenshot",
                        onClick = onNavigateScreenshot,
                        modifier = Modifier.weight(1f)
                    )
                    ToolShortcutCard(
                        title = "Facecam Studio",
                        subtitle = "Circle/Box movable camera bubble",
                        icon = Icons.Default.Face,
                        accentColor = if (isFacecamRunning) TacticalGreen else NeonRed,
                        badgeText = if (isFacecamRunning) "LIVE" else "CAM",
                        testTag = "shortcut_facecam",
                        onClick = onNavigateFacecam,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolShortcutCard(
                        title = "Gaming Tools",
                        subtitle = "Profiles, HUD layouts & device stats",
                        icon = Icons.Default.Gamepad,
                        accentColor = AmberWarning,
                        badgeText = "PRO",
                        testTag = "shortcut_gaming_tools",
                        onClick = onNavigateGamingTools,
                        modifier = Modifier.weight(1f)
                    )
                    ToolShortcutCard(
                        title = "Media Gallery",
                        subtitle = "Movies/SRPDMT & Pictures/SRPDMT",
                        icon = Icons.Default.PhotoLibrary,
                        accentColor = TacticalGreen,
                        badgeText = "${recentVideos.size} VID",
                        testTag = "shortcut_gallery",
                        onClick = onNavigateGallery,
                        modifier = Modifier.weight(1f)
                    )
                }
                ToolShortcutCard(
                    title = "Settings & Permissions",
                    subtitle = "Storage, permissions, theme & privacy disclosure",
                    icon = Icons.Default.Settings,
                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    testTag = "shortcut_settings",
                    onClick = onNavigateSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 3. Recent Recordings Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudSectionTitle(title = "Recent Recordings")
                Text(
                    text = "VIEW ALL",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonRed,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onNavigateGallery)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (recentVideos.isEmpty()) {
            item {
                HudPanel {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(NeonRed.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = NeonRed
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No recordings yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap START REC above or enable Floating Controls to capture your first match to Movies/SRPDMT/.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentVideos.take(8), key = { it.id }) { video ->
                        RecentVideoTile(
                            video = video,
                            thumbnail = videoThumbnails[video.id],
                            onClick = { onOpenVideo(video) }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun RecentVideoTile(
    video: VideoMediaItem,
    thumbnail: Bitmap?,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("recent_video_${video.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = video.displayName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play video",
                        tint = NeonRed,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = FormatUtils.formatTimer(video.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = video.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = FormatUtils.formatBytes(video.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
