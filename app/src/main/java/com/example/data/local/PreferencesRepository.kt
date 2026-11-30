package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeStyle
import com.example.data.model.AudioSourceMode
import com.example.data.model.ButtonPosition
import com.example.data.model.FacecamLens
import com.example.data.model.FacecamSettings
import com.example.data.model.FacecamShape
import com.example.data.model.FloatingButtonId
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.FrameRateOption
import com.example.data.model.RecorderSettings
import com.example.data.model.ScreenshotFormat
import com.example.data.model.ScreenshotSettings
import com.example.data.model.VideoResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.srpdmtDataStore: DataStore<Preferences> by preferencesDataStore(name = "srpdmt_prefs")

class PreferencesRepository(context: Context) {
    private val dataStore = context.srpdmtDataStore

    private object Keys {
        val REC_RESOLUTION = stringPreferencesKey("rec_resolution")
        val REC_FPS = intPreferencesKey("rec_fps")
        val REC_BITRATE_MBPS = intPreferencesKey("rec_bitrate_mbps")
        val REC_AUDIO_MODE = stringPreferencesKey("rec_audio_mode")
        val REC_COUNTDOWN_SEC = intPreferencesKey("rec_countdown_sec")

        val SHOT_FORMAT = stringPreferencesKey("shot_format")
        val SHOT_QUALITY = intPreferencesKey("shot_quality")
        val SHOT_PREVIEW = booleanPreferencesKey("shot_preview")
        val SHOT_NOTIFICATION = booleanPreferencesKey("shot_notification")

        val FACECAM_ENABLED = booleanPreferencesKey("facecam_enabled")
        val FACECAM_LENS = stringPreferencesKey("facecam_lens")
        val FACECAM_SHAPE = stringPreferencesKey("facecam_shape")
        val FACECAM_SIZE_DP = intPreferencesKey("facecam_size_dp")
        val FACECAM_BORDER = booleanPreferencesKey("facecam_border")
        val FACECAM_X = floatPreferencesKey("facecam_x")
        val FACECAM_Y = floatPreferencesKey("facecam_y")

        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_BTN_SIZE = intPreferencesKey("overlay_btn_size")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val OVERLAY_MINIMIZED = booleanPreferencesKey("overlay_minimized")
        val OVERLAY_POSITIONS = stringPreferencesKey("overlay_positions")

        val THEME_STYLE = stringPreferencesKey("theme_style")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    val recorderSettings: Flow<RecorderSettings> = dataStore.data.map { prefs ->
        val res = runCatching {
            VideoResolution.valueOf(prefs[Keys.REC_RESOLUTION] ?: VideoResolution.P720.name)
        }.getOrDefault(VideoResolution.P720)
        val fpsValue = prefs[Keys.REC_FPS] ?: 30
        val fps = if (fpsValue == 60) FrameRateOption.FPS_60 else FrameRateOption.FPS_30
        val audio = runCatching {
            AudioSourceMode.valueOf(prefs[Keys.REC_AUDIO_MODE] ?: AudioSourceMode.MICROPHONE.name)
        }.getOrDefault(AudioSourceMode.MICROPHONE)

        RecorderSettings(
            resolution = res,
            fps = fps,
            bitrateMbps = (prefs[Keys.REC_BITRATE_MBPS] ?: res.defaultBitrateMbps).coerceIn(2, 16),
            audioMode = audio,
            countdownSeconds = (prefs[Keys.REC_COUNTDOWN_SEC] ?: 3).coerceIn(0, 5)
        )
    }

    val screenshotSettings: Flow<ScreenshotSettings> = dataStore.data.map { prefs ->
        val format = runCatching {
            ScreenshotFormat.valueOf(prefs[Keys.SHOT_FORMAT] ?: ScreenshotFormat.PNG.name)
        }.getOrDefault(ScreenshotFormat.PNG)
        ScreenshotSettings(
            format = format,
            jpegQuality = (prefs[Keys.SHOT_QUALITY] ?: 92).coerceIn(50, 100),
            showPreviewToast = prefs[Keys.SHOT_PREVIEW] ?: true,
            showNotification = prefs[Keys.SHOT_NOTIFICATION] ?: true
        )
    }

    val facecamSettings: Flow<FacecamSettings> = dataStore.data.map { prefs ->
        val lens = runCatching {
            FacecamLens.valueOf(prefs[Keys.FACECAM_LENS] ?: FacecamLens.FRONT.name)
        }.getOrDefault(FacecamLens.FRONT)
        val shape = runCatching {
            FacecamShape.valueOf(prefs[Keys.FACECAM_SHAPE] ?: FacecamShape.CIRCLE.name)
        }.getOrDefault(FacecamShape.CIRCLE)
        FacecamSettings(
            enabled = prefs[Keys.FACECAM_ENABLED] ?: false,
            lens = lens,
            shape = shape,
            sizeDp = (prefs[Keys.FACECAM_SIZE_DP] ?: 120).coerceIn(84, 184),
            neonBorder = prefs[Keys.FACECAM_BORDER] ?: true,
            xFraction = (prefs[Keys.FACECAM_X] ?: 0.70f).coerceIn(0f, 0.85f),
            yFraction = (prefs[Keys.FACECAM_Y] ?: 0.14f).coerceIn(0.04f, 0.85f)
        )
    }

    val floatingControlsConfig: Flow<FloatingControlsConfig> = dataStore.data.map { prefs ->
        val encoded = prefs[Keys.OVERLAY_POSITIONS] ?: ""
        FloatingControlsConfig(
            enabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
            buttonSizeDp = (prefs[Keys.OVERLAY_BTN_SIZE] ?: 50).coerceIn(38, 68),
            opacity = (prefs[Keys.OVERLAY_OPACITY] ?: 0.88f).coerceIn(0.25f, 1.0f),
            isMinimized = prefs[Keys.OVERLAY_MINIMIZED] ?: false,
            positions = LayoutPositionsCodec.decode(encoded)
        )
    }

    val themeStyle: Flow<AppThemeStyle> = dataStore.data.map { prefs ->
        runCatching {
            AppThemeStyle.valueOf(prefs[Keys.THEME_STYLE] ?: AppThemeStyle.ESPORTS_OBSIDIAN.name)
        }.getOrDefault(AppThemeStyle.ESPORTS_OBSIDIAN)
    }

    val hapticsEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.HAPTICS_ENABLED] ?: true
    }

    suspend fun updateRecorderSettings(transform: (RecorderSettings) -> RecorderSettings) {
        dataStore.edit { prefs ->
            val currentRes = runCatching {
                VideoResolution.valueOf(prefs[Keys.REC_RESOLUTION] ?: VideoResolution.P720.name)
            }.getOrDefault(VideoResolution.P720)
            val current = RecorderSettings(
                resolution = currentRes,
                fps = if ((prefs[Keys.REC_FPS] ?: 30) == 60) FrameRateOption.FPS_60 else FrameRateOption.FPS_30,
                bitrateMbps = prefs[Keys.REC_BITRATE_MBPS] ?: currentRes.defaultBitrateMbps,
                audioMode = runCatching {
                    AudioSourceMode.valueOf(prefs[Keys.REC_AUDIO_MODE] ?: AudioSourceMode.MICROPHONE.name)
                }.getOrDefault(AudioSourceMode.MICROPHONE),
                countdownSeconds = prefs[Keys.REC_COUNTDOWN_SEC] ?: 3
            )
            val updated = transform(current)
            prefs[Keys.REC_RESOLUTION] = updated.resolution.name
            prefs[Keys.REC_FPS] = updated.fps.fps
            prefs[Keys.REC_BITRATE_MBPS] = updated.bitrateMbps.coerceIn(2, 16)
            prefs[Keys.REC_AUDIO_MODE] = updated.audioMode.name
            prefs[Keys.REC_COUNTDOWN_SEC] = updated.countdownSeconds.coerceIn(0, 5)
        }
    }

    suspend fun updateScreenshotSettings(transform: (ScreenshotSettings) -> ScreenshotSettings) {
        dataStore.edit { prefs ->
            val current = ScreenshotSettings(
                format = runCatching {
                    ScreenshotFormat.valueOf(prefs[Keys.SHOT_FORMAT] ?: ScreenshotFormat.PNG.name)
                }.getOrDefault(ScreenshotFormat.PNG),
                jpegQuality = prefs[Keys.SHOT_QUALITY] ?: 92,
                showPreviewToast = prefs[Keys.SHOT_PREVIEW] ?: true,
                showNotification = prefs[Keys.SHOT_NOTIFICATION] ?: true
            )
            val updated = transform(current)
            prefs[Keys.SHOT_FORMAT] = updated.format.name
            prefs[Keys.SHOT_QUALITY] = updated.jpegQuality.coerceIn(50, 100)
            prefs[Keys.SHOT_PREVIEW] = updated.showPreviewToast
            prefs[Keys.SHOT_NOTIFICATION] = updated.showNotification
        }
    }

    suspend fun updateFacecamSettings(transform: (FacecamSettings) -> FacecamSettings) {
        dataStore.edit { prefs ->
            val current = FacecamSettings(
                enabled = prefs[Keys.FACECAM_ENABLED] ?: false,
                lens = runCatching {
                    FacecamLens.valueOf(prefs[Keys.FACECAM_LENS] ?: FacecamLens.FRONT.name)
                }.getOrDefault(FacecamLens.FRONT),
                shape = runCatching {
                    FacecamShape.valueOf(prefs[Keys.FACECAM_SHAPE] ?: FacecamShape.CIRCLE.name)
                }.getOrDefault(FacecamShape.CIRCLE),
                sizeDp = prefs[Keys.FACECAM_SIZE_DP] ?: 120,
                neonBorder = prefs[Keys.FACECAM_BORDER] ?: true,
                xFraction = prefs[Keys.FACECAM_X] ?: 0.70f,
                yFraction = prefs[Keys.FACECAM_Y] ?: 0.14f
            )
            val updated = transform(current)
            prefs[Keys.FACECAM_ENABLED] = updated.enabled
            prefs[Keys.FACECAM_LENS] = updated.lens.name
            prefs[Keys.FACECAM_SHAPE] = updated.shape.name
            prefs[Keys.FACECAM_SIZE_DP] = updated.sizeDp.coerceIn(84, 184)
            prefs[Keys.FACECAM_BORDER] = updated.neonBorder
            prefs[Keys.FACECAM_X] = updated.xFraction.coerceIn(0f, 0.85f)
            prefs[Keys.FACECAM_Y] = updated.yFraction.coerceIn(0.04f, 0.85f)
        }
    }

    suspend fun updateFloatingControlsConfig(transform: (FloatingControlsConfig) -> FloatingControlsConfig) {
        dataStore.edit { prefs ->
            val current = FloatingControlsConfig(
                enabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
                buttonSizeDp = prefs[Keys.OVERLAY_BTN_SIZE] ?: 50,
                opacity = prefs[Keys.OVERLAY_OPACITY] ?: 0.88f,
                isMinimized = prefs[Keys.OVERLAY_MINIMIZED] ?: false,
                positions = LayoutPositionsCodec.decode(prefs[Keys.OVERLAY_POSITIONS] ?: "")
            )
            val updated = transform(current)
            prefs[Keys.OVERLAY_ENABLED] = updated.enabled
            prefs[Keys.OVERLAY_BTN_SIZE] = updated.buttonSizeDp.coerceIn(38, 68)
            prefs[Keys.OVERLAY_OPACITY] = updated.opacity.coerceIn(0.25f, 1.0f)
            prefs[Keys.OVERLAY_MINIMIZED] = updated.isMinimized
            prefs[Keys.OVERLAY_POSITIONS] = LayoutPositionsCodec.encode(updated.positions)
        }
    }

    suspend fun saveButtonPosition(buttonId: FloatingButtonId, xFraction: Float, yFraction: Float) {
        updateFloatingControlsConfig { config ->
            val currentPos = config.positions[buttonId] ?: ButtonPosition(buttonId.defaultX, buttonId.defaultY, true)
            val updatedMap = config.positions.toMutableMap()
            updatedMap[buttonId] = currentPos.copy(
                xFraction = xFraction.coerceIn(0f, 0.92f),
                yFraction = yFraction.coerceIn(0.04f, 0.90f)
            )
            config.copy(positions = updatedMap)
        }
    }

    suspend fun setButtonVisibility(buttonId: FloatingButtonId, visible: Boolean) {
        updateFloatingControlsConfig { config ->
            val currentPos = config.positions[buttonId] ?: ButtonPosition(buttonId.defaultX, buttonId.defaultY, true)
            val updatedMap = config.positions.toMutableMap()
            updatedMap[buttonId] = currentPos.copy(visible = visible)
            config.copy(positions = updatedMap)
        }
    }

    suspend fun resetFloatingButtonPositions() {
        updateFloatingControlsConfig { config ->
            config.copy(positions = FloatingControlsConfig.defaultButtonPositions())
        }
    }

    suspend fun applyControlLayout(layout: ControlLayoutEntity) {
        updateFloatingControlsConfig { config ->
            config.copy(
                buttonSizeDp = layout.buttonSizeDp,
                opacity = layout.opacity,
                positions = LayoutPositionsCodec.decode(layout.positionsEncoded)
            )
        }
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        dataStore.edit { prefs -> prefs[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.HAPTICS_ENABLED] = enabled }
    }
}
