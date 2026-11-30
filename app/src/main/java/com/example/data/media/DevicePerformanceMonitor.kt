package com.example.data.media

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import android.view.WindowManager
import com.example.data.model.DeviceTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DevicePerformanceMonitor(private val context: Context) {

    suspend fun collectTelemetry(): DeviceTelemetry = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val isLowRam = am.isLowRamDevice || totalRamMb <= 4200L

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeStorageMb = statFs.availableBytes / (1024L * 1024L)
        val totalStorageMb = statFs.totalBytes / (1024L * 1024L)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = tempTenths / 10f

        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Optimal (Nominal)"
                PowerManager.THERMAL_STATUS_LIGHT -> "Warm (Light Load)"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Throttling"
                PowerManager.THERMAL_STATUS_SEVERE -> "High Heat (Drop to 30 FPS)"
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Critical Thermal Alert"
                else -> "Nominal"
            }
        } else {
            if (batteryTempC >= 42f) "Warm (${batteryTempC}°C)" else "Nominal (${batteryTempC}°C)"
        }

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val (displayW, displayH, refreshHz) = readDisplayMetrics(wm)

        val encoderCaps = inspectH264Capabilities()
        val recommended = when {
            isLowRam -> "720p @ 30 FPS • 5 Mbps (3-4 GB RAM Optimized)"
            encoderCaps.supports60Fps && encoderCaps.supports1080p -> "1080p @ 60 FPS • 10 Mbps (Pro Esports)"
            else -> "720p @ 60 FPS • 8 Mbps (Balanced)"
        }

        DeviceTelemetry(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            isLowRamDevice = isLowRam,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            displayWidth = displayW,
            displayHeight = displayH,
            refreshRateHz = refreshHz,
            freeStorageMb = freeStorageMb,
            totalStorageMb = totalStorageMb,
            batteryPercent = batteryPct,
            batteryTempC = batteryTempC,
            thermalStatusLabel = thermalLabel,
            supports60Fps = encoderCaps.supports60Fps,
            supports1080p = encoderCaps.supports1080p,
            maxBitrateMbps = encoderCaps.maxBitrateMbps,
            recommendedPresetLabel = recommended
        )
    }

    @Suppress("DEPRECATION")
    private fun readDisplayMetrics(wm: WindowManager): Triple<Int, Int, Float> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        val defaultDisplay = dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
        val hz = defaultDisplay?.refreshRate ?: 60f
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            Triple(bounds.width(), bounds.height(), hz)
        } else {
            val metrics = android.util.DisplayMetrics()
            defaultDisplay?.getRealMetrics(metrics) ?: wm.defaultDisplay.getRealMetrics(metrics)
            Triple(metrics.widthPixels, metrics.heightPixels, hz)
        }
    }

    private data class EncoderCapabilities(
        val supports1080p: Boolean,
        val supports60Fps: Boolean,
        val maxBitrateMbps: Int
    )

    private fun inspectH264Capabilities(): EncoderCapabilities {
        return runCatching {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            var supports1080p = false
            var supports60Fps = false
            var maxBitrateMbps = 12

            for (info in codecList.codecInfos) {
                if (!info.isEncoder) continue
                if (!info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) {
                    continue
                }
                val caps = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                val videoCaps = caps.videoCapabilities ?: continue
                if (videoCaps.isSizeSupported(1080, 1920) || videoCaps.isSizeSupported(1920, 1080)) {
                    supports1080p = true
                    if (videoCaps.areSizeAndRateSupported(1080, 1920, 60.0) ||
                        videoCaps.areSizeAndRateSupported(1920, 1080, 60.0)
                    ) {
                        supports60Fps = true
                    }
                } else if (videoCaps.areSizeAndRateSupported(720, 1280, 60.0) ||
                    videoCaps.areSizeAndRateSupported(1280, 720, 60.0)
                ) {
                    supports60Fps = true
                }
                val upperBps = videoCaps.bitrateRange.upper
                maxBitrateMbps = (upperBps / 1_000_000).coerceIn(8, 24)
            }
            EncoderCapabilities(supports1080p, supports60Fps, maxBitrateMbps)
        }.getOrDefault(EncoderCapabilities(supports1080p = true, supports60Fps = false, maxBitrateMbps = 12))
    }
}
