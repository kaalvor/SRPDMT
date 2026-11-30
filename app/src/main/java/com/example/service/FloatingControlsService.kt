package com.example.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.MainActivity
import com.example.R
import com.example.SrpdmtApplication
import com.example.data.model.FacecamLens
import com.example.data.model.FacecamSettings
import com.example.data.model.FacecamShape
import com.example.data.model.FloatingButtonId
import com.example.data.model.FloatingControlsConfig
import com.example.data.model.RecordingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingControlsService : Service() {

    companion object {
        const val CHANNEL_OVERLAY = "srpdmt_overlay_channel"
        private const val OVERLAY_NOTIFICATION_ID = 1003
        const val ACTION_START_OVERLAY = "com.srpdmt.gaming.ACTION_START_OVERLAY"
        const val ACTION_STOP_OVERLAY = "com.srpdmt.gaming.ACTION_STOP_OVERLAY"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingControlsService::class.java).apply {
                action = ACTION_START_OVERLAY
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingControlsService::class.java).apply {
                action = ACTION_STOP_OVERLAY
            }
            context.startService(intent)
        }
    }

    private class ServiceLifecycleOwner : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry

        fun moveToStarted() {
            registry.currentState = Lifecycle.State.CREATED
            registry.currentState = Lifecycle.State.STARTED
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun moveToDestroyed() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app by lazy { application as SrpdmtApplication }
    private lateinit var windowManager: WindowManager

    private val buttonViews = mutableMapOf<FloatingButtonId, View>()
    private val buttonParams = mutableMapOf<FloatingButtonId, WindowManager.LayoutParams>()

    private var closeBadgeView: View? = null
    private var closeBadgeParams: WindowManager.LayoutParams? = null

    private var facecamContainer: FrameLayout? = null
    private var facecamPreviewView: PreviewView? = null
    private var facecamParams: WindowManager.LayoutParams? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var facecamLifecycleOwner: ServiceLifecycleOwner? = null
    private var boundLens: FacecamLens? = null

    private var previewToastView: View? = null
    private var previewDismissJob: Job? = null

    private var currentConfig = FloatingControlsConfig()
    private var currentFacecam = FacecamSettings()
    private var currentRecordingState: RecordingState = RecordingState.Idle

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_OVERLAY) {
            closeOverlayCompletely()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            CaptureStateHolder.setOverlayRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        promoteForeground(includeCamera = false)
        CaptureStateHolder.setOverlayRunning(true)
        startObservingState()
        return START_STICKY
    }

    private fun promoteForeground(includeCamera: Boolean) {
        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val openIntent = PendingIntent.getActivity(
            this,
            300,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val closeIntent = PendingIntent.getService(
            this,
            301,
            Intent(this, FloatingControlsService::class.java).apply { action = ACTION_STOP_OVERLAY },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SRPDMT Floating Controls")
            .setContentText("Gaming overlay & facecam toolkit active")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close Overlay", closeIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            if (includeCamera && hasCamera) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            ServiceCompat.startForeground(this, OVERLAY_NOTIFICATION_ID, notification, type)
        } else {
            startForeground(OVERLAY_NOTIFICATION_ID, notification)
        }
    }

    private fun startObservingState() {
        serviceScope.launch {
            combine(
                app.container.preferencesRepository.floatingControlsConfig,
                app.container.preferencesRepository.facecamSettings,
                CaptureStateHolder.recordingState
            ) { overlayCfg, facecamCfg, recState ->
                Triple(overlayCfg, facecamCfg, recState)
            }.collectLatest { (overlayCfg, facecamCfg, recState) ->
                currentConfig = overlayCfg
                currentFacecam = facecamCfg
                currentRecordingState = recState
                syncFloatingButtons(overlayCfg, facecamCfg, recState)
                syncFacecamOverlay(facecamCfg)
            }
        }

        serviceScope.launch {
            CaptureStateHolder.events.collectLatest { event ->
                if (event is CaptureEvent.ScreenshotSaved) {
                    val shotSettings = app.container.preferencesRepository.screenshotSettings.first()
                    if (shotSettings.showPreviewToast) {
                        showFloatingScreenshotPreview(event.uri)
                    }
                }
            }
        }
    }

    private fun getScreenSizePx(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun syncFloatingButtons(
        config: FloatingControlsConfig,
        facecam: FacecamSettings,
        recState: RecordingState
    ) {
        val (screenW, screenH) = getScreenSizePx()
        val sizePx = dpToPx(config.buttonSizeDp)

        FloatingButtonId.entries.forEach { btnId ->
            val pos = config.positions[btnId] ?: return@forEach
            val shouldShow = if (config.isMinimized) {
                btnId == FloatingButtonId.MINIMIZE
            } else {
                pos.visible
            }

            if (!shouldShow) {
                removeButton(btnId)
                return@forEach
            }

            val existingView = buttonViews[btnId] as? FloatingControlButtonView
            val existingParams = buttonParams[btnId]
            val targetX = (pos.xFraction * screenW).toInt().coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
            val targetY = (pos.yFraction * screenH).toInt().coerceIn(0, (screenH - sizePx).coerceAtLeast(0))

            if (existingView == null || existingParams == null) {
                val view = FloatingControlButtonView(this, btnId).apply {
                    alpha = config.opacity
                    updateVisualState(btnId, recState, facecam.enabled, config.isMinimized)
                }
                val params = WindowManager.LayoutParams(
                    sizePx,
                    sizePx,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = targetX
                    y = targetY
                }
                attachDraggableTouch(
                    view = view,
                    params = params,
                    onClick = { handleButtonTap(btnId) },
                    onLongClick = if (btnId == FloatingButtonId.MINIMIZE) {
                        { closeOverlayCompletely() }
                    } else null,
                    onDragEnd = { finalX, finalY ->
                        val (sw, sh) = getScreenSizePx()
                        val xf = finalX.toFloat() / sw.coerceAtLeast(1)
                        val yf = finalY.toFloat() / sh.coerceAtLeast(1)
                        serviceScope.launch {
                            app.container.preferencesRepository.saveButtonPosition(btnId, xf, yf)
                        }
                    }
                )
                runCatching {
                    windowManager.addView(view, params)
                    buttonViews[btnId] = view
                    buttonParams[btnId] = params
                }
            } else {
                existingView.alpha = config.opacity
                existingView.updateVisualState(btnId, recState, facecam.enabled, config.isMinimized)
                existingParams.width = sizePx
                existingParams.height = sizePx
                existingParams.x = targetX
                existingParams.y = targetY
                runCatching { windowManager.updateViewLayout(existingView, existingParams) }
            }
        }

        syncCloseBadge(config, screenW, screenH, sizePx)
    }

    private fun syncCloseBadge(
        config: FloatingControlsConfig,
        screenW: Int,
        screenH: Int,
        mainBtnPx: Int
    ) {
        if (config.isMinimized) {
            removeCloseBadge()
            return
        }
        val minPos = config.positions[FloatingButtonId.MINIMIZE]
        val baseX = ((minPos?.xFraction ?: FloatingButtonId.MINIMIZE.defaultX) * screenW).toInt()
        val baseY = ((minPos?.yFraction ?: FloatingButtonId.MINIMIZE.defaultY) * screenH).toInt()
        val badgeSize = dpToPx(32)
        val badgeX = (baseX + mainBtnPx + dpToPx(6)).coerceIn(0, (screenW - badgeSize).coerceAtLeast(0))
        val badgeY = (baseY + (mainBtnPx - badgeSize) / 2).coerceIn(0, (screenH - badgeSize).coerceAtLeast(0))

        val existing = closeBadgeView
        val params = closeBadgeParams
        if (existing == null || params == null) {
            val closeBtn = FloatingCloseBadgeView(this).apply {
                alpha = config.opacity
                setOnClickListener { closeOverlayCompletely() }
            }
            val lp = WindowManager.LayoutParams(
                badgeSize,
                badgeSize,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = badgeX
                y = badgeY
            }
            runCatching {
                windowManager.addView(closeBtn, lp)
                closeBadgeView = closeBtn
                closeBadgeParams = lp
            }
        } else {
            existing.alpha = config.opacity
            params.x = badgeX
            params.y = badgeY
            runCatching { windowManager.updateViewLayout(existing, params) }
        }
    }

    private fun removeCloseBadge() {
        closeBadgeView?.let { runCatching { windowManager.removeView(it) } }
        closeBadgeView = null
        closeBadgeParams = null
    }

    private fun removeButton(id: FloatingButtonId) {
        buttonViews.remove(id)?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        buttonParams.remove(id)
    }

    private fun handleButtonTap(id: FloatingButtonId) {
        when (id) {
            FloatingButtonId.RECORD -> {
                if (currentRecordingState is RecordingState.Idle || currentRecordingState is RecordingState.Error) {
                    ScreenCaptureService.sendAction(this, ScreenCaptureService.ACTION_START_RECORDING)
                }
            }
            FloatingButtonId.PAUSE_RESUME -> {
                val state = currentRecordingState
                if (state is RecordingState.Recording) {
                    val action = if (state.isPaused) {
                        ScreenCaptureService.ACTION_RESUME_RECORDING
                    } else {
                        ScreenCaptureService.ACTION_PAUSE_RECORDING
                    }
                    ScreenCaptureService.sendAction(this, action)
                }
            }
            FloatingButtonId.STOP -> {
                if (currentRecordingState is RecordingState.Recording ||
                    currentRecordingState is RecordingState.Countdown
                ) {
                    ScreenCaptureService.sendAction(this, ScreenCaptureService.ACTION_STOP_RECORDING)
                }
            }
            FloatingButtonId.SCREENSHOT -> {
                ScreenCaptureService.sendAction(this, ScreenCaptureService.ACTION_TAKE_SCREENSHOT)
            }
            FloatingButtonId.FACECAM -> {
                val hasCamera = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasCamera && !currentFacecam.enabled) {
                    CaptureStateHolder.emitError("Grant Camera permission in SRPDMT to enable Facecam.")
                    val openApp = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(openApp)
                } else {
                    serviceScope.launch {
                        app.container.preferencesRepository.updateFacecamSettings {
                            it.copy(enabled = !it.enabled)
                        }
                    }
                }
            }
            FloatingButtonId.MINIMIZE -> {
                serviceScope.launch {
                    app.container.preferencesRepository.updateFloatingControlsConfig {
                        it.copy(isMinimized = !it.isMinimized)
                    }
                }
            }
        }
    }

    private fun syncFacecamOverlay(settings: FacecamSettings) {
        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (!settings.enabled || !hasCamera) {
            teardownFacecam()
            CaptureStateHolder.setFacecamRunning(false)
            return
        }

        promoteForeground(includeCamera = true)
        val (screenW, screenH) = getScreenSizePx()
        val sizePx = dpToPx(settings.sizeDp)
        val targetX = (settings.xFraction * screenW).toInt().coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        val targetY = (settings.yFraction * screenH).toInt().coerceIn(0, (screenH - sizePx).coerceAtLeast(0))

        val container = facecamContainer
        val params = facecamParams
        if (container == null || params == null) {
            val frame = FrameLayout(this)
            val previewView = PreviewView(this).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            frame.addView(
                previewView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            applyFacecamShapeAndBorder(frame, settings, sizePx)

            val lp = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = targetX
                y = targetY
            }

            attachDraggableTouch(
                view = frame,
                params = lp,
                onClick = {
                    serviceScope.launch {
                        app.container.preferencesRepository.updateFacecamSettings {
                            val nextLens = if (it.lens == FacecamLens.FRONT) FacecamLens.BACK else FacecamLens.FRONT
                            it.copy(lens = nextLens)
                        }
                    }
                },
                onLongClick = null,
                onDragEnd = { finalX, finalY ->
                    val (sw, sh) = getScreenSizePx()
                    val xf = finalX.toFloat() / sw.coerceAtLeast(1)
                    val yf = finalY.toFloat() / sh.coerceAtLeast(1)
                    serviceScope.launch {
                        app.container.preferencesRepository.updateFacecamSettings {
                            it.copy(xFraction = xf, yFraction = yf)
                        }
                    }
                }
            )

            runCatching {
                windowManager.addView(frame, lp)
                facecamContainer = frame
                facecamPreviewView = previewView
                facecamParams = lp
                bindFacecamCamera(previewView, settings.lens)
                CaptureStateHolder.setFacecamRunning(true)
            }
        } else {
            applyFacecamShapeAndBorder(container, settings, sizePx)
            params.width = sizePx
            params.height = sizePx
            params.x = targetX
            params.y = targetY
            runCatching { windowManager.updateViewLayout(container, params) }
            if (boundLens != settings.lens) {
                facecamPreviewView?.let { bindFacecamCamera(it, settings.lens) }
            }
        }
    }

    private fun applyFacecamShapeAndBorder(
        frame: FrameLayout,
        settings: FacecamSettings,
        sizePx: Int
    ) {
        val cornerPx = if (settings.shape == FacecamShape.CIRCLE) sizePx / 2f else dpToPx(16).toFloat()
        frame.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerPx)
            }
        }
        frame.clipToOutline = true
        val strokePx = if (settings.neonBorder) dpToPx(3) else 0
        frame.setPadding(strokePx, strokePx, strokePx, strokePx)
        frame.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(Color.parseColor("#0A0A0D"))
            if (settings.neonBorder) {
                setStroke(strokePx, Color.parseColor("#FF1744"))
            }
        }
    }

    private fun bindFacecamCamera(previewView: PreviewView, lens: FacecamLens) {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                cameraProvider = provider
                facecamLifecycleOwner?.moveToDestroyed()
                val owner = ServiceLifecycleOwner().apply { moveToStarted() }
                facecamLifecycleOwner = owner

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (lens == FacecamLens.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                provider.bindToLifecycle(owner, selector, preview)
                boundLens = lens
            }.onFailure {
                CaptureStateHolder.emitError("Facecam unavailable: ${it.localizedMessage ?: "Camera busy"}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun teardownFacecam() {
        runCatching { cameraProvider?.unbindAll() }
        cameraProvider = null
        boundLens = null
        facecamLifecycleOwner?.moveToDestroyed()
        facecamLifecycleOwner = null
        facecamContainer?.let { runCatching { windowManager.removeView(it) } }
        facecamContainer = null
        facecamPreviewView = null
        facecamParams = null
    }

    private fun showFloatingScreenshotPreview(uri: Uri) {
        previewDismissJob?.cancel()
        previewToastView?.let { runCatching { windowManager.removeView(it) } }
        val w = dpToPx(112)
        val h = dpToPx(168)
        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE101218"))
                cornerRadius = dpToPx(12).toFloat()
                setStroke(dpToPx(2), Color.parseColor("#FF1744"))
            }
            setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
        }
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageURI(uri)
        }
        container.addView(image)
        container.setOnClickListener {
            previewDismissJob?.cancel()
            runCatching { windowManager.removeView(container) }
            previewToastView = null
        }

        val lp = WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dpToPx(16)
            y = dpToPx(64)
        }

        runCatching {
            windowManager.addView(container, lp)
            previewToastView = container
        }

        previewDismissJob = serviceScope.launch {
            delay(2800L)
            previewToastView?.let { runCatching { windowManager.removeView(it) } }
            previewToastView = null
        }
    }

    private fun attachDraggableTouch(
        view: View,
        params: WindowManager.LayoutParams,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        onDragEnd: (Int, Int) -> Unit
    ) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var longPressTriggered = false
        var longPressJob: Job? = null

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    longPressTriggered = false
                    if (onLongClick != null) {
                        longPressJob = serviceScope.launch {
                            delay(650L)
                            if (!moved) {
                                longPressTriggered = true
                                onLongClick()
                            }
                        }
                    }
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        moved = true
                        longPressJob?.cancel()
                    }
                    if (moved) {
                        val (sw, sh) = getScreenSizePx()
                        params.x = (initialX + dx).coerceIn(0, (sw - params.width).coerceAtLeast(0))
                        params.y = (initialY + dy).coerceIn(0, (sh - params.height).coerceAtLeast(0))
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    longPressJob?.cancel()
                    if (moved) {
                        onDragEnd(params.x, params.y)
                    } else if (!longPressTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                        onClick()
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun closeOverlayCompletely() {
        serviceScope.launch {
            app.container.preferencesRepository.updateFloatingControlsConfig {
                it.copy(enabled = false, isMinimized = false)
            }
            app.container.preferencesRepository.updateFacecamSettings {
                it.copy(enabled = false)
            }
            stopSelf()
        }
    }

    override fun onDestroy() {
        previewDismissJob?.cancel()
        previewToastView?.let { runCatching { windowManager.removeView(it) } }
        FloatingButtonId.entries.forEach { removeButton(it) }
        removeCloseBadge()
        teardownFacecam()
        CaptureStateHolder.setOverlayRunning(false)
        CaptureStateHolder.setFacecamRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        serviceScope.cancel()
        super.onDestroy()
    }
}

private class FloatingControlButtonView(
    context: Context,
    private val buttonId: FloatingButtonId
) : View(context) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var recordingActive = false
    private var paused = false
    private var facecamOn = false
    private var minimized = false

    fun updateVisualState(
        id: FloatingButtonId,
        recState: RecordingState,
        isFacecamOn: Boolean,
        isMinimized: Boolean
    ) {
        recordingActive = recState is RecordingState.Recording || recState is RecordingState.Countdown
        paused = recState is RecordingState.Recording && recState.isPaused
        facecamOn = isFacecamOn
        minimized = isMinimized
        contentDescription = id.label
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f) - 4f

        val isAccentActive = when (buttonId) {
            FloatingButtonId.RECORD -> recordingActive
            FloatingButtonId.FACECAM -> facecamOn
            FloatingButtonId.PAUSE_RESUME -> paused
            else -> false
        }

        bgPaint.color = if (isAccentActive) Color.parseColor("#FF1744") else Color.parseColor("#E611131A")
        borderPaint.strokeWidth = (width * 0.055f).coerceAtLeast(2.5f)
        borderPaint.color = when {
            buttonId == FloatingButtonId.SCREENSHOT -> Color.parseColor("#00E5FF")
            buttonId == FloatingButtonId.STOP && recordingActive -> Color.parseColor("#FF4569")
            isAccentActive -> Color.WHITE
            else -> Color.parseColor("#FF1744")
        }

        canvas.drawCircle(cx, cy, radius, bgPaint)
        canvas.drawCircle(cx, cy, radius, borderPaint)

        iconPaint.color = Color.WHITE
        val unit = radius * 0.44f

        when (buttonId) {
            FloatingButtonId.RECORD -> {
                iconPaint.style = Paint.Style.FILL
                iconPaint.color = if (recordingActive) Color.WHITE else Color.parseColor("#FF1744")
                canvas.drawCircle(cx, cy, unit * 0.72f, iconPaint)
            }
            FloatingButtonId.STOP -> {
                iconPaint.style = Paint.Style.FILL
                iconPaint.color = if (recordingActive) Color.WHITE else Color.parseColor("#A7B0C0")
                canvas.drawRoundRect(
                    cx - unit * 0.65f,
                    cy - unit * 0.65f,
                    cx + unit * 0.65f,
                    cy + unit * 0.65f,
                    4f,
                    4f,
                    iconPaint
                )
            }
            FloatingButtonId.PAUSE_RESUME -> {
                iconPaint.style = Paint.Style.FILL
                if (paused) {
                    val path = android.graphics.Path().apply {
                        moveTo(cx - unit * 0.45f, cy - unit * 0.65f)
                        lineTo(cx + unit * 0.65f, cy)
                        lineTo(cx - unit * 0.45f, cy + unit * 0.65f)
                        close()
                    }
                    canvas.drawPath(path, iconPaint)
                } else {
                    val barW = unit * 0.34f
                    val gap = unit * 0.24f
                    canvas.drawRoundRect(cx - gap - barW, cy - unit * 0.65f, cx - gap, cy + unit * 0.65f, 3f, 3f, iconPaint)
                    canvas.drawRoundRect(cx + gap, cy - unit * 0.65f, cx + gap + barW, cy + unit * 0.65f, 3f, 3f, iconPaint)
                }
            }
            FloatingButtonId.SCREENSHOT -> {
                iconPaint.style = Paint.Style.STROKE
                iconPaint.strokeWidth = unit * 0.24f
                iconPaint.color = Color.parseColor("#00E5FF")
                canvas.drawRoundRect(cx - unit * 0.75f, cy - unit * 0.55f, cx + unit * 0.75f, cy + unit * 0.55f, 6f, 6f, iconPaint)
                canvas.drawCircle(cx, cy, unit * 0.30f, iconPaint)
            }
            FloatingButtonId.FACECAM -> {
                iconPaint.style = Paint.Style.STROKE
                iconPaint.strokeWidth = unit * 0.24f
                iconPaint.color = Color.WHITE
                canvas.drawCircle(cx, cy - unit * 0.25f, unit * 0.35f, iconPaint)
                canvas.drawArc(
                    cx - unit * 0.70f,
                    cy + unit * 0.10f,
                    cx + unit * 0.70f,
                    cy + unit * 1.15f,
                    180f,
                    180f,
                    false,
                    iconPaint
                )
            }
            FloatingButtonId.MINIMIZE -> {
                iconPaint.style = Paint.Style.STROKE
                iconPaint.strokeWidth = unit * 0.28f
                iconPaint.color = Color.WHITE
                if (minimized) {
                    canvas.drawLine(cx - unit * 0.6f, cy, cx + unit * 0.6f, cy, iconPaint)
                    canvas.drawLine(cx, cy - unit * 0.6f, cx, cy + unit * 0.6f, iconPaint)
                } else {
                    canvas.drawLine(cx - unit * 0.65f, cy, cx + unit * 0.65f, cy, iconPaint)
                }
            }
        }
    }
}

private class FloatingCloseBadgeView(context: Context) : View(context) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E61A0910")
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#FF4569")
    }
    private val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }

    init {
        contentDescription = "Close floating controls"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = (minOf(width, height) / 2f) - 2f
        canvas.drawCircle(cx, cy, r, bgPaint)
        canvas.drawCircle(cx, cy, r, borderPaint)
        val d = r * 0.38f
        canvas.drawLine(cx - d, cy - d, cx + d, cy + d, xPaint)
        canvas.drawLine(cx + d, cy - d, cx - d, cy + d, xPaint)
    }
}
