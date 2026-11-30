package com.example.service

import android.content.Intent
import android.net.Uri
import com.example.data.model.RecordingState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

object CaptureStateHolder {
    private val _recordingState = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    private val _isFacecamRunning = MutableStateFlow(false)
    val isFacecamRunning: StateFlow<Boolean> = _isFacecamRunning.asStateFlow()

    private val _lastScreenshotUri = MutableStateFlow<Uri?>(null)
    val lastScreenshotUri: StateFlow<Uri?> = _lastScreenshotUri.asStateFlow()

    private val _lastSavedVideoUri = MutableStateFlow<Uri?>(null)
    val lastSavedVideoUri: StateFlow<Uri?> = _lastSavedVideoUri.asStateFlow()

    private val _events = MutableSharedFlow<CaptureEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<CaptureEvent> = _events.asSharedFlow()

    @Volatile
    var cachedProjectionResultCode: Int? = null
    @Volatile
    var cachedProjectionData: Intent? = null

    fun updateRecordingState(state: RecordingState) {
        _recordingState.value = state
    }

    fun setOverlayRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }

    fun setFacecamRunning(running: Boolean) {
        _isFacecamRunning.value = running
    }

    fun emitScreenshotSaved(uri: Uri) {
        _lastScreenshotUri.value = uri
        _events.tryEmit(CaptureEvent.ScreenshotSaved(uri))
    }

    fun emitVideoSaved(uri: Uri) {
        _lastSavedVideoUri.value = uri
        _events.tryEmit(CaptureEvent.VideoSaved(uri))
    }

    fun emitError(message: String) {
        _events.tryEmit(CaptureEvent.Error(message))
    }

    fun clearProjectionCache() {
        cachedProjectionResultCode = null
        cachedProjectionData = null
    }
}

sealed interface CaptureEvent {
    data class ScreenshotSaved(val uri: Uri) : CaptureEvent
    data class VideoSaved(val uri: Uri) : CaptureEvent
    data class Error(val message: String) : CaptureEvent
}
