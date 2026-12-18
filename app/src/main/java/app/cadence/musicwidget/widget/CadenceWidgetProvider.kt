package app.cadence.musicwidget.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.cadence.musicwidget.MainActivity
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.media.MediaStateRepository
import app.cadence.musicwidget.media.SourceResolver
import app.cadence.musicwidget.model.ArtworkTapAction
import app.cadence.musicwidget.ui.SourcePickerActivity

class CadenceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            CadenceWidgetUpdater.updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        CadenceWidgetUpdater.updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val settingsRepo = SettingsRepository.getInstance(context)
        for (id in appWidgetIds) {
            settingsRepo.clearWidgetOverride(id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val settingsRepo = SettingsRepository.getInstance(context)
        val mediaRepo = MediaStateRepository.getInstance(context)
        val config = settingsRepo.getConfigForWidget(appWidgetId)

        when (action) {
            ACTION_PLAY_PAUSE -> {
                mediaRepo.togglePlayPause(config)
                refreshSingle(context, appWidgetId)
            }
            ACTION_NEXT -> {
                mediaRepo.skipNext(config)
            }
            ACTION_PREV -> {
                mediaRepo.skipPrevious(config)
            }
            ACTION_SEEK_BACK -> {
                mediaRepo.seekBy(config, -10_000L)
                refreshSingle(context, appWidgetId)
            }
            ACTION_SEEK_FORWARD -> {
                mediaRepo.seekBy(config, 10_000L)
                refreshSingle(context, appWidgetId)
            }
            ACTION_CYCLE_SOURCE -> {
                val currentSettings = settingsRepo.settings.value
                val candidates = SourceResolver.buildCycleCandidates(
                    activePackages = mediaRepo.activeSessions.value.keys,
                    favoritePackages = currentSettings.favoritePlayerPackages,
                    cachedPackages = mediaRepo.cachedTracks.value.keys,
                    allowedPredicate = { pkg -> currentSettings.isPackageInSwitcher(pkg) }
                )
                val (nextMode, nextPkg) = SourceResolver.nextSourceState(
                    currentMode = config.sourceMode,
                    currentPinnedPackage = config.pinnedPackageName,
                    candidates = candidates
                )
                settingsRepo.setWidgetSource(appWidgetId, nextMode, nextPkg)
                refreshSingle(context, appWidgetId)
            }
            ACTION_OPEN_PICKER -> {
                val pickerIntent = Intent(context, SourcePickerActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                context.startActivity(pickerIntent)
            }
            ACTION_ART_TAP -> {
                when (config.artworkTapAction) {
                    ArtworkTapAction.OPEN_SOURCE_APP -> {
                        val targetPkg = mediaRepo.resolveForConfig(config).effectivePackageName
                        if (targetPkg != null) {
                            mediaRepo.launchApp(targetPkg)
                        } else {
                            openMainApp(context)
                        }
                    }
                    ArtworkTapAction.OPEN_CADENCE_FULLSCREEN -> openMainApp(context)
                    ArtworkTapAction.TOGGLE_PLAY_PAUSE -> {
                        mediaRepo.togglePlayPause(config)
                        refreshSingle(context, appWidgetId)
                    }
                    ArtworkTapAction.CYCLE_STYLE -> {
                        settingsRepo.cycleWidgetStyle(appWidgetId)
                        refreshSingle(context, appWidgetId)
                    }
                }
            }
            ACTION_CYCLE_STYLE -> {
                settingsRepo.cycleWidgetStyle(appWidgetId)
                refreshSingle(context, appWidgetId)
            }
            ACTION_OPEN_APP -> {
                openMainApp(context)
            }
            ACTION_OPEN_CURRENT_APP -> {
                if (!MediaStateRepository.isNotificationListenerEnabled(context)) {
                    openMainApp(context)
                } else {
                    val currentSettings = settingsRepo.settings.value
                    val targetPkg = mediaRepo.resolveForConfig(config).effectivePackageName
                        ?: mediaRepo.activeSessions.value.values
                            .filter { currentSettings.isPackageAllowed(it.packageName) }
                            .sortedByDescending { if (it.isPlaying) Long.MAX_VALUE else it.lastUpdatedWallMs }
                            .firstOrNull()?.packageName
                    if (!targetPkg.isNullOrBlank()) {
                        mediaRepo.launchApp(targetPkg)
                    } else {
                        openMainApp(context)
                    }
                }
            }
        }
    }

    private fun refreshSingle(context: Context, appWidgetId: Int) {
        CadenceWidgetUpdater.updateWidget(
            context,
            AppWidgetManager.getInstance(context),
            appWidgetId
        )
    }

    private fun openMainApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "app.cadence.musicwidget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "app.cadence.musicwidget.ACTION_NEXT"
        const val ACTION_PREV = "app.cadence.musicwidget.ACTION_PREV"
        const val ACTION_SEEK_BACK = "app.cadence.musicwidget.ACTION_SEEK_BACK"
        const val ACTION_SEEK_FORWARD = "app.cadence.musicwidget.ACTION_SEEK_FORWARD"
        const val ACTION_CYCLE_SOURCE = "app.cadence.musicwidget.ACTION_CYCLE_SOURCE"
        const val ACTION_OPEN_PICKER = "app.cadence.musicwidget.ACTION_OPEN_PICKER"
        const val ACTION_ART_TAP = "app.cadence.musicwidget.ACTION_ART_TAP"
        const val ACTION_CYCLE_STYLE = "app.cadence.musicwidget.ACTION_CYCLE_STYLE"
        const val ACTION_OPEN_APP = "app.cadence.musicwidget.ACTION_OPEN_APP"
        const val ACTION_OPEN_CURRENT_APP = "app.cadence.musicwidget.ACTION_OPEN_CURRENT_APP"
    }
}
