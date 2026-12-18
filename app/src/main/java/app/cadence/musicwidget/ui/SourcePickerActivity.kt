package app.cadence.musicwidget.ui

import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.media.MediaStateRepository
import app.cadence.musicwidget.model.SourceSelectionMode
import app.cadence.musicwidget.theme.ThemeEngine
import app.cadence.musicwidget.ui.theme.CadenceAppTheme
import app.cadence.musicwidget.widget.CadenceWidgetUpdater

/**
 * Lightweight translucent dialog launched when the user taps the top-right source button
 * on a home screen widget configured for Quick Picker mode.
 */
class SourcePickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            SettingsRepository.GLOBAL_WIDGET_ID
        )
        val settingsRepo = SettingsRepository.getInstance(this)
        val mediaRepo = MediaStateRepository.getInstance(this)

        setContent {
            val settings by settingsRepo.settings.collectAsState()
            val activeSessions by mediaRepo.activeSessions.collectAsState()
            val cachedTracks by mediaRepo.cachedTracks.collectAsState()
            val config = if (appWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
                settings.globalConfig
            } else {
                settingsRepo.getConfigForWidget(appWidgetId)
            }
            val target = mediaRepo.resolveForConfig(config)
            val art = remember(target.effectivePackageName, target.track?.artVersion) {
                mediaRepo.getAlbumArt(target.effectivePackageName)
            }
            val colors = remember(config, art) { ThemeEngine.resolveColors(this, config, art) }

            CadenceAppTheme(colors = colors) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finish() }
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(bottom = 12.dp)
                    ) {
                        SourcePickerContent(
                            currentMode = config.sourceMode,
                            currentPinnedPackage = config.pinnedPackageName,
                            activePackages = activeSessions.keys,
                            cachedPackages = cachedTracks.keys,
                            favoritePackages = settings.favoritePlayerPackages.toSet(),
                            appFilterMode = settings.appFilterMode,
                            excludedPackages = settings.excludedPackages,
                            includedPackages = settings.includedPackages,
                            onSelectAuto = {
                                settingsRepo.setWidgetSource(appWidgetId, SourceSelectionMode.AUTO, null)
                                CadenceWidgetUpdater.updateAllWidgets(this@SourcePickerActivity)
                                finish()
                            },
                            onSelectPackage = { pkg ->
                                settingsRepo.ensurePackageAllowed(pkg)
                                settingsRepo.ensureFavoritePlayer(pkg)
                                settingsRepo.setWidgetSource(appWidgetId, SourceSelectionMode.PINNED, pkg)
                                mediaRepo.refreshLiveArtIfAvailable(pkg)
                                CadenceWidgetUpdater.updateAllWidgets(this@SourcePickerActivity)
                                finish()
                            },
                            onToggleFavorite = { pkg ->
                                settingsRepo.toggleFavoritePlayer(pkg)
                            },
                            onToggleAppAllowed = { pkg, allowed ->
                                settingsRepo.setPackageAllowed(pkg, allowed)
                                if (!allowed) {
                                    mediaRepo.removeCachedTrack(pkg)
                                } else {
                                    mediaRepo.refreshLiveArtIfAvailable(pkg)
                                }
                                CadenceWidgetUpdater.updateAllWidgets(this@SourcePickerActivity)
                            }
                        )
                    }
                }
            }
        }
    }
}
