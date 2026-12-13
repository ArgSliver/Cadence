package app.cadence.musicwidget.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.musicwidget.R
import app.cadence.musicwidget.media.InstalledPlayersScanner
import app.cadence.musicwidget.media.SourceResolver
import app.cadence.musicwidget.model.ExtraButtonAction
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import app.cadence.musicwidget.theme.ResolvedWidgetColors
import app.cadence.musicwidget.ui.theme.toFontFamily
import app.cadence.musicwidget.widget.ComputedWidgetMetrics
import app.cadence.musicwidget.widget.WidgetBoundsDp
import app.cadence.musicwidget.widget.WidgetScaler

data class DeckPlaybackUiState(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val albumArt: Bitmap?,
    val sourcePackageName: String?,
    val sourceAppLabel: String?,
    val isAutoMode: Boolean
)

data class DeckCallbacks(
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onSourceClick: () -> Unit,
    val onArtClick: () -> Unit,
    val onExtraAction: () -> Unit
)

@Composable
fun CadencePlayerDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean,
    previewBoundsDp: WidgetBoundsDp? = null,
    previewScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    // Smooth, angle-preserving turntable/reel spin loop that stops immediately when paused (zero idle cost!)
    var spinDegrees by remember { mutableFloatStateOf(0f) }
    val shouldAnimateSpin = playback.isPlaying && (isFullScreen || config.enableWidgetSpin)

    LaunchedEffect(shouldAnimateSpin) {
        if (!shouldAnimateSpin) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = (frameNanos - lastNanos) / 1_000_000_000f
                    // ~33.3 RPM visual cadence (100 deg/sec feels silky and authentic)
                    spinDegrees = (spinDegrees + deltaSec * 96f) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (playback.isPlaying) 24f else 2f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "tonearm_angle"
    )

    val previewW = previewBoundsDp?.widthDp ?: 340f
    val previewH = previewBoundsDp?.heightDp ?: 145f
    val metrics = remember(config, previewW, previewH, previewScale) {
        WidgetScaler.computeMetrics(config.style, previewW, previewH, config)
            .let { if (!isFullScreen) it.scaledBy(previewScale) else it }
    }

    val cornerShape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val surfaceColor = Color(colors.surface)
    val shellColor = Color(colors.shellColor)
    val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)

    Box(
        modifier = modifier
            .clip(cornerShape)
            .background(
                if (config.style == WidgetStyle.IPOD_CLASSIC ||
                    config.style == WidgetStyle.IPOD_COMPACT ||
                    config.style == WidgetStyle.CASSETTE_RETRO ||
                    config.style == WidgetStyle.CASSETTE_SIDE ||
                    config.style == WidgetStyle.CASSETTE_CENTER
                ) {
                    Brush.verticalGradient(
                        listOf(
                            shellColor.copy(alpha = config.backgroundOpacity),
                            Color(colors.shellSecondary).copy(alpha = config.backgroundOpacity)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            surfaceColor,
                            Color(colors.surfaceElevated).copy(alpha = config.backgroundOpacity)
                        )
                    )
                }
            )
            .border(1.dp, borderColor, cornerShape)
    ) {
        when (config.style) {
            WidgetStyle.VINYL_SIDE -> VinylSideDeck(
                config, colors, playback, callbacks, spinDegrees, tonearmAngle, isFullScreen, metrics
            )
            WidgetStyle.VINYL_CENTER -> VinylCenterDeck(
                config, colors, playback, callbacks, spinDegrees, tonearmAngle, isFullScreen, metrics
            )
            WidgetStyle.IPOD_CLASSIC -> IpodClassicDeck(
                config, colors, playback, callbacks, isFullScreen, metrics
            )
            WidgetStyle.IPOD_COMPACT -> IpodCompactDeck(
                config, colors, playback, callbacks, isFullScreen, metrics
            )
            WidgetStyle.CASSETTE_RETRO -> CassetteRetroDeck(
                config, colors, playback, callbacks, spinDegrees, isFullScreen, metrics
            )
            WidgetStyle.CASSETTE_SIDE -> CassetteSideDeck(
                config, colors, playback, callbacks, spinDegrees, isFullScreen, metrics
            )
            WidgetStyle.CASSETTE_CENTER -> CassetteCenterDeck(
                config, colors, playback, callbacks, spinDegrees, isFullScreen, metrics
            )
            WidgetStyle.MODERN_ARTWORK -> ModernArtworkDeck(
                config, colors, playback, callbacks, isFullScreen, metrics
            )
            WidgetStyle.ALBUM_POSTER -> AlbumPosterDeck(
                config, colors, playback, callbacks, isFullScreen, metrics
            )
        }

        // Top-right Source Switcher Button (Auto vs Specific App Logo!)
        if (config.showSourceButton) {
            TopRightSourceButton(
                packageName = playback.sourcePackageName,
                appLabel = playback.sourceAppLabel,
                isAutoMode = playback.isAutoMode,
                colors = colors,
                showLabelPill = isFullScreen,
                badgeSizeDp = if (isFullScreen) 30.dp else metrics.sourceBadgeDp.dp,
                onClick = callbacks.onSourceClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(if (isFullScreen) 16.dp else 7.dp)
            )
        }
    }
}

@Composable
private fun VinylSideDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    spinDegrees: Float,
    tonearmAngle: Float,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    if (isFullScreen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(28.dp))

            // Hero Side-by-Side Sleeve + Spinning Vinyl Platter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(216.dp)
                        .offset(x = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SpinningVinylDisc(
                        albumArt = playback.albumArt,
                        spinDegrees = spinDegrees,
                        colors = colors,
                        discSize = 216.dp,
                        labelFraction = 0.42f
                    )
                    if (config.showTonearm) {
                        TurntableTonearm(
                            angleDegrees = tonearmAngle,
                            accentColor = Color(colors.accent),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 18.dp, y = (-8).dp)
                                .size(width = 76.dp, height = 148.dp)
                        )
                    }
                }

                ArtworkBox(
                    albumArt = playback.albumArt,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    colors = colors,
                    onClick = callbacks.onArtClick,
                    modifier = Modifier
                        .size(208.dp)
                        .offset(x = (-48).dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = true, metrics = metrics)
                if (config.showProgressBar) {
                    Spacer(Modifier.height(16.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = true, metrics = metrics)
                }
                Spacer(Modifier.height(18.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = true, metrics = metrics)
            }
        }
    } else if (metrics.isTallLayout) {
        // Tall/Square Widget Preview matching widget_vinyl_side_tall.xml
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.paddingH.dp, vertical = metrics.paddingV.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(
                    width = metrics.vinylStageWidthDp.dp,
                    height = metrics.vinylStageHeightDp.dp
                )
            ) {
                Box(
                    modifier = Modifier
                        .size(metrics.vinylDiscDp.dp)
                        .align(Alignment.CenterEnd)
                        .offset(x = (-2).dp),
                    contentAlignment = Alignment.Center
                ) {
                    SpinningVinylDisc(
                        albumArt = playback.albumArt,
                        spinDegrees = spinDegrees,
                        colors = colors,
                        discSize = metrics.vinylDiscDp.dp,
                        labelFraction = (metrics.vinylLabelDp / metrics.vinylDiscDp).coerceIn(0.28f, 0.55f)
                    )
                }

                ArtworkBox(
                    albumArt = playback.albumArt,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    colors = colors,
                    onClick = callbacks.onArtClick,
                    modifier = Modifier
                        .size(metrics.artworkDp.dp)
                        .align(Alignment.CenterStart)
                )

                if (config.showTonearm) {
                    TurntableTonearm(
                        angleDegrees = tonearmAngle,
                        accentColor = Color(colors.accent),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(width = metrics.tonearmWidthDp.dp, height = metrics.tonearmHeightDp.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = false, metrics = metrics)
            if (config.showProgressBar) {
                Spacer(Modifier.height(5.dp))
                DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false, metrics = metrics)
            }
            Spacer(Modifier.height(6.dp))
            DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false, metrics = metrics)
        }
    } else {
        // Compact Horizontal Widget Preview matching widget_vinyl_side.xml
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.paddingH.dp, vertical = metrics.paddingV.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(
                    width = metrics.vinylStageWidthDp.dp,
                    height = metrics.vinylStageHeightDp.dp
                )
            ) {
                Box(
                    modifier = Modifier
                        .size(metrics.vinylDiscDp.dp)
                        .align(Alignment.CenterEnd)
                        .offset(x = (-2).dp),
                    contentAlignment = Alignment.Center
                ) {
                    SpinningVinylDisc(
                        albumArt = playback.albumArt,
                        spinDegrees = spinDegrees,
                        colors = colors,
                        discSize = metrics.vinylDiscDp.dp,
                        labelFraction = (metrics.vinylLabelDp / metrics.vinylDiscDp).coerceIn(0.28f, 0.55f)
                    )
                }

                ArtworkBox(
                    albumArt = playback.albumArt,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    colors = colors,
                    onClick = callbacks.onArtClick,
                    modifier = Modifier
                        .size(metrics.artworkDp.dp)
                        .align(Alignment.CenterStart)
                )

                if (config.showTonearm) {
                    TurntableTonearm(
                        angleDegrees = tonearmAngle,
                        accentColor = Color(colors.accent),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(width = metrics.tonearmWidthDp.dp, height = metrics.tonearmHeightDp.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Box(modifier = Modifier.padding(end = if (config.showSourceButton) (metrics.sourceBadgeDp + 4f).dp else 0.dp)) {
                    TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = false, metrics = metrics)
                }
                if (config.showProgressBar) {
                    Spacer(Modifier.height(6.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false, metrics = metrics)
                }
                Spacer(Modifier.height(4.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false, metrics = metrics)
            }
        }
    }
}

@Composable
private fun VinylCenterDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    spinDegrees: Float,
    tonearmAngle: Float,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isFullScreen) 24.dp else metrics.paddingH.dp,
                vertical = if (isFullScreen) 24.dp else metrics.paddingV.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isFullScreen) Arrangement.SpaceBetween else Arrangement.Center
    ) {
        if (isFullScreen) Spacer(Modifier.height(24.dp))

        val discSize = if (isFullScreen) 264.dp else metrics.vinylDiscDp.dp
        val stageW = if (isFullScreen) discSize + 36.dp else metrics.vinylStageWidthDp.dp
        Box(
            modifier = Modifier.size(width = stageW, height = discSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(discSize)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = callbacks.onArtClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                SpinningVinylDisc(
                    albumArt = playback.albumArt,
                    spinDegrees = spinDegrees,
                    colors = colors,
                    discSize = discSize,
                    labelFraction = if (isFullScreen) 0.44f else (metrics.vinylLabelDp / metrics.vinylDiscDp).coerceIn(0.28f, 0.62f)
                )
            }

            if (config.showTonearm) {
                TurntableTonearm(
                    angleDegrees = tonearmAngle,
                    accentColor = Color(colors.accent),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(
                            width = if (isFullScreen) 84.dp else metrics.tonearmWidthDp.dp,
                            height = if (isFullScreen) 168.dp else metrics.tonearmHeightDp.dp
                        )
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(if (isFullScreen) 16.dp else 4.dp))
            TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = isFullScreen, metrics = metrics)
            if (config.showProgressBar) {
                Spacer(Modifier.height(if (isFullScreen) 14.dp else 4.dp))
                DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = isFullScreen, metrics = metrics)
            }
            Spacer(Modifier.height(if (isFullScreen) 16.dp else 4.dp))
            DeckTransportRow(config, colors, playback, callbacks, isFullScreen = isFullScreen, metrics = metrics)
        }
    }
}

@Composable
private fun IpodClassicDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val wheelColor = Color(colors.wheelColor)
    val wheelTint = Color(colors.wheelIconTint)
    val fontFamily = config.fontStyle.toFontFamily()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isFullScreen) 22.dp else metrics.paddingH.dp,
                vertical = if (isFullScreen) 22.dp else metrics.paddingV.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isFullScreen) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp)
    ) {
        // Recessed Classic LCD Screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF101828), Color(0xFF090D16))
                    )
                )
                .border(2.dp, Color.Black.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(if (isFullScreen) 16.dp else 8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (config.showSourceButton) (metrics.sourceBadgeDp + 8f).dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (playback.isPlaying) "▶ NOW PLAYING" else "❚❚ PAUSED",
                        color = Color(colors.accent),
                        fontSize = if (isFullScreen) 12.sp else (metrics.timeSp * 0.95f).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.weight(1f))
                    playback.sourceAppLabel?.let { label ->
                        Text(
                            text = label,
                            color = Color(0xFF94A3B8),
                            fontSize = if (isFullScreen) 11.sp else 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // LCD Content Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkBox(
                        albumArt = playback.albumArt,
                        cornerRadiusDp = minOf(config.artCornerRadiusDp, 10),
                        colors = colors,
                        onClick = callbacks.onArtClick,
                        modifier = Modifier.size(if (isFullScreen) 112.dp else metrics.artworkDp.dp)
                    )
                    Spacer(Modifier.width(if (isFullScreen) 16.dp else 8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.title,
                            color = Color.White,
                            fontSize = if (isFullScreen) (20f * config.textScale).sp else metrics.titleSp.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = if (isFullScreen) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (config.showArtist) {
                            Text(
                                text = playback.artist,
                                color = Color(0xFFC2CEE0),
                                fontSize = if (isFullScreen) (15f * config.textScale).sp else metrics.artistSp.sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (config.showAlbum && playback.album.isNotBlank()) {
                            Text(
                                text = playback.album,
                                color = Color(0xFF8B99B0),
                                fontSize = if (isFullScreen) (13f * config.textScale).sp else metrics.albumSp.sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (config.showProgressBar) {
                    DeckProgressBar(
                        config = config,
                        colors = colors.copy(textSecondary = 0xFFB8C4D8.toInt()),
                        playback = playback,
                        onSeekTo = callbacks.onSeekTo,
                        interactive = isFullScreen,
                        metrics = metrics
                    )
                }
            }
        }

        if (isFullScreen) Spacer(Modifier.height(22.dp))

        // Iconic Click Wheel
        val wheelSize = if (isFullScreen) 236.dp else metrics.wheelDp.dp
        val wheelIconSize = if (isFullScreen) 30.dp else (metrics.wheelButtonDp * 0.72f).dp
        Box(
            modifier = Modifier
                .size(wheelSize)
                .clip(CircleShape)
                .background(wheelColor)
                .border(2.dp, Color.Black.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "MENU",
                color = wheelTint,
                fontSize = if (isFullScreen) 13.sp else metrics.wheelMenuSp.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFullScreen) 20.dp else (metrics.wheelDp * 0.08f).dp)
                    .clickable(onClick = callbacks.onArtClick)
            )

            IconButton(
                onClick = callbacks.onPrevious,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(if (isFullScreen) 48.dp else metrics.wheelButtonDp.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = wheelTint,
                    modifier = Modifier.size(wheelIconSize)
                )
            }

            IconButton(
                onClick = callbacks.onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(if (isFullScreen) 48.dp else metrics.wheelButtonDp.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = wheelTint,
                    modifier = Modifier.size(wheelIconSize)
                )
            }

            IconButton(
                onClick = callbacks.onPlayPause,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(if (isFullScreen) 48.dp else metrics.wheelButtonDp.dp)
            ) {
                Icon(
                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = wheelTint,
                    modifier = Modifier.size(wheelIconSize)
                )
            }

            Box(
                modifier = Modifier
                    .size(if (isFullScreen) wheelSize * 0.36f else metrics.wheelCenterDp.dp)
                    .clip(CircleShape)
                    .background(Color(colors.shellSecondary))
                    .border(1.5.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                    .clickable(onClick = {
                        if (config.extraButtonAction == ExtraButtonAction.NONE) {
                            callbacks.onPlayPause()
                        } else {
                            callbacks.onExtraAction()
                        }
                    })
            )
        }

        if (isFullScreen) Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun IpodCompactDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val wheelColor = Color(colors.wheelColor)
    val wheelTint = Color(colors.wheelIconTint)
    val fontFamily = config.fontStyle.toFontFamily()
    val wheelSize = if (isFullScreen) 176.dp else metrics.wheelDp.dp
    val wheelIconSize = if (isFullScreen) 26.dp else (metrics.wheelButtonDp * 0.72f).dp

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isFullScreen) 18.dp else metrics.paddingH.dp,
                vertical = if (isFullScreen) 18.dp else metrics.paddingV.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isFullScreen) 16.dp else 8.dp)
    ) {
        // Left: Recessed Classic LCD Screen
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF101828), Color(0xFF090D16))
                    )
                )
                .border(2.dp, Color.Black.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(horizontal = if (isFullScreen) 14.dp else 7.dp, vertical = if (isFullScreen) 14.dp else 5.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (playback.isPlaying) "▶ NOW PLAYING" else "❚❚ PAUSED",
                    color = Color(colors.accent),
                    fontSize = if (isFullScreen) 11.sp else (metrics.timeSp * 0.92f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkBox(
                        albumArt = playback.albumArt,
                        cornerRadiusDp = minOf(config.artCornerRadiusDp, 10),
                        colors = colors,
                        onClick = callbacks.onArtClick,
                        modifier = Modifier.size(if (isFullScreen) 76.dp else metrics.artworkDp.dp)
                    )
                    Spacer(Modifier.width(if (isFullScreen) 12.dp else 8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.title,
                            color = Color.White,
                            fontSize = if (isFullScreen) (17f * config.textScale).sp else metrics.titleSp.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = if (isFullScreen) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (config.showArtist) {
                            Text(
                                text = playback.artist,
                                color = Color(0xFFC2CEE0),
                                fontSize = if (isFullScreen) (13.5f * config.textScale).sp else metrics.artistSp.sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (config.showAlbum && playback.album.isNotBlank()) {
                            Text(
                                text = playback.album,
                                color = Color(0xFF8B99B0),
                                fontSize = if (isFullScreen) (12f * config.textScale).sp else metrics.albumSp.sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (config.showProgressBar) {
                    DeckProgressBar(
                        config = config,
                        colors = colors.copy(textSecondary = 0xFFB8C4D8.toInt()),
                        playback = playback,
                        onSeekTo = callbacks.onSeekTo,
                        interactive = isFullScreen,
                        metrics = metrics
                    )
                }
            }
        }

        // Right: Thumb-Friendly Click Wheel (auto-scaled so nothing ever clips on compact widgets!)
        Box(
            modifier = Modifier
                .padding(top = if (isFullScreen) 24.dp else metrics.wheelTopMarginDp.dp)
                .size(wheelSize)
                .clip(CircleShape)
                .background(wheelColor)
                .border(2.dp, Color.Black.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "MENU",
                color = wheelTint,
                fontSize = if (isFullScreen) 11.sp else metrics.wheelMenuSp.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFullScreen) 14.dp else (metrics.wheelDp * 0.08f).dp)
                    .clickable(onClick = callbacks.onArtClick)
            )

            IconButton(
                onClick = callbacks.onPrevious,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(if (isFullScreen) 44.dp else metrics.wheelButtonDp.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = wheelTint,
                    modifier = Modifier.size(wheelIconSize)
                )
            }

            IconButton(
                onClick = callbacks.onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(if (isFullScreen) 44.dp else metrics.wheelButtonDp.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = wheelTint,
                    modifier = Modifier.size(wheelIconSize)
                )
            }

            IconButton(
                onClick = callbacks.onPlayPause,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(if (isFullScreen) 44.dp else metrics.wheelButtonDp.dp)
            ) {
                Icon(
                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = wheelTint,
                    modifier = Modifier.size(wheelIconSize)
                )
            }

            Box(
                modifier = Modifier
                    .size(if (isFullScreen) wheelSize * 0.35f else metrics.wheelCenterDp.dp)
                    .clip(CircleShape)
                    .background(Color(colors.shellSecondary))
                    .border(1.5.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                    .clickable(onClick = {
                        if (config.extraButtonAction == ExtraButtonAction.NONE) {
                            callbacks.onPlayPause()
                        } else {
                            callbacks.onExtraAction()
                        }
                    })
            )
        }
    }
}

@Composable
private fun CassetteRetroDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    spinDegrees: Float,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isFullScreen) 22.dp else metrics.paddingH.dp,
                vertical = if (isFullScreen) 22.dp else metrics.paddingV.dp
            ),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Label Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = if (config.showSourceButton) (metrics.sourceBadgeDp + 8f).dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkBox(
                albumArt = playback.albumArt,
                cornerRadiusDp = minOf(config.artCornerRadiusDp, 10),
                colors = colors,
                onClick = callbacks.onArtClick,
                modifier = Modifier.size(if (isFullScreen) 64.dp else metrics.artworkDp.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = isFullScreen, metrics = metrics)
            }
        }

        // Recessed Dual-Reel Cassette Window
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.44f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                .padding(horizontal = if (isFullScreen) 22.dp else 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CassetteReel(
                    spinDegrees = spinDegrees,
                    tapeFillFraction = 1f - progress * 0.65f,
                    accentColor = Color(colors.accent),
                    size = if (isFullScreen) 92.dp else metrics.reelDp.dp
                )

                // Tape bridge indicator
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "TYPE II · CrO₂",
                        color = Color(colors.textSecondary),
                        fontSize = if (isFullScreen) 11.sp else 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    if (config.showProgressBar) {
                        Spacer(Modifier.height(4.dp))
                        DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = isFullScreen, metrics = metrics)
                    }
                }

                CassetteReel(
                    spinDegrees = spinDegrees,
                    tapeFillFraction = 0.35f + progress * 0.65f,
                    accentColor = Color(colors.accent),
                    size = if (isFullScreen) 92.dp else metrics.reelDp.dp
                )
            }
        }

        // Mechanical Deck Controls
        DeckTransportRow(config, colors, playback, callbacks, isFullScreen = isFullScreen, metrics = metrics)
    }
}

@Composable
private fun CassetteSideDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    spinDegrees: Float,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    if (isFullScreen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))

            // Hero Side-by-Side Cassette Module on Left + Big Cover Art on Right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.44f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    ArtworkBox(
                        albumArt = playback.albumArt,
                        cornerRadiusDp = minOf(config.artCornerRadiusDp, 12),
                        colors = colors,
                        onClick = callbacks.onArtClick,
                        modifier = Modifier.size(104.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CassetteReel(
                            spinDegrees = spinDegrees,
                            tapeFillFraction = 1f - progress * 0.65f,
                            accentColor = Color(colors.accent),
                            size = 64.dp
                        )
                        Text(
                            text = "C-90",
                            color = Color(colors.textSecondary),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        CassetteReel(
                            spinDegrees = spinDegrees,
                            tapeFillFraction = 0.35f + progress * 0.65f,
                            accentColor = Color(colors.accent),
                            size = 64.dp
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = true, metrics = metrics)
                if (config.showProgressBar) {
                    Spacer(Modifier.height(14.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = true, metrics = metrics)
                }
                Spacer(Modifier.height(16.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = true, metrics = metrics)
            }
        }
    } else {
        // Widget Preview matching widget_cassette_side.xml
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.paddingH.dp, vertical = metrics.paddingV.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(metrics.cassetteSideWidthDp.dp)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .padding(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ArtworkBox(
                    albumArt = playback.albumArt,
                    cornerRadiusDp = minOf(config.artCornerRadiusDp, 10),
                    colors = colors,
                    onClick = callbacks.onArtClick,
                    modifier = Modifier.size(metrics.artworkDp.dp)
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CassetteReel(
                        spinDegrees = spinDegrees,
                        tapeFillFraction = 1f - progress * 0.65f,
                        accentColor = Color(colors.accent),
                        size = metrics.reelDp.dp
                    )
                    Text(
                        text = "C-90",
                        color = Color(colors.textSecondary),
                        fontSize = (metrics.timeSp * 0.85f).sp,
                        fontWeight = FontWeight.Bold
                    )
                    CassetteReel(
                        spinDegrees = spinDegrees,
                        tapeFillFraction = 0.35f + progress * 0.65f,
                        accentColor = Color(colors.accent),
                        size = metrics.reelDp.dp
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Box(modifier = Modifier.padding(end = if (config.showSourceButton) (metrics.sourceBadgeDp + 4f).dp else 0.dp)) {
                    TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = false, metrics = metrics)
                }
                if (config.showProgressBar) {
                    Spacer(Modifier.height(5.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false, metrics = metrics)
                }
                Spacer(Modifier.height(4.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false, metrics = metrics)
            }
        }
    }
}

@Composable
private fun CassetteCenterDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    spinDegrees: Float,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isFullScreen) 22.dp else metrics.paddingH.dp,
                vertical = if (isFullScreen) 24.dp else metrics.paddingV.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (isFullScreen) Spacer(Modifier.height(24.dp))

        // Top Metadata Strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (config.showSourceButton && !isFullScreen) (metrics.sourceBadgeDp + 4f).dp else 0.dp)
        ) {
            TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = isFullScreen, metrics = metrics)
        }

        // Center Cassette Window: [Left Spinning Reel]  [Center Album Cover]  [Right Spinning Reel]
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = if (isFullScreen) 18.dp else 4.dp)
                .clip(RoundedCornerShape(if (isFullScreen) 20.dp else 12.dp))
                .background(Color.Black.copy(alpha = 0.44f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(if (isFullScreen) 20.dp else 12.dp))
                .padding(horizontal = if (isFullScreen) 16.dp else 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CassetteReel(
                    spinDegrees = spinDegrees,
                    tapeFillFraction = 1f - progress * 0.65f,
                    accentColor = Color(colors.accent),
                    size = if (isFullScreen) 82.dp else metrics.reelDp.dp
                )

                ArtworkBox(
                    albumArt = playback.albumArt,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    colors = colors,
                    onClick = callbacks.onArtClick,
                    modifier = Modifier.size(if (isFullScreen) 156.dp else metrics.artworkDp.dp)
                )

                CassetteReel(
                    spinDegrees = spinDegrees,
                    tapeFillFraction = 0.35f + progress * 0.65f,
                    accentColor = Color(colors.accent),
                    size = if (isFullScreen) 82.dp else metrics.reelDp.dp
                )
            }
        }

        // Bottom Progress Bar + Mechanical Deck Controls
        Column(modifier = Modifier.fillMaxWidth()) {
            if (config.showProgressBar) {
                DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = isFullScreen, metrics = metrics)
                Spacer(Modifier.height(if (isFullScreen) 14.dp else 4.dp))
            }
            DeckTransportRow(config, colors, playback, callbacks, isFullScreen = isFullScreen, metrics = metrics)
        }
    }
}

@Composable
private fun ModernArtworkDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    if (isFullScreen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(28.dp))

            ArtworkBox(
                albumArt = playback.albumArt,
                cornerRadiusDp = config.artCornerRadiusDp,
                colors = colors,
                onClick = callbacks.onArtClick,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = true, metrics = metrics)
                if (config.showProgressBar) {
                    Spacer(Modifier.height(14.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = true, metrics = metrics)
                }
                Spacer(Modifier.height(16.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = true, metrics = metrics)
            }
        }
    } else if (metrics.isTallLayout) {
        // Tall/Square Widget Preview matching widget_modern_artwork_tall.xml
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.paddingH.dp, vertical = metrics.paddingV.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ArtworkBox(
                albumArt = playback.albumArt,
                cornerRadiusDp = config.artCornerRadiusDp,
                colors = colors,
                onClick = callbacks.onArtClick,
                modifier = Modifier.size(metrics.artworkDp.dp)
            )
            Spacer(Modifier.height(6.dp))
            TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = false, metrics = metrics)
            if (config.showProgressBar) {
                Spacer(Modifier.height(5.dp))
                DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false, metrics = metrics)
            }
            Spacer(Modifier.height(6.dp))
            DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false, metrics = metrics)
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.paddingH.dp, vertical = metrics.paddingV.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkBox(
                albumArt = playback.albumArt,
                cornerRadiusDp = config.artCornerRadiusDp,
                colors = colors,
                onClick = callbacks.onArtClick,
                modifier = Modifier.size(metrics.artworkDp.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Box(modifier = Modifier.padding(end = if (config.showSourceButton) (metrics.sourceBadgeDp + 4f).dp else 0.dp)) {
                    TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = false, metrics = metrics)
                }
                if (config.showProgressBar) {
                    Spacer(Modifier.height(6.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false, metrics = metrics)
                }
                Spacer(Modifier.height(6.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false, metrics = metrics)
            }
        }
    }
}

@Composable
private fun AlbumPosterDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = callbacks.onArtClick
            )
    ) {
        if (playback.albumArt != null && !playback.albumArt.isRecycled) {
            Image(
                bitmap = playback.albumArt.asImageBitmap(),
                contentDescription = "Album poster",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(colors.accent).copy(alpha = 0.55f),
                                Color(colors.surface)
                            )
                        )
                    )
            )
        }

        // Readability Scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.35f),
                        0.32f to Color.Transparent,
                        0.62f to Color.Black.copy(alpha = 0.58f),
                        1.0f to Color.Black.copy(alpha = 0.90f)
                    )
                )
        )

        val posterColors = colors.copy(
            textPrimary = 0xFFFFFFFF.toInt(),
            textSecondary = 0xFFDCE6F7.toInt()
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    horizontal = if (isFullScreen) 24.dp else metrics.paddingH.dp,
                    vertical = if (isFullScreen) 24.dp else metrics.paddingV.dp
                )
        ) {
            TrackMetadataBlock(config, posterColors, playback, centered = false, isFullScreen = isFullScreen, metrics = metrics)
            if (config.showProgressBar) {
                Spacer(Modifier.height(if (isFullScreen) 14.dp else 6.dp))
                DeckProgressBar(config, posterColors, playback, callbacks.onSeekTo, interactive = isFullScreen, metrics = metrics)
            }
            Spacer(Modifier.height(if (isFullScreen) 16.dp else 6.dp))
            DeckTransportRow(config, posterColors, playback, callbacks, isFullScreen = isFullScreen, metrics = metrics)
        }
    }
}

@Composable
private fun SpinningVinylDisc(
    albumArt: Bitmap?,
    spinDegrees: Float,
    colors: ResolvedWidgetColors,
    discSize: Dp,
    labelFraction: Float
) {
    Box(
        modifier = Modifier
            .size(discSize)
            .rotate(spinDegrees),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Matte black vinyl platter
            drawCircle(color = Color(0xFF101218), radius = r, center = center)

            // Specular glossy sheen wedges
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = -55f,
                sweepAngle = 34f,
                useCenter = true
            )
            drawArc(
                color = Color.White.copy(alpha = 0.09f),
                startAngle = 125f,
                sweepAngle = 34f,
                useCenter = true
            )

            // Micro-grooves
            val grooveFractions = floatArrayOf(0.92f, 0.84f, 0.76f, 0.68f, 0.60f, 0.52f)
            grooveFractions.forEachIndexed { idx, frac ->
                drawCircle(
                    color = Color.White.copy(alpha = if (idx % 2 == 0) 0.14f else 0.08f),
                    radius = r * frac,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
            }

            // Outer rim highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = r - 1f,
                center = center,
                style = Stroke(width = 2f)
            )
        }

        // Center circular album artwork label
        val labelSize = discSize * labelFraction
        Box(
            modifier = Modifier
                .size(labelSize)
                .clip(CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (albumArt != null && !albumArt.isRecycled) {
                Image(
                    bitmap = albumArt.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(colors.accent))
                )
            }
            // Metallic spindle hole
            Box(
                modifier = Modifier
                    .size(labelSize * 0.22f)
                    .clip(CircleShape)
                    .background(Color(0xFFE2E8F0))
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0E1015))
            )
        }
    }
}

@Composable
private fun TurntableTonearm(
    angleDegrees: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val pivot = Offset(size.width * 0.68f, size.height * 0.16f)

        // Base mount
        drawCircle(color = Color(0xFF232B38), radius = size.width * 0.22f, center = pivot)
        drawCircle(
            color = Color(0xFFCBD5E1),
            radius = size.width * 0.22f,
            center = pivot,
            style = Stroke(width = 2.5f)
        )

        rotate(degrees = angleDegrees, pivot = pivot) {
            val elbow = Offset(pivot.x, size.height * 0.68f)
            val tip = Offset(pivot.x - size.width * 0.20f, size.height * 0.84f)
            drawLine(
                color = Color(0xFFE2E8F0),
                start = pivot,
                end = elbow,
                strokeWidth = size.width * 0.085f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE2E8F0),
                start = elbow,
                end = tip,
                strokeWidth = size.width * 0.085f,
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = Color(0xFF151921),
                topLeft = Offset(tip.x - size.width * 0.11f, tip.y - size.height * 0.05f),
                size = Size(size.width * 0.22f, size.height * 0.13f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawCircle(
                color = accentColor,
                radius = size.width * 0.05f,
                center = Offset(tip.x, tip.y + size.height * 0.04f)
            )
        }

        drawCircle(color = Color(0xFFF1F5F9), radius = size.width * 0.08f, center = pivot)
    }
}

@Composable
private fun CassetteReel(
    spinDegrees: Float,
    tapeFillFraction: Float,
    accentColor: Color,
    size: Dp
) {
    Canvas(
        modifier = Modifier
            .size(size)
            .rotate(spinDegrees)
    ) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)

        // Magnetic tape spool ring (grows/shrinks with song progress!)
        val spoolR = r * (0.52f + 0.44f * tapeFillFraction.coerceIn(0f, 1f))
        drawCircle(color = Color(0xFF2A1D19), radius = spoolR, center = c)
        drawCircle(
            color = accentColor.copy(alpha = 0.45f),
            radius = spoolR,
            center = c,
            style = Stroke(width = 1.5f)
        )

        // Inner plastic wheel + 3 teeth
        drawCircle(color = Color(0xFFE2E8F0), radius = r * 0.46f, center = c)
        drawCircle(color = Color(0xFF0E1117), radius = r * 0.26f, center = c)
        for (i in 0 until 3) {
            rotate(degrees = i * 120f, pivot = c) {
                drawLine(
                    color = Color(0xFF0E1117),
                    start = Offset(c.x, c.y - r * 0.26f),
                    end = Offset(c.x, c.y - r * 0.45f),
                    strokeWidth = r * 0.14f
                )
            }
        }
    }
}

@Composable
private fun ArtworkBox(
    albumArt: Bitmap?,
    cornerRadiusDp: Int,
    colors: ResolvedWidgetColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(colors.accent).copy(alpha = 0.55f), Color(colors.surfaceElevated))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (albumArt != null && !albumArt.isRecycled) {
            Image(
                bitmap = albumArt.asImageBitmap(),
                contentDescription = "Album cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
private fun TrackMetadataBlock(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    centered: Boolean,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val fontFamily = config.fontStyle.toFontFamily()
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Text(
            text = playback.title,
            color = Color(colors.textPrimary),
            fontSize = if (isFullScreen) (23f * config.textScale).sp else metrics.titleSp.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            textAlign = textAlign,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (config.showArtist) {
            Text(
                text = playback.artist,
                color = Color(colors.textSecondary),
                fontSize = if (isFullScreen) (15.5f * config.textScale).sp else metrics.artistSp.sp,
                fontFamily = fontFamily,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (config.showAlbum && playback.album.isNotBlank()) {
            Text(
                text = playback.album,
                color = Color(colors.textSecondary).copy(alpha = 0.76f),
                fontSize = if (isFullScreen) (13f * config.textScale).sp else metrics.albumSp.sp,
                fontFamily = fontFamily,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeckProgressBar(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    onSeekTo: (Long) -> Unit,
    interactive: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val duration = playback.durationMs.coerceAtLeast(1L)
    val liveFraction = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(liveFraction) }
    val displayFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayPosMs = if (isScrubbing) (scrubFraction * duration).toLong() else playback.positionMs

    Column(modifier = Modifier.fillMaxWidth()) {
        if (interactive) {
            Slider(
                value = displayFraction,
                onValueChange = {
                    isScrubbing = true
                    scrubFraction = it
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    if (playback.durationMs > 0L) {
                        onSeekTo((scrubFraction * playback.durationMs).toLong())
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color(colors.accent),
                    activeTrackColor = Color(colors.accent),
                    inactiveTrackColor = Color(colors.progressTrack)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            )
        } else {
            val barH = metrics.progressHeightDp.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barH)
                    .clip(CircleShape)
                    .background(Color(colors.progressTrack))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction.coerceIn(0.01f, 1f))
                        .height(barH)
                        .clip(CircleShape)
                        .background(Color(colors.accent))
                )
            }
        }

        if (config.showTimestamps) {
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = SourceResolver.formatDuration(displayPosMs),
                    color = Color(colors.textSecondary),
                    fontSize = if (interactive) 11.sp else metrics.timeSp.sp
                )
                Text(
                    text = SourceResolver.formatDuration(playback.durationMs),
                    color = Color(colors.textSecondary),
                    fontSize = if (interactive) 11.sp else metrics.timeSp.sp
                )
            }
        }
    }
}

@Composable
private fun DeckTransportRow(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean,
    metrics: ComputedWidgetMetrics
) {
    val iconColor = Color(colors.textPrimary)
    val accent = Color(colors.accent)
    val onAccent = Color(colors.onAccent)

    val skipDp = if (isFullScreen) 52.dp else metrics.skipButtonDp.dp
    val skipIconDp = if (isFullScreen) 34.dp else (metrics.skipButtonDp * 0.72f).dp
    val playDp = if (isFullScreen) 66.dp else metrics.playButtonDp.dp
    val playIconDp = if (isFullScreen) 38.dp else (metrics.playButtonDp * 0.62f).dp
    val extraDp = if (isFullScreen) 44.dp else metrics.extraButtonDp.dp
    val extraIconDp = if (isFullScreen) 26.dp else (metrics.extraButtonDp * 0.62f).dp
    val playGapDp = if (isFullScreen) 18.dp else (metrics.playButtonDp * 0.26f).coerceIn(6f, 16f).dp
    val extraGapDp = if (isFullScreen) 12.dp else (metrics.playButtonDp * 0.18f).coerceIn(4f, 12f).dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (config.showSkipButtons) {
            IconButton(
                onClick = callbacks.onPrevious,
                modifier = Modifier.size(skipDp)
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = iconColor,
                    modifier = Modifier.size(skipIconDp)
                )
            }
            Spacer(Modifier.width(playGapDp))
        }

        Box(
            modifier = Modifier
                .size(playDp)
                .clip(CircleShape)
                .background(accent)
                .clickable(onClick = callbacks.onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Play or Pause",
                tint = onAccent,
                modifier = Modifier.size(playIconDp)
            )
        }

        if (config.showSkipButtons) {
            Spacer(Modifier.width(playGapDp))
            IconButton(
                onClick = callbacks.onNext,
                modifier = Modifier.size(skipDp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = iconColor,
                    modifier = Modifier.size(skipIconDp)
                )
            }
        }

        if (config.extraButtonAction != ExtraButtonAction.NONE) {
            Spacer(Modifier.width(extraGapDp))
            val extraIcon = when (config.extraButtonAction) {
                ExtraButtonAction.SEEK_BACK_10 -> Icons.Rounded.Replay10
                ExtraButtonAction.SEEK_FORWARD_10 -> Icons.Rounded.Forward10
                ExtraButtonAction.CYCLE_STYLE -> Icons.Rounded.Palette
                ExtraButtonAction.OPEN_SOURCE_APP, ExtraButtonAction.OPEN_CADENCE -> Icons.AutoMirrored.Rounded.OpenInNew
                ExtraButtonAction.NONE -> Icons.AutoMirrored.Rounded.OpenInNew
            }
            IconButton(
                onClick = callbacks.onExtraAction,
                modifier = Modifier.size(extraDp)
            ) {
                Icon(
                    imageVector = extraIcon,
                    contentDescription = config.extraButtonAction.displayName,
                    tint = iconColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(extraIconDp)
                )
            }
        }
    }
}

@Composable
fun TopRightSourceButton(
    packageName: String?,
    appLabel: String?,
    isAutoMode: Boolean,
    colors: ResolvedWidgetColors,
    showLabelPill: Boolean,
    badgeSizeDp: Dp = 30.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appIcon = remember(packageName) {
        packageName?.let { InstalledPlayersScanner.loadAppIconBitmap(context, it, 96) }
    }
    val accent = Color(colors.accent)
    val ringColor = if (isAutoMode) accent.copy(alpha = 0.85f) else accent

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(colors.surfaceElevated).copy(alpha = 0.90f))
            .border(if (isAutoMode) 1.2.dp else 1.8.dp, ringColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(
                start = if (showLabelPill) 10.dp else 2.dp,
                end = 2.dp,
                top = 2.dp,
                bottom = 2.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showLabelPill) {
            Icon(
                imageVector = if (isAutoMode) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (isAutoMode) Color(colors.textSecondary) else accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (isAutoMode) {
                    "Auto" + (appLabel?.let { " · $it" } ?: "")
                } else {
                    appLabel ?: "Pinned"
                },
                color = Color(colors.textPrimary),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(7.dp))
        }

        Box(modifier = Modifier.size(badgeSizeDp), contentAlignment = Alignment.Center) {
            if (isAutoMode) {
                Box(
                    modifier = Modifier
                        .size(badgeSizeDp * 0.92f)
                        .clip(CircleShape)
                        .background(Color(colors.surfaceElevated)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_auto_mode),
                        contentDescription = "Auto mode",
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color(colors.textPrimary)),
                        modifier = Modifier.size(badgeSizeDp * 0.60f)
                    )
                }
            } else if (appIcon != null && !appIcon.isRecycled) {
                Image(
                    bitmap = appIcon.asImageBitmap(),
                    contentDescription = appLabel ?: "Source App",
                    modifier = Modifier
                        .size(badgeSizeDp * 0.88f)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(badgeSizeDp * 0.88f)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Pinned",
                        tint = accent,
                        modifier = Modifier.size(badgeSizeDp * 0.52f)
                    )
                }
            }

            // Corner lock dot when Pinned in compact widget preview
            if (!showLabelPill && !isAutoMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size((badgeSizeDp * 0.34f).coerceAtLeast(8.dp))
                        .clip(CircleShape)
                        .background(accent)
                        .border(1.dp, Color.White, CircleShape)
                )
            }
        }
    }
}
