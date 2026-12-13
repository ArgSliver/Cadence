package app.cadence.musicwidget.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import app.cadence.musicwidget.model.FontStyleOption
import app.cadence.musicwidget.theme.ResolvedWidgetColors

fun FontStyleOption.toFontFamily(): FontFamily = when (this) {
    FontStyleOption.DEFAULT -> FontFamily.SansSerif
    FontStyleOption.ROUNDED -> FontFamily.SansSerif
    FontStyleOption.SERIF -> FontFamily.Serif
    FontStyleOption.MONOSPACE -> FontFamily.Monospace
}

@Composable
fun CadenceAppTheme(
    colors: ResolvedWidgetColors,
    content: @Composable () -> Unit
) {
    val accent = Color(colors.accent)
    val onAccent = Color(colors.onAccent)
    val surface = Color(colors.surface or 0xFF000000.toInt())
    val elevated = Color(colors.surfaceElevated or 0xFF000000.toInt())
    val textPri = Color(colors.textPrimary)
    val textSec = Color(colors.textSecondary)

    val scheme = if (colors.isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            background = surface,
            onBackground = textPri,
            surface = elevated,
            onSurface = textPri,
            surfaceVariant = elevated,
            onSurfaceVariant = textSec,
            outline = textSec.copy(alpha = 0.28f)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = accent,
            background = surface,
            onBackground = textPri,
            surface = elevated,
            onSurface = textPri,
            surfaceVariant = elevated,
            onSurfaceVariant = textSec,
            outline = textSec.copy(alpha = 0.28f)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
