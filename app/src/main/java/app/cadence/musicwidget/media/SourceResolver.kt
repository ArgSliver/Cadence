package app.cadence.musicwidget.media

import app.cadence.musicwidget.model.MediaTrackState
import app.cadence.musicwidget.model.ResolvedPlaybackTarget
import app.cadence.musicwidget.model.SourceSelectionMode
import app.cadence.musicwidget.model.WidgetConfig

object SourceResolver {

    /**
     * Resolves which track/app should be displayed for a given [config] given all known
     * [activeSessions] (live MediaControllers) and [cachedTracks] (persisted last-known tracks).
     *
     * Rules:
     * - In [SourceSelectionMode.PINNED], ONLY the pinned package is ever returned (live session first,
     *   falling back to cached last-known track for that app, or an offline placeholder for that app).
     * - In [SourceSelectionMode.AUTO], prioritizes:
     *     1. Currently playing live session (most recently updated)
     *     2. Buffering live session
     *     3. Most recently updated paused/active live session
     *     4. Most recently updated cached track (so widget still shows last played track gracefully)
     */
    fun resolveTarget(
        config: WidgetConfig,
        activeSessions: Map<String, MediaTrackState>,
        cachedTracks: Map<String, MediaTrackState>,
        appLabelProvider: (String) -> String,
        allowedPredicate: (String) -> Boolean = { true }
    ): ResolvedPlaybackTarget {
        val pinnedPkg = config.pinnedPackageName
        if (
            config.sourceMode == SourceSelectionMode.PINNED &&
            !pinnedPkg.isNullOrBlank() &&
            allowedPredicate(pinnedPkg)
        ) {
            val live = activeSessions[pinnedPkg]
            if (live != null) {
                return ResolvedPlaybackTarget(
                    track = live,
                    effectivePackageName = pinnedPkg,
                    effectiveAppLabel = live.appLabel.ifBlank { appLabelProvider(pinnedPkg) },
                    isAutoMode = false,
                    isPinnedTargetOffline = false
                )
            }
            val cached = cachedTracks[pinnedPkg]
            return ResolvedPlaybackTarget(
                track = cached?.copy(isPlaying = false, isBuffering = false, isActiveSession = false),
                effectivePackageName = pinnedPkg,
                effectiveAppLabel = cached?.appLabel?.ifBlank { appLabelProvider(pinnedPkg) }
                    ?: appLabelProvider(pinnedPkg),
                isAutoMode = false,
                isPinnedTargetOffline = true
            )
        }

        // AUTO mode: pick highest priority active session among allowed apps
        val activeList = activeSessions.values.filter { allowedPredicate(it.packageName) }
        val chosenLive = activeList
            .filter { it.isPlaying }
            .maxByOrNull { it.lastUpdatedWallMs }
            ?: activeList
                .filter { it.isBuffering }
                .maxByOrNull { it.lastUpdatedWallMs }
            ?: activeList
                .filter { it.title.isNotBlank() }
                .maxByOrNull { it.lastUpdatedWallMs }
            ?: activeList.maxByOrNull { it.lastUpdatedWallMs }

        if (chosenLive != null) {
            return ResolvedPlaybackTarget(
                track = chosenLive,
                effectivePackageName = chosenLive.packageName,
                effectiveAppLabel = chosenLive.appLabel.ifBlank { appLabelProvider(chosenLive.packageName) },
                isAutoMode = true,
                isPinnedTargetOffline = false
            )
        }

        val lastCached = cachedTracks.values
            .filter { allowedPredicate(it.packageName) && it.title.isNotBlank() }
            .maxByOrNull { it.lastUpdatedWallMs }
            ?.copy(isPlaying = false, isBuffering = false, isActiveSession = false)

        return ResolvedPlaybackTarget(
            track = lastCached,
            effectivePackageName = lastCached?.packageName,
            effectiveAppLabel = lastCached?.let { it.appLabel.ifBlank { appLabelProvider(it.packageName) } },
            isAutoMode = true,
            isPinnedTargetOffline = false
        )
    }

    /**
     * Computes the ordered list of cycle candidates for 1-tap cycling on the top-right source button:
     * null (AUTO) followed by deduplicated allowed packages: active sessions -> favorite players -> cached tracks.
     */
    fun buildCycleCandidates(
        activePackages: Collection<String>,
        favoritePackages: List<String>,
        cachedPackages: Collection<String>,
        allowedPredicate: (String) -> Boolean = { true }
    ): List<String?> {
        val ordered = LinkedHashSet<String>()
        activePackages.filter { it.isNotBlank() && allowedPredicate(it) }.forEach { ordered.add(it) }
        favoritePackages.filter { it.isNotBlank() && allowedPredicate(it) }.forEach { ordered.add(it) }
        cachedPackages.filter { it.isNotBlank() && allowedPredicate(it) }.forEach { ordered.add(it) }
        return buildList {
            add(null) // AUTO
            addAll(ordered)
        }
    }

    /**
     * Advances source selection by 1 step: AUTO -> pkg1 -> pkg2 -> ... -> AUTO.
     */
    fun nextSourceState(
        currentMode: SourceSelectionMode,
        currentPinnedPackage: String?,
        candidates: List<String?>
    ): Pair<SourceSelectionMode, String?> {
        if (candidates.size <= 1) {
            return SourceSelectionMode.AUTO to null
        }
        val currentKey: String? = if (currentMode == SourceSelectionMode.AUTO) null else currentPinnedPackage
        val currentIdx = candidates.indexOf(currentKey)
        val nextKey = if (currentIdx < 0) {
            candidates.getOrNull(1)
        } else {
            candidates[(currentIdx + 1) % candidates.size]
        }
        return if (nextKey == null) {
            SourceSelectionMode.AUTO to null
        } else {
            SourceSelectionMode.PINNED to nextKey
        }
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }
}
