package app.cadence.musicwidget.model

import kotlinx.serialization.Serializable

@Serializable
enum class WidgetStyle(
    val displayName: String,
    val subtitle: String
) {
    VINYL_SIDE("Vinyl Side Deck", "Album sleeve paired with a spinning grooved record"),
    VINYL_CENTER("Vinyl Center", "Full centered turntable disc with album cover label"),
    IPOD_CLASSIC("iPod Classic", "Anodized retro shell, LCD display & tactile click wheel"),
    IPOD_COMPACT("iPod Side Wheel", "Compact horizontal iPod with LCD on left & thumb wheel on right"),
    CASSETTE_RETRO("Cassette Deck", "Classic tape shell with dual reels & mechanical keys"),
    CASSETTE_SIDE("Cassette Side Deck", "Retro cassette window on the left with controls on the right"),
    CASSETTE_CENTER("Cassette Center Art", "Spinning tape reels flanking the album cover in the middle"),
    MODERN_ARTWORK("Minimal Card", "Clean album artwork card with progress & controls"),
    ALBUM_POSTER("Full-Bleed Poster", "Edge-to-edge album cover with floating transport controls")
}

@Serializable
enum class ThemePreset(
    val displayName: String,
    val subtitle: String
) {
    ALBUM_DYNAMIC("Album Dynamic", "Offline palette extracted from current cover art"),
    MATERIAL_YOU("Material You", "Follows your Android wallpaper dynamic theme"),
    AMOLED("AMOLED Pitch", "Pure #000000 canvas for OLED battery savings"),
    NORD("Nord Frost", "Arctic slate surfaces with glacier cyan accents"),
    CATPPUCCIN("Catppuccin Mocha", "Warm espresso base with soft mauve highlights"),
    GRUVBOX("Gruvbox Retro", "Warm analog charcoal with amber & terracotta"),
    TOKYO_NIGHT("Tokyo Night", "Deep indigo night sky with electric lavender"),
    PAPER_LIGHT("Paper Light", "Crisp editorial light surface with ink contrast"),
    CUSTOM("Custom Palette", "Full manual control over every surface & accent color")
}

@Serializable
enum class HardwareFinish(
    val displayName: String,
    val shellColor: Long,
    val shellSecondaryColor: Long,
    val wheelColor: Long,
    val isDarkShell: Boolean
) {
    SYNC_THEME("Match Theme", 0xFF202531, 0xFF151922, 0xFF2B3242, true),
    CLASSIC_SILVER("Classic Silver", 0xFFD9DEE6, 0xFFB8C0CC, 0xFFF5F7FA, false),
    SPACE_BLACK("Anodized Black", 0xFF1B1E24, 0xFF101217, 0xFF262A33, true),
    CRIMSON_U2("Studio Red", 0xFF181A1F, 0xFF0E1014, 0xFFD9383A, true),
    MIDNIGHT_BLUE("Midnight Blue", 0xFF1A2742, 0xFF111B30, 0xFF283A61, true),
    FOREST_SAGE("Sage Olive", 0xFF233229, 0xFF18241D, 0xFF33493B, true),
    WARM_WALNUT("Walnut Deck", 0xFF473022, 0xFF312016, 0xFF5D402F, true),
    CREAM_RETRO("Warm Cream", 0xFFEDE6D6, 0xFFD7CEBC, 0xFFFBF8F0, false)
}

@Serializable
enum class SourceSelectionMode {
    AUTO,
    PINNED
}

@Serializable
enum class SourceButtonAction(val displayName: String) {
    CYCLE_APPS("1-Tap Cycle (Auto → Apps)"),
    OPEN_PICKER("Open Quick Source Picker")
}

@Serializable
enum class ArtworkTapAction(val displayName: String) {
    OPEN_SOURCE_APP("Open Music App"),
    OPEN_CADENCE_FULLSCREEN("Open Full-Screen Deck"),
    TOGGLE_PLAY_PAUSE("Play / Pause"),
    CYCLE_STYLE("Cycle Widget Style")
}

@Serializable
enum class ExtraButtonAction(val displayName: String) {
    NONE("None"),
    SEEK_BACK_10("Rewind 10s"),
    SEEK_FORWARD_10("Forward 10s"),
    OPEN_SOURCE_APP("Launch Source App"),
    CYCLE_STYLE("Switch Style"),
    OPEN_CADENCE("Open Cadence")
}

@Serializable
enum class BatteryMode(
    val displayName: String,
    val description: String,
    val progressIntervalMs: Long
) {
    ULTRA_SAVER(
        "Ultra Saver",
        "Event-driven + gentle 15s progress tick while screen is on. Zero wakeups when paused or screen off.",
        15_000L
    ),
    BALANCED(
        "Balanced",
        "Partial IPC progress tick every 3s while playing & screen on. Zero bitmap re-sends.",
        3_000L
    ),
    SMOOTH(
        "Smooth",
        "1s lightweight progress tick while playing & screen on. Pauses instantly on screen off.",
        1_000L
    )
}

@Serializable
enum class FontStyleOption(val displayName: String) {
    DEFAULT("Clean Sans"),
    ROUNDED("Soft Rounded"),
    SERIF("Editorial Serif"),
    MONOSPACE("Retro Mono")
}

@Serializable
data class WidgetConfig(
    val style: WidgetStyle = WidgetStyle.VINYL_SIDE,
    val themePreset: ThemePreset = ThemePreset.ALBUM_DYNAMIC,
    val hardwareFinish: HardwareFinish = HardwareFinish.SYNC_THEME,
    val customSurfaceColor: Long = 0xFF171A23,
    val customAccentColor: Long = 0xFFFF6B4A,
    val customTextPrimaryColor: Long = 0xFFF8FAFC,
    val customTextSecondaryColor: Long = 0xFF9AA5B8,
    val cornerRadiusDp: Int = 24,
    val backgroundOpacity: Float = 0.96f,
    val artCornerRadiusDp: Int = 14,
    val showProgressBar: Boolean = true,
    val showTimestamps: Boolean = true,
    val showArtist: Boolean = true,
    val showAlbum: Boolean = false,
    val showSourceButton: Boolean = true,
    val showSkipButtons: Boolean = true,
    val showTonearm: Boolean = true,
    val enableWidgetSpin: Boolean = true,
    val extraButtonAction: ExtraButtonAction = ExtraButtonAction.NONE,
    val sourceButtonAction: SourceButtonAction = SourceButtonAction.CYCLE_APPS,
    val artworkTapAction: ArtworkTapAction = ArtworkTapAction.OPEN_SOURCE_APP,
    val fontStyle: FontStyleOption = FontStyleOption.DEFAULT,
    val autoScale: Boolean = true,
    val textScale: Float = 1.0f,
    val artworkScale: Float = 1.0f,
    val controlsScale: Float = 1.0f,
    val elementScale: Float = 1.0f,
    val sourceMode: SourceSelectionMode = SourceSelectionMode.AUTO,
    val pinnedPackageName: String? = null
)

@Serializable
enum class AppFilterMode(
    val displayName: String,
    val shortName: String,
    val description: String
) {
    EXCLUDE_SELECTED(
        "Blocklist (Exclude Specific Apps)",
        "Exclude Mode",
        "Allow all media apps except the ones you toggle off (great for hiding browsers, Reddit, YouTube, etc.)."
    ),
    INCLUDE_ONLY(
        "Allowlist (Only Included Apps)",
        "Include Only",
        "Only display music players you explicitly toggle on (e.g., Nori, Spotify, Symfonium)."
    )
}

@Serializable
data class AppSettings(
    val globalConfig: WidgetConfig = WidgetConfig(),
    val widgetConfigs: Map<Int, WidgetConfig> = emptyMap(),
    val favoritePlayerPackages: List<String> = emptyList(),
    val appFilterMode: AppFilterMode = AppFilterMode.EXCLUDE_SELECTED,
    val excludedPackages: Set<String> = emptySet(),
    val includedPackages: Set<String> = emptySet(),
    val batteryMode: BatteryMode = BatteryMode.BALANCED,
    val keepScreenAwakeFullscreen: Boolean = false,
    val useSamplePreviewWhenIdle: Boolean = true
) {
    fun isPackageAllowed(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return when (appFilterMode) {
            AppFilterMode.EXCLUDE_SELECTED -> packageName !in excludedPackages
            AppFilterMode.INCLUDE_ONLY -> packageName in includedPackages
        }
    }
}

@Serializable
data class CachedTrackRecord(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val positionMs: Long,
    val lastUpdatedWallMs: Long
)

data class MediaTrackState(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val positionMs: Long,
    val playbackSpeed: Float,
    val positionUpdateElapsedMs: Long,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val isActiveSession: Boolean,
    val artVersion: Int = 0,
    val lastUpdatedWallMs: Long = System.currentTimeMillis()
) {
    fun currentPositionMs(nowElapsedMs: Long): Long {
        val raw = if (isPlaying && playbackSpeed > 0f && positionUpdateElapsedMs > 0L) {
            val delta = (nowElapsedMs - positionUpdateElapsedMs).coerceAtLeast(0L)
            positionMs + (delta * playbackSpeed).toLong()
        } else {
            positionMs
        }
        return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
    }

    fun progressFraction(nowElapsedMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (currentPositionMs(nowElapsedMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isDetectedMusicPlayer: Boolean,
    val isActiveSession: Boolean,
    val isFavorite: Boolean,
    val isCachedRecent: Boolean = false,
    val isAllowed: Boolean = true
)

data class ResolvedPlaybackTarget(
    val track: MediaTrackState?,
    val effectivePackageName: String?,
    val effectiveAppLabel: String?,
    val isAutoMode: Boolean,
    val isPinnedTargetOffline: Boolean
)
