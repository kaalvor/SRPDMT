package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioSourceMode
import com.example.data.model.DeviceTelemetry
import com.example.data.model.FrameRateOption
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.data.model.VideoResolution
import com.example.ui.components.FormatUtils
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.LiveRecordingPill
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalGreen
import kotlin.math.roundToInt

@Composable
fun RecorderScreen(
    settings: RecorderSettings,
    recordingState: RecordingState,
    telemetry: DeviceTelemetry?,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onStartRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onStopRecording: () -> Unit,
    onResolutionChange: (VideoResolution) -> Unit,
    onFpsChange: (FrameRateOption) -> Unit,
    onBitrateChange: (Int) -> Unit,
    onAudioModeChange: (AudioSourceMode) -> Unit,
    onCountdownChange: (Int) -> Unit,
    onNavigateFloating: () -> Unit,
    onNavigateFacecam: () -> Unit
) {
    val isActiveRecording = recordingState is RecordingState.Recording ||
        recordingState is RecordingState.Countdown ||
        recordingState is RecordingState.Stopping

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recorder_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SrpdmtSubScreenHeader(
                title = "Screen Recorder",
                subtitle = "Hardware H.264 MediaProjection Engine",
                trailing = { LiveRecordingPill(recordingState) }
            )
        }

        // Recording Console Deck
        item {
            HudPanel(
                modifier = Modifier.padding(horizontal = 16.dp),
                accentBorder = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val timerText = when (recordingState) {
                        is RecordingState.Recording -> FormatUtils.formatTimer(recordingState.elapsedMs)
                        is RecordingState.Countdown -> "00:0${recordingState.secondsRemaining}"
                        else -> "00:00"
                    }
                    Text(
                        text = timerText,
                        style = MaterialTheme.typography.displayLarge,
                        color = if (recordingState is RecordingState.Recording && !recordingState.isPaused) {
                            NeonRed
                        } else {
                            Color.White
                        },
                        modifier = Modifier.testTag("recorder_timer_text")
                    )

                    val subStatus = when (recordingState) {
                        is RecordingState.Idle -> "Ready • Saves automatically to Movies/SRPDMT/"
                        is RecordingState.Countdown -> "Get ready — switching to game..."
                        is RecordingState.Recording ->
                            if (recordingState.isPaused) "Recording Paused • ${recordingState.activeFileName}"
                            else "Capturing ${settings.resolution.label} @ ${settings.fps.label}"
                        is RecordingState.Stopping -> "Muxing & saving video..."
                        is RecordingState.Error -> recordingState.message
                    }
                    Text(
                        text = subStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (recordingState is RecordingState.Error) NeonRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    when (recordingState) {
                        is RecordingState.Idle, is RecordingState.Error -> {
                            Button(
                                onClick = onStartRecording,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("recorder_start_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.FiberManualRecord, contentDescription = "Start Recording")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("START SCREEN RECORDING", style = MaterialTheme.typography.labelLarge)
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
                                        .height(52.dp)
                                        .testTag("recorder_pause_resume_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (recordingState.isPaused) TacticalGreen else AmberWarning,
                                        contentColor = ObsidianVoid
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        if (recordingState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = if (recordingState.isPaused) "Resume" else "Pause"
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (recordingState.isPaused) "RESUME" else "PAUSE",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Button(
                                    onClick = onStopRecording,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("recorder_stop_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "Stop")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("STOP", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        is RecordingState.Countdown -> {
                            Button(
                                onClick = onStopRecording,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianVoid),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("CANCEL COUNTDOWN", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        is RecordingState.Stopping -> Unit
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickPillLink(
                            text = "Floating HUD",
                            onClick = onNavigateFloating,
                            modifier = Modifier.weight(1f)
                        )
                        QuickPillLink(
                            text = "Facecam Bubble",
                            onClick = onNavigateFacecam,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Resolution Selector
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(
                    title = "Video Resolution",
                    trailingText = if (telemetry?.isLowRamDevice == true) "720p Recommended" else null
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoResolution.entries.forEach { res ->
                        val selected = settings.resolution == res
                        SelectableChipCard(
                            label = res.label,
                            selected = selected,
                            enabled = !isActiveRecording,
                            testTag = "res_${res.name}",
                            onClick = { onResolutionChange(res) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // FPS & Bitrate
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                val fpsSupportNote = when {
                    telemetry == null -> "Hardware Check"
                    telemetry.supports60Fps -> "60 FPS Supported"
                    else -> "30 FPS Optimal"
                }
                HudSectionTitle(title = "Frame Rate & Bitrate", trailingText = fpsSupportNote)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FrameRateOption.entries.forEach { fps ->
                        SelectableChipCard(
                            label = fps.label,
                            selected = settings.fps == fps,
                            enabled = !isActiveRecording,
                            testTag = "fps_${fps.fps}",
                            onClick = { onFpsChange(fps) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bitrate", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${settings.bitrateMbps} Mbps",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonRed
                    )
                }
                Slider(
                    value = settings.bitrateMbps.toFloat(),
                    onValueChange = { if (!isActiveRecording) onBitrateChange(it.roundToInt()) },
                    valueRange = 2f..16f,
                    steps = 13,
                    enabled = !isActiveRecording,
                    modifier = Modifier.testTag("bitrate_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = NeonRed,
                        activeTrackColor = NeonRed
                    )
                )
                Text(
                    text = "Tip: 4–6 Mbps runs smoothly on 3–4 GB RAM phones without game frame drops.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Audio Source Selector
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(
                    title = "Audio Capture",
                    trailingText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Android 10+ Internal" else "API < 29 Mic Only"
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (!hasMicPermission) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clickable(onClick = onRequestMicPermission),
                        shape = RoundedCornerShape(10.dp),
                        color = AmberWarning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AmberWarning)
                            Text(
                                text = "Microphone permission needed for Mic / Internal audio. Tap to grant.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioSourceMode.entries.forEach { mode ->
                        val supported = !mode.isInternalRequired() || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        val selected = settings.audioMode == mode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isActiveRecording && supported) {
                                    onAudioModeChange(mode)
                                }
                                .testTag("audio_${mode.name}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) NeonRed.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (selected) NeonRed else ObsidianBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (supported) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (supported) mode.description else "Requires Android 10 (API 29) or higher",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) NeonRed else Color.Transparent)
                                        .border(2.dp, if (selected) NeonRed else ObsidianBorder, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Countdown Selector
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Pre-Record Countdown")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 3, 5).forEach { sec ->
                        SelectableChipCard(
                            label = if (sec == 0) "Instant" else "${sec}s Delay",
                            selected = settings.countdownSeconds == sec,
                            enabled = !isActiveRecording,
                            testTag = "countdown_$sec",
                            onClick = { onCountdownChange(sec) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableChipCard(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NeonRed.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) NeonRed else ObsidianBorder)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun QuickPillLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = CyberCyan
            )
        }
    }
}
