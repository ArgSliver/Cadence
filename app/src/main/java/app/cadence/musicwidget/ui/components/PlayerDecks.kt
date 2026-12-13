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
                    config.style == WidgetStyle.CASSETTE_RETRO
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
                config, colors, playback, callbacks, spinDegrees, tonearmAngle, isFullScreen
            )
            WidgetStyle.VINYL_CENTER -> VinylCenterDeck(
                config, colors, playback, callbacks, spinDegrees, tonearmAngle, isFullScreen
            )
            WidgetStyle.IPOD_CLASSIC -> IpodClassicDeck(
                config, colors, playback, callbacks, isFullScreen
            )
            WidgetStyle.IPOD_COMPACT -> IpodCompactDeck(
                config, colors, playback, callbacks, isFullScreen
            )
            WidgetStyle.CASSETTE_RETRO -> CassetteRetroDeck(
                config, colors, playback, callbacks, spinDegrees, isFullScreen
            )
            WidgetStyle.MODERN_ARTWORK -> ModernArtworkDeck(
                config, colors, playback, callbacks, isFullScreen
            )
            WidgetStyle.ALBUM_POSTER -> AlbumPosterDeck(
                config, colors, playback, callbacks, isFullScreen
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
                onClick = callbacks.onSourceClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(if (isFullScreen) 16.dp else 10.dp)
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
    isFullScreen: Boolean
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
                TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = true)
                if (config.showProgressBar) {
                    Spacer(Modifier.height(16.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = true)
                }
                Spacer(Modifier.height(18.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = true)
            }
        }
    } else {
        // Compact Widget Preview matching widget_vinyl_side.xml
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(width = 148.dp, height = 104.dp)) {
                Box(
                    modifier = Modifier
                        .size(94.dp)
                        .align(Alignment.CenterEnd)
                        .offset(x = (-4).dp),
                    contentAlignment = Alignment.Center
                ) {
                    SpinningVinylDisc(
                        albumArt = playback.albumArt,
                        spinDegrees = spinDegrees,
                        colors = colors,
                        discSize = 94.dp,
                        labelFraction = 0.38f
                    )
                }

                ArtworkBox(
                    albumArt = playback.albumArt,
                    cornerRadiusDp = config.artCornerRadiusDp,
                    colors = colors,
                    onClick = callbacks.onArtClick,
                    modifier = Modifier
                        .size(92.dp)
                        .align(Alignment.CenterStart)
                )

                if (config.showTonearm) {
                    TurntableTonearm(
                        angleDegrees = tonearmAngle,
                        accentColor = Color(colors.accent),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(width = 38.dp, height = 68.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.padding(end = if (config.showSourceButton) 36.dp else 0.dp)) {
                    TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = false)
                }
                if (config.showProgressBar) {
                    Spacer(Modifier.height(8.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false)
                }
                Spacer(Modifier.height(6.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false)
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
    isFullScreen: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFullScreen) Modifier.fillMaxSize() else Modifier)
            .padding(if (isFullScreen) 24.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isFullScreen) Arrangement.SpaceBetween else Arrangement.Center
    ) {
        if (isFullScreen) Spacer(Modifier.height(24.dp))

        val discSize = if (isFullScreen) 264.dp else 132.dp
        Box(
            modifier = Modifier.size(width = discSize + 36.dp, height = discSize),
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
                    labelFraction = 0.44f
                )
            }

            if (config.showTonearm) {
                TurntableTonearm(
                    angleDegrees = tonearmAngle,
                    accentColor = Color(colors.accent),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(
                            width = if (isFullScreen) 84.dp else 46.dp,
                            height = if (isFullScreen) 168.dp else 86.dp
                        )
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(if (isFullScreen) 16.dp else 8.dp))
            TrackMetadataBlock(config, colors, playback, centered = true, isFullScreen = isFullScreen)
            if (config.showProgressBar) {
                Spacer(Modifier.height(if (isFullScreen) 14.dp else 6.dp))
                DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = isFullScreen)
            }
            Spacer(Modifier.height(if (isFullScreen) 16.dp else 6.dp))
            DeckTransportRow(config, colors, playback, callbacks, isFullScreen = isFullScreen)
        }
    }
}

@Composable
private fun IpodClassicDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean
) {
    val wheelColor = Color(colors.wheelColor)
    val wheelTint = Color(colors.wheelIconTint)
    val fontFamily = config.fontStyle.toFontFamily()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFullScreen) Modifier.fillMaxSize() else Modifier)
            .padding(if (isFullScreen) 22.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isFullScreen) Arrangement.SpaceBetween else Arrangement.spacedBy(10.dp)
    ) {
        // Recessed Classic LCD Screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFullScreen) Modifier.weight(1f) else Modifier)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF101828), Color(0xFF090D16))
                    )
                )
                .border(2.5.dp, Color.Black.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .padding(if (isFullScreen) 16.dp else 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (config.showSourceButton) 40.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (playback.isPlaying) "▶ NOW PLAYING" else "❚❚ PAUSED",
                        color = Color(colors.accent),
                        fontSize = if (isFullScreen) 12.sp else 10.sp,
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

                Spacer(Modifier.height(if (isFullScreen) 14.dp else 8.dp))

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
                        modifier = Modifier.size(if (isFullScreen) 112.dp else 56.dp)
                    )
                    Spacer(Modifier.width(if (isFullScreen) 16.dp else 10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.title,
                            color = Color.White,
                            fontSize = ((if (isFullScreen) 20f else 14f) * config.textScale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = if (isFullScreen) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (config.showArtist) {
                            Text(
                                text = playback.artist,
                                color = Color(0xFFC2CEE0),
                                fontSize = ((if (isFullScreen) 15f else 11.5f) * config.textScale).sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (config.showAlbum && playback.album.isNotBlank()) {
                            Text(
                                text = playback.album,
                                color = Color(0xFF8B99B0),
                                fontSize = ((if (isFullScreen) 13f else 10f) * config.textScale).sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (config.showProgressBar) {
                    Spacer(Modifier.height(if (isFullScreen) 20.dp else 8.dp))
                    DeckProgressBar(
                        config = config,
                        colors = colors.copy(textSecondary = 0xFFB8C4D8.toInt()),
                        playback = playback,
                        onSeekTo = callbacks.onSeekTo,
                        interactive = isFullScreen
                    )
                }
            }
        }

        if (isFullScreen) Spacer(Modifier.height(26.dp))

        // Iconic Click Wheel
        val wheelSize = if (isFullScreen) 236.dp else 134.dp
        Box(
            modifier = Modifier
                .size(wheelSize)
                .clip(CircleShape)
                .background(wheelColor)
                .border(2.dp, Color.Black.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // MENU top
            Text(
                text = "MENU",
                color = wheelTint,
                fontSize = if (isFullScreen) 13.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFullScreen) 20.dp else 10.dp)
                    .clickable(onClick = callbacks.onArtClick)
            )

            // Previous left
            IconButton(
                onClick = callbacks.onPrevious,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = if (isFullScreen) 12.dp else 4.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = wheelTint,
                    modifier = Modifier.size(if (isFullScreen) 30.dp else 20.dp)
                )
            }

            // Next right
            IconButton(
                onClick = callbacks.onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = if (isFullScreen) 12.dp else 4.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = wheelTint,
                    modifier = Modifier.size(if (isFullScreen) 30.dp else 20.dp)
                )
            }

            // Play/Pause bottom
            IconButton(
                onClick = callbacks.onPlayPause,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isFullScreen) 10.dp else 2.dp)
            ) {
                Icon(
                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = wheelTint,
                    modifier = Modifier.size(if (isFullScreen) 30.dp else 20.dp)
                )
            }

            // Center Tactile Select Button
            Box(
                modifier = Modifier
                    .size(wheelSize * 0.36f)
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
    isFullScreen: Boolean
) {
    val wheelColor = Color(colors.wheelColor)
    val wheelTint = Color(colors.wheelIconTint)
    val fontFamily = config.fontStyle.toFontFamily()
    val wheelSize = if (isFullScreen) 176.dp else 118.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFullScreen) Modifier.fillMaxSize() else Modifier)
            .padding(if (isFullScreen) 18.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isFullScreen) 16.dp else 10.dp)
    ) {
        // Left: Recessed Classic LCD Screen
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF101828), Color(0xFF090D16))
                    )
                )
                .border(2.dp, Color.Black.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .padding(if (isFullScreen) 14.dp else 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isFullScreen) 12.dp else 6.dp)
            ) {
                Text(
                    text = if (playback.isPlaying) "▶ NOW PLAYING" else "❚❚ PAUSED",
                    color = Color(colors.accent),
                    fontSize = if (isFullScreen) 11.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    letterSpacing = 0.9.sp,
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
                        modifier = Modifier.size(if (isFullScreen) 76.dp else 48.dp)
                    )
                    Spacer(Modifier.width(if (isFullScreen) 12.dp else 8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.title,
                            color = Color.White,
                            fontSize = ((if (isFullScreen) 17f else 13f) * config.textScale).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = if (isFullScreen) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (config.showArtist) {
                            Text(
                                text = playback.artist,
                                color = Color(0xFFC2CEE0),
                                fontSize = ((if (isFullScreen) 13.5f else 11f) * config.textScale).sp,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (config.showAlbum && playback.album.isNotBlank()) {
                            Text(
                                text = playback.album,
                                color = Color(0xFF8B99B0),
                                fontSize = ((if (isFullScreen) 12f else 9.5f) * config.textScale).sp,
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
                        interactive = isFullScreen
                    )
                }
            }
        }

        // Right: Thumb-Friendly Click Wheel (with top padding so top-right source button sits cleanly above)
        Box(
            modifier = Modifier
                .padding(top = if (config.showSourceButton) (if (isFullScreen) 36.dp else 14.dp) else 0.dp)
                .size(wheelSize)
                .clip(CircleShape)
                .background(wheelColor)
                .border(2.dp, Color.Black.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "MENU",
                color = wheelTint,
                fontSize = if (isFullScreen) 11.sp else 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFullScreen) 14.dp else 8.dp)
                    .clickable(onClick = callbacks.onArtClick)
            )

            IconButton(
                onClick = callbacks.onPrevious,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = if (isFullScreen) 6.dp else 2.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = wheelTint,
                    modifier = Modifier.size(if (isFullScreen) 26.dp else 18.dp)
                )
            }

            IconButton(
                onClick = callbacks.onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = if (isFullScreen) 6.dp else 2.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = wheelTint,
                    modifier = Modifier.size(if (isFullScreen) 26.dp else 18.dp)
                )
            }

            IconButton(
                onClick = callbacks.onPlayPause,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isFullScreen) 4.dp else 0.dp)
            ) {
                Icon(
                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = wheelTint,
                    modifier = Modifier.size(if (isFullScreen) 26.dp else 18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(wheelSize * 0.35f)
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
    isFullScreen: Boolean
) {
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFullScreen) Modifier.fillMaxSize() else Modifier)
            .padding(if (isFullScreen) 22.dp else 14.dp),
        verticalArrangement = if (isFullScreen) Arrangement.SpaceBetween else Arrangement.spacedBy(10.dp)
    ) {
        // Top Label Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = if (config.showSourceButton) 40.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkBox(
                albumArt = playback.albumArt,
                cornerRadiusDp = minOf(config.artCornerRadiusDp, 10),
                colors = colors,
                onClick = callbacks.onArtClick,
                modifier = Modifier.size(if (isFullScreen) 64.dp else 44.dp)
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = isFullScreen)
            }
        }

        // Recessed Dual-Reel Cassette Window
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFullScreen) 186.dp else 72.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.44f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(horizontal = if (isFullScreen) 22.dp else 12.dp),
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
                    size = if (isFullScreen) 92.dp else 44.dp
                )

                // Tape bridge indicator
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "TYPE II · CrO₂",
                        color = Color(colors.textSecondary),
                        fontSize = if (isFullScreen) 11.sp else 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    if (config.showProgressBar) {
                        Spacer(Modifier.height(6.dp))
                        DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = isFullScreen)
                    }
                }

                CassetteReel(
                    spinDegrees = spinDegrees,
                    tapeFillFraction = 0.35f + progress * 0.65f,
                    accentColor = Color(colors.accent),
                    size = if (isFullScreen) 92.dp else 44.dp
                )
            }
        }

        // Mechanical Deck Controls
        DeckTransportRow(config, colors, playback, callbacks, isFullScreen = isFullScreen)
    }
}

@Composable
private fun ModernArtworkDeck(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    isFullScreen: Boolean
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
                TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = true)
                if (config.showProgressBar) {
                    Spacer(Modifier.height(14.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = true)
                }
                Spacer(Modifier.height(16.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = true)
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkBox(
                albumArt = playback.albumArt,
                cornerRadiusDp = config.artCornerRadiusDp,
                colors = colors,
                onClick = callbacks.onArtClick,
                modifier = Modifier.size(96.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.padding(end = if (config.showSourceButton) 36.dp else 0.dp)) {
                    TrackMetadataBlock(config, colors, playback, centered = false, isFullScreen = false)
                }
                if (config.showProgressBar) {
                    Spacer(Modifier.height(8.dp))
                    DeckProgressBar(config, colors, playback, callbacks.onSeekTo, interactive = false)
                }
                Spacer(Modifier.height(6.dp))
                DeckTransportRow(config, colors, playback, callbacks, isFullScreen = false)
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
    isFullScreen: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFullScreen) Modifier.fillMaxSize() else Modifier.height(210.dp))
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
                .padding(if (isFullScreen) 24.dp else 14.dp)
        ) {
            TrackMetadataBlock(config, posterColors, playback, centered = false, isFullScreen = isFullScreen)
            if (config.showProgressBar) {
                Spacer(Modifier.height(if (isFullScreen) 14.dp else 8.dp))
                DeckProgressBar(config, posterColors, playback, callbacks.onSeekTo, interactive = isFullScreen)
            }
            Spacer(Modifier.height(if (isFullScreen) 16.dp else 8.dp))
            DeckTransportRow(config, posterColors, playback, callbacks, isFullScreen = isFullScreen)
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
    isFullScreen: Boolean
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
            fontSize = ((if (isFullScreen) 23f else 15f) * config.textScale).sp,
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
                fontSize = ((if (isFullScreen) 15.5f else 12f) * config.textScale).sp,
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
                fontSize = ((if (isFullScreen) 13f else 10.5f) * config.textScale).sp,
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
    interactive: Boolean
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color(colors.progressTrack))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction.coerceIn(0.01f, 1f))
                        .height(5.dp)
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
                    fontSize = 11.sp
                )
                Text(
                    text = SourceResolver.formatDuration(playback.durationMs),
                    color = Color(colors.textSecondary),
                    fontSize = 11.sp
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
    isFullScreen: Boolean
) {
    val iconColor = Color(colors.textPrimary)
    val accent = Color(colors.accent)
    val onAccent = Color(colors.onAccent)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (config.showSkipButtons) {
            IconButton(
                onClick = callbacks.onPrevious,
                modifier = Modifier.size(if (isFullScreen) 52.dp else 36.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = iconColor,
                    modifier = Modifier.size(if (isFullScreen) 32.dp else 22.dp)
                )
            }
            Spacer(Modifier.width(if (isFullScreen) 18.dp else 8.dp))
        }

        Box(
            modifier = Modifier
                .size(if (isFullScreen) 66.dp else 42.dp)
                .clip(CircleShape)
                .background(accent)
                .clickable(onClick = callbacks.onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Play or Pause",
                tint = onAccent,
                modifier = Modifier.size(if (isFullScreen) 36.dp else 24.dp)
            )
        }

        if (config.showSkipButtons) {
            Spacer(Modifier.width(if (isFullScreen) 18.dp else 8.dp))
            IconButton(
                onClick = callbacks.onNext,
                modifier = Modifier.size(if (isFullScreen) 52.dp else 36.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = iconColor,
                    modifier = Modifier.size(if (isFullScreen) 32.dp else 22.dp)
                )
            }
        }

        if (config.extraButtonAction != ExtraButtonAction.NONE) {
            Spacer(Modifier.width(if (isFullScreen) 12.dp else 4.dp))
            val extraIcon = when (config.extraButtonAction) {
                ExtraButtonAction.SEEK_BACK_10 -> Icons.Rounded.Replay10
                ExtraButtonAction.SEEK_FORWARD_10 -> Icons.Rounded.Forward10
                ExtraButtonAction.CYCLE_STYLE -> Icons.Rounded.Palette
                ExtraButtonAction.OPEN_SOURCE_APP, ExtraButtonAction.OPEN_CADENCE -> Icons.AutoMirrored.Rounded.OpenInNew
                ExtraButtonAction.NONE -> Icons.AutoMirrored.Rounded.OpenInNew
            }
            IconButton(
                onClick = callbacks.onExtraAction,
                modifier = Modifier.size(if (isFullScreen) 44.dp else 32.dp)
            ) {
                Icon(
                    imageVector = extraIcon,
                    contentDescription = config.extraButtonAction.displayName,
                    tint = iconColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(if (isFullScreen) 24.dp else 18.dp)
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appIcon = remember(packageName) {
        packageName?.let { InstalledPlayersScanner.loadAppIconBitmap(context, it, 96) }
    }
    val accent = Color(colors.accent)
    val ringColor = if (isAutoMode) Color.White.copy(alpha = 0.35f) else accent

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(colors.surfaceElevated).copy(alpha = 0.90f))
            .border(if (isAutoMode) 1.dp else 1.8.dp, ringColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(
                start = if (showLabelPill) 10.dp else 3.dp,
                end = 3.dp,
                top = 3.dp,
                bottom = 3.dp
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

        Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            if (isAutoMode) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(colors.surfaceElevated)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_auto_mode),
                        contentDescription = "Auto mode",
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color(colors.textPrimary)),
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (appIcon != null && !appIcon.isRecycled) {
                Image(
                    bitmap = appIcon.asImageBitmap(),
                    contentDescription = appLabel ?: "Source App",
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Pinned",
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Corner lock dot when Pinned in compact widget preview
            if (!showLabelPill && !isAutoMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .border(1.dp, Color.White, CircleShape)
                )
            }
        }
    }
}
