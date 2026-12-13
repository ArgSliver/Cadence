package app.cadence.musicwidget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Measured physical dimensions of a placed home-screen widget in dp and approximate launcher grid cells.
 */
data class WidgetBoundsDp(
    val appWidgetId: Int,
    val widthDp: Float,
    val heightDp: Float
) {
    val approxCols: Int
        get() = ((widthDp + 24f) / 72f).roundToInt().coerceIn(1, 8)

    val approxRows: Int
        get() = ((heightDp + 24f) / 76f).roundToInt().coerceIn(1, 8)

    val sizeCategory: String
        get() = when {
            heightDp < 130f -> "Compact"
            heightDp < 200f -> "Medium"
            else -> "Large"
        }

    val shortBadge: String
        get() = "${approxCols}×${approxRows}"

    val detailedLabel: String
        get() = "${widthDp.roundToInt()}×${heightDp.roundToInt()} dp · ~${approxCols}×${approxRows} · $sizeCategory"
}

/**
 * Computed layout metrics (in dp/sp) shared by BOTH Android RemoteViews rendering AND the
 * Jetpack Compose live Widget Studio preview so what you see in the app matches your home screen.
 */
data class ComputedWidgetMetrics(
    val paddingH: Float,
    val paddingV: Float,
    val artworkDp: Float,
    val vinylDiscDp: Float,
    val vinylStageWidthDp: Float,
    val vinylStageHeightDp: Float,
    val vinylLabelDp: Float,
    val tonearmWidthDp: Float,
    val tonearmHeightDp: Float,
    val wheelDp: Float,
    val wheelTopMarginDp: Float,
    val wheelCenterDp: Float,
    val wheelButtonDp: Float,
    val wheelMenuSp: Float,
    val reelDp: Float,
    val playButtonDp: Float,
    val skipButtonDp: Float,
    val extraButtonDp: Float,
    val sourceBadgeDp: Float,
    val titleSp: Float,
    val artistSp: Float,
    val albumSp: Float,
    val timeSp: Float,
    val progressHeightDp: Float
)

object WidgetScaler {

    /**
     * Reads the true portrait/current dimensions of a placed widget from [AppWidgetManager].
     * Prefers Android 12+ [AppWidgetManager.OPTION_APPWIDGET_SIZES] when provided by the launcher,
     * falling back accurately to MIN_WIDTH × MAX_HEIGHT (portrait) or MAX_WIDTH × MIN_HEIGHT (landscape).
     */
    @Suppress("DEPRECATION")
    fun readWidgetBounds(context: Context, appWidgetId: Int): WidgetBoundsDp {
        val manager = AppWidgetManager.getInstance(context)
        val options = manager.getAppWidgetOptions(appWidgetId)
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!sizes.isNullOrEmpty()) {
                val chosen = if (isLandscape) {
                    sizes.maxByOrNull { it.width } ?: sizes.first()
                } else {
                    sizes.minByOrNull { it.width } ?: sizes.first()
                }
                if (chosen.width > 40f && chosen.height > 40f) {
                    return WidgetBoundsDp(appWidgetId, chosen.width, chosen.height)
                }
            }
        }

        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).toFloat()
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).toFloat()
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()

        val width = when {
            isLandscape && maxW > 40f -> maxW
            minW > 40f -> minW
            maxW > 40f -> maxW
            else -> 320f
        }
        // On Android launchers in portrait, MAX_HEIGHT is the true portrait height (MIN_HEIGHT is landscape).
        val height = when {
            isLandscape && minH > 40f -> minH
            maxH > 40f -> maxH
            minH > 40f -> minH
            else -> 140f
        }
        return WidgetBoundsDp(appWidgetId, width, height)
    }

    /**
     * Pure deterministic layout scaler — easy to unit test and shared between RemoteViews and Compose preview.
     */
    fun computeMetrics(
        style: WidgetStyle,
        widthDp: Float,
        heightDp: Float,
        config: WidgetConfig
    ): ComputedWidgetMetrics {
        val w = widthDp.coerceIn(140f, 700f)
        val h = heightDp.coerceIn(72f, 600f)

        val auto = config.autoScale
        val artUser = config.artworkScale.coerceIn(0.5f, 1.8f)
        val txtUser = config.textScale.coerceIn(0.6f, 1.7f)
        val ctrlUser = config.controlsScale.coerceIn(0.5f, 1.8f)
        val elemUser = config.elementScale.coerceIn(0.5f, 1.8f)

        // Normalized auto-scale factor based on reference 320x140 widget
        val heightRatio = (h / 140f).coerceIn(0.62f, 1.85f)
        val widthRatio = (w / 320f).coerceIn(0.68f, 1.55f)
        val autoFactor = if (auto) min(heightRatio, widthRatio * 1.15f) else 1.0f

        val padH = (if (auto) (10f * autoFactor).coerceIn(7f, 18f) else 12f)
        val padV = (if (auto) (8f * autoFactor).coerceIn(5f, 16f) else 10f)
        val innerW = (w - padH * 2f).coerceAtLeast(100f)
        val innerH = (h - padV * 2f).coerceAtLeast(60f)

        val sourceBadge = (if (auto) (28f * autoFactor).coerceIn(22f, 38f) else 30f * elemUser)
            .let { if (auto) (it * elemUser).coerceIn(20f, 44f) else it.coerceIn(20f, 48f) }

        val textFactor = if (auto) (0.85f + 0.15f * autoFactor) * txtUser else txtUser
        val titleSp = (14.5f * textFactor).coerceIn(10f, 24f)
        val artistSp = (11.5f * textFactor).coerceIn(8.5f, 19f)
        val albumSp = (10.5f * textFactor).coerceIn(8f, 16f)
        val timeSp = (9.5f * textFactor).coerceIn(7.5f, 14f)
        val progressHeight = (if (auto) (4.5f * autoFactor).coerceIn(3.5f, 7f) else 4.5f * elemUser).coerceIn(3f, 9f)

        val basePlayBtn = if (auto) (38f * autoFactor).coerceIn(30f, 58f) else 38f
        val playBtn = (basePlayBtn * ctrlUser).coerceIn(26f, 72f)
        val skipBtn = (playBtn * 0.84f).coerceIn(22f, 60f)
        val extraBtn = (playBtn * 0.78f).coerceIn(22f, 54f)

        return when (style) {
            WidgetStyle.IPOD_COMPACT -> {
                // Horizontal iPod: LCD on left, circular click wheel on right.
                // Ensure the wheel ALWAYS fits vertically inside innerH (fixes bottom play button clipping!)
                val maxWheelByHeight = (innerH - 2f).coerceAtLeast(58f)
                val maxWheelByWidth = (innerW * 0.42f).coerceAtLeast(64f)
                val baseWheel = if (auto) {
                    min(maxWheelByHeight, maxWheelByWidth)
                } else {
                    108f
                }
                val wheel = (baseWheel * elemUser).let {
                    if (auto) it.coerceIn(58f, min(maxWheelByHeight, maxWheelByWidth * 1.15f))
                    else it.coerceIn(56f, 190f)
                }
                // Only add top margin for the wheel when there's vertical room above it for the source badge
                val wheelTopMargin = if (innerH - wheel >= 18f) {
                    min(12f, (innerH - wheel) * 0.45f)
                } else {
                    0f
                }
                val wheelBtn = (wheel * 0.27f * (if (auto) ctrlUser else ctrlUser)).coerceIn(18f, wheel * 0.36f)
                val wheelCenter = (wheel * 0.34f).coerceIn(20f, wheel * 0.44f)
                val wheelMenuSp = (wheel * 0.082f * txtUser).coerceIn(6.5f, 14f)

                val lcdArtBase = if (auto) (innerH * 0.44f).coerceIn(34f, 88f) else 44f
                val art = (lcdArtBase * artUser).coerceIn(28f, (innerH * 0.62f).coerceAtLeast(36f))

                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = art,
                    vinylDiscDp = 0f,
                    vinylStageWidthDp = 0f,
                    vinylStageHeightDp = 0f,
                    vinylLabelDp = 0f,
                    tonearmWidthDp = 0f,
                    tonearmHeightDp = 0f,
                    wheelDp = wheel,
                    wheelTopMarginDp = wheelTopMargin,
                    wheelCenterDp = wheelCenter,
                    wheelButtonDp = wheelBtn,
                    wheelMenuSp = wheelMenuSp,
                    reelDp = 0f,
                    playButtonDp = wheelBtn,
                    skipButtonDp = wheelBtn,
                    extraButtonDp = wheelCenter,
                    sourceBadgeDp = sourceBadge.coerceAtMost(28f * elemUser).coerceIn(20f, 38f),
                    titleSp = (12.5f * textFactor).coerceIn(9.5f, 22f),
                    artistSp = (10.5f * textFactor).coerceIn(8f, 18f),
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.IPOD_CLASSIC -> {
                // Vertical iPod: LCD on top, Click Wheel centered below
                val baseWheel = if (auto) {
                    min(innerH * 0.46f, innerW * 0.56f).coerceIn(76f, 190f)
                } else {
                    116f
                }
                val wheel = (baseWheel * elemUser).coerceIn(64f, 220f)
                val wheelBtn = (wheel * 0.27f * ctrlUser).coerceIn(20f, wheel * 0.36f)
                val wheelCenter = (wheel * 0.34f).coerceIn(22f, wheel * 0.44f)
                val wheelMenuSp = (wheel * 0.082f * txtUser).coerceIn(7f, 14f)

                val artBase = if (auto) (innerH * 0.22f).coerceIn(36f, 84f) else 48f
                val art = (artBase * artUser).coerceIn(30f, 120f)

                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = art,
                    vinylDiscDp = 0f,
                    vinylStageWidthDp = 0f,
                    vinylStageHeightDp = 0f,
                    vinylLabelDp = 0f,
                    tonearmWidthDp = 0f,
                    tonearmHeightDp = 0f,
                    wheelDp = wheel,
                    wheelTopMarginDp = 6f,
                    wheelCenterDp = wheelCenter,
                    wheelButtonDp = wheelBtn,
                    wheelMenuSp = wheelMenuSp,
                    reelDp = 0f,
                    playButtonDp = wheelBtn,
                    skipButtonDp = wheelBtn,
                    extraButtonDp = wheelCenter,
                    sourceBadgeDp = sourceBadge,
                    titleSp = (13f * textFactor).coerceIn(10f, 22f),
                    artistSp = (11f * textFactor).coerceIn(8.5f, 18f),
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.MODERN_ARTWORK -> {
                // Minimal Artwork Card: scales album cover boldly with widget height (fixes big Widget #30!)
                val maxArt = min(innerH * 0.88f, innerW * 0.46f)
                val baseArt = if (auto) maxArt.coerceIn(64f, 185f) else 92f
                val art = (baseArt * artUser).let {
                    if (auto) it.coerceIn(48f, min(innerH * 0.94f, innerW * 0.54f))
                    else it.coerceIn(48f, 220f)
                }

                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = art,
                    vinylDiscDp = 0f,
                    vinylStageWidthDp = 0f,
                    vinylStageHeightDp = 0f,
                    vinylLabelDp = 0f,
                    tonearmWidthDp = 0f,
                    tonearmHeightDp = 0f,
                    wheelDp = 0f,
                    wheelTopMarginDp = 0f,
                    wheelCenterDp = 0f,
                    wheelButtonDp = 0f,
                    wheelMenuSp = 0f,
                    reelDp = 0f,
                    playButtonDp = playBtn,
                    skipButtonDp = skipBtn,
                    extraButtonDp = extraBtn,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.VINYL_SIDE -> {
                val maxStageH = min(innerH * 0.90f, innerW * 0.44f)
                val baseSleeve = if (auto) (maxStageH * 0.88f).coerceIn(58f, 152f) else 84f
                val sleeve = (baseSleeve * artUser).coerceIn(44f, 175f)
                val baseDisc = if (auto) (maxStageH * 0.90f).coerceIn(60f, 156f) else 86f
                val disc = (baseDisc * elemUser).coerceIn(48f, 180f)
                val stageW = (sleeve + disc * 0.62f).coerceAtMost(innerW * 0.54f)
                val stageH = maxOf(sleeve, disc) + 8f

                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = sleeve,
                    vinylDiscDp = disc,
                    vinylStageWidthDp = stageW,
                    vinylStageHeightDp = stageH,
                    vinylLabelDp = (disc * 0.38f).coerceIn(22f, 70f),
                    tonearmWidthDp = (disc * 0.48f).coerceIn(26f, 76f),
                    tonearmHeightDp = (disc * 0.78f).coerceIn(42f, 124f),
                    wheelDp = 0f,
                    wheelTopMarginDp = 0f,
                    wheelCenterDp = 0f,
                    wheelButtonDp = 0f,
                    wheelMenuSp = 0f,
                    reelDp = 0f,
                    playButtonDp = playBtn,
                    skipButtonDp = skipBtn,
                    extraButtonDp = extraBtn,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.VINYL_CENTER -> {
                val baseDisc = if (auto) {
                    min(innerH * 0.46f, innerW * 0.56f).coerceIn(72f, 200f)
                } else {
                    108f
                }
                val disc = (baseDisc * elemUser).coerceIn(60f, 230f)
                val label = (disc * 0.42f * artUser).coerceIn(26f, disc * 0.62f)

                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = label,
                    vinylDiscDp = disc,
                    vinylStageWidthDp = disc + disc * 0.28f,
                    vinylStageHeightDp = disc + 4f,
                    vinylLabelDp = label,
                    tonearmWidthDp = (disc * 0.42f).coerceIn(28f, 84f),
                    tonearmHeightDp = (disc * 0.78f).coerceIn(48f, 148f),
                    wheelDp = 0f,
                    wheelTopMarginDp = 0f,
                    wheelCenterDp = 0f,
                    wheelButtonDp = 0f,
                    wheelMenuSp = 0f,
                    reelDp = 0f,
                    playButtonDp = playBtn,
                    skipButtonDp = skipBtn,
                    extraButtonDp = extraBtn,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.CASSETTE_RETRO -> {
                val artBase = if (auto) (innerH * 0.24f).coerceIn(32f, 68f) else 40f
                val art = (artBase * artUser).coerceIn(26f, 88f)
                val reelBase = if (auto) (innerH * 0.26f).coerceIn(30f, 66f) else 40f
                val reel = (reelBase * elemUser).coerceIn(24f, 84f)

                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = art,
                    vinylDiscDp = 0f,
                    vinylStageWidthDp = 0f,
                    vinylStageHeightDp = 0f,
                    vinylLabelDp = 0f,
                    tonearmWidthDp = 0f,
                    tonearmHeightDp = 0f,
                    wheelDp = 0f,
                    wheelTopMarginDp = 0f,
                    wheelCenterDp = 0f,
                    wheelButtonDp = 0f,
                    wheelMenuSp = 0f,
                    reelDp = reel,
                    playButtonDp = playBtn,
                    skipButtonDp = skipBtn,
                    extraButtonDp = extraBtn,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.ALBUM_POSTER -> {
                ComputedWidgetMetrics(
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = min(innerW, innerH),
                    vinylDiscDp = 0f,
                    vinylStageWidthDp = 0f,
                    vinylStageHeightDp = 0f,
                    vinylLabelDp = 0f,
                    tonearmWidthDp = 0f,
                    tonearmHeightDp = 0f,
                    wheelDp = 0f,
                    wheelTopMarginDp = 0f,
                    wheelCenterDp = 0f,
                    wheelButtonDp = 0f,
                    wheelMenuSp = 0f,
                    reelDp = 0f,
                    playButtonDp = (playBtn * 1.08f).coerceIn(32f, 76f),
                    skipButtonDp = skipBtn,
                    extraButtonDp = extraBtn,
                    sourceBadgeDp = sourceBadge,
                    titleSp = (titleSp * 1.08f).coerceIn(11f, 26f),
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }
        }
    }
}
