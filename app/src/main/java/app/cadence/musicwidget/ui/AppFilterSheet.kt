package app.cadence.musicwidget.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.musicwidget.media.InstalledPlayersScanner
import app.cadence.musicwidget.model.AppFilterMode
import app.cadence.musicwidget.model.InstalledAppInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppFilterSheetContent(
    filterMode: AppFilterMode,
    excludedPackages: Set<String>,
    includedPackages: Set<String>,
    activePackages: Set<String>,
    cachedPackages: Set<String>,
    favoritePackages: Set<String>,
    onSelectFilterMode: (AppFilterMode, Collection<String>) -> Unit,
    onToggleAppAllowed: (String, Boolean) -> Unit,
    onIncludeAllMusicApps: (Collection<String>) -> Unit,
    onClearExcluded: () -> Unit,
    onClearRecentHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    // 0 = Recent & Music, 1 = All Installed, 2 = Excluded/Included
    var selectedFilterTab by remember { mutableIntStateOf(0) }
    var sessionTouchedPackages by remember(selectedFilterTab, filterMode) {
        mutableStateOf<Set<String>>(emptySet())
    }

    val trackedPackages = remember(excludedPackages, includedPackages, sessionTouchedPackages) {
        excludedPackages + includedPackages + sessionTouchedPackages
    }

    val installedApps = remember(
        activePackages,
        favoritePackages,
        cachedPackages,
        trackedPackages,
        filterMode
    ) {
        InstalledPlayersScanner.scanInstalledApps(
            context = context,
            activePackages = activePackages,
            favoritePackages = favoritePackages,
            cachedPackages = cachedPackages,
            extraTrackedPackages = trackedPackages,
            isAllowedPredicate = { pkg ->
                when (filterMode) {
                    AppFilterMode.EXCLUDE_SELECTED -> pkg !in excludedPackages
                    AppFilterMode.INCLUDE_ONLY -> pkg in includedPackages
                }
            }
        )
    }

    val detectedMusicPackages = remember(installedApps) {
        installedApps.filter { it.isDetectedMusicPlayer }.map { it.packageName }
    }

    val filteredApps = remember(
        installedApps,
        searchQuery,
        selectedFilterTab,
        filterMode,
        sessionTouchedPackages
    ) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            val matchesQuery = q.isBlank() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            val isTouched = app.packageName in sessionTouchedPackages
            val matchesTab = if (q.isNotBlank()) {
                true
            } else {
                when (selectedFilterTab) {
                    0 -> isTouched || app.isActiveSession || app.isCachedRecent || app.isFavorite ||
                        app.isDetectedMusicPlayer || !app.isAllowed ||
                        (filterMode == AppFilterMode.INCLUDE_ONLY && app.isAllowed)
                    1 -> true
                    else -> isTouched || when (filterMode) {
                        AppFilterMode.EXCLUDE_SELECTED -> !app.isAllowed
                        AppFilterMode.INCLUDE_ONLY -> app.isAllowed
                    }
                }
            }
            matchesQuery && matchesTab
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(
            text = "App Filter (Include / Exclude)",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = filterMode.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        // Mode switcher pills
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilterMode.entries.forEach { mode ->
                FilterChip(
                    selected = filterMode == mode,
                    onClick = {
                        val seed = if (mode == AppFilterMode.INCLUDE_ONLY) detectedMusicPackages else emptyList()
                        onSelectFilterMode(mode, seed)
                    },
                    label = { Text(mode.shortName) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search apps (e.g. Firefox, Chrome, Nori…)") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = selectedFilterTab == 0,
                onClick = { selectedFilterTab = 0 },
                label = { Text("Recent & Music") }
            )
            FilterChip(
                selected = selectedFilterTab == 1,
                onClick = { selectedFilterTab = 1 },
                label = { Text("All Installed (${installedApps.size})") }
            )
            FilterChip(
                selected = selectedFilterTab == 2,
                onClick = { selectedFilterTab = 2 },
                label = {
                    val count = if (filterMode == AppFilterMode.EXCLUDE_SELECTED) {
                        excludedPackages.size
                    } else {
                        includedPackages.size
                    }
                    val title = if (filterMode == AppFilterMode.EXCLUDE_SELECTED) "Excluded" else "Included"
                    Text("$title ($count)")
                }
            )
        }

        // Quick helper actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (filterMode == AppFilterMode.EXCLUDE_SELECTED && excludedPackages.isNotEmpty()) {
                TextButton(onClick = {
                    sessionTouchedPackages = emptySet()
                    onClearExcluded()
                }) {
                    Text("Unblock All")
                }
            } else if (filterMode == AppFilterMode.INCLUDE_ONLY && detectedMusicPackages.isNotEmpty()) {
                TextButton(onClick = { onIncludeAllMusicApps(detectedMusicPackages) }) {
                    Text("Include All Music Apps")
                }
            }
            if (cachedPackages.isNotEmpty()) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    sessionTouchedPackages = emptySet()
                    onClearRecentHistory()
                }) {
                    Text("Clear Recent Cache")
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 380.dp)
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                AppFilterToggleRow(
                    app = app,
                    onToggleAllowed = { allowed ->
                        sessionTouchedPackages = sessionTouchedPackages + app.packageName
                        onToggleAppAllowed(app.packageName, allowed)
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
                            text = if (selectedFilterTab == 2) {
                                if (filterMode == AppFilterMode.EXCLUDE_SELECTED) {
                                    "No excluded apps yet"
                                } else {
                                    "No included apps selected yet"
                                }
                            } else {
                                "No matching apps found"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        if (selectedFilterTab != 1) {
                            OutlinedButton(onClick = { selectedFilterTab = 1 }) {
                                Text("Browse All Installed Apps")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppFilterToggleRow(
    app: InstalledAppInfo,
    subtitleOverride: String? = null,
    onToggleAllowed: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val iconBitmap: Bitmap? = remember(app.packageName) {
        InstalledPlayersScanner.loadAppIconBitmap(context, app.packageName, 96)
    }
    val rowAlpha = if (app.isAllowed) 1f else 0.56f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggleAllowed(!app.isAllowed) }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconBitmap != null && !iconBitmap.isRecycled) {
            Image(
                bitmap = iconBitmap.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .alpha(rowAlpha)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .alpha(rowAlpha),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).alpha(rowAlpha)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.label,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (app.isActiveSession) {
                    Spacer(Modifier.width(6.dp))
                    MiniStatusPill(
                        text = "LIVE",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                } else if (app.isCachedRecent) {
                    Spacer(Modifier.width(6.dp))
                    MiniStatusPill(
                        text = "RECENT",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else if (!app.isAllowed) {
                    Spacer(Modifier.width(6.dp))
                    MiniStatusPill(
                        text = "HIDDEN",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            Text(
                text = subtitleOverride ?: app.packageName,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Switch(
            checked = app.isAllowed,
            onCheckedChange = onToggleAllowed
        )
    }
}

@Composable
private fun MiniStatusPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Text(
        text = text,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = contentColor,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}
