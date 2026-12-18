package app.cadence.musicwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.media.InstalledPlayersScanner
import app.cadence.musicwidget.media.MediaStateRepository
import app.cadence.musicwidget.model.AppFilterMode
import app.cadence.musicwidget.model.ExtraButtonAction
import app.cadence.musicwidget.model.SourceSelectionMode
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.theme.ThemeEngine
import app.cadence.musicwidget.ui.AppFilterSheetContent
import app.cadence.musicwidget.ui.SourcePickerContent
import app.cadence.musicwidget.ui.components.DeckCallbacks
import app.cadence.musicwidget.ui.components.DeckPlaybackUiState
import app.cadence.musicwidget.ui.screens.AppsSettingsScreen
import app.cadence.musicwidget.ui.screens.CustomizeStudioScreen
import app.cadence.musicwidget.ui.screens.NowPlayingScreen
import app.cadence.musicwidget.ui.theme.CadenceAppTheme
import app.cadence.musicwidget.widget.CadenceWidgetUpdater
import app.cadence.musicwidget.widget.WidgetScaler
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var configuringWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (intent?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE) {
            configuringWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            // Default to CANCELED until user confirms or finishes
            setResult(
                Activity.RESULT_CANCELED,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, configuringWidgetId)
            )
        }

        val settingsRepo = SettingsRepository.getInstance(this)
        val mediaRepo = MediaStateRepository.getInstance(this)

        setContent {
            CadenceRootApp(
                settingsRepo = settingsRepo,
                mediaRepo = mediaRepo,
                initialConfigureWidgetId = configuringWidgetId,
                onKeepScreenAwakeChanged = { awake ->
                    if (awake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                },
                onCompleteWidgetConfigure = { widgetId ->
                    CadenceWidgetUpdater.updateWidget(
                        this,
                        AppWidgetManager.getInstance(this),
                        widgetId
                    )
                    val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    setResult(Activity.RESULT_OK, resultIntent)
                    finish()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CadenceRootApp(
    settingsRepo: SettingsRepository,
    mediaRepo: MediaStateRepository,
    initialConfigureWidgetId: Int,
    onKeepScreenAwakeChanged: (Boolean) -> Unit,
    onCompleteWidgetConfigure: (Int) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by settingsRepo.settings.collectAsState()
    val activeSessions by mediaRepo.activeSessions.collectAsState()
    val cachedTracks by mediaRepo.cachedTracks.collectAsState()
    val isBridgeConnected by mediaRepo.serviceConnected.collectAsState()
    val fullRenderCount by mediaRepo.fullRenderCount.collectAsState()
    val partialTickCount by mediaRepo.partialTickCount.collectAsState()

    val isConfiguringWidget = initialConfigureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    var selectedTab by remember { mutableIntStateOf(if (isConfiguringWidget) 1 else 0) }
    var selectedTargetWidgetId by remember {
        mutableIntStateOf(
            if (isConfiguringWidget) initialConfigureWidgetId else SettingsRepository.GLOBAL_WIDGET_ID
        )
    }
    var isImmersive by remember { mutableStateOf(false) }
    var showSourcePickerSheet by remember { mutableStateOf(false) }
    var showAppFilterSheet by remember { mutableStateOf(false) }
    var sourcePickerTargetWidgetId by remember { mutableIntStateOf(SettingsRepository.GLOBAL_WIDGET_ID) }
    var hasNotificationAccess by remember {
        mutableStateOf(MediaStateRepository.isNotificationListenerEnabled(context))
    }
    var placedWidgetBounds by remember {
        mutableStateOf(
            CadenceWidgetUpdater.getWidgetIds(context).map { WidgetScaler.readWidgetBounds(context, it) }
        )
    }

    // Refresh permission & placed widget sizes whenever activity resumes
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess = MediaStateRepository.isNotificationListenerEnabled(context)
                placedWidgetBounds = CadenceWidgetUpdater.getWidgetIds(context)
                    .map { WidgetScaler.readWidgetBounds(context, it) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep screen awake only when user enabled it AND is on the full-screen Deck tab
    LaunchedEffect(settings.keepScreenAwakeFullscreen, selectedTab) {
        onKeepScreenAwakeChanged(settings.keepScreenAwakeFullscreen && selectedTab == 0)
    }

    // Config for full-screen Deck (always globalConfig) vs Studio target config
    val fullScreenConfig = settings.globalConfig
    val studioConfig = if (selectedTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
        settings.globalConfig
    } else {
        settings.widgetConfigs[selectedTargetWidgetId] ?: settings.globalConfig
    }

    // Resolve live playback for full-screen Deck & Studio (recomputes instantly when app filter changes)
    val activeTarget = remember(
        fullScreenConfig,
        activeSessions,
        cachedTracks,
        settings.appFilterMode,
        settings.excludedPackages,
        settings.includedPackages
    ) {
        mediaRepo.resolveForConfig(fullScreenConfig)
    }
    val studioTarget = remember(
        studioConfig,
        activeSessions,
        cachedTracks,
        settings.appFilterMode,
        settings.excludedPackages,
        settings.includedPackages
    ) {
        mediaRepo.resolveForConfig(studioConfig)
    }

    // Smooth UI progress ticker ONLY while playing (stops completely when paused!)
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val isAnyPlaying = activeTarget.track?.isPlaying == true || studioTarget.track?.isPlaying == true
    LaunchedEffect(isAnyPlaying) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        while (isAnyPlaying) {
            delay(500L)
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    val sampleArtBitmap = remember { createSampleArtworkBitmap() }

    val fullScreenArt = remember(activeTarget.effectivePackageName, activeTarget.track?.artVersion) {
        mediaRepo.getAlbumArt(activeTarget.effectivePackageName)
    }
    val studioRealArt = remember(studioTarget.effectivePackageName, studioTarget.track?.artVersion) {
        mediaRepo.getAlbumArt(studioTarget.effectivePackageName)
    }

    val showDemoInStudio = studioTarget.track == null && settings.useSamplePreviewWhenIdle
    val studioDisplayArt = studioRealArt ?: if (showDemoInStudio) sampleArtBitmap else null

    val appThemeConfig = if (selectedTab == 1) studioConfig else fullScreenConfig
    val appThemeArt = if (selectedTab == 1) studioDisplayArt else fullScreenArt
    val resolvedColors = remember(appThemeConfig, appThemeArt) {
        ThemeEngine.resolveColors(context, appThemeConfig, appThemeArt)
    }

    val fullScreenPlayback = DeckPlaybackUiState(
        title = activeTarget.track?.title?.takeIf { it.isNotBlank() } ?: if (activeTarget.isPinnedTargetOffline) {
            "${activeTarget.effectiveAppLabel ?: "Player"} Idle"
        } else {
            "Nothing Playing"
        },
        artist = activeTarget.track?.artist?.takeIf { it.isNotBlank() } ?: if (activeTarget.isPinnedTargetOffline) {
            "Tap Play or cover to launch ${activeTarget.effectiveAppLabel ?: "app"}"
        } else {
            "Start playback in Nori, Spotify, or any music app"
        },
        album = activeTarget.track?.album.orEmpty(),
        durationMs = activeTarget.track?.durationMs ?: 0L,
        positionMs = activeTarget.track?.currentPositionMs(nowElapsedMs) ?: 0L,
        isPlaying = activeTarget.track?.isPlaying == true,
        albumArt = fullScreenArt,
        sourcePackageName = activeTarget.effectivePackageName,
        sourceAppLabel = activeTarget.effectiveAppLabel,
        isAutoMode = activeTarget.isAutoMode
    )

    val studioPlayback = if (showDemoInStudio) {
        DeckPlaybackUiState(
            title = "Midnight Vinyl Session",
            artist = "Analog Dreams",
            album = "Late Night Pressings",
            durationMs = 242_000L,
            positionMs = 98_000L,
            isPlaying = true,
            albumArt = studioDisplayArt,
            sourcePackageName = studioTarget.effectivePackageName,
            sourceAppLabel = studioTarget.effectiveAppLabel ?: "Auto",
            isAutoMode = studioTarget.isAutoMode
        )
    } else {
        DeckPlaybackUiState(
            title = studioTarget.track?.title?.takeIf { it.isNotBlank() } ?: "Nothing Playing",
            artist = studioTarget.track?.artist?.takeIf { it.isNotBlank() } ?: "Start music in any app",
            album = studioTarget.track?.album.orEmpty(),
            durationMs = studioTarget.track?.durationMs ?: 0L,
            positionMs = studioTarget.track?.currentPositionMs(nowElapsedMs) ?: 0L,
            isPlaying = studioTarget.track?.isPlaying == true,
            albumArt = studioRealArt,
            sourcePackageName = studioTarget.effectivePackageName,
            sourceAppLabel = studioTarget.effectiveAppLabel,
            isAutoMode = studioTarget.isAutoMode
        )
    }

    fun handleExtraAction(targetConfig: WidgetConfig, targetWidgetId: Int) {
        when (targetConfig.extraButtonAction) {
            ExtraButtonAction.SEEK_BACK_10 -> mediaRepo.seekBy(targetConfig, -10_000L)
            ExtraButtonAction.SEEK_FORWARD_10 -> mediaRepo.seekBy(targetConfig, 10_000L)
            ExtraButtonAction.OPEN_SOURCE_APP -> mediaRepo.launchApp(mediaRepo.resolveForConfig(targetConfig).effectivePackageName)
            ExtraButtonAction.CYCLE_STYLE -> {
                settingsRepo.cycleWidgetStyle(targetWidgetId)
                CadenceWidgetUpdater.updateAllWidgets(context)
            }
            ExtraButtonAction.OPEN_CADENCE, ExtraButtonAction.NONE -> Unit
        }
    }

    val fullScreenCallbacks = DeckCallbacks(
        onPlayPause = { mediaRepo.togglePlayPause(fullScreenConfig) },
        onNext = { mediaRepo.skipNext(fullScreenConfig) },
        onPrevious = { mediaRepo.skipPrevious(fullScreenConfig) },
        onSeekTo = { pos -> mediaRepo.seekTo(fullScreenConfig, pos) },
        onSourceClick = {
            sourcePickerTargetWidgetId = SettingsRepository.GLOBAL_WIDGET_ID
            showSourcePickerSheet = true
        },
        onArtClick = {
            mediaRepo.launchApp(activeTarget.effectivePackageName)
        },
        onExtraAction = { handleExtraAction(fullScreenConfig, SettingsRepository.GLOBAL_WIDGET_ID) }
    )

    val studioCallbacks = DeckCallbacks(
        onPlayPause = { mediaRepo.togglePlayPause(studioConfig) },
        onNext = { mediaRepo.skipNext(studioConfig) },
        onPrevious = { mediaRepo.skipPrevious(studioConfig) },
        onSeekTo = { pos -> mediaRepo.seekTo(studioConfig, pos) },
        onSourceClick = {
            sourcePickerTargetWidgetId = selectedTargetWidgetId
            showSourcePickerSheet = true
        },
        onArtClick = {
            mediaRepo.launchApp(studioTarget.effectivePackageName)
        },
        onExtraAction = { handleExtraAction(studioConfig, selectedTargetWidgetId) }
    )

    CadenceAppTheme(colors = resolvedColors) {
        Scaffold(
            bottomBar = {
                if (!isImmersive && !isConfiguringWidget) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                            label = { Text("Deck") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                            label = { Text("Customize") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                            label = { Text("Sources") }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> NowPlayingScreen(
                        config = fullScreenConfig,
                        colors = resolvedColors,
                        playback = fullScreenPlayback,
                        callbacks = fullScreenCallbacks,
                        hasNotificationAccess = hasNotificationAccess,
                        isImmersive = isImmersive,
                        onToggleImmersive = { isImmersive = !isImmersive },
                        onSelectStyle = { style ->
                            settingsRepo.updateGlobalConfig { it.copy(style = style) }
                            CadenceWidgetUpdater.updateAllWidgets(context)
                        }
                    )

                    1 -> CustomizeStudioScreen(
                        selectedTargetWidgetId = selectedTargetWidgetId,
                        placedWidgetBounds = placedWidgetBounds,
                        hasOverrideForSelected = settingsRepo.hasWidgetOverride(selectedTargetWidgetId),
                        config = studioConfig,
                        colors = resolvedColors,
                        previewPlayback = studioPlayback,
                        previewCallbacks = studioCallbacks,
                        useSamplePreviewWhenIdle = settings.useSamplePreviewWhenIdle,
                        isConfiguringWidgetFromLauncher = isConfiguringWidget,
                        onSelectTargetWidget = { wid -> selectedTargetWidgetId = wid },
                        onUpdateConfig = { transform ->
                            if (selectedTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
                                settingsRepo.updateGlobalConfig(transform)
                            } else {
                                settingsRepo.updateWidgetConfig(selectedTargetWidgetId, transform)
                            }
                            CadenceWidgetUpdater.updateAllWidgets(context)
                        },
                        onResetOverrideToGlobal = {
                            settingsRepo.clearWidgetOverride(selectedTargetWidgetId)
                            CadenceWidgetUpdater.updateAllWidgets(context)
                        },
                        onToggleSamplePreview = { enabled ->
                            settingsRepo.setUseSamplePreviewWhenIdle(enabled)
                        },
                        onExportJson = { settingsRepo.exportConfigJson(selectedTargetWidgetId) },
                        onImportJson = { raw ->
                            settingsRepo.importConfigJson(raw, selectedTargetWidgetId).also { res ->
                                if (res.isSuccess) {
                                    CadenceWidgetUpdater.updateAllWidgets(context)
                                }
                            }
                        },
                        onFinishWidgetConfigure = if (isConfiguringWidget) {
                            { onCompleteWidgetConfigure(initialConfigureWidgetId) }
                        } else null
                    )

                    2 -> AppsSettingsScreen(
                        hasNotificationAccess = hasNotificationAccess,
                        isBridgeConnected = isBridgeConnected,
                        activeSessions = activeSessions,
                        cachedTracks = cachedTracks,
                        fullRenderCount = fullRenderCount,
                        partialTickCount = partialTickCount,
                        batteryMode = settings.batteryMode,
                        keepScreenAwakeFullscreen = settings.keepScreenAwakeFullscreen,
                        currentSourceMode = fullScreenConfig.sourceMode,
                        currentPinnedLabel = fullScreenConfig.pinnedPackageName?.let {
                            InstalledPlayersScanner.resolveAppLabel(context, it)
                        },
                        favoriteCount = settings.favoritePlayerPackages.size,
                        appFilterMode = settings.appFilterMode,
                        excludedPackages = settings.excludedPackages,
                        includedPackages = settings.includedPackages,
                        onSelectBatteryMode = { mode -> settingsRepo.setBatteryMode(mode) },
                        onToggleKeepScreenAwake = { awake -> settingsRepo.setKeepScreenAwakeFullscreen(awake) },
                        onOpenSourcePicker = {
                            sourcePickerTargetWidgetId = SettingsRepository.GLOBAL_WIDGET_ID
                            showSourcePickerSheet = true
                        },
                        onSelectAppFilterMode = { mode ->
                            val seed = if (mode == AppFilterMode.INCLUDE_ONLY && settings.includedPackages.isEmpty()) {
                                InstalledPlayersScanner.scanInstalledApps(
                                    context = context,
                                    activePackages = activeSessions.keys,
                                    favoritePackages = settings.favoritePlayerPackages.toSet()
                                ).filter { it.isDetectedMusicPlayer }.map { it.packageName }
                            } else {
                                emptyList()
                            }
                            settingsRepo.setAppFilterMode(mode, seed)
                            mediaRepo.purgeDisallowedCachedTracks()
                            CadenceWidgetUpdater.updateAllWidgets(context)
                        },
                        onToggleAppAllowed = { pkg, allowed ->
                            settingsRepo.setPackageAllowed(pkg, allowed)
                            if (!allowed) {
                                mediaRepo.removeCachedTrack(pkg)
                            } else {
                                mediaRepo.refreshLiveArtIfAvailable(pkg)
                            }
                            CadenceWidgetUpdater.updateAllWidgets(context)
                        },
                        onOpenAppFilterSheet = { showAppFilterSheet = true },
                        onClearRecentHistory = {
                            mediaRepo.clearAllCachedTracks()
                            CadenceWidgetUpdater.updateAllWidgets(context)
                        }
                    )
                }
            }
        }

        if (showSourcePickerSheet) {
            val pickerConfig = if (sourcePickerTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
                settings.globalConfig
            } else {
                settingsRepo.getConfigForWidget(sourcePickerTargetWidgetId)
            }
            ModalBottomSheet(onDismissRequest = { showSourcePickerSheet = false }) {
                SourcePickerContent(
                    currentMode = pickerConfig.sourceMode,
                    currentPinnedPackage = pickerConfig.pinnedPackageName,
                    activePackages = activeSessions.keys,
                    cachedPackages = cachedTracks.keys,
                    favoritePackages = settings.favoritePlayerPackages.toSet(),
                    appFilterMode = settings.appFilterMode,
                    excludedPackages = settings.excludedPackages,
                    includedPackages = settings.includedPackages,
                    onSelectAuto = {
                        settingsRepo.setWidgetSource(sourcePickerTargetWidgetId, SourceSelectionMode.AUTO, null)
                        CadenceWidgetUpdater.updateAllWidgets(context)
                        showSourcePickerSheet = false
                    },
                    onSelectPackage = { pkg ->
                        settingsRepo.ensurePackageAllowed(pkg)
                        settingsRepo.ensureFavoritePlayer(pkg)
                        settingsRepo.setWidgetSource(sourcePickerTargetWidgetId, SourceSelectionMode.PINNED, pkg)
                        mediaRepo.refreshLiveArtIfAvailable(pkg)
                        CadenceWidgetUpdater.updateAllWidgets(context)
                        showSourcePickerSheet = false
                    },
                    onToggleFavorite = { pkg ->
                        settingsRepo.toggleFavoritePlayer(pkg)
                    },
                    onToggleAppAllowed = { pkg, allowed ->
                        settingsRepo.setPackageAllowed(pkg, allowed)
                        if (!allowed) {
                            mediaRepo.removeCachedTrack(pkg)
                        } else {
                            mediaRepo.refreshLiveArtIfAvailable(pkg)
                        }
                        CadenceWidgetUpdater.updateAllWidgets(context)
                    }
                )
            }
        }

        if (showAppFilterSheet) {
            ModalBottomSheet(onDismissRequest = { showAppFilterSheet = false }) {
                AppFilterSheetContent(
                    filterMode = settings.appFilterMode,
                    excludedPackages = settings.excludedPackages,
                    includedPackages = settings.includedPackages,
                    activePackages = activeSessions.keys,
                    cachedPackages = cachedTracks.keys,
                    favoritePackages = settings.favoritePlayerPackages.toSet(),
                    onSelectFilterMode = { mode, seed ->
                        settingsRepo.setAppFilterMode(mode, seed)
                        mediaRepo.purgeDisallowedCachedTracks()
                        CadenceWidgetUpdater.updateAllWidgets(context)
                    },
                    onToggleAppAllowed = { pkg, allowed ->
                        settingsRepo.setPackageAllowed(pkg, allowed)
                        if (!allowed) {
                            mediaRepo.removeCachedTrack(pkg)
                        } else {
                            mediaRepo.refreshLiveArtIfAvailable(pkg)
                        }
                        CadenceWidgetUpdater.updateAllWidgets(context)
                    },
                    onIncludeAllMusicApps = { musicPkgs ->
                        settingsRepo.includePackages(musicPkgs)
                        musicPkgs.forEach { mediaRepo.refreshLiveArtIfAvailable(it) }
                        CadenceWidgetUpdater.updateAllWidgets(context)
                    },
                    onClearExcluded = {
                        settingsRepo.clearExcludedPackages()
                        activeSessions.keys.forEach { mediaRepo.refreshLiveArtIfAvailable(it) }
                        CadenceWidgetUpdater.updateAllWidgets(context)
                    },
                    onClearRecentHistory = {
                        mediaRepo.clearAllCachedTracks()
                        CadenceWidgetUpdater.updateAllWidgets(context)
                    }
                )
            }
        }
    }
}

/**
 * Generates an atmospheric offline sample cover bitmap for the Customization Studio preview
 * when no music is playing yet — zero network assets required.
 */
private fun createSampleArtworkBitmap(): Bitmap {
    val size = 320
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            intArrayOf(0xFF1F2A44.toInt(), 0xFF7C3AED.toInt(), 0xFFFF6B4A.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

    val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xDDFDE68A.toInt()
    }
    canvas.drawCircle(size * 0.5f, size * 0.44f, size * 0.22f, sunPaint)

    val horizonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAA0F172A.toInt()
    }
    canvas.drawRect(0f, size * 0.56f, size.toFloat(), size.toFloat(), horizonPaint)

    val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 255, 255, 255)
        strokeWidth = 3f
    }
    for (i in 0 until 6) {
        val y = size * (0.61f + i * 0.06f)
        canvas.drawLine(size * 0.16f, y, size * 0.84f, y, stripePaint)
    }
    return bmp
}
