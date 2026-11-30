package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SrpdmtApplication
import com.example.data.model.AppThemeStyle
import com.example.data.model.StorageStats
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as SrpdmtApplication).container
    private val prefs = container.preferencesRepository
    private val mediaRepo = container.mediaStoreRepository

    val themeStyle: StateFlow<AppThemeStyle> = prefs.themeStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeStyle.ESPORTS_OBSIDIAN)

    val hapticsEnabled: StateFlow<Boolean> = prefs.hapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = mediaRepo.getStorageStats()
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val bytes = mediaRepo.clearTempCache()
            refreshStorageStats()
            val mb = bytes / (1024f * 1024f)
            _messages.tryEmit(String.format("Cleared %.2f MB of temporary recording cache", mb))
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch {
            prefs.setThemeStyle(style)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setHapticsEnabled(enabled)
        }
    }
}
