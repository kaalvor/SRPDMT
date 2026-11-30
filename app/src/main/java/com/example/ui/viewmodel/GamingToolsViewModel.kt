package com.example.ui.viewmodel

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SrpdmtApplication
import com.example.data.local.ControlLayoutEntity
import com.example.data.local.GameProfileEntity
import com.example.data.local.InstalledAppShortcut
import com.example.data.local.LayoutPositionsCodec
import com.example.data.model.AudioSourceMode
import com.example.data.model.DeviceTelemetry
import com.example.data.model.FrameRateOption
import com.example.data.model.VideoResolution
import com.example.service.FloatingControlsService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GamingToolsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as SrpdmtApplication).container
    private val toolsRepo = container.gameToolsRepository
    private val prefsRepo = container.preferencesRepository
    private val telemetryMonitor = container.devicePerformanceMonitor

    val profiles: StateFlow<List<GameProfileEntity>> = toolsRepo.gameProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val layouts: StateFlow<List<ControlLayoutEntity>> = toolsRepo.controlLayouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _installedApps = MutableStateFlow<List<InstalledAppShortcut>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppShortcut>> = _installedApps.asStateFlow()

    private val _telemetry = MutableStateFlow<DeviceTelemetry?>(null)
    val telemetry: StateFlow<DeviceTelemetry?> = _telemetry.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    init {
        refreshTelemetry()
        refreshInstalledApps()
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            _telemetry.value = telemetryMonitor.collectTelemetry()
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = toolsRepo.queryInstalledApps()
        }
    }

    fun isGameInstalled(packageName: String): Boolean = toolsRepo.isPackageInstalled(packageName)

    fun applyPresetAndLaunch(profile: GameProfileEntity) {
        viewModelScope.launch {
            val res = runCatching { VideoResolution.valueOf(profile.resolution) }
                .getOrDefault(VideoResolution.P720)
            val fps = if (profile.fps == 60) FrameRateOption.FPS_60 else FrameRateOption.FPS_30
            val audio = runCatching { AudioSourceMode.valueOf(profile.audioMode) }
                .getOrDefault(AudioSourceMode.MICROPHONE)

            prefsRepo.updateRecorderSettings {
                it.copy(
                    resolution = res,
                    fps = fps,
                    bitrateMbps = profile.bitrateMbps,
                    audioMode = audio
                )
            }
            prefsRepo.updateFacecamSettings {
                it.copy(enabled = profile.facecamEnabled)
            }
            val layout = toolsRepo.activateControlLayout(profile.layoutId)
            if (layout != null) {
                prefsRepo.applyControlLayout(layout)
            }
            toolsRepo.markProfileLaunched(profile)

            val ctx = getApplication<Application>()
            if (Settings.canDrawOverlays(ctx)) {
                prefsRepo.updateFloatingControlsConfig { it.copy(enabled = true, isMinimized = false) }
                FloatingControlsService.start(ctx)
            }

            if (toolsRepo.launchGame(profile.packageName)) {
                _messages.tryEmit("Preset applied & launching ${profile.name}")
            } else {
                _messages.tryEmit("Preset applied for ${profile.name}. Game package not installed on this device.")
            }
        }
    }

    fun addOrUpdateProfile(profile: GameProfileEntity) {
        viewModelScope.launch {
            toolsRepo.saveProfile(profile)
            _messages.tryEmit("Saved profile for ${profile.name}")
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            toolsRepo.deleteProfile(id)
            _messages.tryEmit("Profile removed")
        }
    }

    fun saveCurrentOverlayAsLayout(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val currentCfg = prefsRepo.floatingControlsConfig.first()
            val newId = toolsRepo.saveControlLayout(
                ControlLayoutEntity(
                    name = name.trim(),
                    buttonSizeDp = currentCfg.buttonSizeDp,
                    opacity = currentCfg.opacity,
                    positionsEncoded = LayoutPositionsCodec.encode(currentCfg.positions),
                    isActive = true
                )
            )
            toolsRepo.activateControlLayout(newId)
            _messages.tryEmit("Saved layout \"$name\"")
        }
    }

    fun activateLayout(layout: ControlLayoutEntity) {
        viewModelScope.launch {
            toolsRepo.activateControlLayout(layout.id)
            prefsRepo.applyControlLayout(layout)
            _messages.tryEmit("Applied layout \"${layout.name}\"")
        }
    }

    fun deleteLayout(id: Long) {
        viewModelScope.launch {
            toolsRepo.deleteControlLayout(id)
        }
    }

    fun applyRecommendedPreset() {
        val currentTelemetry = _telemetry.value ?: return
        viewModelScope.launch {
            if (currentTelemetry.isLowRamDevice) {
                prefsRepo.updateRecorderSettings {
                    it.copy(
                        resolution = VideoResolution.P720,
                        fps = FrameRateOption.FPS_30,
                        bitrateMbps = 5
                    )
                }
            } else if (currentTelemetry.supports60Fps && currentTelemetry.supports1080p) {
                prefsRepo.updateRecorderSettings {
                    it.copy(
                        resolution = VideoResolution.P1080,
                        fps = FrameRateOption.FPS_60,
                        bitrateMbps = 10
                    )
                }
            } else {
                prefsRepo.updateRecorderSettings {
                    it.copy(
                        resolution = VideoResolution.P720,
                        fps = FrameRateOption.FPS_60,
                        bitrateMbps = 8
                    )
                }
            }
            _messages.tryEmit("Applied ${currentTelemetry.recommendedPresetLabel}")
        }
    }
}
