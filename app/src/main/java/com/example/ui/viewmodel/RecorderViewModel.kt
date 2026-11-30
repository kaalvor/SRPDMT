package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SrpdmtApplication
import com.example.data.model.AudioSourceMode
import com.example.data.model.FacecamLens
import com.example.data.model.FacecamSettings
import com.example.data.model.FacecamShape
import com.example.data.model.FloatingButtonId
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.FrameRateOption
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.data.model.ScreenshotFormat
import com.example.data.model.ScreenshotSettings
import com.example.data.model.VideoResolution
import com.example.service.CaptureEvent
import com.example.service.CaptureStateHolder
import com.example.service.FloatingControlsService
import com.example.service.ScreenCaptureService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecorderViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as SrpdmtApplication).container
    private val prefs = container.preferencesRepository

    val recorderSettings: StateFlow<RecorderSettings> = prefs.recorderSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecorderSettings())

    val screenshotSettings: StateFlow<ScreenshotSettings> = prefs.screenshotSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScreenshotSettings())

    val facecamSettings: StateFlow<FacecamSettings> = prefs.facecamSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FacecamSettings())

    val floatingConfig: StateFlow<FloatingControlsConfig> = prefs.floatingControlsConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FloatingControlsConfig())

    val recordingState: StateFlow<RecordingState> = CaptureStateHolder.recordingState
    val isOverlayRunning: StateFlow<Boolean> = CaptureStateHolder.isOverlayRunning
    val isFacecamRunning: StateFlow<Boolean> = CaptureStateHolder.isFacecamRunning
    val lastScreenshotUri: StateFlow<Uri?> = CaptureStateHolder.lastScreenshotUri

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val uiMessages = _uiMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            CaptureStateHolder.events.collect { event ->
                when (event) {
                    is CaptureEvent.ScreenshotSaved -> _uiMessages.tryEmit("Screenshot saved to Pictures/SRPDMT/")
                    is CaptureEvent.VideoSaved -> _uiMessages.tryEmit("Recording saved to Movies/SRPDMT/")
                    is CaptureEvent.Error -> _uiMessages.tryEmit(event.message)
                }
            }
        }
    }

    fun startRecordingWithProjection(resultCode: Int, data: Intent) {
        ScreenCaptureService.launchWithProjection(
            context = getApplication(),
            action = ScreenCaptureService.ACTION_START_RECORDING,
            resultCode = resultCode,
            resultData = data
        )
    }

    fun takeScreenshotWithProjection(resultCode: Int, data: Intent) {
        ScreenCaptureService.launchWithProjection(
            context = getApplication(),
            action = ScreenCaptureService.ACTION_TAKE_SCREENSHOT,
            resultCode = resultCode,
            resultData = data
        )
    }

    fun pauseOrResumeRecording() {
        val state = recordingState.value
        if (state is RecordingState.Recording) {
            val action = if (state.isPaused) {
                ScreenCaptureService.ACTION_RESUME_RECORDING
            } else {
                ScreenCaptureService.ACTION_PAUSE_RECORDING
            }
            ScreenCaptureService.sendAction(getApplication(), action)
        }
    }

    fun stopRecording() {
        ScreenCaptureService.sendAction(getApplication(), ScreenCaptureService.ACTION_STOP_RECORDING)
    }

    fun setResolution(res: VideoResolution) {
        viewModelScope.launch {
            prefs.updateRecorderSettings { it.copy(resolution = res, bitrateMbps = res.defaultBitrateMbps) }
        }
    }

    fun setFps(fps: FrameRateOption) {
        viewModelScope.launch { prefs.updateRecorderSettings { it.copy(fps = fps) } }
    }

    fun setBitrate(mbps: Int) {
        viewModelScope.launch { prefs.updateRecorderSettings { it.copy(bitrateMbps = mbps) } }
    }

    fun setAudioMode(mode: AudioSourceMode) {
        viewModelScope.launch { prefs.updateRecorderSettings { it.copy(audioMode = mode) } }
    }

    fun setCountdown(seconds: Int) {
        viewModelScope.launch { prefs.updateRecorderSettings { it.copy(countdownSeconds = seconds) } }
    }

    fun setScreenshotFormat(format: ScreenshotFormat) {
        viewModelScope.launch { prefs.updateScreenshotSettings { it.copy(format = format) } }
    }

    fun setJpegQuality(quality: Int) {
        viewModelScope.launch { prefs.updateScreenshotSettings { it.copy(jpegQuality = quality) } }
    }

    fun setScreenshotPreviewToast(enabled: Boolean) {
        viewModelScope.launch { prefs.updateScreenshotSettings { it.copy(showPreviewToast = enabled) } }
    }

    fun setScreenshotNotification(enabled: Boolean) {
        viewModelScope.launch { prefs.updateScreenshotSettings { it.copy(showNotification = enabled) } }
    }

    fun toggleFloatingOverlay(enable: Boolean) {
        val ctx = getApplication<Application>()
        if (enable && !Settings.canDrawOverlays(ctx)) {
            _uiMessages.tryEmit("Please grant Display Over Other Apps permission first.")
            return
        }
        viewModelScope.launch {
            prefs.updateFloatingControlsConfig { it.copy(enabled = enable, isMinimized = false) }
            if (enable) {
                FloatingControlsService.start(ctx)
            } else {
                FloatingControlsService.stop(ctx)
            }
        }
    }

    fun setButtonSizeDp(sizeDp: Int) {
        viewModelScope.launch { prefs.updateFloatingControlsConfig { it.copy(buttonSizeDp = sizeDp) } }
    }

    fun setOverlayOpacity(opacity: Float) {
        viewModelScope.launch { prefs.updateFloatingControlsConfig { it.copy(opacity = opacity) } }
    }

    fun setButtonVisible(buttonId: FloatingButtonId, visible: Boolean) {
        viewModelScope.launch { prefs.setButtonVisibility(buttonId, visible) }
    }

    fun saveButtonPreviewPosition(buttonId: FloatingButtonId, xFraction: Float, yFraction: Float) {
        viewModelScope.launch { prefs.saveButtonPosition(buttonId, xFraction, yFraction) }
    }

    fun resetFloatingPositions() {
        viewModelScope.launch { prefs.resetFloatingButtonPositions() }
    }

    fun setFacecamEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            prefs.updateFacecamSettings { it.copy(enabled = enabled) }
            if (enabled && Settings.canDrawOverlays(ctx)) {
                prefs.updateFloatingControlsConfig { it.copy(enabled = true) }
                FloatingControlsService.start(ctx)
            }
        }
    }

    fun setFacecamLens(lens: FacecamLens) {
        viewModelScope.launch { prefs.updateFacecamSettings { it.copy(lens = lens) } }
    }

    fun setFacecamShape(shape: FacecamShape) {
        viewModelScope.launch { prefs.updateFacecamSettings { it.copy(shape = shape) } }
    }

    fun setFacecamSize(sizeDp: Int) {
        viewModelScope.launch { prefs.updateFacecamSettings { it.copy(sizeDp = sizeDp) } }
    }

    fun setFacecamBorder(enabled: Boolean) {
        viewModelScope.launch { prefs.updateFacecamSettings { it.copy(neonBorder = enabled) } }
    }
}
