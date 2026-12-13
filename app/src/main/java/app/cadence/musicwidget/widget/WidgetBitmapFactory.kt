package app.cadence.musicwidget.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import app.cadence.musicwidget.media.InstalledPlayersScanner
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import app.cadence.musicwidget.theme.ResolvedWidgetColors

object WidgetBitmapFactory {

    private fun dp(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    /**
     * Renders a crisp rounded widget background (or hardware chassis for iPod / Cassette).
     */
    fun createBackgroundBitmap(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        config: WidgetConfig,
        colors: ResolvedWidgetColors
    ): Bitmap {
        val w = widthPx.coerceIn(160, 960)
        val h = heightPx.coerceIn(120, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = dp(context, config.cornerRadiusDp.toFloat()).coerceAtMost(minOf(w, h) / 2f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())

        val baseColor = when (config.style) {
            WidgetStyle.IPOD_CLASSIC,
            WidgetStyle.IPOD_COMPACT,
            WidgetStyle.CASSETTE_RETRO,
            WidgetStyle.CASSETTE_SIDE,
            WidgetStyle.CASSETTE_CENTER -> colors.shellColor
            else -> colors.surface
        }

        val topTint = ColorUtils.blendARGB(baseColor, Color.WHITE, 0.08f)
        val bottomTint = ColorUtils.blendARGB(baseColor, Color.BLACK, 0.12f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), topTint, bottomTint, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        // Subtle style-specific craftsmanship details
        if (config.style == WidgetStyle.CASSETTE_RETRO ||
            config.style == WidgetStyle.CASSETTE_SIDE ||
            config.style == WidgetStyle.CASSETTE_CENTER
        ) {
            if (config.style == WidgetStyle.CASSETTE_RETRO) {
                // Recessed dark tape window across middle
                val winRect = RectF(w * 0.08f, h * 0.34f, w * 0.92f, h * 0.72f)
                val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.setAlphaComponent(Color.BLACK, 120)
                }
                canvas.drawRoundRect(winRect, dp(context, 10f), dp(context, 10f), winPaint)
            } else if (config.style == WidgetStyle.CASSETTE_CENTER) {
                // Wide recessed cassette window framing [Left Reel] [Center Photo] [Right Reel]
                val winRect = RectF(w * 0.06f, h * 0.24f, w * 0.94f, h * 0.72f)
                val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.setAlphaComponent(Color.BLACK, 118)
                }
                canvas.drawRoundRect(winRect, dp(context, 14f), dp(context, 14f), winPaint)
            }

            // Four tiny retro corner screws
            val screwPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(colors.textSecondary, 90)
            }
            val inset = dp(context, 9f)
            val sr = dp(context, 2.2f)
            canvas.drawCircle(inset, inset, sr, screwPaint)
            canvas.drawCircle(w - inset, inset, sr, screwPaint)
            canvas.drawCircle(inset, h - inset, sr, screwPaint)
            canvas.drawCircle(w - inset, h - inset, sr, screwPaint)
        }

        // Crisp subtle rim stroke so widget pops on both light and dark wallpapers
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(context, 1.2f)
            color = if (colors.isDark) {
                ColorUtils.setAlphaComponent(Color.WHITE, 34)
            } else {
                ColorUtils.setAlphaComponent(Color.BLACK, 28)
            }
        }
        val insetRect = RectF(1f, 1f, w - 1f, h - 1f)
        canvas.drawRoundRect(insetRect, radius, radius, strokePaint)

        return bmp
    }

    /**
     * Renders the recessed glossy LCD screen panel for the iPod Classic style.
     */
    fun createIpodScreenBitmap(
        context: Context,
        colors: ResolvedWidgetColors
    ): Bitmap {
        val w = 420
        val h = 210
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val r = dp(context, 10f)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())

        val topColor = ColorUtils.blendARGB(colors.surfaceElevated, 0xFF0A101E.toInt(), 0.55f)
        val botColor = ColorUtils.blendARGB(colors.surface, 0xFF070A12.toInt(), 0.65f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), topColor, botColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, r, r, fillPaint)

        // Classic subtle header divider line
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(colors.accent, 65)
        }
        canvas.drawRect(0f, 34f, w.toFloat(), 36f, headerPaint)

        // Recessed dark bezel border
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = ColorUtils.setAlphaComponent(Color.BLACK, 160)
        }
        canvas.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), r, r, bezelPaint)
        return bmp
    }

    /**
     * Renders the iconic tactile iPod Click Wheel with inner select button.
     */
    fun createIpodWheelBitmap(
        colors: ResolvedWidgetColors
    ): Bitmap {
        val size = 240
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val outerR = size * 0.47f
        val innerR = size * 0.18f

        // Outer wheel disc
        val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.wheelColor
        }
        canvas.drawCircle(cx, cy, outerR, wheelPaint)

        // Subtle tactile ring rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = ColorUtils.setAlphaComponent(Color.BLACK, 48)
        }
        canvas.drawCircle(cx, cy, outerR - 1.5f, rimPaint)

        // Center select button recessed into chassis color
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(colors.shellSecondary, 255)
        }
        canvas.drawCircle(cx, cy, innerR, centerPaint)
        canvas.drawCircle(cx, cy, innerR, rimPaint)

        return bmp
    }

    /**
     * Renders rounded square album cover art (or an atmospheric gradient placeholder if null).
     */
    fun createRoundedArtworkBitmap(
        context: Context,
        source: Bitmap?,
        sizePx: Int,
        cornerRadiusDp: Int,
        accentColor: Int,
        surfaceColor: Int
    ): Bitmap {
        val size = sizePx.coerceIn(72, 512)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val radius = dp(context, cornerRadiusDp.toFloat()).coerceAtMost(size / 2f)

        val clipPath = Path().apply {
            addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        if (source != null && !source.isRecycled) {
            drawCenterCropped(canvas, source, size, size)
        } else {
            drawPlaceholderArt(canvas, size, size, accentColor, surfaceColor)
        }
        canvas.restore()

        // Delicate border stroke
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = ColorUtils.setAlphaComponent(Color.WHITE, 38)
        }
        canvas.drawRoundRect(RectF(1f, 1f, size - 1f, size - 1f), radius, radius, borderPaint)
        return out
    }

    /**
     * Renders circular vinyl center label with album artwork, label trim ring, and center spindle hole.
     */
    fun createVinylCenterLabelBitmap(
        source: Bitmap?,
        sizePx: Int,
        accentColor: Int,
        surfaceColor: Int
    ): Bitmap {
        val size = sizePx.coerceIn(64, 240)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cx = size / 2f
        val cy = size / 2f
        val radius = size * 0.48f

        val clipPath = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        if (source != null && !source.isRecycled) {
            drawCenterCropped(canvas, source, size, size)
        } else {
            drawPlaceholderArt(canvas, size, size, accentColor, surfaceColor)
        }
        canvas.restore()

        // Crisp paper label rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = ColorUtils.setAlphaComponent(Color.WHITE, 120)
        }
        canvas.drawCircle(cx, cy, radius - 1f, rimPaint)

        // Metallic spindle ring + center hole
        val spindleRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD9E2EC.toInt()
        }
        val spindleHole = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0E1015.toInt()
        }
        canvas.drawCircle(cx, cy, size * 0.11f, spindleRing)
        canvas.drawCircle(cx, cy, size * 0.065f, spindleHole)
        return out
    }

    /**
     * Renders a sleek turntable tonearm in either engaged (playing) or parked (paused) position.
     */
    fun createTonearmBitmap(
        isPlaying: Boolean,
        accentColor: Int
    ): Bitmap {
        val w = 110
        val h = 190
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val pivotX = w * 0.68f
        val pivotY = h * 0.16f

        // Pivot housing
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF28303E.toInt() }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0xFFB8C5D6.toInt()
        }
        canvas.drawCircle(pivotX, pivotY, 17f, basePaint)
        canvas.drawCircle(pivotX, pivotY, 17f, ringPaint)

        canvas.save()
        val angle = if (isPlaying) 24f else 2f
        canvas.rotate(angle, pivotX, pivotY)

        // Tonearm shaft
        val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E8F0.toInt()
            strokeWidth = 6.5f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val armPath = Path().apply {
            moveTo(pivotX, pivotY)
            lineTo(pivotX, h * 0.68f)
            lineTo(pivotX - 15f, h * 0.82f)
        }
        canvas.drawPath(armPath, armPaint)

        // Cartridge head + subtle accent stylus indicator
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF181D26.toInt() }
        canvas.drawRoundRect(
            RectF(pivotX - 24f, h * 0.77f, pivotX - 6f, h * 0.90f),
            4f, 4f, headPaint
        )
        val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(pivotX - 15f, h * 0.87f, 3.2f, tipPaint)
        canvas.restore()

        // Center pivot pin
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8F0.toInt() }
        canvas.drawCircle(pivotX, pivotY, 6f, pinPaint)

        return bmp
    }

    /**
     * Renders the Full-Bleed Poster backdrop: edge-to-edge album art with rounded corners and
     * a smooth cinematic bottom scrim so overlaid text & buttons stay super crisp.
     */
    fun createPosterBackdropBitmap(
        context: Context,
        source: Bitmap?,
        widthPx: Int,
        heightPx: Int,
        config: WidgetConfig,
        colors: ResolvedWidgetColors
    ): Bitmap {
        val w = widthPx.coerceIn(220, 640)
        val h = heightPx.coerceIn(180, 640)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val radius = dp(context, config.cornerRadiusDp.toFloat()).coerceAtMost(minOf(w, h) / 2f)

        val clipPath = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        if (source != null && !source.isRecycled) {
            drawCenterCropped(canvas, source, w, h)
        } else {
            drawPlaceholderArt(canvas, w, h, colors.accent, colors.surface)
        }

        // Top subtle vignette (for source pill contrast) + smooth bottom readability scrim
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    Color.argb(95, 8, 10, 14),
                    Color.argb(25, 8, 10, 14),
                    Color.argb(155, 8, 10, 14),
                    Color.argb(232, 8, 10, 14)
                ),
                floatArrayOf(0f, 0.25f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrimPaint)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(context, 1.2f)
            color = ColorUtils.setAlphaComponent(Color.WHITE, 46)
        }
        canvas.drawRoundRect(RectF(1f, 1f, w - 1f, h - 1f), radius, radius, borderPaint)
        return out
    }

    /**
     * Renders the top-right Source Switcher button:
     * - In AUTO mode: renders the unmistakable Auto icon (ic_auto_mode) on a crisp circular badge
     *   so Auto mode is immediately obvious at a glance.
     * - In PINNED mode: renders the locked music app's real launcher icon (e.g., Nori, Spotify)
     *   framed by an accent lock ring + corner lock dot.
     */
    fun createSourceBadgeBitmap(
        context: Context,
        packageName: String?,
        isAutoMode: Boolean,
        colors: ResolvedWidgetColors
    ): Bitmap {
        val size = 104
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cx = size / 2f
        val cy = size / 2f
        val outerR = size * 0.45f

        if (isAutoMode) {
            // Theme-matched circular backing with crisp tinted Auto (left-bars) icon
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(colors.surfaceElevated, 238)
            }
            canvas.drawCircle(cx, cy, outerR, bgPaint)

            val autoBmp = android.graphics.BitmapFactory.decodeResource(
                context.resources,
                app.cadence.musicwidget.R.drawable.ic_auto_mode
            )
            if (autoBmp != null && !autoBmp.isRecycled) {
                val iconR = size * 0.27f
                val dst = RectF(cx - iconR, cy - iconR, cx + iconR, cy + iconR)
                val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = android.graphics.PorterDuffColorFilter(
                        colors.textPrimary,
                        PorterDuff.Mode.SRC_IN
                    )
                }
                canvas.drawBitmap(autoBmp, null, dst, iconPaint)
                autoBmp.recycle()
            }

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                color = ColorUtils.setAlphaComponent(colors.accent, 215)
            }
            canvas.drawCircle(cx, cy, outerR - 1.5f, ringPaint)
            return out
        }

        // PINNED mode: show the specific locked app's real launcher icon + accent lock ring
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(colors.surfaceElevated, 238)
        }
        canvas.drawCircle(cx, cy, outerR, bgPaint)

        val appIcon = packageName?.let { InstalledPlayersScanner.loadAppIconBitmap(context, it, 76) }
        if (appIcon != null && !appIcon.isRecycled) {
            val iconR = size * 0.35f
            val clipPath = Path().apply { addCircle(cx, cy, iconR, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            val dst = RectF(cx - iconR, cy - iconR, cx + iconR, cy + iconR)
            canvas.drawBitmap(appIcon, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            color = colors.accent
        }
        canvas.drawCircle(cx, cy, outerR - 2f, ringPaint)

        // Small bottom-right lock dot indicating pinned source
        val dotX = size * 0.79f
        val dotY = size * 0.79f
        val dotR = size * 0.15f
        val dotBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.accent }
        val dotBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.WHITE
        }
        canvas.drawCircle(dotX, dotY, dotR, dotBg)
        canvas.drawCircle(dotX, dotY, dotR, dotBorder)

        return out
    }

    private fun drawCenterCropped(canvas: Canvas, src: Bitmap, dstW: Int, dstH: Int) {
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val dstRatio = dstW.toFloat() / dstH.toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (src.height * dstRatio).toInt()
            val left = (src.width - cropW) / 2
            Rect(left, 0, left + cropW, src.height)
        } else {
            val cropH = (src.width / dstRatio).toInt()
            val top = (src.height - cropH) / 2
            Rect(0, top, src.width, top + cropH)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, srcRect, Rect(0, 0, dstW, dstH), paint)
    }

    private fun drawPlaceholderArt(
        canvas: Canvas,
        w: Int,
        h: Int,
        accentColor: Int,
        surfaceColor: Int
    ) {
        val c1 = ColorUtils.blendARGB(ColorUtils.setAlphaComponent(surfaceColor, 255), accentColor, 0.42f)
        val c2 = ColorUtils.blendARGB(ColorUtils.setAlphaComponent(surfaceColor, 255), Color.BLACK, 0.35f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle minimal concentric vinyl emblem
        val cx = w / 2f
        val cy = h / 2f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = ColorUtils.setAlphaComponent(Color.WHITE, 60)
        }
        canvas.drawCircle(cx, cy, minOf(w, h) * 0.28f, ringPaint)
        canvas.drawCircle(cx, cy, minOf(w, h) * 0.16f, ringPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(Color.WHITE, 140)
        }
        canvas.drawCircle(cx, cy, minOf(w, h) * 0.055f, dotPaint)
    }
}
