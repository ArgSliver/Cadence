package app.cadence.musicwidget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import app.cadence.musicwidget.model.ExtraButtonAction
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
            heightDp < 140f -> "Compact"
            heightDp < 225f -> "Medium"
            else -> "Large"
        }

    val shortBadge: String
        get() = "${approxCols}×${approxRows}"

    val detailedLabel: String
        get() = "${widthDp.roundToInt()}×${heightDp.roundToInt()} dp · ~${approxCols}×${approxRows} · $sizeCategory"
}

/**
 * Computed layout metrics (in dp/sp) shared by BOTH Android RemoteViews rendering AND the
 * Jetpack Compose live Widget Studio preview so what you see in the app matches your home screen 1:1.
 */
data class ComputedWidgetMetrics(
    val isTallLayout: Boolean,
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
    val cassetteSideWidthDp: Float = 0f,
    val playButtonDp: Float,
    val skipButtonDp: Float,
    val extraButtonDp: Float,
    val sourceBadgeDp: Float,
    val titleSp: Float,
    val artistSp: Float,
    val albumSp: Float,
    val timeSp: Float,
    val progressHeightDp: Float
) {
    /**
     * Proportionally scales all visual metrics by [factor] for faithful miniature previews in Widget Studio.
     */
    fun scaledBy(factor: Float): ComputedWidgetMetrics {
        val f = factor.coerceIn(0.35f, 1.5f)
        return copy(
            paddingH = paddingH * f,
            paddingV = paddingV * f,
            artworkDp = artworkDp * f,
            vinylDiscDp = vinylDiscDp * f,
            vinylStageWidthDp = vinylStageWidthDp * f,
            vinylStageHeightDp = vinylStageHeightDp * f,
            vinylLabelDp = vinylLabelDp * f,
            tonearmWidthDp = tonearmWidthDp * f,
            tonearmHeightDp = tonearmHeightDp * f,
            wheelDp = wheelDp * f,
            wheelTopMarginDp = wheelTopMarginDp * f,
            wheelCenterDp = wheelCenterDp * f,
            wheelButtonDp = wheelButtonDp * f,
            wheelMenuSp = wheelMenuSp * f,
            reelDp = reelDp * f,
            cassetteSideWidthDp = cassetteSideWidthDp * f,
            playButtonDp = playButtonDp * f,
            skipButtonDp = skipButtonDp * f,
            extraButtonDp = extraButtonDp * f,
            sourceBadgeDp = sourceBadgeDp * f,
            titleSp = titleSp * f,
            artistSp = artistSp * f,
            albumSp = albumSp * f,
            timeSp = timeSp * f,
            progressHeightDp = (progressHeightDp * f).coerceAtLeast(2.5f)
        )
    }
}

object WidgetScaler {

    fun isTallSquareAspect(widthDp: Float, heightDp: Float): Boolean {
        return heightDp >= 260f || heightDp >= widthDp * 0.72f
    }

    /**
     * Reads the true portrait/current dimensions of a placed widget from [AppWidgetManager].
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
        val height = when {
            isLandscape && minH > 40f -> minH
            maxH > 40f -> maxH
            minH > 40f -> minH
            else -> 140f
        }
        return WidgetBoundsDp(appWidgetId, width, height)
    }

    /**
     * Pure deterministic layout scaler shared between Android RemoteViews and Compose preview.
     */
    fun computeMetrics(
        style: WidgetStyle,
        widthDp: Float,
        heightDp: Float,
        config: WidgetConfig
    ): ComputedWidgetMetrics {
        val w = widthDp.coerceIn(140f, 700f)
        val h = heightDp.coerceIn(72f, 620f)
        val tall = isTallSquareAspect(w, h)

        val auto = config.autoScale
        val artUser = config.artworkScale.coerceIn(0.5f, 1.8f)
        val txtUser = config.textScale.coerceIn(0.6f, 1.7f)
        val ctrlUser = config.controlsScale.coerceIn(0.5f, 1.8f)
        val elemUser = config.elementScale.coerceIn(0.5f, 1.8f)

        val heightRatio = (h / 145f).coerceIn(0.64f, 1.85f)
        val widthRatio = (w / 320f).coerceIn(0.68f, 1.55f)
        val autoFactor = if (auto) min(heightRatio, widthRatio * 1.18f) else 1.0f

        val padH = if (auto) (11f * autoFactor).coerceIn(8f, 18f) else 12f
        val padV = if (auto) (8f * autoFactor).coerceIn(5f, 16f) else 10f
        val innerW = (w - padH * 2f).coerceAtLeast(100f)
        val innerH = (h - padV * 2f).coerceAtLeast(60f)

        val sourceBadge = (if (auto) (31f * autoFactor).coerceIn(28f, 40f) else 32f)
            .let { (it * elemUser).coerceIn(22f, 48f) }

        val textFactor = if (auto) (0.90f + 0.14f * autoFactor) * txtUser else txtUser
        val titleSp = (15.2f * textFactor).coerceIn(11f, 24f)
        val artistSp = (12.0f * textFactor).coerceIn(9f, 19f)
        val albumSp = (10.8f * textFactor).coerceIn(8.5f, 16f)
        val timeSp = (10.0f * textFactor).coerceIn(8f, 14f)
        val progressHeight = (if (auto) (4.5f * autoFactor).coerceIn(3.5f, 7f) else 4.5f * elemUser).coerceIn(3f, 9f)

        fun fitTransportRow(availableWidthDp: Float, desiredPlayDp: Float): Triple<Float, Float, Float> {
            val hasSkips = config.showSkipButtons
            val hasExtra = config.extraButtonAction != ExtraButtonAction.NONE
            val play = if (auto) {
                val buttonMultiple = 1.0f + (if (hasSkips) 1.76f else 0f) + (if (hasExtra) 0.80f else 0f)
                val gapReserve = (if (hasSkips) 16f else 0f) + (if (hasExtra) 6f else 0f)
                val maxPlayThatFits = ((availableWidthDp - gapReserve) / buttonMultiple).coerceAtLeast(28f)
                desiredPlayDp.coerceIn(30f, min(72f, maxPlayThatFits))
            } else {
                desiredPlayDp.coerceIn(26f, 72f)
            }
            val skip = (play * 0.88f).coerceIn(24f, 64f)
            val extra = (play * 0.80f).coerceIn(22f, 58f)
            return Triple(play, skip, extra)
        }

        // Natural baseline: ~38-42dp Play button on standard 2-row widgets (104-125dp tall),
        // scaling smoothly up to 58dp on large 6x5 widgets without shrinking tiny on normal sizes.
        val playBase = if (auto) {
            (38.5f + (h - 104f).coerceAtLeast(0f) * 0.115f).coerceIn(34f, 58f)
        } else {
            42f
        }
        val desiredBasePlay = playBase * ctrlUser

        return when (style) {
            WidgetStyle.IPOD_COMPACT -> {
                val maxWheelByHeight = (innerH - 2f).coerceAtLeast(58f)
                val maxWheelByWidth = (innerW * 0.42f).coerceAtLeast(64f)
                val baseWheel = if (auto) min(maxWheelByHeight, maxWheelByWidth) else 100f
                val wheel = (baseWheel * elemUser).let {
                    if (auto) it.coerceIn(58f, min(maxWheelByHeight, maxWheelByWidth * 1.15f))
                    else it.coerceIn(56f, 190f)
                }
                val wheelTopMargin = if (innerH - wheel >= 18f) {
                    min(12f, (innerH - wheel) * 0.45f)
                } else {
                    0f
                }
                val wheelBtn = (wheel * 0.27f * ctrlUser).coerceIn(18f, wheel * 0.36f)
                val wheelCenter = (wheel * 0.34f).coerceIn(20f, wheel * 0.44f)
                val wheelMenuSp = (wheel * 0.082f * txtUser).coerceIn(6.5f, 14f)

                val lcdArtBase = if (auto) (innerH * 0.40f).coerceIn(32f, 84f) else 44f
                val art = (lcdArtBase * artUser).coerceIn(26f, (innerH * 0.56f).coerceAtLeast(34f))

                ComputedWidgetMetrics(
                    isTallLayout = false,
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
                val baseWheel = if (auto) {
                    min(innerH * 0.44f, innerW * 0.54f).coerceIn(76f, 188f)
                } else {
                    116f
                }
                val wheel = (baseWheel * elemUser).coerceIn(64f, 220f)
                val wheelBtn = (wheel * 0.27f * ctrlUser).coerceIn(20f, wheel * 0.36f)
                val wheelCenter = (wheel * 0.34f).coerceIn(22f, wheel * 0.44f)
                val wheelMenuSp = (wheel * 0.082f * txtUser).coerceIn(7f, 14f)

                val artBase = if (auto) (innerH * 0.22f).coerceIn(36f, 92f) else 48f
                val art = (artBase * artUser).coerceIn(30f, 130f)

                ComputedWidgetMetrics(
                    isTallLayout = true,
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
                    titleSp = (13.5f * textFactor).coerceIn(10f, 22f),
                    artistSp = (11f * textFactor).coerceIn(8.5f, 18f),
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.MODERN_ARTWORK -> {
                if (tall) {
                    // Vertical stacked hero card for square/tall widgets (e.g. 6x5 = 389x359 dp!)
                    val maxArtH = (innerH - 128f).coerceAtLeast(88f)
                    val baseArt = if (auto) min(maxArtH, innerW * 0.62f).coerceIn(92f, 220f) else 156f
                    val art = (baseArt * artUser).let {
                        if (auto) it.coerceIn(72f, min((innerH - 110f).coerceAtLeast(84f), innerW * 0.78f))
                        else it.coerceIn(64f, 260f)
                    }
                    val (play, skip, extra) = fitTransportRow(innerW, desiredBasePlay)

                    ComputedWidgetMetrics(
                        isTallLayout = true,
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
                        playButtonDp = play,
                        skipButtonDp = skip,
                        extraButtonDp = extra,
                        sourceBadgeDp = sourceBadge,
                        titleSp = (titleSp * 1.06f).coerceIn(11f, 25f),
                        artistSp = artistSp,
                        albumSp = albumSp,
                        timeSp = timeSp,
                        progressHeightDp = progressHeight
                    )
                } else {
                    // Compact/Medium horizontal card
                    val maxArt = min(innerH * 0.86f, innerW * 0.42f)
                    val baseArt = if (auto) maxArt.coerceIn(58f, 156f) else 92f
                    val art = (baseArt * artUser).let {
                        if (auto) it.coerceIn(48f, min(innerH * 0.92f, innerW * 0.46f))
                        else it.coerceIn(48f, 180f)
                    }
                    val rightColW = (innerW - art - 14f).coerceAtLeast(110f)
                    val (play, skip, extra) = fitTransportRow(rightColW, desiredBasePlay)

                    ComputedWidgetMetrics(
                        isTallLayout = false,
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
                        playButtonDp = play,
                        skipButtonDp = skip,
                        extraButtonDp = extra,
                        sourceBadgeDp = sourceBadge,
                        titleSp = titleSp,
                        artistSp = artistSp,
                        albumSp = albumSp,
                        timeSp = timeSp,
                        progressHeightDp = progressHeight
                    )
                }
            }

            WidgetStyle.VINYL_SIDE -> {
                if (tall) {
                    // Vertical stacked hero sleeve + spinning vinyl disc on top, controls below
                    val maxStageH = (innerH - 130f).coerceAtLeast(88f)
                    val baseSleeve = if (auto) min(maxStageH * 0.90f, innerW * 0.48f).coerceIn(84f, 176f) else 142f
                    val sleeve = (baseSleeve * artUser).coerceIn(64f, 200f)
                    val baseDisc = if (auto) min(maxStageH * 0.92f, innerW * 0.50f).coerceIn(88f, 182f) else 146f
                    val disc = (baseDisc * elemUser).coerceIn(68f, 210f)
                    val stageW = (sleeve + disc * 0.62f).coerceAtMost(innerW * 0.92f)
                    val stageH = maxOf(sleeve, disc) + 8f
                    val (play, skip, extra) = fitTransportRow(innerW, desiredBasePlay)

                    ComputedWidgetMetrics(
                        isTallLayout = true,
                        paddingH = padH,
                        paddingV = padV,
                        artworkDp = sleeve,
                        vinylDiscDp = disc,
                        vinylStageWidthDp = stageW,
                        vinylStageHeightDp = stageH,
                        vinylLabelDp = (disc * 0.38f).coerceIn(28f, 78f),
                        tonearmWidthDp = (disc * 0.44f).coerceIn(34f, 84f),
                        tonearmHeightDp = (disc * 0.76f).coerceIn(58f, 138f),
                        wheelDp = 0f,
                        wheelTopMarginDp = 0f,
                        wheelCenterDp = 0f,
                        wheelButtonDp = 0f,
                        wheelMenuSp = 0f,
                        reelDp = 0f,
                        playButtonDp = play,
                        skipButtonDp = skip,
                        extraButtonDp = extra,
                        sourceBadgeDp = sourceBadge,
                        titleSp = (titleSp * 1.06f).coerceIn(11f, 25f),
                        artistSp = artistSp,
                        albumSp = albumSp,
                        timeSp = timeSp,
                        progressHeightDp = progressHeight
                    )
                } else {
                    val maxStageH = min(innerH * 0.90f, innerW * 0.40f)
                    val baseSleeve = if (auto) (maxStageH * 0.88f).coerceIn(56f, 128f) else 84f
                    val sleeve = (baseSleeve * artUser).coerceIn(44f, 155f)
                    val baseDisc = if (auto) (maxStageH * 0.90f).coerceIn(58f, 132f) else 86f
                    val disc = (baseDisc * elemUser).coerceIn(48f, 160f)
                    val stageW = (sleeve + disc * 0.58f).coerceAtMost(innerW * 0.48f)
                    val stageH = maxOf(sleeve, disc) + 6f
                    val rightColW = (innerW - stageW - 12f).coerceAtLeast(110f)
                    val (play, skip, extra) = fitTransportRow(rightColW, desiredBasePlay)

                    ComputedWidgetMetrics(
                        isTallLayout = false,
                        paddingH = padH,
                        paddingV = padV,
                        artworkDp = sleeve,
                        vinylDiscDp = disc,
                        vinylStageWidthDp = stageW,
                        vinylStageHeightDp = stageH,
                        vinylLabelDp = (disc * 0.38f).coerceIn(22f, 64f),
                        tonearmWidthDp = (disc * 0.48f).coerceIn(26f, 68f),
                        tonearmHeightDp = (disc * 0.78f).coerceIn(42f, 110f),
                        wheelDp = 0f,
                        wheelTopMarginDp = 0f,
                        wheelCenterDp = 0f,
                        wheelButtonDp = 0f,
                        wheelMenuSp = 0f,
                        reelDp = 0f,
                        playButtonDp = play,
                        skipButtonDp = skip,
                        extraButtonDp = extra,
                        sourceBadgeDp = sourceBadge,
                        titleSp = titleSp,
                        artistSp = artistSp,
                        albumSp = albumSp,
                        timeSp = timeSp,
                        progressHeightDp = progressHeight
                    )
                }
            }

            WidgetStyle.VINYL_CENTER -> {
                val maxDiscH = (innerH - 118f).coerceAtLeast(68f)
                val baseDisc = if (auto) {
                    min(maxDiscH, innerW * 0.58f).coerceIn(72f, 210f)
                } else {
                    108f
                }
                val disc = (baseDisc * elemUser).coerceIn(60f, 240f)
                val label = (disc * 0.42f * artUser).coerceIn(26f, disc * 0.62f)
                val (play, skip, extra) = fitTransportRow(innerW, desiredBasePlay)

                ComputedWidgetMetrics(
                    isTallLayout = true,
                    paddingH = padH,
                    paddingV = padV,
                    artworkDp = label,
                    vinylDiscDp = disc,
                    vinylStageWidthDp = disc + disc * 0.28f,
                    vinylStageHeightDp = disc + 4f,
                    vinylLabelDp = label,
                    tonearmWidthDp = (disc * 0.42f).coerceIn(28f, 88f),
                    tonearmHeightDp = (disc * 0.78f).coerceIn(48f, 156f),
                    wheelDp = 0f,
                    wheelTopMarginDp = 0f,
                    wheelCenterDp = 0f,
                    wheelButtonDp = 0f,
                    wheelMenuSp = 0f,
                    reelDp = 0f,
                    playButtonDp = play,
                    skipButtonDp = skip,
                    extraButtonDp = extra,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.CASSETTE_RETRO -> {
                val artBase = if (auto) (innerH * 0.22f).coerceIn(32f, 72f) else 40f
                val art = (artBase * artUser).coerceIn(26f, 96f)
                val reelBase = if (auto) (innerH * 0.25f).coerceIn(30f, 76f) else 40f
                val reel = (reelBase * elemUser).coerceIn(24f, 94f)
                val (play, skip, extra) = fitTransportRow(innerW, desiredBasePlay)

                ComputedWidgetMetrics(
                    isTallLayout = true,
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
                    playButtonDp = play,
                    skipButtonDp = skip,
                    extraButtonDp = extra,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.CASSETTE_SIDE -> {
                // Retro cassette module on the left side, track info + progress + controls on the right
                val sideRatio = if (h >= 200f) 0.43f else 0.39f
                val sideWBase = if (auto) (innerW * sideRatio).coerceIn(106f, 184f) else 138f
                val sideW = (sideWBase * (0.65f + 0.35f * elemUser)).coerceIn(96f, innerW * 0.48f)
                val artBase = if (auto) min(innerH * 0.44f, sideW * 0.54f).coerceIn(32f, 92f) else 44f
                val art = (artBase * artUser).coerceIn(26f, min(innerH * 0.56f, sideW * 0.78f))
                val reelBase = if (auto) min(innerH * 0.32f, (sideW - 34f) * 0.46f).coerceIn(24f, 54f) else 34f
                val reel = (reelBase * elemUser).coerceIn(22f, min(innerH * 0.42f, (sideW - 24f) * 0.50f))
                val rightColW = (innerW - sideW - 12f).coerceAtLeast(110f)
                val (play, skip, extra) = fitTransportRow(rightColW, desiredBasePlay)

                ComputedWidgetMetrics(
                    isTallLayout = false,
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
                    cassetteSideWidthDp = sideW,
                    playButtonDp = play,
                    skipButtonDp = skip,
                    extraButtonDp = extra,
                    sourceBadgeDp = sourceBadge,
                    titleSp = titleSp,
                    artistSp = artistSp,
                    albumSp = albumSp,
                    timeSp = timeSp,
                    progressHeightDp = progressHeight
                )
            }

            WidgetStyle.CASSETTE_CENTER -> {
                // Center album cover photo flanked by spinning tape reels on left & right, controls cleanly below
                val isCompactHeight = h < 155f
                val reservedVertical = if (isCompactHeight) 62f else 124f
                val maxMiddleH = (innerH - reservedVertical).coerceAtLeast(38f)

                val baseArt = if (auto) min(maxMiddleH, innerW * 0.44f).coerceIn(38f, 168f) else 84f
                val art = (baseArt * artUser).let {
                    if (auto) it.coerceIn(34f, min(maxMiddleH * 1.06f, innerW * 0.54f))
                    else it.coerceIn(34f, 210f)
                }

                val maxReelByWidth = ((innerW - art - 32f) / 2f).coerceAtLeast(24f)
                val baseReel = if (auto) min(art * 0.56f, maxReelByWidth).coerceIn(26f, 78f) else 44f
                val reel = (baseReel * elemUser).coerceIn(22f, min(maxReelByWidth, 96f))

                val desiredPlay = if (isCompactHeight) min(desiredBasePlay, 35f * ctrlUser) else desiredBasePlay
                val (play, skip, extra) = fitTransportRow(innerW, desiredPlay)

                ComputedWidgetMetrics(
                    isTallLayout = !isCompactHeight,
                    paddingH = padH,
                    paddingV = if (isCompactHeight) padV.coerceAtMost(5f) else padV,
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
                    playButtonDp = play,
                    skipButtonDp = skip,
                    extraButtonDp = extra,
                    sourceBadgeDp = if (isCompactHeight) sourceBadge.coerceAtMost(26f) else sourceBadge,
                    titleSp = if (isCompactHeight) (11.5f * txtUser).coerceIn(9f, 16f) else (titleSp * 1.04f).coerceIn(11f, 24f),
                    artistSp = if (isCompactHeight) (9.5f * txtUser).coerceIn(7.5f, 14f) else artistSp,
                    albumSp = albumSp,
                    timeSp = if (isCompactHeight) (8f * txtUser).coerceIn(7f, 11f) else timeSp,
                    progressHeightDp = if (isCompactHeight) 3.5f else progressHeight
                )
            }

            WidgetStyle.ALBUM_POSTER -> {
                val (play, skip, extra) = fitTransportRow(innerW, desiredBasePlay * 1.08f)
                ComputedWidgetMetrics(
                    isTallLayout = true,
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
                    playButtonDp = play,
                    skipButtonDp = skip,
                    extraButtonDp = extra,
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
