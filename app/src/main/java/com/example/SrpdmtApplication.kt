package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.example.data.local.GameToolsRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.SrpdmtDatabase
import com.example.data.media.DevicePerformanceMonitor
import com.example.data.media.MediaStoreRepository
import com.example.service.FloatingControlsService
import com.example.service.ScreenCaptureService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val database: SrpdmtDatabase = SrpdmtDatabase.create(context)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(context)
    val mediaStoreRepository: MediaStoreRepository = MediaStoreRepository(context)
    val gameToolsRepository: GameToolsRepository = GameToolsRepository(
        context = context,
        gameProfileDao = database.gameProfileDao(),
        controlLayoutDao = database.controlLayoutDao()
    )
    val devicePerformanceMonitor: DevicePerformanceMonitor = DevicePerformanceMonitor(context)
}

class SrpdmtApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()

        appScope.launch {
            // Clean up any leftover temp cache files from interrupted sessions
            container.mediaStoreRepository.clearTempCache()
            container.gameToolsRepository.ensureSeeded()
        }
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val recordingChannel = NotificationChannel(
            ScreenCaptureService.CHANNEL_RECORDING,
            getString(R.string.channel_recording_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_recording_desc)
            setShowBadge(false)
        }

        val screenshotChannel = NotificationChannel(
            ScreenCaptureService.CHANNEL_SCREENSHOT,
            getString(R.string.channel_screenshot_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.channel_screenshot_desc)
        }

        val overlayChannel = NotificationChannel(
            FloatingControlsService.CHANNEL_OVERLAY,
            getString(R.string.channel_overlay_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_overlay_desc)
            setShowBadge(false)
        }

        nm.createNotificationChannels(listOf(recordingChannel, screenshotChannel, overlayChannel))
    }
}
