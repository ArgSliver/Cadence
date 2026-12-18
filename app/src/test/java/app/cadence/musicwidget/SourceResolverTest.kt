package app.cadence.musicwidget

import app.cadence.musicwidget.media.SourceResolver
import app.cadence.musicwidget.model.MediaTrackState
import app.cadence.musicwidget.model.SourceSelectionMode
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceResolverTest {

    private fun track(
        pkg: String,
        label: String,
        title: String,
        isPlaying: Boolean,
        updatedMs: Long,
        posMs: Long = 30_000L,
        durMs: Long = 180_000L,
        elapsedBase: Long = 1_000L
    ) = MediaTrackState(
        packageName = pkg,
        appLabel = label,
        title = title,
        artist = "Artist",
        album = "Album",
        durationMs = durMs,
        positionMs = posMs,
        playbackSpeed = if (isPlaying) 1.0f else 0f,
        positionUpdateElapsedMs = elapsedBase,
        isPlaying = isPlaying,
        isBuffering = false,
        isActiveSession = true,
        lastUpdatedWallMs = updatedMs
    )

    @Test
    fun autoModePrioritizesPlayingSessionOverPausedSession() {
        val nori = track("app.nori.music", "Nori", "Track A", isPlaying = false, updatedMs = 2000L)
        val spotify = track("com.spotify.music", "Spotify", "Track B", isPlaying = true, updatedMs = 1000L)

        val resolved = SourceResolver.resolveTarget(
            config = WidgetConfig(sourceMode = SourceSelectionMode.AUTO),
            activeSessions = mapOf(nori.packageName to nori, spotify.packageName to spotify),
            cachedTracks = emptyMap(),
            appLabelProvider = { it }
        )

        assertTrue(resolved.isAutoMode)
        assertEquals("com.spotify.music", resolved.effectivePackageName)
        assertEquals("Track B", resolved.track?.title)
    }

    @Test
    fun pinnedModeDisplaysOnlyNoriEvenWhenAnotherAppIsPlaying() {
        val nori = track("app.nori.music", "Nori", "Nori Song", isPlaying = false, updatedMs = 1000L)
        val spotify = track("com.spotify.music", "Spotify", "Spotify Song", isPlaying = true, updatedMs = 5000L)

        val resolved = SourceResolver.resolveTarget(
            config = WidgetConfig(
                sourceMode = SourceSelectionMode.PINNED,
                pinnedPackageName = "app.nori.music"
            ),
            activeSessions = mapOf(spotify.packageName to spotify),
            cachedTracks = mapOf(nori.packageName to nori),
            appLabelProvider = { "Nori" }
        )

        assertFalse(resolved.isAutoMode)
        assertTrue(resolved.isPinnedTargetOffline)
        assertEquals("app.nori.music", resolved.effectivePackageName)
        assertEquals("Nori Song", resolved.track?.title)
        assertFalse(resolved.track?.isPlaying == true)
    }

    @Test
    fun cycleSourceMovesAutoToAppsAndWrapsBackToAuto() {
        val candidates = SourceResolver.buildCycleCandidates(
            activePackages = listOf("app.nori.music"),
            favoritePackages = listOf("com.spotify.music", "app.nori.music"),
            cachedPackages = listOf("org.videolan.vlc")
        )
        assertEquals(listOf(null, "app.nori.music", "com.spotify.music", "org.videolan.vlc"), candidates)

        val step1 = SourceResolver.nextSourceState(SourceSelectionMode.AUTO, null, candidates)
        assertEquals(SourceSelectionMode.PINNED to "app.nori.music", step1)

        val step2 = SourceResolver.nextSourceState(step1.first, step1.second, candidates)
        assertEquals(SourceSelectionMode.PINNED to "com.spotify.music", step2)

        val step3 = SourceResolver.nextSourceState(step2.first, step2.second, candidates)
        assertEquals(SourceSelectionMode.PINNED to "org.videolan.vlc", step3)

        val step4 = SourceResolver.nextSourceState(step3.first, step3.second, candidates)
        assertEquals(SourceSelectionMode.AUTO, step4.first)
        assertNull(step4.second)
    }

    @Test
    fun positionExtrapolationClampsToDuration() {
        val playing = track(
            pkg = "app.nori.music",
            label = "Nori",
            title = "Song",
            isPlaying = true,
            updatedMs = 1000L,
            posMs = 175_000L,
            durMs = 180_000L,
            elapsedBase = 10_000L
        )
        assertEquals(178_000L, playing.currentPositionMs(13_000L))
        assertEquals(180_000L, playing.currentPositionMs(25_000L))
        assertEquals(1.0f, playing.progressFraction(25_000L), 0.0001f)
    }

    @Test
    fun durationFormattingHandlesMinutesAndHours() {
        assertEquals("0:00", SourceResolver.formatDuration(0L))
        assertEquals("3:05", SourceResolver.formatDuration(185_000L))
        assertEquals("1:02:09", SourceResolver.formatDuration(3_729_000L))
    }

    @Test
    fun widgetConfigRoundTripsThroughJsonSerialization() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val original = WidgetConfig(
            style = WidgetStyle.IPOD_CLASSIC,
            cornerRadiusDp = 28,
            backgroundOpacity = 0.88f,
            sourceMode = SourceSelectionMode.PINNED,
            pinnedPackageName = "app.nori.music"
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<WidgetConfig>(encoded)
        assertEquals(original, decoded)

        val sideWheel = original.copy(style = WidgetStyle.IPOD_COMPACT)
        assertEquals(sideWheel, json.decodeFromString<WidgetConfig>(json.encodeToString(sideWheel)))

        val cassetteSide = original.copy(style = WidgetStyle.CASSETTE_SIDE)
        assertEquals(cassetteSide, json.decodeFromString<WidgetConfig>(json.encodeToString(cassetteSide)))

        val cassetteCenter = original.copy(style = WidgetStyle.CASSETTE_CENTER)
        assertEquals(cassetteCenter, json.decodeFromString<WidgetConfig>(json.encodeToString(cassetteCenter)))
    }

    @Test
    fun compactIpodSideWheelNeverClipsVertically() {
        val cfg = WidgetConfig(style = WidgetStyle.IPOD_COMPACT, autoScale = true)
        val m = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            style = WidgetStyle.IPOD_COMPACT,
            widthDp = 360f,
            heightDp = 104f,
            config = cfg
        )
        assertTrue(
            "Wheel + margins + padding must fit inside 104dp compact widget height",
            m.wheelDp + m.wheelTopMarginDp + m.paddingV * 2f <= 104f
        )
    }

    @Test
    fun largeMinimalCardScalesUpSignificantlyOverCompactWidget() {
        val cfg = WidgetConfig(style = WidgetStyle.MODERN_ARTWORK, autoScale = true)
        val compact = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.MODERN_ARTWORK, 360f, 104f, cfg
        )
        val large = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.MODERN_ARTWORK, 360f, 228f, cfg
        )
        assertTrue(large.artworkDp > compact.artworkDp * 1.6f)
        assertTrue(large.playButtonDp > compact.playButtonDp * 1.25f)
        assertTrue(large.titleSp > compact.titleSp)
    }

    @Test
    fun manualPerPartScalesApplyIndependentlyWhenAutoScaleIsOff() {
        val base = WidgetConfig(style = WidgetStyle.VINYL_SIDE, autoScale = false)
        val tweaked = base.copy(artworkScale = 1.4f, textScale = 1.3f, controlsScale = 1.35f, elementScale = 1.5f)
        val mBase = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(WidgetStyle.VINYL_SIDE, 340f, 140f, base)
        val mTweaked = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(WidgetStyle.VINYL_SIDE, 340f, 140f, tweaked)

        assertTrue(mTweaked.artworkDp > mBase.artworkDp * 1.3f)
        assertTrue(mTweaked.titleSp > mBase.titleSp * 1.2f)
        assertTrue(mTweaked.playButtonDp > mBase.playButtonDp * 1.25f)
        assertTrue(mTweaked.vinylDiscDp > mBase.vinylDiscDp * 1.35f)
    }

    @Test
    fun sixByFiveWidgetUsesTallVerticalLayoutAndFitsAllFourButtons() {
        val cfg = WidgetConfig(
            style = WidgetStyle.MODERN_ARTWORK,
            autoScale = true,
            extraButtonAction = app.cadence.musicwidget.model.ExtraButtonAction.OPEN_SOURCE_APP
        )
        val m = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.MODERN_ARTWORK, 389f, 359f, cfg
        )
        assertTrue(m.isTallLayout)
        assertTrue("Hero art should fill tall 6x5 card generously", m.artworkDp >= 165f)
        val scaledPreview = m.scaledBy(260f / 389f)
        assertEquals(m.artworkDp * (260f / 389f), scaledPreview.artworkDp, 0.01f)
    }

    @Test
    fun cassetteSideAndCenterArtScaleCleanlyOnCompactAndLargeWidgets() {
        val sideCfg = WidgetConfig(style = WidgetStyle.CASSETTE_SIDE, autoScale = true)
        val sideCompact = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.CASSETTE_SIDE, 389f, 120f, sideCfg
        )
        val sideLarge = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.CASSETTE_SIDE, 389f, 359f, sideCfg
        )
        assertTrue(sideCompact.cassetteSideWidthDp > 0f)
        assertTrue(sideCompact.cassetteSideWidthDp < 389f * 0.5f)
        assertTrue(sideCompact.reelDp > 0f)
        assertTrue(sideLarge.cassetteSideWidthDp >= sideCompact.cassetteSideWidthDp)
        assertTrue(sideLarge.artworkDp > sideCompact.artworkDp)

        val centerCfg = WidgetConfig(style = WidgetStyle.CASSETTE_CENTER, autoScale = true)
        val centerCompact = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.CASSETTE_CENTER, 389f, 120f, centerCfg
        )
        val centerLarge = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.CASSETTE_CENTER, 389f, 359f, centerCfg
        )
        assertTrue(centerCompact.artworkDp > 0f && centerCompact.reelDp > 0f)
        assertTrue(
            "Center art + 2 reels must fit comfortably inside widget width",
            centerCompact.artworkDp + centerCompact.reelDp * 2f + centerCompact.paddingH * 2f < 389f
        )
        assertTrue(
            "Large center art + 2 reels must fit inside widget width",
            centerLarge.artworkDp + centerLarge.reelDp * 2f + centerLarge.paddingH * 2f < 389f
        )
        assertTrue(centerLarge.artworkDp > centerCompact.artworkDp * 1.5f)
        assertTrue(centerLarge.reelDp > centerCompact.reelDp)
    }

    @Test
    fun defaultSixByTwoTransportButtonsAreNormalSizedAndFitComfortably() {
        val cfg = WidgetConfig(
            style = WidgetStyle.MODERN_ARTWORK,
            autoScale = true,
            extraButtonAction = app.cadence.musicwidget.model.ExtraButtonAction.OPEN_SOURCE_APP
        )
        val m = app.cadence.musicwidget.widget.WidgetScaler.computeMetrics(
            WidgetStyle.MODERN_ARTWORK, 389f, 120f, cfg
        )
        assertTrue("Default 6x2 Play button should be >= 40dp, was ${m.playButtonDp}", m.playButtonDp >= 40f)
        assertTrue("Default 6x2 Skip buttons should be >= 35dp, was ${m.skipButtonDp}", m.skipButtonDp >= 35f)
        assertTrue("Default 6x2 Extra button should be >= 32dp, was ${m.extraButtonDp}", m.extraButtonDp >= 32f)
        val rightColW = 389f - m.paddingH * 2f - m.artworkDp - 14f
        val buttonsTotalW = m.playButtonDp + m.skipButtonDp * 2f + m.extraButtonDp + 30f
        assertTrue("All 4 buttons ($buttonsTotalW dp) must fit inside right column ($rightColW dp)", buttonsTotalW <= rightColW)
    }

    @Test
    fun turnedOffBrowserIsHiddenFromLiveCachedPinnedAndCycle() {
        val browser = track("org.mozilla.firefox", "Firefox", "Random Web Video", isPlaying = true, updatedMs = 9000L)
        val nori = track("app.nori.music", "Nori", "Favorite Song", isPlaying = false, updatedMs = 2000L)

        val settings = app.cadence.musicwidget.model.AppSettings(
            excludedPackages = setOf("org.mozilla.firefox"),
            recentMediaPackages = listOf("org.mozilla.firefox", "app.nori.music")
        )
        assertFalse(settings.isPackageAllowed("org.mozilla.firefox"))
        assertTrue(settings.isPackageAllowed("app.nori.music"))

        val autoResolved = SourceResolver.resolveTarget(
            config = WidgetConfig(sourceMode = SourceSelectionMode.AUTO),
            activeSessions = mapOf(browser.packageName to browser),
            cachedTracks = mapOf(browser.packageName to browser, nori.packageName to nori),
            appLabelProvider = { it },
            allowedPredicate = { settings.isPackageAllowed(it) }
        )
        assertEquals("app.nori.music", autoResolved.effectivePackageName)
        assertEquals("Favorite Song", autoResolved.track?.title)

        // Even if a widget was previously pinned to the turned-off browser, it falls back safely
        val pinnedBlocked = SourceResolver.resolveTarget(
            config = WidgetConfig(sourceMode = SourceSelectionMode.PINNED, pinnedPackageName = "org.mozilla.firefox"),
            activeSessions = mapOf(browser.packageName to browser),
            cachedTracks = mapOf(nori.packageName to nori),
            appLabelProvider = { it },
            allowedPredicate = { settings.isPackageAllowed(it) }
        )
        assertTrue(pinnedBlocked.isAutoMode)
        assertEquals("app.nori.music", pinnedBlocked.effectivePackageName)

        val cycle = SourceResolver.buildCycleCandidates(
            activePackages = listOf("org.mozilla.firefox", "app.nori.music"),
            favoritePackages = listOf("org.mozilla.firefox", "com.spotify.music"),
            cachedPackages = listOf("org.mozilla.firefox"),
            allowedPredicate = { settings.isPackageAllowed(it) }
        )
        assertEquals(listOf(null, "app.nori.music", "com.spotify.music"), cycle)
    }

    @Test
    fun appSettingsExcludedAndRecentMediaPackagesRoundTripThroughJson() {
        val settings = app.cadence.musicwidget.model.AppSettings(
            excludedPackages = setOf("com.android.chrome"),
            hiddenFromCyclePackages = setOf("org.mozilla.firefox"),
            recentMediaPackages = listOf("app.nori.music", "org.mozilla.firefox")
        )
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val roundTripped = json.decodeFromString<app.cadence.musicwidget.model.AppSettings>(json.encodeToString(settings))
        assertEquals(settings, roundTripped)
        assertFalse(roundTripped.isPackageAllowed("com.android.chrome"))
        assertFalse(roundTripped.isPackageInSwitcher("com.android.chrome"))
        assertTrue(roundTripped.isPackageAllowed("org.mozilla.firefox"))
        assertFalse(roundTripped.isPackageInSwitcher("org.mozilla.firefox"))
        assertTrue(roundTripped.isPackageAllowed("app.nori.music"))
        assertTrue(roundTripped.isPackageInSwitcher("app.nori.music"))
    }

    @Test
    fun autoOnlyAppShowsOnCurrentlyPlayingAutoPageButNotInTopRightSwitcher() {
        val browser = track("org.mozilla.firefox", "Firefox", "Podcast Stream", isPlaying = true, updatedMs = 9000L)
        val nori = track("app.nori.music", "Nori", "Favorite Song", isPlaying = false, updatedMs = 2000L)

        val settings = app.cadence.musicwidget.model.AppSettings(
            hiddenFromCyclePackages = setOf("org.mozilla.firefox")
        )

        // Auto / Currently Playing still shows Firefox while playing
        val autoResolved = SourceResolver.resolveTarget(
            config = WidgetConfig(sourceMode = SourceSelectionMode.AUTO),
            activeSessions = mapOf(browser.packageName to browser, nori.packageName to nori),
            cachedTracks = emptyMap(),
            appLabelProvider = { it },
            allowedPredicate = { settings.isPackageAllowed(it) }
        )
        assertEquals("org.mozilla.firefox", autoResolved.effectivePackageName)
        assertEquals("Podcast Stream", autoResolved.track?.title)

        // Scrolling/cycling through top-right button skips Firefox completely
        val cycle = SourceResolver.buildCycleCandidates(
            activePackages = listOf("org.mozilla.firefox", "app.nori.music"),
            favoritePackages = listOf("org.mozilla.firefox", "com.spotify.music"),
            cachedPackages = listOf("org.mozilla.firefox"),
            allowedPredicate = { settings.isPackageInSwitcher(it) }
        )
        assertEquals(listOf(null, "app.nori.music", "com.spotify.music"), cycle)
    }
}
