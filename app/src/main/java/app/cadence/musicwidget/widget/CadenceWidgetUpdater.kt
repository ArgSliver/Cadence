package app.cadence.musicwidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import app.cadence.musicwidget.MainActivity
import app.cadence.musicwidget.R
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.media.MediaStateRepository
import app.cadence.musicwidget.media.SourceResolver
import app.cadence.musicwidget.model.ArtworkTapAction
import app.cadence.musicwidget.model.ExtraButtonAction
import app.cadence.musicwidget.model.SourceButtonAction
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import app.cadence.musicwidget.theme.ResolvedWidgetColors
import app.cadence.musicwidget.theme.ThemeEngine
import app.cadence.musicwidget.ui.SourcePickerActivity

object CadenceWidgetUpdater {

    fun getWidgetIds(context: Context): IntArray {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getAppWidgetIds(ComponentName(context, CadenceWidgetProvider::class.java))
    }

    fun hasActiveWidgets(context: Context): Boolean = getWidgetIds(context).isNotEmpty()

    fun updateAllWidgets(context: Context) {
        val ids = getWidgetIds(context)
        if (ids.isEmpty()) return
        val manager = AppWidgetManager.getInstance(context)
        for (widgetId in ids) {
            updateWidget(context, manager, widgetId)
        }
    }

    fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val settingsRepo = SettingsRepository.getInstance(context)
        val mediaRepo = MediaStateRepository.getInstance(context)
        val config = settingsRepo.getConfigForWidget(appWidgetId)
        val target = mediaRepo.resolveForConfig(config)
        val track = target.track
        val albumArt = mediaRepo.getAlbumArt(target.effectivePackageName)
        val colors = ThemeEngine.resolveColors(context, config, albumArt)

        // Measure true widget dimensions in dp & compute auto + manual per-part scaling metrics
        val bounds = WidgetScaler.readWidgetBounds(context, appWidgetId)
        val metrics = WidgetScaler.computeMetrics(config.style, bounds.widthDp, bounds.heightDp, config)

        val layoutRes = resolveLayoutRes(config.style, metrics.isTallLayout)
        val rv = RemoteViews(context.packageName, layoutRes)

        val density = context.resources.displayMetrics.density
        val bgWidthPx = (bounds.widthDp * density).toInt()
        val bgHeightPx = (bounds.heightDp * density).toInt()
        val artRenderPx = (metrics.artworkDp * density).toInt().coerceIn(96, 512)

        // 1. Background / Chassis / Full-Bleed Poster Backdrop
        if (config.style == WidgetStyle.ALBUM_POSTER) {
            val posterBmp = WidgetBitmapFactory.createPosterBackdropBitmap(
                context = context,
                source = albumArt,
                widthPx = bgWidthPx,
                heightPx = bgHeightPx,
                config = config,
                colors = colors
            )
            rv.setImageViewBitmap(R.id.widget_bg, posterBmp)
        } else {
            val bgBmp = WidgetBitmapFactory.createBackgroundBitmap(
                context = context,
                widthPx = bgWidthPx,
                heightPx = bgHeightPx,
                config = config,
                colors = colors
            )
            rv.setImageViewBitmap(R.id.widget_bg, bgBmp)
        }

        // Apply dynamic container padding & element sizes (API 31+ layout sizing + API 26+ padding/text)
        applyDynamicScaling(context, rv, config.style, metrics)

        // 2. Style-Specific Visuals (Vinyl spin, Tonearm, iPod LCD/Click Wheel, Cassette Reels)
        val isPlaying = track?.isPlaying == true
        when (config.style) {
            WidgetStyle.VINYL_SIDE -> {
                val sleeveBmp = WidgetBitmapFactory.createRoundedArtworkBitmap(
                    context = context,
                    source = albumArt,
                    sizePx = artRenderPx,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    accentColor = colors.accent,
                    surfaceColor = colors.surface
                )
                rv.setImageViewBitmap(R.id.art_primary, sleeveBmp)

                val labelBmp = WidgetBitmapFactory.createVinylCenterLabelBitmap(
                    source = albumArt,
                    sizePx = (metrics.vinylLabelDp * density).toInt().coerceIn(72, 240),
                    accentColor = colors.accent,
                    surfaceColor = colors.surface
                )
                rv.setImageViewBitmap(R.id.vinyl_label, labelBmp)

                val shouldSpin = isPlaying && config.enableWidgetSpin
                rv.setViewVisibility(R.id.vinyl_spinner, if (shouldSpin) View.VISIBLE else View.GONE)
                rv.setViewVisibility(R.id.vinyl_static, if (shouldSpin) View.GONE else View.VISIBLE)

                if (config.showTonearm) {
                    rv.setViewVisibility(R.id.vinyl_tonearm, View.VISIBLE)
                    rv.setImageViewBitmap(
                        R.id.vinyl_tonearm,
                        WidgetBitmapFactory.createTonearmBitmap(isPlaying, colors.accent)
                    )
                } else {
                    rv.setViewVisibility(R.id.vinyl_tonearm, View.GONE)
                }
            }

            WidgetStyle.VINYL_CENTER -> {
                val labelBmp = WidgetBitmapFactory.createVinylCenterLabelBitmap(
                    source = albumArt,
                    sizePx = (metrics.vinylLabelDp * density).toInt().coerceIn(84, 240),
                    accentColor = colors.accent,
                    surfaceColor = colors.surface
                )
                rv.setImageViewBitmap(R.id.art_primary, labelBmp)

                val shouldSpin = isPlaying && config.enableWidgetSpin
                rv.setViewVisibility(R.id.vinyl_spinner, if (shouldSpin) View.VISIBLE else View.GONE)
                rv.setViewVisibility(R.id.vinyl_static, if (shouldSpin) View.GONE else View.VISIBLE)

                if (config.showTonearm) {
                    rv.setViewVisibility(R.id.vinyl_tonearm, View.VISIBLE)
                    rv.setImageViewBitmap(
                        R.id.vinyl_tonearm,
                        WidgetBitmapFactory.createTonearmBitmap(isPlaying, colors.accent)
                    )
                } else {
                    rv.setViewVisibility(R.id.vinyl_tonearm, View.GONE)
                }
            }

            WidgetStyle.IPOD_CLASSIC, WidgetStyle.IPOD_COMPACT -> {
                rv.setImageViewBitmap(R.id.ipod_screen_bg, WidgetBitmapFactory.createIpodScreenBitmap(context, colors))
                rv.setImageViewBitmap(R.id.ipod_wheel_bg, WidgetBitmapFactory.createIpodWheelBitmap(colors))
                val artBmp = WidgetBitmapFactory.createRoundedArtworkBitmap(
                    context = context,
                    source = albumArt,
                    sizePx = artRenderPx,
                    cornerRadiusDp = minOf(config.artCornerRadiusDp, 10),
                    accentColor = colors.accent,
                    surfaceColor = colors.surface
                )
                rv.setImageViewBitmap(R.id.art_primary, artBmp)
                val statusText = when {
                    isPlaying -> "▶ NOW PLAYING"
                    target.isPinnedTargetOffline -> "■ ${target.effectiveAppLabel?.uppercase() ?: "PAUSED"}"
                    track != null -> "❚❚ PAUSED"
                    else -> "CADENCE CLASSIC"
                }
                rv.setTextViewText(R.id.ipod_status_label, statusText)
                rv.setTextColor(R.id.ipod_status_label, colors.accent)
                rv.setTextColor(R.id.ipod_btn_menu, colors.wheelIconTint)
                rv.setTextViewTextSize(R.id.ipod_btn_menu, TypedValue.COMPLEX_UNIT_SP, metrics.wheelMenuSp)
                rv.setOnClickPendingIntent(
                    R.id.ipod_btn_menu,
                    openCadencePendingIntent(context, appWidgetId, 101)
                )
            }

            WidgetStyle.CASSETTE_RETRO, WidgetStyle.CASSETTE_SIDE, WidgetStyle.CASSETTE_CENTER -> {
                val artBmp = WidgetBitmapFactory.createRoundedArtworkBitmap(
                    context = context,
                    source = albumArt,
                    sizePx = artRenderPx,
                    cornerRadiusDp = if (config.style == WidgetStyle.CASSETTE_CENTER) {
                        config.artCornerRadiusDp
                    } else {
                        minOf(config.artCornerRadiusDp, 10)
                    },
                    accentColor = colors.accent,
                    surfaceColor = colors.surface
                )
                rv.setImageViewBitmap(R.id.art_primary, artBmp)

                val shouldSpin = isPlaying && config.enableWidgetSpin
                rv.setViewVisibility(R.id.reel_left_spin, if (shouldSpin) View.VISIBLE else View.GONE)
                rv.setViewVisibility(R.id.reel_left_static, if (shouldSpin) View.GONE else View.VISIBLE)
                rv.setViewVisibility(R.id.reel_right_spin, if (shouldSpin) View.VISIBLE else View.GONE)
                rv.setViewVisibility(R.id.reel_right_static, if (shouldSpin) View.GONE else View.VISIBLE)
            }

            WidgetStyle.MODERN_ARTWORK -> {
                val artBmp = WidgetBitmapFactory.createRoundedArtworkBitmap(
                    context = context,
                    source = albumArt,
                    sizePx = artRenderPx,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    accentColor = colors.accent,
                    surfaceColor = colors.surface
                )
                rv.setImageViewBitmap(R.id.art_primary, artBmp)
            }

            WidgetStyle.ALBUM_POSTER -> {
                // Full-bleed art already rendered into widget_bg
            }
        }

        // 3. Metadata Text & Typography Sizing
        val titleText = track?.title?.takeIf { it.isNotBlank() } ?: when {
            !MediaStateRepository.isNotificationListenerEnabled(context) -> "Enable Media Access"
            target.isPinnedTargetOffline && !target.effectiveAppLabel.isNullOrBlank() ->
                "${target.effectiveAppLabel} Idle"
            else -> "Nothing Playing"
        }
        val artistText = track?.artist?.takeIf { it.isNotBlank() } ?: when {
            !MediaStateRepository.isNotificationListenerEnabled(context) -> "Tap to grant permission in Cadence"
            target.isPinnedTargetOffline && !target.effectiveAppLabel.isNullOrBlank() ->
                "Tap Play or cover to open ${target.effectiveAppLabel}"
            else -> "Play music in any app"
        }
        val albumText = track?.album.orEmpty()

        val isIpodStyle = config.style == WidgetStyle.IPOD_CLASSIC || config.style == WidgetStyle.IPOD_COMPACT
        val titleColor = if (config.style == WidgetStyle.ALBUM_POSTER || isIpodStyle) {
            0xFFFFFFFF.toInt()
        } else {
            colors.textPrimary
        }
        val secondaryColor = if (config.style == WidgetStyle.ALBUM_POSTER || isIpodStyle) {
            0xFFD8E2F2.toInt()
        } else {
            colors.textSecondary
        }

        rv.setTextViewText(R.id.text_title, titleText)
        rv.setTextColor(R.id.text_title, titleColor)
        rv.setTextViewTextSize(R.id.text_title, TypedValue.COMPLEX_UNIT_SP, metrics.titleSp)

        if (config.showArtist) {
            rv.setViewVisibility(R.id.text_artist, View.VISIBLE)
            rv.setTextViewText(R.id.text_artist, artistText)
            rv.setTextColor(R.id.text_artist, secondaryColor)
            rv.setTextViewTextSize(R.id.text_artist, TypedValue.COMPLEX_UNIT_SP, metrics.artistSp)
        } else {
            rv.setViewVisibility(R.id.text_artist, View.GONE)
        }

        if (config.showAlbum && albumText.isNotBlank()) {
            rv.setViewVisibility(R.id.text_album, View.VISIBLE)
            rv.setTextViewText(R.id.text_album, albumText)
            rv.setTextColor(R.id.text_album, ColorUtils.setAlphaComponent(secondaryColor, 185))
            rv.setTextViewTextSize(R.id.text_album, TypedValue.COMPLEX_UNIT_SP, metrics.albumSp)
        } else {
            rv.setViewVisibility(R.id.text_album, View.GONE)
        }

        // 4. Progress Bar + Timestamps
        if (config.showProgressBar) {
            rv.setViewVisibility(R.id.progress_container, View.VISIBLE)
            val nowElapsed = SystemClock.elapsedRealtime()
            val posMs = track?.currentPositionMs(nowElapsed) ?: 0L
            val durMs = track?.durationMs ?: 0L
            val progressUnits = if (durMs > 0L) ((posMs * 1000L) / durMs).toInt().coerceIn(0, 1000) else 0
            rv.setProgressBar(R.id.progress_bar, 1000, progressUnits, false)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                rv.setColorStateList(R.id.progress_bar, "setProgressTintList", ColorStateList.valueOf(colors.accent))
                rv.setColorStateList(
                    R.id.progress_bar,
                    "setProgressBackgroundTintList",
                    ColorStateList.valueOf(colors.progressTrack)
                )
            }

            if (config.showTimestamps) {
                rv.setViewVisibility(R.id.timestamps_row, View.VISIBLE)
                rv.setTextViewText(R.id.text_elapsed, SourceResolver.formatDuration(posMs))
                rv.setTextViewText(R.id.text_duration, SourceResolver.formatDuration(durMs))
                rv.setTextColor(R.id.text_elapsed, secondaryColor)
                rv.setTextColor(R.id.text_duration, secondaryColor)
                rv.setTextViewTextSize(R.id.text_elapsed, TypedValue.COMPLEX_UNIT_SP, metrics.timeSp)
                rv.setTextViewTextSize(R.id.text_duration, TypedValue.COMPLEX_UNIT_SP, metrics.timeSp)
            } else {
                rv.setViewVisibility(R.id.timestamps_row, View.GONE)
            }
        } else {
            rv.setViewVisibility(R.id.progress_container, View.GONE)
        }

        // 5. Transport Buttons + Tint + Click PendingIntents
        val iconTint = when (config.style) {
            WidgetStyle.IPOD_CLASSIC, WidgetStyle.IPOD_COMPACT -> colors.wheelIconTint
            WidgetStyle.ALBUM_POSTER -> 0xFFFFFFFF.toInt()
            else -> colors.textPrimary
        }

        rv.setImageViewResource(R.id.btn_play_pause, if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        if (!isIpodStyle && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setColorStateList(
                R.id.btn_play_pause,
                "setBackgroundTintList",
                ColorStateList.valueOf(colors.accent)
            )
            rv.setInt(R.id.btn_play_pause, "setColorFilter", colors.onAccent)
        } else {
            rv.setInt(R.id.btn_play_pause, "setColorFilter", if (isIpodStyle) iconTint else colors.accent)
        }
        rv.setInt(R.id.btn_prev, "setColorFilter", iconTint)
        rv.setInt(R.id.btn_next, "setColorFilter", iconTint)

        val skipVis = if (config.showSkipButtons || isIpodStyle) View.VISIBLE else View.GONE
        rv.setViewVisibility(R.id.btn_prev, skipVis)
        rv.setViewVisibility(R.id.btn_next, skipVis)

        rv.setOnClickPendingIntent(
            R.id.btn_play_pause,
            actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_PLAY_PAUSE, 10)
        )
        rv.setOnClickPendingIntent(
            R.id.btn_prev,
            actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_PREV, 11)
        )
        rv.setOnClickPendingIntent(
            R.id.btn_next,
            actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_NEXT, 12)
        )

        val currentSettings = settingsRepo.settings.value
        val effectiveOpenPkg = target.effectivePackageName
            ?: mediaRepo.activeSessions.value.values
                .filter { currentSettings.isPackageAllowed(it.packageName) }
                .sortedByDescending { if (it.isPlaying) Long.MAX_VALUE else it.lastUpdatedWallMs }
                .firstOrNull()?.packageName

        val openMusicAppPi = openMusicAppPendingIntent(
            context = context,
            mediaRepo = mediaRepo,
            appWidgetId = appWidgetId,
            targetPackageName = effectiveOpenPkg,
            codeOffset = 40
        )

        // Extra customizable button (or iPod center select button)
        configureExtraButton(context, rv, appWidgetId, config, iconTint, openMusicAppPi)

        // Artwork tap action (uses direct PendingIntent.getActivity when launching an app!)
        val artPendingIntent = when (config.artworkTapAction) {
            ArtworkTapAction.OPEN_SOURCE_APP -> openMusicAppPi
            ArtworkTapAction.OPEN_CADENCE_FULLSCREEN -> openCadencePendingIntent(context, appWidgetId, 21)
            ArtworkTapAction.TOGGLE_PLAY_PAUSE ->
                actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_PLAY_PAUSE, 22)
            ArtworkTapAction.CYCLE_STYLE ->
                actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_CYCLE_STYLE, 23)
        }
        rv.setOnClickPendingIntent(R.id.art_primary, artPendingIntent)

        // 6. Top-Right Source App Switcher Button (Auto vs Specific App Logo!)
        if (config.showSourceButton) {
            rv.setViewVisibility(R.id.btn_source, View.VISIBLE)
            val badgeBmp = WidgetBitmapFactory.createSourceBadgeBitmap(
                context = context,
                packageName = target.effectivePackageName,
                isAutoMode = target.isAutoMode,
                colors = colors
            )
            rv.setImageViewBitmap(R.id.btn_source, badgeBmp)

            val sourcePendingIntent = when (config.sourceButtonAction) {
                SourceButtonAction.CYCLE_APPS ->
                    actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_CYCLE_SOURCE, 30)
                SourceButtonAction.OPEN_PICKER ->
                    openSourcePickerPendingIntent(context, appWidgetId, 31)
            }
            rv.setOnClickPendingIntent(R.id.btn_source, sourcePendingIntent)
        } else {
            rv.setViewVisibility(R.id.btn_source, View.GONE)
        }

        // Tapping anywhere on the widget body (root, background, title, artist, album) directly launches
        // the currently playing/showing music app using PendingIntent.getActivity (BAL-safe on Android 14-16!)
        rv.setOnClickPendingIntent(R.id.widget_root, openMusicAppPi)
        rv.setOnClickPendingIntent(R.id.widget_bg, openMusicAppPi)
        rv.setOnClickPendingIntent(R.id.text_title, openMusicAppPi)
        rv.setOnClickPendingIntent(R.id.text_artist, openMusicAppPi)
        rv.setOnClickPendingIntent(R.id.text_album, openMusicAppPi)

        manager.updateAppWidget(appWidgetId, rv)
        mediaRepo.recordFullRender()
    }

    /**
     * Ultra-battery-friendly partial IPC update: ONLY updates the progress bar and elapsed timestamp
     * without rebuilding or re-sending any album art or background bitmaps!
     */
    fun updateProgressOnly(context: Context) {
        val ids = getWidgetIds(context)
        if (ids.isEmpty()) return

        val manager = AppWidgetManager.getInstance(context)
        val settingsRepo = SettingsRepository.getInstance(context)
        val mediaRepo = MediaStateRepository.getInstance(context)
        val nowElapsed = SystemClock.elapsedRealtime()

        for (widgetId in ids) {
            val config = settingsRepo.getConfigForWidget(widgetId)
            if (!config.showProgressBar) continue
            val track = mediaRepo.resolveForConfig(config).track ?: continue
            if (!track.isPlaying || track.durationMs <= 0L) continue

            val bounds = WidgetScaler.readWidgetBounds(context, widgetId)
            val isTall = WidgetScaler.isTallSquareAspect(bounds.widthDp, bounds.heightDp)
            val layoutRes = resolveLayoutRes(config.style, isTall)

            val posMs = track.currentPositionMs(nowElapsed)
            val progressUnits = ((posMs * 1000L) / track.durationMs).toInt().coerceIn(0, 1000)

            val partialRv = RemoteViews(context.packageName, layoutRes)
            partialRv.setProgressBar(R.id.progress_bar, 1000, progressUnits, false)
            if (config.showTimestamps) {
                partialRv.setTextViewText(R.id.text_elapsed, SourceResolver.formatDuration(posMs))
            }
            manager.partiallyUpdateAppWidget(widgetId, partialRv)
        }
        mediaRepo.recordPartialTick()
    }

    private fun configureExtraButton(
        context: Context,
        rv: RemoteViews,
        appWidgetId: Int,
        config: WidgetConfig,
        iconTint: Int,
        openMusicAppPi: PendingIntent
    ) {
        if (config.style == WidgetStyle.IPOD_CLASSIC || config.style == WidgetStyle.IPOD_COMPACT) {
            // Center tactile wheel button always stays active (Play/Pause or chosen Extra Action)
            val pi = when (config.extraButtonAction) {
                ExtraButtonAction.NONE ->
                    actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_PLAY_PAUSE, 15)
                ExtraButtonAction.SEEK_BACK_10 ->
                    actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_SEEK_BACK, 15)
                ExtraButtonAction.SEEK_FORWARD_10 ->
                    actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_SEEK_FORWARD, 15)
                ExtraButtonAction.OPEN_SOURCE_APP -> openMusicAppPi
                ExtraButtonAction.CYCLE_STYLE ->
                    actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_CYCLE_STYLE, 15)
                ExtraButtonAction.OPEN_CADENCE -> openCadencePendingIntent(context, appWidgetId, 16)
            }
            rv.setOnClickPendingIntent(R.id.btn_extra, pi)
            return
        }

        if (config.extraButtonAction == ExtraButtonAction.NONE) {
            rv.setViewVisibility(R.id.btn_extra, View.GONE)
            return
        }

        rv.setViewVisibility(R.id.btn_extra, View.VISIBLE)
        val (iconRes, pi) = when (config.extraButtonAction) {
            ExtraButtonAction.SEEK_BACK_10 ->
                R.drawable.ic_replay_10 to actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_SEEK_BACK, 15)
            ExtraButtonAction.SEEK_FORWARD_10 ->
                R.drawable.ic_forward_10 to actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_SEEK_FORWARD, 15)
            ExtraButtonAction.OPEN_SOURCE_APP ->
                R.drawable.ic_open_app to openMusicAppPi
            ExtraButtonAction.CYCLE_STYLE ->
                R.drawable.ic_style_cycle to actionPendingIntent(context, appWidgetId, CadenceWidgetProvider.ACTION_CYCLE_STYLE, 15)
            ExtraButtonAction.OPEN_CADENCE ->
                R.drawable.ic_open_app to openCadencePendingIntent(context, appWidgetId, 16)
            ExtraButtonAction.NONE ->
                R.drawable.ic_open_app to openCadencePendingIntent(context, appWidgetId, 16)
        }
        rv.setImageViewResource(R.id.btn_extra, iconRes)
        rv.setInt(R.id.btn_extra, "setColorFilter", iconTint)
        rv.setOnClickPendingIntent(R.id.btn_extra, pi)
    }

    /**
     * Builds a direct [PendingIntent.getActivity] for launching the active/pinned music app.
     * Using an Activity PendingIntent directly (instead of starting an Activity from a BroadcastReceiver)
     * ensures Android 14/15/16 Background Activity Launch (BAL) restrictions never block widget taps.
     */
    private fun openMusicAppPendingIntent(
        context: Context,
        mediaRepo: MediaStateRepository,
        appWidgetId: Int,
        targetPackageName: String?,
        codeOffset: Int
    ): PendingIntent {
        if (!MediaStateRepository.isNotificationListenerEnabled(context) || targetPackageName.isNullOrBlank()) {
            return openCadencePendingIntent(context, appWidgetId, codeOffset)
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPackageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val requestCode = ((appWidgetId * 100 + codeOffset) * 31) xor targetPackageName.hashCode()
            return PendingIntent.getActivity(
                context,
                requestCode,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        // Fallback to MediaController's own sessionActivity PendingIntent if available
        mediaRepo.getSessionActivity(targetPackageName)?.let { return it }

        return openCadencePendingIntent(context, appWidgetId, codeOffset)
    }

    private fun openCadencePendingIntent(
        context: Context,
        appWidgetId: Int,
        codeOffset: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId * 100 + codeOffset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openSourcePickerPendingIntent(
        context: Context,
        appWidgetId: Int,
        codeOffset: Int
    ): PendingIntent {
        val intent = Intent(context, SourcePickerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId * 100 + codeOffset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun resolveLayoutRes(style: WidgetStyle, isTall: Boolean): Int = when (style) {
        WidgetStyle.VINYL_SIDE -> if (isTall) R.layout.widget_vinyl_side_tall else R.layout.widget_vinyl_side
        WidgetStyle.VINYL_CENTER -> R.layout.widget_vinyl_center
        WidgetStyle.IPOD_CLASSIC -> R.layout.widget_ipod_classic
        WidgetStyle.IPOD_COMPACT -> R.layout.widget_ipod_compact
        WidgetStyle.CASSETTE_RETRO -> R.layout.widget_cassette_retro
        WidgetStyle.CASSETTE_SIDE -> R.layout.widget_cassette_side
        WidgetStyle.CASSETTE_CENTER -> R.layout.widget_cassette_center
        WidgetStyle.MODERN_ARTWORK -> if (isTall) R.layout.widget_modern_artwork_tall else R.layout.widget_modern_artwork
        WidgetStyle.ALBUM_POSTER -> R.layout.widget_album_poster
    }

    private fun applyDynamicScaling(
        context: Context,
        rv: RemoteViews,
        style: WidgetStyle,
        m: ComputedWidgetMetrics
    ) {
        val density = context.resources.displayMetrics.density
        val padHPx = (m.paddingH * density).toInt()
        val padVPx = (m.paddingV * density).toInt()
        rv.setViewPadding(R.id.content_row, padHPx, padVPx, padHPx, padVPx)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        fun sizeDp(id: Int, widthDp: Float, heightDp: Float = widthDp) {
            rv.setViewLayoutWidth(id, widthDp, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(id, heightDp, TypedValue.COMPLEX_UNIT_DIP)
        }

        fun padDp(id: Int, padAllDp: Float) {
            val px = (padAllDp * density).toInt().coerceAtLeast(1)
            rv.setViewPadding(id, px, px, px, px)
        }

        fun applyStandardTransportButtons(pillSkips: Boolean = false, cassetteShape: Boolean = false) {
            val playH = if (cassetteShape) (m.playButtonDp * 0.88f).coerceAtLeast(28f) else m.playButtonDp
            val skipH = if (cassetteShape) (m.skipButtonDp * 0.88f).coerceAtLeast(26f) else m.skipButtonDp
            sizeDp(R.id.btn_play_pause, m.playButtonDp, playH)
            sizeDp(R.id.btn_prev, m.skipButtonDp, skipH)
            sizeDp(R.id.btn_next, m.skipButtonDp, skipH)
            sizeDp(R.id.btn_extra, m.extraButtonDp)

            // Dynamic proportional icon padding keeps icons bold & crisp instead of choked by static XML padding
            padDp(R.id.btn_play_pause, (minOf(m.playButtonDp, playH) * 0.19f).coerceIn(4f, 11f))
            val skipPadRatio = if (pillSkips) 0.17f else 0.13f
            val skipPad = (minOf(m.skipButtonDp, skipH) * skipPadRatio).coerceIn(3f, 9f)
            padDp(R.id.btn_prev, skipPad)
            padDp(R.id.btn_next, skipPad)
            padDp(R.id.btn_extra, (m.extraButtonDp * 0.17f).coerceIn(3.5f, 8.5f))

            // Balanced horizontal breathing room between transport buttons
            val playMargin = (m.playButtonDp * 0.28f).coerceIn(8f, 18f)
            val extraMargin = (m.playButtonDp * 0.22f).coerceIn(6f, 14f)
            rv.setViewLayoutMargin(R.id.btn_play_pause, RemoteViews.MARGIN_START, playMargin, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutMargin(R.id.btn_play_pause, RemoteViews.MARGIN_END, playMargin, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutMargin(R.id.btn_extra, RemoteViews.MARGIN_START, extraMargin, TypedValue.COMPLEX_UNIT_DIP)
        }

        // Source switcher badge & progress bar height
        sizeDp(R.id.btn_source, m.sourceBadgeDp)
        rv.setViewLayoutHeight(R.id.progress_bar, m.progressHeightDp, TypedValue.COMPLEX_UNIT_DIP)

        when (style) {
            WidgetStyle.IPOD_COMPACT, WidgetStyle.IPOD_CLASSIC -> {
                sizeDp(R.id.art_primary, m.artworkDp)
                sizeDp(R.id.ipod_wheel_container, m.wheelDp)
                rv.setViewLayoutMargin(
                    R.id.ipod_wheel_container,
                    RemoteViews.MARGIN_TOP,
                    m.wheelTopMarginDp,
                    TypedValue.COMPLEX_UNIT_DIP
                )
                val wheelPlayH = (m.wheelButtonDp * 0.85f).coerceAtLeast(18f)
                sizeDp(R.id.btn_prev, m.wheelButtonDp)
                sizeDp(R.id.btn_next, m.wheelButtonDp)
                sizeDp(R.id.btn_play_pause, m.wheelButtonDp, wheelPlayH)
                sizeDp(R.id.btn_extra, m.wheelCenterDp)
                val wheelPad = (m.wheelButtonDp * 0.16f).coerceIn(2.5f, 7f)
                padDp(R.id.btn_prev, wheelPad)
                padDp(R.id.btn_next, wheelPad)
                padDp(R.id.btn_play_pause, (wheelPlayH * 0.15f).coerceIn(2.5f, 6.5f))
            }

            WidgetStyle.MODERN_ARTWORK -> {
                sizeDp(R.id.art_primary, m.artworkDp)
                applyStandardTransportButtons(pillSkips = false)
            }

            WidgetStyle.VINYL_SIDE -> {
                sizeDp(R.id.vinyl_stage, m.vinylStageWidthDp, m.vinylStageHeightDp)
                sizeDp(R.id.vinyl_disc_container, m.vinylDiscDp)
                sizeDp(R.id.vinyl_label, m.vinylLabelDp)
                sizeDp(R.id.art_primary, m.artworkDp)
                sizeDp(R.id.vinyl_tonearm, m.tonearmWidthDp, m.tonearmHeightDp)
                applyStandardTransportButtons(pillSkips = false)
            }

            WidgetStyle.VINYL_CENTER -> {
                sizeDp(R.id.vinyl_stage, m.vinylStageWidthDp, m.vinylStageHeightDp)
                sizeDp(R.id.vinyl_disc_container, m.vinylDiscDp)
                sizeDp(R.id.art_primary, m.vinylLabelDp)
                sizeDp(R.id.vinyl_tonearm, m.tonearmWidthDp, m.tonearmHeightDp)
                applyStandardTransportButtons(pillSkips = false)
            }

            WidgetStyle.CASSETTE_RETRO, WidgetStyle.CASSETTE_CENTER -> {
                sizeDp(R.id.art_primary, m.artworkDp)
                sizeDp(R.id.reel_left_container, m.reelDp)
                sizeDp(R.id.reel_right_container, m.reelDp)
                applyStandardTransportButtons(pillSkips = true, cassetteShape = true)
            }

            WidgetStyle.CASSETTE_SIDE -> {
                rv.setViewLayoutWidth(R.id.cassette_side_shell, m.cassetteSideWidthDp, TypedValue.COMPLEX_UNIT_DIP)
                sizeDp(R.id.art_primary, m.artworkDp)
                sizeDp(R.id.reel_left_container, m.reelDp)
                sizeDp(R.id.reel_right_container, m.reelDp)
                applyStandardTransportButtons(pillSkips = true, cassetteShape = true)
            }

            WidgetStyle.ALBUM_POSTER -> {
                applyStandardTransportButtons(pillSkips = true)
            }
        }
    }

    private fun actionPendingIntent(
        context: Context,
        appWidgetId: Int,
        action: String,
        codeOffset: Int
    ): PendingIntent {
        val intent = Intent(context, CadenceWidgetProvider::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            appWidgetId * 100 + codeOffset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
