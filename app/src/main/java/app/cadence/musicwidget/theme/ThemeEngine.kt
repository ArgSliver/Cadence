package app.cadence.musicwidget.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import app.cadence.musicwidget.model.HardwareFinish
import app.cadence.musicwidget.model.ThemePreset
import app.cadence.musicwidget.model.WidgetConfig

data class ResolvedWidgetColors(
    val surface: Int,
    val surfaceElevated: Int,
    val accent: Int,
    val onAccent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val progressTrack: Int,
    val controlBackground: Int,
    val shellColor: Int,
    val shellSecondary: Int,
    val wheelColor: Int,
    val wheelIconTint: Int,
    val isDark: Boolean
)

object ThemeEngine {

    fun resolveColors(
        context: Context,
        config: WidgetConfig,
        albumArt: Bitmap?
    ): ResolvedWidgetColors {
        val base = when (config.themePreset) {
            ThemePreset.ALBUM_DYNAMIC -> resolveAlbumDynamic(albumArt)
            ThemePreset.MATERIAL_YOU -> resolveMaterialYou(context)
            ThemePreset.AMOLED -> palette(
                surface = 0xFF000000.toInt(),
                elevated = 0xFF12141A.toInt(),
                accent = 0xFF38BDF8.toInt(),
                textPrimary = 0xFFFFFFFF.toInt(),
                textSecondary = 0xFF94A3B8.toInt(),
                isDark = true
            )
            ThemePreset.NORD -> palette(
                surface = 0xFF242933.toInt(),
                elevated = 0xFF2E3440.toInt(),
                accent = 0xFF88C0D0.toInt(),
                textPrimary = 0xFFECEFF4.toInt(),
                textSecondary = 0xFFD8DEE9.toInt(),
                isDark = true
            )
            ThemePreset.CATPPUCCIN -> palette(
                surface = 0xFF1E1E2E.toInt(),
                elevated = 0xFF313244.toInt(),
                accent = 0xFFCBA6F7.toInt(),
                textPrimary = 0xFFCDD6F4.toInt(),
                textSecondary = 0xFFA6ADC8.toInt(),
                isDark = true
            )
            ThemePreset.GRUVBOX -> palette(
                surface = 0xFF282828.toInt(),
                elevated = 0xFF3C3836.toInt(),
                accent = 0xFFFE8019.toInt(),
                textPrimary = 0xFFFBF1C7.toInt(),
                textSecondary = 0xFFD5C4A1.toInt(),
                isDark = true
            )
            ThemePreset.TOKYO_NIGHT -> palette(
                surface = 0xFF1A1B26.toInt(),
                elevated = 0xFF24283B.toInt(),
                accent = 0xFF7AA2F7.toInt(),
                textPrimary = 0xFFC0CAF5.toInt(),
                textSecondary = 0xFF9AA5CE.toInt(),
                isDark = true
            )
            ThemePreset.PAPER_LIGHT -> palette(
                surface = 0xFFF5F3EE.toInt(),
                elevated = 0xFFE8E3D9.toInt(),
                accent = 0xFFD95D39.toInt(),
                textPrimary = 0xFF171A21.toInt(),
                textSecondary = 0xFF565E6D.toInt(),
                isDark = false
            )
            ThemePreset.CUSTOM -> {
                val surf = config.customSurfaceColor.toInt()
                val dark = ColorUtils.calculateLuminance(surf) < 0.45
                val elevated = if (dark) {
                    ColorUtils.blendARGB(surf, Color.WHITE, 0.10f)
                } else {
                    ColorUtils.blendARGB(surf, Color.BLACK, 0.07f)
                }
                palette(
                    surface = surf,
                    elevated = elevated,
                    accent = config.customAccentColor.toInt(),
                    textPrimary = config.customTextPrimaryColor.toInt(),
                    textSecondary = config.customTextSecondaryColor.toInt(),
                    isDark = dark
                )
            }
        }

        val alphaInt = (config.backgroundOpacity.coerceIn(0f, 1f) * 255f).toInt()
        val surfaceWithAlpha = ColorUtils.setAlphaComponent(base.surface, alphaInt)

        val finish = config.hardwareFinish
        val shellColor: Int
        val shellSecondary: Int
        val wheelColor: Int
        val wheelIconTint: Int
        if (finish == HardwareFinish.SYNC_THEME) {
            shellColor = base.surface
            shellSecondary = base.surfaceElevated
            wheelColor = if (base.isDark) {
                ColorUtils.blendARGB(base.surface, Color.WHITE, 0.14f)
            } else {
                ColorUtils.blendARGB(base.surface, Color.WHITE, 0.65f)
            }
            wheelIconTint = base.textPrimary
        } else {
            shellColor = finish.shellColor.toInt()
            shellSecondary = finish.shellSecondaryColor.toInt()
            wheelColor = finish.wheelColor.toInt()
            val wheelIsDark = ColorUtils.calculateLuminance(wheelColor) < 0.45
            wheelIconTint = if (wheelIsDark) 0xFFF1F5F9.toInt() else 0xFF1E293B.toInt()
        }

        return base.copy(
            surface = surfaceWithAlpha,
            shellColor = ColorUtils.setAlphaComponent(shellColor, alphaInt),
            shellSecondary = shellSecondary,
            wheelColor = wheelColor,
            wheelIconTint = wheelIconTint
        )
    }

    private fun resolveAlbumDynamic(albumArt: Bitmap?): ResolvedWidgetColors {
        if (albumArt == null || albumArt.isRecycled) {
            return palette(
                surface = 0xFF171B26.toInt(),
                elevated = 0xFF23293A.toInt(),
                accent = 0xFFFF6B4A.toInt(),
                textPrimary = 0xFFF8FAFC.toInt(),
                textSecondary = 0xFFA2AFC4.toInt(),
                isDark = true
            )
        }
        val p = Palette.from(albumArt).maximumColorCount(12).generate()
        val rawBg = p.getDarkMutedColor(
            p.getDarkVibrantColor(
                p.getDominantColor(0xFF181C26.toInt())
            )
        )
        // Ensure rich dark legibility so text always pops nicely
        val surface = if (ColorUtils.calculateLuminance(rawBg) > 0.22) {
            ColorUtils.blendARGB(rawBg, 0xFF0E1016.toInt(), 0.58f)
        } else {
            ColorUtils.blendARGB(rawBg, 0xFF0B0D12.toInt(), 0.20f)
        }
        val elevated = ColorUtils.blendARGB(surface, Color.WHITE, 0.11f)

        val rawAccent = p.getVibrantColor(
            p.getLightVibrantColor(
                p.getLightMutedColor(0xFFFF6B4A.toInt())
            )
        )
        // Boost accent lightness if too dark against surface
        val accent = ensureContrast(rawAccent, surface, minRatio = 3.2)

        return palette(
            surface = surface,
            elevated = elevated,
            accent = accent,
            textPrimary = 0xFFF8FAFC.toInt(),
            textSecondary = ColorUtils.blendARGB(0xFFF8FAFC.toInt(), accent, 0.22f)
                .let { ColorUtils.setAlphaComponent(it, 200) },
            isDark = true
        )
    }

    private fun resolveMaterialYou(context: Context): ResolvedWidgetColors {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val res = context.resources
            val surf = res.getColor(android.R.color.system_neutral1_900, context.theme)
            val elevated = res.getColor(android.R.color.system_neutral1_800, context.theme)
            val accent = res.getColor(android.R.color.system_accent1_200, context.theme)
            val textPri = res.getColor(android.R.color.system_neutral1_50, context.theme)
            val textSec = res.getColor(android.R.color.system_neutral2_300, context.theme)
            return palette(surf, elevated, accent, textPri, textSec, isDark = true)
        }
        return palette(
            surface = 0xFF191C22.toInt(),
            elevated = 0xFF252A34.toInt(),
            accent = 0xFF7DD3FC.toInt(),
            textPrimary = 0xFFF8FAFC.toInt(),
            textSecondary = 0xFFA5B4CB.toInt(),
            isDark = true
        )
    }

    private fun ensureContrast(foreground: Int, background: Int, minRatio: Double): Int {
        var candidate = foreground
        val bgOpaque = ColorUtils.setAlphaComponent(background, 255)
        for (i in 0 until 6) {
            if (ColorUtils.calculateContrast(ColorUtils.setAlphaComponent(candidate, 255), bgOpaque) >= minRatio) {
                return candidate
            }
            candidate = ColorUtils.blendARGB(candidate, Color.WHITE, 0.22f)
        }
        return candidate
    }

    private fun palette(
        surface: Int,
        elevated: Int,
        accent: Int,
        textPrimary: Int,
        textSecondary: Int,
        isDark: Boolean
    ): ResolvedWidgetColors {
        val onAccent = if (ColorUtils.calculateLuminance(accent) > 0.45) {
            0xFF101319.toInt()
        } else {
            0xFFFFFFFF.toInt()
        }
        val progressTrack = if (isDark) {
            ColorUtils.setAlphaComponent(textPrimary, 48)
        } else {
            ColorUtils.setAlphaComponent(textPrimary, 36)
        }
        val controlBg = if (isDark) {
            ColorUtils.setAlphaComponent(Color.WHITE, 24)
        } else {
            ColorUtils.setAlphaComponent(Color.BLACK, 18)
        }
        return ResolvedWidgetColors(
            surface = surface,
            surfaceElevated = elevated,
            accent = accent,
            onAccent = onAccent,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            progressTrack = progressTrack,
            controlBackground = controlBg,
            shellColor = surface,
            shellSecondary = elevated,
            wheelColor = elevated,
            wheelIconTint = textPrimary,
            isDark = isDark
        )
    }
}
