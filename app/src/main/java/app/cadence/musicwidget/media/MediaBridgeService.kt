package app.cadence.musicwidget.media

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.model.MediaTrackState
import app.cadence.musicwidget.widget.CadenceWidgetUpdater

/**
 * Battery-optimized MediaSession bridge backed by [NotificationListenerService].
 *
 * Battery guarantees:
 * 1. Zero polling when paused, stopped, or when the device screen is off.
 * 2. Pure event-driven updates via [MediaSessionManager.OnActiveSessionsChangedListener]
 *    and [MediaController.Callback].
 * 3. Lightweight progress-only partial widget updates ([CadenceWidgetUpdater.updateProgressOnly])
 *    while playing + screen is interactive + at least one widget is placed.
 */
class MediaBridgeService : NotificationListenerService() {

    private lateinit var mediaRepo: MediaStateRepository
    private lateinit var settingsRepo: SettingsRepository
    private var sessionManager: MediaSessionManager? = null
    private lateinit var listenerComponent: ComponentName

    private val mainHandler = Handler(Looper.getMainLooper())
    private val registeredCallbacks = LinkedHashMap<MediaController, MediaController.Callback>()
    private var isScreenInteractive: Boolean = true
    private var tickerScheduled: Boolean = false
    private var screenReceiverRegistered: Boolean = false

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            syncControllers(controllers.orEmpty())
        }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopProgressTicker()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    // Refresh widgets immediately on wake so progress bar is spot-on
                    CadenceWidgetUpdater.updateAllWidgets(applicationContext)
                    evaluateProgressTicker()
                }
            }
        }
    }

    private val progressTickRunnable = object : Runnable {
        override fun run() {
            tickerScheduled = false
            if (!isScreenInteractive || !mediaRepo.isAnySessionPlaying()) {
                return
            }
            if (!CadenceWidgetUpdater.hasActiveWidgets(applicationContext)) {
                return
            }
            // Partial IPC update: only updates ProgressBar & elapsed timestamp — zero bitmap transfer!
            CadenceWidgetUpdater.updateProgressOnly(applicationContext)
            scheduleNextTick()
        }
    }

    override fun onCreate() {
        super.onCreate()
        mediaRepo = MediaStateRepository.getInstance(applicationContext)
        settingsRepo = SettingsRepository.getInstance(applicationContext)
        listenerComponent = ComponentName(this, MediaBridgeService::class.java)
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = pm?.isInteractive ?: true

        registerScreenReceiver()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        mediaRepo.setServiceConnected(true)
        attachMediaSessionListener()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        mediaRepo.setServiceConnected(false)
        detachAllControllers()
        stopProgressTicker()
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
    }

    override fun onDestroy() {
        stopProgressTicker()
        detachAllControllers()
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            screenReceiverRegistered = false
        }
        mediaRepo.setServiceConnected(false)
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenStateReceiver, filter)
        screenReceiverRegistered = true
    }

    private fun attachMediaSessionListener() {
        val manager = sessionManager ?: return
        runCatching {
            manager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent, mainHandler)
            val current = manager.getActiveSessions(listenerComponent)
            syncControllers(current)
        }
    }

    private fun syncControllers(controllers: List<MediaController>) {
        detachAllControllers()

        val controllersByPkg = LinkedHashMap<String, MediaController>()
        val statesByPkg = LinkedHashMap<String, MediaTrackState>()

        for (controller in controllers) {
            val pkg = controller.packageName ?: continue
            if (pkg == packageName) continue

            // If an app publishes multiple sessions, prefer the one that is playing
            val existing = controllersByPkg[pkg]
            if (existing != null) {
                val existingPlaying = existing.playbackState?.state == PlaybackState.STATE_PLAYING
                val candidatePlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
                if (existingPlaying && !candidatePlaying) continue
            }

            controllersByPkg[pkg] = controller
            val isAllowedInitially = settingsRepo.settings.value.isPackageAllowed(pkg)
            statesByPkg[pkg] = buildTrackState(controller, storeArt = isAllowedInitially)

            val callback = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    val allowed = settingsRepo.settings.value.isPackageAllowed(pkg)
                    val state = buildTrackState(controller, storeArt = allowed)
                    mediaRepo.updateSingleSession(pkg, controller, state)
                    if (allowed) {
                        CadenceWidgetUpdater.updateAllWidgets(applicationContext)
                        evaluateProgressTicker()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: PlaybackState?) {
                    val allowed = settingsRepo.settings.value.isPackageAllowed(pkg)
                    val state = buildTrackState(controller, storeArt = false)
                    mediaRepo.updateSingleSession(pkg, controller, state)
                    if (allowed) {
                        CadenceWidgetUpdater.updateAllWidgets(applicationContext)
                        evaluateProgressTicker()
                    }
                }

                override fun onSessionDestroyed() {
                    val allowed = settingsRepo.settings.value.isPackageAllowed(pkg)
                    mediaRepo.removeSession(pkg)
                    if (allowed) {
                        CadenceWidgetUpdater.updateAllWidgets(applicationContext)
                        evaluateProgressTicker()
                    }
                }
            }
            controller.registerCallback(callback, mainHandler)
            registeredCallbacks[controller] = callback
        }

        mediaRepo.updateLiveControllers(controllersByPkg, statesByPkg)
        CadenceWidgetUpdater.updateAllWidgets(applicationContext)
        evaluateProgressTicker()
    }

    private fun detachAllControllers() {
        for ((controller, callback) in registeredCallbacks) {
            runCatching { controller.unregisterCallback(callback) }
        }
        registeredCallbacks.clear()
    }

    private fun buildTrackState(controller: MediaController, storeArt: Boolean): MediaTrackState {
        val pkg = controller.packageName
        val meta = controller.metadata
        val pb = controller.playbackState

        val title = meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()

        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty()

        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L

        val pbState = pb?.state ?: PlaybackState.STATE_NONE
        val isPlaying = pbState == PlaybackState.STATE_PLAYING
        val isBuffering = pbState == PlaybackState.STATE_BUFFERING || pbState == PlaybackState.STATE_CONNECTING
        val position = pb?.position?.coerceAtLeast(0L) ?: 0L
        val speed = pb?.playbackSpeed ?: if (isPlaying) 1f else 0f
        val updateTime = pb?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()

        val artVersion = if (storeArt) {
            val bmp = extractArtworkBitmap(meta)
            if (bmp != null) {
                mediaRepo.storeAlbumArt(pkg, bmp)
            } else {
                mediaRepo.activeSessions.value[pkg]?.artVersion ?: 0
            }
        } else {
            mediaRepo.activeSessions.value[pkg]?.artVersion ?: 0
        }

        val label = InstalledPlayersScanner.resolveAppLabel(applicationContext, pkg)

        return MediaTrackState(
            packageName = pkg,
            appLabel = label,
            title = title,
            artist = artist,
            album = album,
            durationMs = duration,
            positionMs = position,
            playbackSpeed = speed,
            positionUpdateElapsedMs = updateTime,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            isActiveSession = true,
            artVersion = artVersion,
            lastUpdatedWallMs = System.currentTimeMillis()
        )
    }

    private fun extractArtworkBitmap(meta: MediaMetadata?): Bitmap? {
        if (meta == null) return null
        return meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
    }

    private fun evaluateProgressTicker() {
        val shouldTick = isScreenInteractive &&
            mediaRepo.isAnySessionPlaying() &&
            CadenceWidgetUpdater.hasActiveWidgets(applicationContext)

        if (shouldTick) {
            if (!tickerScheduled) {
                scheduleNextTick()
            }
        } else {
            stopProgressTicker()
        }
    }

    private fun scheduleNextTick() {
        val interval = settingsRepo.settings.value.batteryMode.progressIntervalMs
        mainHandler.removeCallbacks(progressTickRunnable)
        tickerScheduled = true
        mainHandler.postDelayed(progressTickRunnable, interval)
    }

    private fun stopProgressTicker() {
        tickerScheduled = false
        mainHandler.removeCallbacks(progressTickRunnable)
    }
}
