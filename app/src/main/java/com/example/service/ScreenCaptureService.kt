package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SrpdmtApplication
import com.example.data.model.AudioSourceMode
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.data.model.ScreenshotSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class ScreenCaptureService : Service() {

    companion object {
        private const val TAG = "ScreenCaptureService"
        const val CHANNEL_RECORDING = "srpdmt_recording_channel"
        const val CHANNEL_SCREENSHOT = "srpdmt_screenshot_channel"
        private const val RECORDING_NOTIFICATION_ID = 1001
        private const val SCREENSHOT_NOTIFICATION_ID = 1002

        const val ACTION_START_RECORDING = "com.srpdmt.gaming.ACTION_START_RECORDING"
        const val ACTION_PAUSE_RECORDING = "com.srpdmt.gaming.ACTION_PAUSE_RECORDING"
        const val ACTION_RESUME_RECORDING = "com.srpdmt.gaming.ACTION_RESUME_RECORDING"
        const val ACTION_STOP_RECORDING = "com.srpdmt.gaming.ACTION_STOP_RECORDING"
        const val ACTION_TAKE_SCREENSHOT = "com.srpdmt.gaming.ACTION_TAKE_SCREENSHOT"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        fun launchWithProjection(
            context: Context,
            action: String,
            resultCode: Int,
            resultData: Intent
        ) {
            CaptureStateHolder.cachedProjectionResultCode = resultCode
            CaptureStateHolder.cachedProjectionData = Intent(resultData)
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                this.action = action
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                this.action = action
            }
            if (action == ACTION_TAKE_SCREENSHOT || action == ACTION_START_RECORDING) {
                val code = CaptureStateHolder.cachedProjectionResultCode
                val data = CaptureStateHolder.cachedProjectionData
                if (code != null && data != null) {
                    intent.putExtra(EXTRA_RESULT_CODE, code)
                    intent.putExtra(EXTRA_RESULT_DATA, Intent(data))
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startActivity(ProjectionPermissionActivity.createIntent(context, action))
                }
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null

    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var eglForwarder: EglSurfaceForwarder? = null
    private var muxer: ThreadSafeMuxer? = null
    private var audioEncoder: AudioCaptureEncoder? = null

    private var videoDrainThread: Thread? = null
    private val isRecording = AtomicBoolean(false)
    private val isStopping = AtomicBoolean(false)
    @Volatile
    private var isPaused = false

    private var tempOutputFile: File? = null
    private var activeFileName: String = ""
    private var targetVideoWidth: Int = 720
    private var targetVideoHeight: Int = 1280

    private var timerJob: Job? = null
    private var countdownJob: Job? = null
    private var activeElapsedMs: Long = 0L
    private var lastTickMs: Long = 0L
    private var startedAtMs: Long = 0L

    private val app by lazy { application as SrpdmtApplication }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY

        when (action) {
            ACTION_START_RECORDING -> {
                if (isRecording.get() || isStopping.get()) return START_NOT_STICKY
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
                val resultData = extractResultData(intent)
                if (resultCode == Int.MIN_VALUE || resultData == null) {
                    startActivity(ProjectionPermissionActivity.createIntent(this, ACTION_START_RECORDING))
                    return START_NOT_STICKY
                }
                promoteToForeground(includeMic = hasMicPermission(), title = "Preparing Screen Recorder...")
                serviceScope.launch {
                    val settings = app.container.preferencesRepository.recorderSettings.first()
                    startRecordingFlow(resultCode, resultData, settings)
                }
            }

            ACTION_PAUSE_RECORDING -> pauseRecording()
            ACTION_RESUME_RECORDING -> resumeRecording()
            ACTION_STOP_RECORDING -> serviceScope.launch { stopRecordingAndSave() }

            ACTION_TAKE_SCREENSHOT -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
                val resultData = extractResultData(intent)
                if (!isRecording.get()) {
                    promoteToForeground(includeMic = false, title = "Capturing gameplay screenshot...")
                }
                serviceScope.launch {
                    val shotSettings = app.container.preferencesRepository.screenshotSettings.first()
                    captureScreenshotFlow(resultCode, resultData, shotSettings)
                }
            }
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun extractResultData(intent: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun promoteToForeground(includeMic: Boolean, title: String) {
        val notification = buildRecordingNotification(title, isPaused = false, elapsedMs = 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (includeMic && hasMicPermission()) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            ServiceCompat.startForeground(this, RECORDING_NOTIFICATION_ID, notification, type)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                RECORDING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(RECORDING_NOTIFICATION_ID, notification)
        }
    }

    private suspend fun startRecordingFlow(
        resultCode: Int,
        resultData: Intent,
        settings: RecorderSettings
    ) {
        val countdown = settings.countdownSeconds
        if (countdown > 0) {
            countdownJob?.cancel()
            countdownJob = serviceScope.launch {
                for (sec in countdown downTo 1) {
                    CaptureStateHolder.updateRecordingState(RecordingState.Countdown(sec))
                    updateNotification("Starting in ${sec}s...", isPaused = false, elapsedMs = 0L)
                    delay(1000L)
                }
                beginMediaProjectionRecording(resultCode, resultData, settings)
            }
        } else {
            beginMediaProjectionRecording(resultCode, resultData, settings)
        }
    }

    private fun ensureProjection(resultCode: Int, resultData: Intent): MediaProjection? {
        if (mediaProjection != null) return mediaProjection
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = runCatching { mgr.getMediaProjection(resultCode, resultData) }.getOrNull()
            ?: return null

        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "MediaProjection stopped externally (status bar chip / lock / new session)")
                CaptureStateHolder.clearProjectionCache()
                if (isRecording.get() && !isStopping.get()) {
                    serviceScope.launch { stopRecordingAndSave() }
                } else {
                    mediaProjection = null
                }
            }

            override fun onCapturedContentResize(width: Int, height: Int) {
                eglForwarder?.resizeInputBuffer(width, height)
            }
        }
        projection.registerCallback(callback, mainHandler)
        projectionCallback = callback
        mediaProjection = projection
        return projection
    }

    private fun readDisplaySizeAndDensity(): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val densityDpi = resources.displayMetrics.densityDpi
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            Triple(bounds.width(), bounds.height(), densityDpi)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Triple(dm.widthPixels, dm.heightPixels, dm.densityDpi)
        }
    }

    private fun beginMediaProjectionRecording(
        resultCode: Int,
        resultData: Intent,
        settings: RecorderSettings
    ) {
        val projection = ensureProjection(resultCode, resultData)
        if (projection == null) {
            CaptureStateHolder.updateRecordingState(RecordingState.Error("Unable to start screen capture."))
            stopSelfCleanly()
            return
        }

        val (screenW, screenH, densityDpi) = readDisplaySizeAndDensity()
        val (targetW, targetH) = settings.resolution.computeTargetDimensions(screenW, screenH)
        targetVideoWidth = targetW
        targetVideoHeight = targetH

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        activeFileName = "SRPDMT_${stamp}.mp4"
        val outFile = File(cacheDir, "srpdmt_recording_${stamp}.mp4")
        tempOutputFile = outFile

        val effectiveAudioMode = settings.audioMode.resolveForApi()
        val micGranted = hasMicPermission()
        val expectAudio = effectiveAudioMode != AudioSourceMode.MUTE && micGranted

        runCatching {
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                targetW,
                targetH
            ).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, settings.bitrateMbps * 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, settings.fps.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            val encoderInputSurface = codec.createInputSurface()
            codec.start()
            videoEncoder = codec

            val forwarder = EglSurfaceForwarder(encoderInputSurface, targetW, targetH)
            val displaySurface = forwarder.prepareInputSurface()
            eglForwarder = forwarder

            val threadMuxer = ThreadSafeMuxer(
                outputPath = outFile.absolutePath,
                expectedTrackCount = if (expectAudio) 2 else 1
            )
            muxer = threadMuxer

            isPaused = false
            isRecording.set(true)
            isStopping.set(false)
            activeElapsedMs = 0L
            startedAtMs = System.currentTimeMillis()
            lastTickMs = startedAtMs

            if (expectAudio) {
                val audio = AudioCaptureEncoder(
                    muxer = threadMuxer,
                    mode = effectiveAudioMode,
                    mediaProjection = projection,
                    hasMicPermission = micGranted
                )
                if (audio.start()) {
                    audioEncoder = audio
                } else {
                    // Fallback to video-only muxer if audio hardware failed to init
                    threadMuxer.stopAndRelease()
                    val fallbackMuxer = ThreadSafeMuxer(outFile.absolutePath, expectedTrackCount = 1)
                    muxer = fallbackMuxer
                }
            }

            val currentMuxer = requireNotNull(muxer)
            videoDrainThread = thread(name = "SRPDMT-VideoDrain") {
                drainVideoEncoder(codec, currentMuxer)
            }

            virtualDisplay = projection.createVirtualDisplay(
                "SRPDMT_Recorder_Display",
                targetW,
                targetH,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                displaySurface,
                null,
                mainHandler
            )

            startTimerLoop()
            CaptureStateHolder.updateRecordingState(
                RecordingState.Recording(
                    elapsedMs = 0L,
                    isPaused = false,
                    startedAtMs = startedAtMs,
                    activeFileName = activeFileName
                )
            )
            updateNotification("Recording • 00:00", isPaused = false, elapsedMs = 0L)
        }.onFailure { err ->
            Log.e(TAG, "Failed to start recording pipeline", err)
            CaptureStateHolder.updateRecordingState(
                RecordingState.Error("Recording failed: ${err.localizedMessage ?: "Encoder error"}")
            )
            cleanupRecorderResources()
            stopSelfCleanly()
        }
    }

    private fun drainVideoEncoder(codec: MediaCodec, threadMuxer: ThreadSafeMuxer) {
        val bufferInfo = MediaCodec.BufferInfo()
        var videoTrackIndex = -1

        while (isRecording.get() || !isStopping.get()) {
            val outIdx = runCatching { codec.dequeueOutputBuffer(bufferInfo, 10_000L) }.getOrDefault(-1)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!isRecording.get()) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (videoTrackIndex < 0) {
                        videoTrackIndex = threadMuxer.addTrack(codec.outputFormat)
                    }
                }
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                        bufferInfo.size > 0
                    ) {
                        if (threadMuxer.isStarted() || threadMuxer.waitForStart(1000L)) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            threadMuxer.writeSampleData(videoTrackIndex, outBuf, bufferInfo)
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && isRecording.get()) {
                val now = System.currentTimeMillis()
                if (!isPaused) {
                    activeElapsedMs += (now - lastTickMs).coerceAtLeast(0L)
                }
                lastTickMs = now
                CaptureStateHolder.updateRecordingState(
                    RecordingState.Recording(
                        elapsedMs = activeElapsedMs,
                        isPaused = isPaused,
                        startedAtMs = startedAtMs,
                        activeFileName = activeFileName
                    )
                )
                val statusLabel = if (isPaused) "Paused" else "Recording"
                updateNotification("$statusLabel • ${formatTimer(activeElapsedMs)}", isPaused, activeElapsedMs)
                delay(500L)
            }
        }
    }

    private fun pauseRecording() {
        if (!isRecording.get() || isPaused) return
        isPaused = true
        eglForwarder?.setPaused(true)
        audioEncoder?.isPaused = true
        updateNotification("Paused • ${formatTimer(activeElapsedMs)}", isPaused = true, elapsedMs = activeElapsedMs)
    }

    private fun resumeRecording() {
        if (!isRecording.get() || !isPaused) return
        lastTickMs = System.currentTimeMillis()
        isPaused = false
        eglForwarder?.setPaused(false)
        audioEncoder?.isPaused = false
        updateNotification("Recording • ${formatTimer(activeElapsedMs)}", isPaused = false, elapsedMs = activeElapsedMs)
    }

    private suspend fun stopRecordingAndSave() {
        if (!isStopping.compareAndSet(false, true)) return
        countdownJob?.cancel()
        timerJob?.cancel()

        if (!isRecording.getAndSet(false)) {
            cleanupRecorderResources()
            CaptureStateHolder.updateRecordingState(RecordingState.Idle)
            stopSelfCleanly()
            return
        }

        CaptureStateHolder.updateRecordingState(RecordingState.Stopping)
        val savedDurationMs = activeElapsedMs
        val sourceFile = tempOutputFile
        val displayName = activeFileName

        withContext(Dispatchers.IO) {
            runCatching { videoEncoder?.signalEndOfInputStream() }
            runCatching { videoDrainThread?.join(2000L) }
            cleanupRecorderResources()
        }

        if (sourceFile != null && sourceFile.exists() && sourceFile.length() > 0L) {
            val savedUri = app.container.mediaStoreRepository.saveVideoToMediaStore(
                sourceFile = sourceFile,
                displayName = displayName,
                durationMs = savedDurationMs,
                width = targetVideoWidth,
                height = targetVideoHeight
            )
            if (savedUri != null) {
                CaptureStateHolder.emitVideoSaved(savedUri)
            } else {
                CaptureStateHolder.emitError("Recording saved to cache only; MediaStore export failed.")
            }
        }

        isStopping.set(false)
        CaptureStateHolder.updateRecordingState(RecordingState.Idle)
        stopSelfCleanly()
    }

    private fun cleanupRecorderResources() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { audioEncoder?.stopAndRelease() }
        audioEncoder = null

        runCatching { eglForwarder?.release() }
        eglForwarder = null

        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { muxer?.stopAndRelease() }
        muxer = null

        videoDrainThread = null
    }

    private suspend fun captureScreenshotFlow(
        resultCode: Int,
        resultData: Intent?,
        shotSettings: ScreenshotSettings
    ) {
        val projection = mediaProjection ?: if (resultCode != Int.MIN_VALUE && resultData != null) {
            ensureProjection(resultCode, resultData)
        } else {
            null
        }

        if (projection == null) {
            startActivity(ProjectionPermissionActivity.createIntent(this, ACTION_TAKE_SCREENSHOT))
            if (!isRecording.get()) stopSelfCleanly()
            return
        }

        val (screenW, screenH, densityDpi) = readDisplaySizeAndDensity()
        val shotBitmap = withContext(Dispatchers.IO) {
            grabSingleFrameBitmap(projection, screenW, screenH, densityDpi)
        }

        if (shotBitmap != null) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val name = "SRPDMT_Shot_$stamp"
            val savedUri = app.container.mediaStoreRepository.saveScreenshotToMediaStore(
                bitmap = shotBitmap,
                displayName = name,
                format = shotSettings.format,
                jpegQuality = shotSettings.jpegQuality
            )
            if (savedUri != null) {
                CaptureStateHolder.emitScreenshotSaved(savedUri)
                if (shotSettings.showNotification) {
                    postScreenshotNotification(savedUri, shotBitmap, name)
                }
            } else {
                CaptureStateHolder.emitError("Failed to save screenshot to Gallery.")
            }
            shotBitmap.recycle()
        } else {
            CaptureStateHolder.emitError("Screenshot capture timed out.")
        }

        if (!isRecording.get()) {
            stopSelfCleanly()
        }
    }

    private fun grabSingleFrameBitmap(
        projection: MediaProjection,
        width: Int,
        height: Int,
        densityDpi: Int
    ): Bitmap? {
        val thread = HandlerThread("SRPDMT-Screenshot").apply { start() }
        val handler = Handler(thread.looper)
        val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        var shotDisplay: VirtualDisplay? = null
        var capturedBitmap: Bitmap? = null
        val doneLock = Object()
        var completed = false

        imageReader.setOnImageAvailableListener({ reader ->
            synchronized(doneLock) {
                if (completed) return@setOnImageAvailableListener
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                runCatching {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val fullBitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    fullBitmap.copyPixelsFromBuffer(buffer)
                    capturedBitmap = if (rowPadding == 0) {
                        fullBitmap
                    } else {
                        Bitmap.createBitmap(fullBitmap, 0, 0, width, height).also {
                            fullBitmap.recycle()
                        }
                    }
                    completed = true
                    doneLock.notifyAll()
                }.also {
                    image.close()
                }
            }
        }, handler)

        runCatching {
            shotDisplay = projection.createVirtualDisplay(
                "SRPDMT_Screenshot_Display",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.surface,
                null,
                handler
            )
            synchronized(doneLock) {
                if (!completed) {
                    doneLock.wait(2200L)
                }
            }
        }

        runCatching { shotDisplay?.release() }
        runCatching { imageReader.close() }
        thread.quitSafely()
        return capturedBitmap
    }

    private fun postScreenshotNotification(uri: Uri, bitmap: Bitmap, title: String) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val viewPending = PendingIntent.getActivity(
            this,
            201,
            viewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shareIntent = app.container.mediaStoreRepository.buildShareIntent(uri, "image/*", "Share Screenshot")
        val sharePending = PendingIntent.getActivity(
            this,
            202,
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_SCREENSHOT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Screenshot Saved")
            .setContentText("Saved to Pictures/SRPDMT/$title")
            .setStyle(NotificationCompat.BigPictureStyle().bigPicture(bitmap))
            .setContentIntent(viewPending)
            .addAction(android.R.drawable.ic_menu_share, "Share", sharePending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(SCREENSHOT_NOTIFICATION_ID, notification)
    }

    private fun buildRecordingNotification(
        contentText: String,
        isPaused: Boolean,
        elapsedMs: Long
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeActionIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = if (isPaused) ACTION_RESUME_RECORDING else ACTION_PAUSE_RECORDING
        }
        val pauseResumePending = PendingIntent.getService(
            this,
            101,
            pauseResumeActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ACTION_STOP_RECORDING
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SRPDMT Screen Recorder")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(
                if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (isPaused) "Resume" else "Pause",
                pauseResumePending
            )
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .setUsesChronometer(false)
            .build()
    }

    private fun updateNotification(text: String, isPaused: Boolean, elapsedMs: Long) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(RECORDING_NOTIFICATION_ID, buildRecordingNotification(text, isPaused, elapsedMs))
    }

    private fun stopSelfCleanly() {
        projectionCallback?.let { cb ->
            runCatching { mediaProjection?.unregisterCallback(cb) }
        }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        projectionCallback = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        countdownJob?.cancel()
        timerJob?.cancel()
        if (isRecording.get()) {
            runCatching { videoEncoder?.signalEndOfInputStream() }
            cleanupRecorderResources()
            CaptureStateHolder.updateRecordingState(RecordingState.Idle)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun formatTimer(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
