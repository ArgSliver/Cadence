package app.cadence.musicwidget.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import app.cadence.musicwidget.theme.ResolvedWidgetColors
import app.cadence.musicwidget.ui.components.CadencePlayerDeck
import app.cadence.musicwidget.ui.components.DeckCallbacks
import app.cadence.musicwidget.ui.components.DeckPlaybackUiState

@Composable
fun NowPlayingScreen(
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    playback: DeckPlaybackUiState,
    callbacks: DeckCallbacks,
    hasNotificationAccess: Boolean,
    isImmersive: Boolean,
    onToggleImmersive: () -> Unit,
    onSelectStyle: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isImmersive) 10.dp else 16.dp,
                vertical = if (isImmersive) 10.dp else 12.dp
            )
    ) {
        if (!hasNotificationAccess && !isImmersive) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Media Session Access",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Lets Cadence read & control Nori, Spotify, Symfonium, and all other players offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Grant")
                    }
                }
            }
        }

        // Full-Screen Player Deck
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CadencePlayerDeck(
                config = config,
                colors = colors,
                playback = playback,
                callbacks = callbacks,
                isFullScreen = true,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle top-left immersive fullscreen toggle button
            IconButton(
                onClick = onToggleImmersive,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(colors.surfaceElevated).copy(alpha = 0.72f))
                    .size(36.dp)
            ) {
                Icon(
                    imageVector = if (isImmersive) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = if (isImmersive) "Exit full screen" else "Immersive full screen",
                    tint = Color(colors.textPrimary),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (!isImmersive) {
            Spacer(Modifier.height(12.dp))
            // Quick Style Switcher Strip right below the deck
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(WidgetStyle.entries) { style ->
                    FilterChip(
                        selected = config.style == style,
                        onClick = { onSelectStyle(style) },
                        label = { Text(style.displayName) }
                    )
                }
            }
        }
    }
}
