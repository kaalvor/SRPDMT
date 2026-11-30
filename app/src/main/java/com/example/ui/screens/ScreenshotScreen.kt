package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ScreenshotFormat
import com.example.data.model.ScreenshotSettings
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import kotlin.math.roundToInt

@Composable
fun ScreenshotScreen(
    settings: ScreenshotSettings,
    lastScreenshotUri: Uri?,
    onCaptureScreenshot: () -> Unit,
    onFormatChange: (ScreenshotFormat) -> Unit,
    onQualityChange: (Int) -> Unit,
    onPreviewToastChange: (Boolean) -> Unit,
    onNotificationChange: (Boolean) -> Unit,
    onShareScreenshot: (Uri) -> Unit,
    onOpenGalleryPhotos: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screenshot_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SrpdmtSubScreenHeader(
                title = "Screenshot Tool",
                subtitle = "Saves directly to Pictures/SRPDMT/ in Phone Gallery",
                onBack = onBack
            )
        }

        // Capture Action + Latest Preview
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp), accentBorder = true) {
                Button(
                    onClick = onCaptureScreenshot,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("capture_screenshot_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Take Screenshot")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CAPTURE GAMEPLAY SCREENSHOT", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(modifier = Modifier.height(14.dp))
                HudSectionTitle(title = "Latest Capture Preview", accentColor = CyberCyan)
                Spacer(modifier = Modifier.height(8.dp))

                if (lastScreenshotUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, CyberCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = lastScreenshotUri,
                            contentDescription = "Latest gameplay screenshot",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onShareScreenshot(lastScreenshotUri) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_last_screenshot_btn"),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SHARE", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                        OutlinedButton(
                            onClick = onOpenGalleryPhotos,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_photos_gallery_btn"),
                            border = BorderStroke(1.dp, CyberCyan),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Open Photos", tint = CyberCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GALLERY", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Snap a screenshot above or from the Floating Shutter button.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }

        // Format & Quality
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Image Format & Compression", accentColor = CyberCyan)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScreenshotFormat.entries.forEach { format ->
                        val selected = settings.format == format
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onFormatChange(format) }
                                .testTag("format_${format.name}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CyberCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (selected) CyberCyan else ObsidianBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CyberCyan else Color.White
                                )
                            }
                        }
                    }
                }

                if (settings.format == ScreenshotFormat.JPEG) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("JPEG Quality", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.jpegQuality}%", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                    }
                    Slider(
                        value = settings.jpegQuality.toFloat(),
                        onValueChange = { onQualityChange(it.roundToInt()) },
                        valueRange = 50f..100f,
                        colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan)
                    )
                }
            }
        }

        // Notifications & In-game preview
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Capture Feedback")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Floating Preview Card", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Briefly show captured thumbnail over games",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.showPreviewToast,
                        onCheckedChange = onPreviewToastChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonRed)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Screenshot Notification", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Post expandable screenshot notification with Share button",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.showNotification,
                        onCheckedChange = onNotificationChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonRed)
                    )
                }
            }
        }
    }
}
