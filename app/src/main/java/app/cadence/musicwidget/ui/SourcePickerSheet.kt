package app.cadence.musicwidget.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.musicwidget.media.InstalledPlayersScanner
import app.cadence.musicwidget.model.AppFilterMode
import app.cadence.musicwidget.model.InstalledAppInfo
import app.cadence.musicwidget.model.SourceSelectionMode

@Composable
fun SourcePickerContent(
    currentMode: SourceSelectionMode,
    currentPinnedPackage: String?,
    activePackages: Set<String>,
    cachedPackages: Set<String> = emptySet(),
    favoritePackages: Set<String>,
    appFilterMode: AppFilterMode = AppFilterMode.EXCLUDE_SELECTED,
    excludedPackages: Set<String> = emptySet(),
    includedPackages: Set<String> = emptySet(),
    onSelectAuto: () -> Unit,
    onSelectPackage: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleAppAllowed: ((String, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showAllApps by remember { mutableStateOf(false) }
    var sessionTouchedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    val installedApps = remember(
        activePackages,
        cachedPackages,
        favoritePackages,
        appFilterMode,
        excludedPackages,
        includedPackages,
        sessionTouchedPackages
    ) {
        InstalledPlayersScanner.scanInstalledApps(
            context = context,
            activePackages = activePackages,
            favoritePackages = favoritePackages,
            cachedPackages = cachedPackages,
            extraTrackedPackages = excludedPackages + includedPackages + sessionTouchedPackages,
            isAllowedPredicate = { pkg ->
                when (appFilterMode) {
                    AppFilterMode.EXCLUDE_SELECTED -> pkg !in excludedPackages
                    AppFilterMode.INCLUDE_ONLY -> pkg in includedPackages
                }
            }
        )
    }

    val filteredApps = remember(installedApps, searchQuery, showAllApps, sessionTouchedPackages) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            val matchesFilter = showAllApps || q.isNotBlank() ||
                app.packageName in sessionTouchedPackages ||
                !app.isAllowed ||
                app.isActiveSession || app.isCachedRecent || app.isFavorite || app.isDetectedMusicPlayer
            val matchesQuery = q.isBlank() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = "Music Source",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Follow playing apps, lock to one client, or tap the block icon to hide an app (like a browser).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))

        // Auto Mode Card
        val isAutoSelected = currentMode == SourceSelectionMode.AUTO
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isAutoSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = if (isAutoSelected) 1.5.dp else 1.dp,
                    color = if (isAutoSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    },
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable(onClick = onSelectAuto)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(app.cadence.musicwidget.R.drawable.ic_auto_mode),
                        contentDescription = "Auto mode",
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto (Follow Playing)",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Automatically switches to whichever allowed music app is active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isAutoSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Search & Filter bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search apps (e.g. Nori, Spotify, Firefox…)") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !showAllApps,
                onClick = { showAllApps = false },
                label = { Text("Music & Recent") }
            )
            FilterChip(
                selected = showAllApps,
                onClick = { showAllApps = true },
                label = { Text("All Installed (${installedApps.size})") }
            )
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 380.dp)
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                val isSelected = currentMode == SourceSelectionMode.PINNED &&
                    currentPinnedPackage == app.packageName
                SourceAppRow(
                    app = app,
                    isSelected = isSelected,
                    onClick = { onSelectPackage(app.packageName) },
                    onToggleFavorite = { onToggleFavorite(app.packageName) },
                    onToggleAllowed = onToggleAppAllowed?.let { cb ->
                        {
                            sessionTouchedPackages = sessionTouchedPackages + app.packageName
                            cb(app.packageName, !app.isAllowed)
                        }
                    }
                )
            }
            if (filteredApps.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No matching apps found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap 'All Installed' above to lock or hide any app on your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceAppRow(
    app: InstalledAppInfo,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleAllowed: (() -> Unit)?
) {
    val context = LocalContext.current
    val iconBitmap: Bitmap? = remember(app.packageName) {
        InstalledPlayersScanner.loadAppIconBitmap(context, app.packageName, 96)
    }
    val contentAlpha = if (app.isAllowed) 1f else 0.52f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconBitmap != null && !iconBitmap.isRecycled) {
            Image(
                bitmap = iconBitmap.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .alpha(contentAlpha)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .alpha(contentAlpha),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).alpha(contentAlpha)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.label,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!app.isAllowed) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "HIDDEN",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                } else if (app.isActiveSession) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "LIVE",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                } else if (app.isCachedRecent) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "RECENT",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onToggleAllowed != null) {
            IconButton(onClick = onToggleAllowed) {
                Icon(
                    imageVector = if (app.isAllowed) Icons.Rounded.VisibilityOff else Icons.Rounded.Block,
                    contentDescription = if (app.isAllowed) "Exclude app from Cadence" else "Re-include app in Cadence",
                    tint = if (app.isAllowed) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (app.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = "Include in 1-tap widget cycle",
                tint = if (app.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Pinned",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
