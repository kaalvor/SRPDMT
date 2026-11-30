package com.example.ui.screens

import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.FacecamLens
import com.example.data.model.FacecamSettings
import com.example.data.model.FacecamShape
import com.example.ui.components.HudPanel
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalGreen
import kotlin.math.roundToInt

@Composable
fun FacecamScreen(
    settings: FacecamSettings,
    hasCameraPermission: Boolean,
    hasOverlayPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleFacecam: (Boolean) -> Unit,
    onLensChange: (FacecamLens) -> Unit,
    onShapeChange: (FacecamShape) -> Unit,
    onSizeChange: (Int) -> Unit,
    onBorderChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("facecam_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SrpdmtSubScreenHeader(
                title = "Facecam Studio",
                subtitle = "Live Synchronized Camera Bubble in Recorded Gameplay",
                onBack = onBack
            )
        }

        // Live Preview + Enable Card
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp), accentBorder = true) {
                if (!hasCameraPermission) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Face,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(44.dp)
                        )
                        Text("Camera Permission Needed", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Grant Camera permission to preview and embed your Facecam bubble into recordings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onRequestCameraPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_camera_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("GRANT CAMERA PERMISSION", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    val previewShape = if (settings.shape == FacecamShape.CIRCLE) {
                        CircleShape
                    } else {
                        RoundedCornerShape(18.dp)
                    }
                    val previewSizeDp = settings.sizeDp.coerceIn(96, 176).dp

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        // Only bind in-app preview when floating overlay facecam isn't simultaneously holding the camera
                        if (!settings.enabled) {
                            val previewView = remember {
                                PreviewView(context).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                            }
                            DisposableEffect(settings.lens, lifecycleOwner) {
                                val future = ProcessCameraProvider.getInstance(context)
                                future.addListener({
                                    runCatching {
                                        val provider = future.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val selector = if (settings.lens == FacecamLens.FRONT) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }
                                        provider.unbindAll()
                                        provider.bindToLifecycle(lifecycleOwner, selector, preview)
                                    }
                                }, ContextCompat.getMainExecutor(context))
                                onDispose {
                                    runCatching { future.get().unbindAll() }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(previewSizeDp)
                                    .clip(previewShape)
                                    .then(
                                        if (settings.neonBorder) Modifier.border(3.dp, NeonRed, previewShape)
                                        else Modifier
                                    )
                            ) {
                                AndroidView(
                                    factory = { previewView },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(previewShape)
                                        .background(TacticalGreen.copy(alpha = 0.16f))
                                        .border(2.dp, TacticalGreen, previewShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Face, contentDescription = null, tint = TacticalGreen)
                                }
                                Text(
                                    "Floating Facecam Bubble is LIVE",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TacticalGreen
                                )
                                Text(
                                    "Drag the bubble anywhere on screen; MediaProjection records it in sync.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    if (!hasOverlayPermission) {
                        Button(
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianVoid),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("ALLOW OVERLAY TO FLOAT FACECAM", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Floating Facecam", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Integrates live facecam into recorded gameplay MP4",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.enabled,
                                onCheckedChange = onToggleFacecam,
                                modifier = Modifier.testTag("facecam_enable_switch"),
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonRed)
                            )
                        }
                    }
                }
            }
        }

        // Camera Lens & Bubble Shape
        item {
            HudPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                HudSectionTitle(title = "Camera & Bubble Geometry")
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FacecamLens.entries.forEach { lens ->
                        val selected = settings.lens == lens
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onLensChange(lens) }
                                .testTag("lens_${lens.name}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonRed.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (selected) NeonRed else ObsidianBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Cameraswitch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(lens.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FacecamShape.entries.forEach { shape ->
                        val selected = settings.shape == shape
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onShapeChange(shape) }
                                .testTag("shape_${shape.name}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonRed.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (selected) NeonRed else ObsidianBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(shape.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Bubble Size", style = MaterialTheme.typography.titleSmall)
                    Text("${settings.sizeDp} dp", style = MaterialTheme.typography.labelMedium, color = NeonRed)
                }
                Slider(
                    value = settings.sizeDp.toFloat(),
                    onValueChange = { onSizeChange(it.roundToInt()) },
                    valueRange = 84f..184f,
                    modifier = Modifier.testTag("facecam_size_slider"),
                    colors = SliderDefaults.colors(thumbColor = NeonRed, activeTrackColor = NeonRed)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Neon Crimson Frame Border", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = settings.neonBorder,
                        onCheckedChange = onBorderChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonRed)
                    )
                }
            }
        }
    }
}
