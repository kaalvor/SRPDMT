package com.example.data.model

import android.net.Uri
import android.os.Build

enum class VideoResolution(val label: String, val shortSidePx: Int, val defaultBitrateMbps: Int) {
    P480("480p SD", 480, 3),
    P720("720p HD", 720, 6),
    P1080("1080p FHD", 1080, 10);

    fun computeTargetDimensions(screenWidth: Int, screenHeight: Int): Pair<Int, Int> {
        val safeW = screenWidth.coerceAtLeast(480)
        val safeH = screenHeight.coerceAtLeast(480)
        val isPortrait = safeH >= safeW
        val ratio = if (isPortrait) safeH.toFloat() / safeW.toFloat() else safeW.toFloat() / safeH.toFloat()

        // Align dimensions to multiples of 16 for broad hardware H.264 encoder compatibility
        fun align16(value: Int): Int = ((value + 8) / 16) * 16

        return if (isPortrait) {
            val targetW = align16(shortSidePx)
            val targetH = align16((shortSidePx * ratio).toInt())
            targetW to targetH
        } else {
            val targetH = align16(shortSidePx)
            val targetW = align16((shortSidePx * ratio).toInt())
            targetW to targetH
        }
    }
}

enum class FrameRateOption(val fps: Int, val label: String) {
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

enum class AudioSourceMode(val label: String, val description: String) {
    MUTE("Muted", "Video only, lowest CPU/RAM load"),
    MICROPHONE("Microphone", "Voice commentary & room audio"),
    INTERNAL("Internal Game Audio", "Android 10+ game audio (where app allows)"),
    INTERNAL_AND_MIC("Internal + Mic", "Mixed gameplay audio & voice commentary");

    fun isInternalRequired(): Boolean = this == INTERNAL || this == INTERNAL_AND_MIC
    fun isMicRequired(): Boolean = this == MICROPHONE || this == INTERNAL_AND_MIC

    fun resolveForApi(sdkInt: Int = Build.VERSION.SDK_INT): AudioSourceMode {
        if (sdkInt < Build.VERSION_CODES.Q && isInternalRequired()) {
            return if (this == INTERNAL_AND_MIC) MICROPHONE else MUTE
        }
        return this
    }
}

enum class ScreenshotFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPEG (Compact)", "jpg", "image/jpeg")
}

enum class FacecamShape(val label: String) {
    CIRCLE("Circle"),
    RECTANGLE("Rounded Box")
}

enum class FacecamLens(val label: String) {
    FRONT("Front Camera"),
    BACK("Rear Camera")
}

enum class AppThemeStyle(val label: String) {
    ESPORTS_OBSIDIAN("Obsidian Dark"),
    AMOLED_STEALTH("AMOLED Pure Black")
}

enum class FloatingButtonId(val label: String, val defaultX: Float, val defaultY: Float) {
    RECORD("Record", 0.04f, 0.25f),
    PAUSE_RESUME("Pause / Resume", 0.04f, 0.34f),
    STOP("Stop", 0.04f, 0.43f),
    SCREENSHOT("Screenshot", 0.04f, 0.52f),
    FACECAM("Facecam", 0.04f, 0.61f),
    MINIMIZE("Minimize / Close", 0.04f, 0.16f)
}

data class ButtonPosition(
    val xFraction: Float,
    val yFraction: Float,
    val visible: Boolean = true
)

data class RecorderSettings(
    val resolution: VideoResolution = VideoResolution.P720,
    val fps: FrameRateOption = FrameRateOption.FPS_30,
    val bitrateMbps: Int = 6,
    val audioMode: AudioSourceMode = AudioSourceMode.MICROPHONE,
    val countdownSeconds: Int = 3
)

data class ScreenshotSettings(
    val format: ScreenshotFormat = ScreenshotFormat.PNG,
    val jpegQuality: Int = 92,
    val showPreviewToast: Boolean = true,
    val showNotification: Boolean = true
)

data class FacecamSettings(
    val enabled: Boolean = false,
    val lens: FacecamLens = FacecamLens.FRONT,
    val shape: FacecamShape = FacecamShape.CIRCLE,
    val sizeDp: Int = 120,
    val neonBorder: Boolean = true,
    val xFraction: Float = 0.70f,
    val yFraction: Float = 0.14f
)

data class FloatingControlsConfig(
    val enabled: Boolean = false,
    val buttonSizeDp: Int = 50,
    val opacity: Float = 0.88f,
    val isMinimized: Boolean = false,
    val positions: Map<FloatingButtonId, ButtonPosition> = defaultButtonPositions()
) {
    companion object {
        fun defaultButtonPositions(): Map<FloatingButtonId, ButtonPosition> =
            FloatingButtonId.entries.associateWith { btn ->
                ButtonPosition(btn.defaultX, btn.defaultY, visible = true)
            }
    }
}

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Countdown(val secondsRemaining: Int) : RecordingState
    data class Recording(
        val elapsedMs: Long,
        val isPaused: Boolean,
        val startedAtMs: Long,
        val activeFileName: String
    ) : RecordingState
    data object Stopping : RecordingState
    data class Error(val message: String) : RecordingState
}

data class VideoMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int
)

data class PhotoMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
    val mimeType: String
)

data class StorageStats(
    val videoCount: Int = 0,
    val videoBytes: Long = 0L,
    val photoCount: Int = 0,
    val photoBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L
) {
    val totalMediaBytes: Long get() = videoBytes + photoBytes
}

data class DeviceTelemetry(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val isLowRamDevice: Boolean,
    val cpuCores: Int,
    val primaryAbi: String,
    val displayWidth: Int,
    val displayHeight: Int,
    val refreshRateHz: Float,
    val freeStorageMb: Long,
    val totalStorageMb: Long,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val thermalStatusLabel: String,
    val supports60Fps: Boolean,
    val supports1080p: Boolean,
    val maxBitrateMbps: Int,
    val recommendedPresetLabel: String
)
