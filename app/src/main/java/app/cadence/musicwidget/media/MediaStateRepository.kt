package app.cadence.musicwidget.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.util.LruCache
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.model.CachedTrackRecord
import app.cadence.musicwidget.model.MediaTrackState
import app.cadence.musicwidget.model.ResolvedPlaybackTarget
import app.cadence.musicwidget.model.WidgetConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class MediaStateRepository private constructor(private val appContext: Context) {

    private val settingsRepo = SettingsRepository.getInstance(appContext)
    private val artDir = File(appContext.cacheDir, "album_art").apply { mkdirs() }
    private val artMemoryCache = LruCache<String, Bitmap>(12)
    private val artVersionCounter = AtomicInteger(1)

    // Live controllers managed by MediaBridgeService
    private val liveControllers = ConcurrentHashMap<String, MediaController>()

    private val _activeSessions = MutableStateFlow<Map<String, MediaTrackState>>(emptyMap())
    val activeSessions: StateFlow<Map<String, MediaTrackState>> = _activeSessions.asStateFlow()

    private val _cachedTracks = MutableStateFlow<Map<String, MediaTrackState>>(loadInitialCachedTracks())
    val cachedTracks: StateFlow<Map<String, MediaTrackState>> = _cachedTracks.asStateFlow()

    private val _serviceConnected = MutableStateFlow(false)
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()

    private val _lastWidgetUpdateMs = MutableStateFlow(0L)
    val lastWidgetUpdateMs: StateFlow<Long> = _lastWidgetUpdateMs.asStateFlow()

    private val _partialTickCount = MutableStateFlow(0L)
    val partialTickCount: StateFlow<Long> = _partialTickCount.asStateFlow()

    private val _fullRenderCount = MutableStateFlow(0L)
    val fullRenderCount: StateFlow<Long> = _fullRenderCount.asStateFlow()

    private fun loadInitialCachedTracks(): Map<String, MediaTrackState> {
        val cached = settingsRepo.loadCachedTracks()
        if (cached.isNotEmpty()) {
            settingsRepo.recordRecentMediaPackages(
                cached.values.sortedByDescending { it.lastUpdatedWallMs }.map { it.packageName }
            )
        }
        return cached.mapValues { (_, rec) ->
            MediaTrackState(
                packageName = rec.packageName,
                appLabel = rec.appLabel,
                title = rec.title,
                artist = rec.artist,
                album = rec.album,
                durationMs = rec.durationMs,
                positionMs = rec.positionMs,
                playbackSpeed = 0f,
                positionUpdateElapsedMs = 0L,
                isPlaying = false,
                isBuffering = false,
                isActiveSession = false,
                artVersion = 0,
                lastUpdatedWallMs = rec.lastUpdatedWallMs
            )
        }
    }

    fun setServiceConnected(connected: Boolean) {
        _serviceConnected.value = connected
    }

    fun recordFullRender() {
        _lastWidgetUpdateMs.value = System.currentTimeMillis()
        _fullRenderCount.value = _fullRenderCount.value + 1
    }

    fun recordPartialTick() {
        _lastWidgetUpdateMs.value = System.currentTimeMillis()
        _partialTickCount.value = _partialTickCount.value + 1
    }

    fun updateLiveControllers(
        controllersByPkg: Map<String, MediaController>,
        statesByPkg: Map<String, MediaTrackState>
    ) {
        liveControllers.clear()
        liveControllers.putAll(controllersByPkg)
        _activeSessions.value = statesByPkg
        settingsRepo.recordRecentMediaPackages(statesByPkg.keys)
        mergeIntoCache(statesByPkg.values)
    }

    fun updateSingleSession(pkg: String, controller: MediaController, state: MediaTrackState) {
        liveControllers[pkg] = controller
        val updated = _activeSessions.value.toMutableMap()
        updated[pkg] = state
        _activeSessions.value = updated
        settingsRepo.recordRecentMediaPackages(listOf(pkg))
        mergeIntoCache(listOf(state))
    }

    fun removeSession(pkg: String) {
        liveControllers.remove(pkg)
        val updated = _activeSessions.value.toMutableMap()
        if (updated.remove(pkg) != null) {
            _activeSessions.value = updated
        }
    }

    private fun mergeIntoCache(states: Collection<MediaTrackState>) {
        val currentSettings = settingsRepo.settings.value
        val current = _cachedTracks.value.toMutableMap()
        var changed = false
        for (state in states) {
            if (state.title.isBlank()) continue
            if (!currentSettings.isPackageAllowed(state.packageName)) continue
            current[state.packageName] = state.copy(isActiveSession = false)
            changed = true
        }
        if (changed) {
            persistCachedTracksMap(current)
        }
    }

    fun removeCachedTrack(packageName: String) {
        if (packageName.isBlank()) return
        val current = _cachedTracks.value.toMutableMap()
        val removed = current.remove(packageName) != null
        artMemoryCache.remove(packageName)
        runCatching { artFileFor(packageName).delete() }
        if (removed) {
            persistCachedTracksMap(current)
        }
    }

    fun purgeDisallowedCachedTracks() {
        val currentSettings = settingsRepo.settings.value
        val current = _cachedTracks.value.toMutableMap()
        val toRemove = current.keys.filter { !currentSettings.isPackageAllowed(it) }
        if (toRemove.isEmpty()) return
        for (pkg in toRemove) {
            current.remove(pkg)
            artMemoryCache.remove(pkg)
            runCatching { artFileFor(pkg).delete() }
        }
        persistCachedTracksMap(current)
    }

    fun clearAllCachedTracks() {
        val keys = _cachedTracks.value.keys.toList()
        for (pkg in keys) {
            if (!_activeSessions.value.containsKey(pkg)) {
                artMemoryCache.remove(pkg)
                runCatching { artFileFor(pkg).delete() }
            }
        }
        persistCachedTracksMap(emptyMap())
    }

    fun refreshLiveArtIfAvailable(packageName: String) {
        val controller = liveControllers[packageName] ?: return
        val meta = controller.metadata ?: return
        val bmp = meta.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val newArtVersion = if (bmp != null) storeAlbumArt(packageName, bmp) else 0
        val existing = _activeSessions.value[packageName]
        if (existing != null) {
            val updatedState = if (newArtVersion > 0) existing.copy(artVersion = newArtVersion) else existing
            val map = _activeSessions.value.toMutableMap()
            map[packageName] = updatedState
            _activeSessions.value = map
            mergeIntoCache(listOf(updatedState))
        }
    }

    private fun persistCachedTracksMap(map: Map<String, MediaTrackState>) {
        _cachedTracks.value = map
        val records = map.mapValues { (_, s) ->
            CachedTrackRecord(
                packageName = s.packageName,
                appLabel = s.appLabel,
                title = s.title,
                artist = s.artist,
                album = s.album,
                durationMs = s.durationMs,
                positionMs = s.currentPositionMs(SystemClock.elapsedRealtime()),
                lastUpdatedWallMs = s.lastUpdatedWallMs
            )
        }
        settingsRepo.saveCachedTracks(records)
    }

    fun storeAlbumArt(packageName: String, rawBitmap: Bitmap?): Int {
        if (rawBitmap == null || rawBitmap.isRecycled) return 0
        val scaled = scaleDownBitmap(rawBitmap, maxDimension = 512)
        artMemoryCache.put(packageName, scaled)
        // Persist compactly to app cache for offline/idle recall
        runCatching {
            val outFile = artFileFor(packageName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
        }
        return artVersionCounter.incrementAndGet()
    }

    fun getAlbumArt(packageName: String?): Bitmap? {
        if (packageName.isNullOrBlank()) return null
        artMemoryCache.get(packageName)?.let { if (!it.isRecycled) return it }
        val file = artFileFor(packageName)
        if (!file.exists()) return null
        val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        if (decoded != null && !decoded.isRecycled) {
            artMemoryCache.put(packageName, decoded)
        }
        return decoded
    }

    private fun artFileFor(packageName: String): File {
        val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(artDir, "$safeName.jpg")
    }

    private fun scaleDownBitmap(src: Bitmap, maxDimension: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDimension && h <= maxDimension) {
            return src.copy(Bitmap.Config.ARGB_8888, false)
        }
        val ratio = maxDimension.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }

    fun resolveForConfig(config: WidgetConfig): ResolvedPlaybackTarget {
        val currentSettings = settingsRepo.settings.value
        return SourceResolver.resolveTarget(
            config = config,
            activeSessions = _activeSessions.value,
            cachedTracks = _cachedTracks.value,
            appLabelProvider = { pkg -> InstalledPlayersScanner.resolveAppLabel(appContext, pkg) },
            allowedPredicate = { pkg -> currentSettings.isPackageAllowed(pkg) }
        )
    }

    fun isAnySessionPlaying(): Boolean {
        val currentSettings = settingsRepo.settings.value
        return _activeSessions.value.values.any {
            it.isPlaying && currentSettings.isPackageAllowed(it.packageName)
        }
    }

    fun togglePlayPause(config: WidgetConfig) {
        val target = resolveForConfig(config)
        val pkg = target.effectivePackageName ?: return
        val controller = liveControllers[pkg]
        if (controller != null) {
            val state = controller.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            // App has no active MediaSession right now — open it so the user can resume effortlessly
            launchApp(pkg)
        }
    }

    fun skipNext(config: WidgetConfig) {
        val pkg = resolveForConfig(config).effectivePackageName ?: return
        liveControllers[pkg]?.transportControls?.skipToNext()
    }

    fun skipPrevious(config: WidgetConfig) {
        val pkg = resolveForConfig(config).effectivePackageName ?: return
        liveControllers[pkg]?.transportControls?.skipToPrevious()
    }

    fun seekTo(config: WidgetConfig, positionMs: Long) {
        val pkg = resolveForConfig(config).effectivePackageName ?: return
        liveControllers[pkg]?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekBy(config: WidgetConfig, deltaMs: Long) {
        val target = resolveForConfig(config)
        val track = target.track ?: return
        val pkg = target.effectivePackageName ?: return
        val controller = liveControllers[pkg] ?: return
        val nowPos = track.currentPositionMs(SystemClock.elapsedRealtime())
        val nextPos = (nowPos + deltaMs).coerceIn(0L, track.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE)
        controller.transportControls.seekTo(nextPos)
    }

    fun getSessionActivity(packageName: String?): android.app.PendingIntent? {
        if (packageName.isNullOrBlank()) return null
        return liveControllers[packageName]?.sessionActivity
    }

    fun launchApp(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        // Prefer the active sessionActivity PendingIntent if available
        val controller = liveControllers[packageName]
        val sessionActivity = controller?.sessionActivity
        if (sessionActivity != null) {
            runCatching {
                sessionActivity.send()
                return
            }
        }
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(launchIntent) }
    }

    companion object {
        @Volatile
        private var instance: MediaStateRepository? = null

        fun getInstance(context: Context): MediaStateRepository {
            return instance ?: synchronized(this) {
                instance ?: MediaStateRepository(context.applicationContext).also { instance = it }
            }
        }

        fun isNotificationListenerEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, MediaBridgeService::class.java).flattenToString()
            return flat.split(':').any { entry ->
                entry.equals(target, ignoreCase = true) ||
                    entry.contains(context.packageName, ignoreCase = true)
            }
        }
    }
}
