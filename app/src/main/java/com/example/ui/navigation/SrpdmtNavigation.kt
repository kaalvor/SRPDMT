package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.PhotoMediaItem
import com.example.data.model.VideoMediaItem
import com.example.service.ProjectionPermissionActivity
import com.example.ui.components.PermissionHelper
import com.example.ui.screens.FacecamScreen
import com.example.ui.screens.FloatingControlsScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.GamingToolsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.RecorderScreen
import com.example.ui.screens.ScreenshotScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.GalleryViewModel
import com.example.ui.viewmodel.GamingToolsViewModel
import com.example.ui.viewmodel.RecorderViewModel
import com.example.ui.viewmodel.SettingsViewModel

object SrpdmtRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_RECORDER = "recorder"
    const val ROUTE_FLOATING = "floating_controls"
    const val ROUTE_SCREENSHOT = "screenshot_tool"
    const val ROUTE_FACECAM = "facecam_studio"
    const val ROUTE_GALLERY = "gallery"
    const val ROUTE_GALLERY_PHOTOS = "gallery_photos"
    const val ROUTE_TOOLS = "gaming_tools"
    const val ROUTE_SETTINGS = "settings"
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val primaryNavItems = listOf(
    TopNavItem(SrpdmtRoutes.ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopNavItem(SrpdmtRoutes.ROUTE_RECORDER, "Record", Icons.Filled.Videocam, Icons.Outlined.Videocam, "nav_recorder"),
    TopNavItem(SrpdmtRoutes.ROUTE_GALLERY, "Gallery", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_gallery"),
    TopNavItem(SrpdmtRoutes.ROUTE_TOOLS, "Tools", Icons.Filled.Gamepad, Icons.Outlined.Gamepad, "nav_tools"),
    TopNavItem(SrpdmtRoutes.ROUTE_SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun SrpdmtAppRoot(
    recorderVm: RecorderViewModel = viewModel(),
    galleryVm: GalleryViewModel = viewModel(),
    toolsVm: GamingToolsViewModel = viewModel(),
    settingsVm: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val recorderSettings by recorderVm.recorderSettings.collectAsStateWithLifecycle()
    val screenshotSettings by recorderVm.screenshotSettings.collectAsStateWithLifecycle()
    val facecamSettings by recorderVm.facecamSettings.collectAsStateWithLifecycle()
    val floatingConfig by recorderVm.floatingConfig.collectAsStateWithLifecycle()
    val recordingState by recorderVm.recordingState.collectAsStateWithLifecycle()
    val isOverlayRunning by recorderVm.isOverlayRunning.collectAsStateWithLifecycle()
    val isFacecamRunning by recorderVm.isFacecamRunning.collectAsStateWithLifecycle()
    val lastScreenshotUri by recorderVm.lastScreenshotUri.collectAsStateWithLifecycle()

    val galleryState by galleryVm.uiState.collectAsStateWithLifecycle()
    val profiles by toolsVm.profiles.collectAsStateWithLifecycle()
    val layouts by toolsVm.layouts.collectAsStateWithLifecycle()
    val installedApps by toolsVm.installedApps.collectAsStateWithLifecycle()
    val telemetry by toolsVm.telemetry.collectAsStateWithLifecycle()

    val storageStats by settingsVm.storageStats.collectAsStateWithLifecycle()
    val themeStyle by settingsVm.themeStyle.collectAsStateWithLifecycle()
    val hapticsEnabled by settingsVm.hapticsEnabled.collectAsStateWithLifecycle()

    var hasOverlayPerm by remember { mutableStateOf(PermissionHelper.hasOverlayPermission(context)) }
    var hasMicPerm by remember { mutableStateOf(PermissionHelper.hasMicPermission(context)) }
    var hasCameraPerm by remember { mutableStateOf(PermissionHelper.hasCameraPermission(context)) }
    var hasNotifPerm by remember { mutableStateOf(PermissionHelper.hasNotificationPermission(context)) }

    var pendingProjectionMode by remember { mutableStateOf("record") }
    var activeVideoPlayerItem by remember { mutableStateOf<VideoMediaItem?>(null) }
    var activePhotoViewerItem by remember { mutableStateOf<PhotoMediaItem?>(null) }
    var galleryTabIndex by remember { mutableIntStateOf(0) }

    fun refreshPermissions() {
        hasOverlayPerm = PermissionHelper.hasOverlayPermission(context)
        hasMicPerm = PermissionHelper.hasMicPermission(context)
        hasCameraPerm = PermissionHelper.hasCameraPermission(context)
        hasNotifPerm = PermissionHelper.hasNotificationPermission(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshPermissions()
        galleryVm.refreshMedia()
        settingsVm.refreshStorageStats()
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            if (pendingProjectionMode == "screenshot") {
                recorderVm.takeScreenshotWithProjection(result.resultCode, result.data!!)
            } else {
                recorderVm.startRecordingWithProjection(result.resultCode, result.data!!)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    fun launchProjectionRecord() {
        if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        pendingProjectionMode = "record"
        projectionLauncher.launch(ProjectionPermissionActivity.buildScreenCaptureIntent(context))
    }

    fun launchProjectionScreenshot() {
        pendingProjectionMode = "screenshot"
        projectionLauncher.launch(ProjectionPermissionActivity.buildScreenCaptureIntent(context))
    }

    LaunchedEffect(Unit) {
        recorderVm.uiMessages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(Unit) {
        toolsVm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(Unit) {
        settingsVm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(galleryState.feedbackMessage) {
        galleryState.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            galleryVm.clearMessage()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SrpdmtRoutes.ROUTE_HOME
    val showPrimaryNav = currentRoute in primaryNavItems.map { it.route } &&
        activeVideoPlayerItem == null && activePhotoViewerItem == null

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showPrimaryNav && !isWideScreen) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        primaryNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonRed,
                                    selectedTextColor = NeonRed,
                                    indicatorColor = NeonRed.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (showPrimaryNav && isWideScreen) {
                    NavigationRail(
                        containerColor = ObsidianSurface
                    ) {
                        primaryNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NeonRed,
                                    selectedTextColor = NeonRed,
                                    indicatorColor = NeonRed.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = SrpdmtRoutes.ROUTE_HOME,
                            enterTransition = { fadeIn() },
                            exitTransition = { fadeOut() }
                        ) {
                            composable(SrpdmtRoutes.ROUTE_HOME) {
                                HomeScreen(
                                    recordingState = recordingState,
                                    recorderSettings = recorderSettings,
                                    floatingConfig = floatingConfig,
                                    isOverlayRunning = isOverlayRunning,
                                    isFacecamRunning = isFacecamRunning,
                                    recentVideos = galleryState.videos,
                                    videoThumbnails = galleryState.thumbnails,
                                    onStartRecording = { launchProjectionRecord() },
                                    onPauseResume = { recorderVm.pauseOrResumeRecording() },
                                    onStopRecording = { recorderVm.stopRecording() },
                                    onNavigateRecorder = { navigateTopLevel(SrpdmtRoutes.ROUTE_RECORDER) },
                                    onNavigateFloatingControls = { navController.navigate(SrpdmtRoutes.ROUTE_FLOATING) },
                                    onNavigateScreenshot = { navController.navigate(SrpdmtRoutes.ROUTE_SCREENSHOT) },
                                    onNavigateFacecam = { navController.navigate(SrpdmtRoutes.ROUTE_FACECAM) },
                                    onNavigateGallery = {
                                        galleryTabIndex = 0
                                        navigateTopLevel(SrpdmtRoutes.ROUTE_GALLERY)
                                    },
                                    onNavigateGamingTools = { navigateTopLevel(SrpdmtRoutes.ROUTE_TOOLS) },
                                    onNavigateSettings = { navigateTopLevel(SrpdmtRoutes.ROUTE_SETTINGS) },
                                    onOpenVideo = { activeVideoPlayerItem = it }
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_RECORDER) {
                                RecorderScreen(
                                    settings = recorderSettings,
                                    recordingState = recordingState,
                                    telemetry = telemetry,
                                    hasMicPermission = hasMicPerm,
                                    onRequestMicPermission = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    onStartRecording = { launchProjectionRecord() },
                                    onPauseResume = { recorderVm.pauseOrResumeRecording() },
                                    onStopRecording = { recorderVm.stopRecording() },
                                    onResolutionChange = recorderVm::setResolution,
                                    onFpsChange = recorderVm::setFps,
                                    onBitrateChange = recorderVm::setBitrate,
                                    onAudioModeChange = recorderVm::setAudioMode,
                                    onCountdownChange = recorderVm::setCountdown,
                                    onNavigateFloating = { navController.navigate(SrpdmtRoutes.ROUTE_FLOATING) },
                                    onNavigateFacecam = { navController.navigate(SrpdmtRoutes.ROUTE_FACECAM) }
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_FLOATING) {
                                FloatingControlsScreen(
                                    config = floatingConfig,
                                    isOverlayRunning = isOverlayRunning,
                                    hasOverlayPermission = hasOverlayPerm,
                                    onRequestOverlayPermission = { PermissionHelper.openOverlaySettings(context) },
                                    onToggleOverlay = recorderVm::toggleFloatingOverlay,
                                    onButtonSizeChange = recorderVm::setButtonSizeDp,
                                    onOpacityChange = recorderVm::setOverlayOpacity,
                                    onToggleButtonVisibility = recorderVm::setButtonVisible,
                                    onSaveButtonPosition = recorderVm::saveButtonPreviewPosition,
                                    onResetPositions = recorderVm::resetFloatingPositions,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_SCREENSHOT) {
                                ScreenshotScreen(
                                    settings = screenshotSettings,
                                    lastScreenshotUri = lastScreenshotUri,
                                    onCaptureScreenshot = { launchProjectionScreenshot() },
                                    onFormatChange = recorderVm::setScreenshotFormat,
                                    onQualityChange = recorderVm::setJpegQuality,
                                    onPreviewToastChange = recorderVm::setScreenshotPreviewToast,
                                    onNotificationChange = recorderVm::setScreenshotNotification,
                                    onShareScreenshot = { uri ->
                                        galleryVm.shareMedia(uri, "image/*", "Share Gameplay Screenshot")
                                    },
                                    onOpenGalleryPhotos = {
                                        galleryTabIndex = 1
                                        navigateTopLevel(SrpdmtRoutes.ROUTE_GALLERY)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_FACECAM) {
                                FacecamScreen(
                                    settings = facecamSettings,
                                    hasCameraPermission = hasCameraPerm,
                                    hasOverlayPermission = hasOverlayPerm,
                                    onRequestCameraPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                                    onRequestOverlayPermission = { PermissionHelper.openOverlaySettings(context) },
                                    onToggleFacecam = recorderVm::setFacecamEnabled,
                                    onLensChange = recorderVm::setFacecamLens,
                                    onShapeChange = recorderVm::setFacecamShape,
                                    onSizeChange = recorderVm::setFacecamSize,
                                    onBorderChange = recorderVm::setFacecamBorder,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_GALLERY) {
                                GalleryScreen(
                                    uiState = galleryState,
                                    initialTab = galleryTabIndex,
                                    onRefresh = galleryVm::refreshMedia,
                                    onEnsureThumbnail = galleryVm::ensureThumbnail,
                                    onRenameVideo = galleryVm::renameVideo,
                                    onDeleteVideo = galleryVm::deleteVideo,
                                    onRenamePhoto = galleryVm::renamePhoto,
                                    onDeletePhoto = galleryVm::deletePhoto,
                                    onShareVideo = { galleryVm.shareMedia(it.uri, "video/mp4", "Share Gameplay Video") },
                                    onSharePhoto = { galleryVm.shareMedia(it.uri, it.mimeType, "Share Screenshot") },
                                    onOpenVideoPlayer = { activeVideoPlayerItem = it },
                                    onOpenPhotoViewer = { activePhotoViewerItem = it }
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_TOOLS) {
                                GamingToolsScreen(
                                    profiles = profiles,
                                    layouts = layouts,
                                    installedApps = installedApps,
                                    telemetry = telemetry,
                                    isGameInstalled = toolsVm::isGameInstalled,
                                    onApplyAndLaunch = toolsVm::applyPresetAndLaunch,
                                    onSaveProfile = toolsVm::addOrUpdateProfile,
                                    onDeleteProfile = toolsVm::deleteProfile,
                                    onSaveCurrentLayout = toolsVm::saveCurrentOverlayAsLayout,
                                    onActivateLayout = toolsVm::activateLayout,
                                    onDeleteLayout = toolsVm::deleteLayout,
                                    onRefreshTelemetry = toolsVm::refreshTelemetry,
                                    onApplyRecommendedPreset = toolsVm::applyRecommendedPreset
                                )
                            }

                            composable(SrpdmtRoutes.ROUTE_SETTINGS) {
                                SettingsScreen(
                                    recorderSettings = recorderSettings,
                                    screenshotSettings = screenshotSettings,
                                    facecamSettings = facecamSettings,
                                    floatingConfig = floatingConfig,
                                    storageStats = storageStats,
                                    themeStyle = themeStyle,
                                    hapticsEnabled = hapticsEnabled,
                                    hasOverlayPermission = hasOverlayPerm,
                                    hasMicPermission = hasMicPerm,
                                    hasCameraPermission = hasCameraPerm,
                                    hasNotificationPermission = hasNotifPerm,
                                    onNavigateRecorder = { navigateTopLevel(SrpdmtRoutes.ROUTE_RECORDER) },
                                    onNavigateScreenshot = { navController.navigate(SrpdmtRoutes.ROUTE_SCREENSHOT) },
                                    onNavigateFacecam = { navController.navigate(SrpdmtRoutes.ROUTE_FACECAM) },
                                    onNavigateFloatingControls = { navController.navigate(SrpdmtRoutes.ROUTE_FLOATING) },
                                    onGrantOverlay = { PermissionHelper.openOverlaySettings(context) },
                                    onGrantMic = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    onGrantCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                                    onGrantNotification = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onClearCache = settingsVm::clearTempCache,
                                    onThemeChange = settingsVm::setThemeStyle,
                                    onHapticsChange = settingsVm::setHapticsEnabled
                                )
                            }
                        }

                        // Full-screen Video Player & Photo Preview Overlays
                        activeVideoPlayerItem?.let { video ->
                            VideoPlayerScreen(
                                video = video,
                                onShare = { galleryVm.shareMedia(video.uri, "video/mp4", "Share Gameplay Video") },
                                onBack = { activeVideoPlayerItem = null }
                            )
                        }
                        activePhotoViewerItem?.let { photo ->
                            PhotoViewerScreen(
                                photo = photo,
                                onShare = { galleryVm.shareMedia(photo.uri, photo.mimeType, "Share Screenshot") },
                                onBack = { activePhotoViewerItem = null }
                            )
                        }
                    }
                }
            }
        }
    }
}
