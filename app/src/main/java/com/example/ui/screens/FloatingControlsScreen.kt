package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.FloatingButtonId
import com.example.data.model.FloatingControlsConfig
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalGreen
import kotlin.math.roundToInt

@Composable
fun FloatingControlsScreen(
    config: FloatingControlsConfig,
    isOverlayRunning: Boolean,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onButtonSizeChange: (Int) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleButtonVisibility: (FloatingButtonId, Boolean) -> Unit,
    onSaveButtonPosition: (FloatingButtonId, Float, Float) -> Unit,
    onResetPositions: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("floating_controls_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SrpdmtSubScreenHeader(
                title = "Floating Controls",
                subtitle = "Movable Game Overlay for Free Fire, BGMI & More",
                onBack = onBack
            )
        }

        // Overlay Activation Card
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp), accentBorder = true) {
                if (!hasOverlayPermission) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = AmberWarning)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Overlay Permission Required", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Allow \"Display over other apps\" so SRPDMT controls float over games.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRequestOverlayPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("grant_overlay_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianVoid),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("GRANT DISPLAY OVER APPS", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOverlayRunning) "Floating Controls Active" else "Floating Controls Ready",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isOverlayRunning) TacticalGreen else Color.White
                            )
                            Text(
                                text = "Each button can be dragged independently over games and remembers its coordinates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = isOverlayRunning || config.enabled,
                            onCheckedChange = onToggleOverlay,
                            modifier = Modifier.testTag("overlay_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonRed
                            )
                        )
                    }
                }
            }
        }

        // Interactive Drag-and-Drop HUD Canvas
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(
                    title = "Interactive HUD Positioner",
                    trailingText = "DRAG BUTTONS"
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Drag any button below to customize your claw/thumb layout. Changes sync live with the overlay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianVoid)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                ) {
                    val density = LocalDensity.current
                    val canvasW = with(density) { maxWidth.toPx() }
                    val canvasH = with(density) { maxHeight.toPx() }
                    val previewBtnDp = (config.buttonSizeDp * 0.72f).dp
                    val previewBtnPx = with(density) { previewBtnDp.toPx() }

                    Text(
                        text = "GAMEPLAY VIEWPORT PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianBorder,
                        modifier = Modifier.align(Alignment.Center)
                    )

                    FloatingButtonId.entries.forEach { btnId ->
                        val pos = config.positions[btnId] ?: return@forEach
                        if (!pos.visible) return@forEach

                        val startX = (pos.xFraction * (canvasW - previewBtnPx)).roundToInt()
                        val startY = (pos.yFraction * (canvasH - previewBtnPx)).roundToInt()

                        val icon = when (btnId) {
                            FloatingButtonId.RECORD -> Icons.Default.FiberManualRecord
                            FloatingButtonId.PAUSE_RESUME -> Icons.Default.Pause
                            FloatingButtonId.STOP -> Icons.Default.Stop
                            FloatingButtonId.SCREENSHOT -> Icons.Default.CameraAlt
                            FloatingButtonId.FACECAM -> Icons.Default.Face
                            FloatingButtonId.MINIMIZE -> Icons.Default.Minimize
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(startX, startY) }
                                .size(previewBtnDp)
                                .alpha(config.opacity)
                                .clip(CircleShape)
                                .background(Color(0xFF151822))
                                .border(
                                    1.5.dp,
                                    if (btnId == FloatingButtonId.SCREENSHOT) CyberCyan else NeonRed,
                                    CircleShape
                                )
                                .pointerInput(btnId, canvasW, canvasH) {
                                    var dragX = startX.toFloat()
                                    var dragY = startY.toFloat()
                                    detectDragGestures(
                                        onDragStart = {
                                            dragX = pos.xFraction * (canvasW - previewBtnPx)
                                            dragY = pos.yFraction * (canvasH - previewBtnPx)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragX = (dragX + dragAmount.x).coerceIn(0f, (canvasW - previewBtnPx).coerceAtLeast(1f))
                                            dragY = (dragY + dragAmount.y).coerceIn(0f, (canvasH - previewBtnPx).coerceAtLeast(1f))
                                            val xf = dragX / (canvasW - previewBtnPx).coerceAtLeast(1f)
                                            val yf = dragY / (canvasH - previewBtnPx).coerceAtLeast(1f)
                                            onSaveButtonPosition(btnId, xf.coerceIn(0f, 0.92f), yf.coerceIn(0.04f, 0.90f))
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = btnId.label,
                                tint = if (btnId == FloatingButtonId.RECORD) NeonRed else Color.White,
                                modifier = Modifier.size(previewBtnDp * 0.52f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onResetPositions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_positions_btn"),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RESET DEFAULT POSITIONS", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }

        // Size & Transparency
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Size & Transparency")
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Button Size", style = MaterialTheme.typography.titleSmall)
                    Text("${config.buttonSizeDp} dp", style = MaterialTheme.typography.labelMedium, color = NeonRed)
                }
                Slider(
                    value = config.buttonSizeDp.toFloat(),
                    onValueChange = { onButtonSizeChange(it.roundToInt()) },
                    valueRange = 38f..68f,
                    modifier = Modifier.testTag("overlay_size_slider"),
                    colors = SliderDefaults.colors(thumbColor = NeonRed, activeTrackColor = NeonRed)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Transparency (Opacity)", style = MaterialTheme.typography.titleSmall)
                    Text("${(config.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                }
                Slider(
                    value = config.opacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.25f..1.0f,
                    modifier = Modifier.testTag("overlay_opacity_slider"),
                    colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan)
                )
            }
        }

        // Individual Button Visibility Toggles
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Visible Floating Buttons")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FloatingButtonId.entries.forEach { btnId ->
                        val visible = config.positions[btnId]?.visible ?: true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(btnId.label, style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = visible,
                                onCheckedChange = { onToggleButtonVisibility(btnId, it) },
                                modifier = Modifier.testTag("toggle_btn_${btnId.name}"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = NeonRed
                                )
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Android Note: Works over Free Fire, BGMI, and most games. Android 12+ may restrict overlay interactions over system security dialogs or apps using hideOverlayWindows().",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
