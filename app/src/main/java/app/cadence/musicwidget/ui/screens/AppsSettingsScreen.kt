package app.cadence.musicwidget.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.cadence.musicwidget.model.BatteryMode
import app.cadence.musicwidget.model.InstalledAppInfo
import app.cadence.musicwidget.model.MediaTrackState
import app.cadence.musicwidget.model.SourceSelectionMode

@Composable
fun AppsSettingsScreen(
    hasNotificationAccess: Boolean,
    isBridgeConnected: Boolean,
    activeSessions: Map<String, MediaTrackState>,
    cachedTracks: Map<String, MediaTrackState>,
    fullRenderCount: Long,
    partialTickCount: Long,
    batteryMode: BatteryMode,
    keepScreenAwakeFullscreen: Boolean,
    currentSourceMode: SourceSelectionMode,
    currentPinnedLabel: String?,
    favoriteCount: Int,
    recentMediaPackages: List<String>,
    excludedPackages: Set<String>,
    hiddenFromCyclePackages: Set<String>,
    onSelectBatteryMode: (BatteryMode) -> Unit,
    onToggleKeepScreenAwake: (Boolean) -> Unit,
    onOpenSourcePicker: () -> Unit,
    onToggleAppAllowed: (String, Boolean) -> Unit,
    onToggleHiddenFromCycle: (String, Boolean) -> Unit,
    onClearRecentHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTurnedOffDropdown by remember { mutableStateOf(false) }

    // Build clean lists of Allowed (recently used / active / Auto-only) and Turned Off (blacklisted) apps
    val allowedApps = remember(
        activeSessions,
        cachedTracks,
        recentMediaPackages,
        excludedPackages,
        hiddenFromCyclePackages
    ) {
        val ordered = LinkedHashSet<String>()
        activeSessions.values.sortedByDescending { it.lastUpdatedWallMs }.forEach { ordered.add(it.packageName) }
        cachedTracks.values.sortedByDescending { it.lastUpdatedWallMs }.forEach { ordered.add(it.packageName) }
        recentMediaPackages.forEach { ordered.add(it) }
        hiddenFromCyclePackages.sorted().forEach { ordered.add(it) }
        ordered.filter { it !in excludedPackages }.map { pkg ->
            buildAppRowModel(context, pkg, activeSessions[pkg], cachedTracks[pkg], isAllowed = true)
        }
    }

    val turnedOffApps = remember(activeSessions, cachedTracks, recentMediaPackages, excludedPackages) {
        val ordered = LinkedHashSet<String>()
        recentMediaPackages.filter { it in excludedPackages }.forEach { ordered.add(it) }
        excludedPackages.sorted().forEach { ordered.add(it) }
        ordered.map { pkg ->
            buildAppRowModel(context, pkg, activeSessions[pkg], cachedTracks[pkg], isAllowed = false)
        }
    }

    val canClearRecent = cachedTracks.isNotEmpty() ||
        recentMediaPackages.any {
            it !in activeSessions && it !in excludedPackages && it !in hiddenFromCyclePackages
        }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Sources & Battery",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Manage recent media apps, permissions, and zero-idle battery efficiency.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Media Session Bridge Status Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (hasNotificationAccess) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (hasNotificationAccess) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (hasNotificationAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasNotificationAccess) "Media Bridge Active" else "Notification Access Needed",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when {
                                    hasNotificationAccess && isBridgeConnected ->
                                        "Connected · ${activeSessions.size} active media session(s) detected"
                                    hasNotificationAccess ->
                                        "Permission granted · Waiting for Android to bind service"
                                    else ->
                                        "Required by Android to read active MediaSessions from Nori, Spotify, and other music players."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    if (!hasNotificationAccess) {
                        Text(
                            text = "Android 13+ sideload tip: if the toggle is grayed out ('Restricted Setting'), tap App Info → ⋮ (top-right) → Allow restricted settings, then return here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasNotificationAccess) "Manage Access" else "Notification Access")
                        }
                        if (!hasNotificationAccess) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            android.net.Uri.fromParts("package", context.packageName, null)
                                        )
                                        context.startActivity(intent)
                                    }
                                }
                            ) {
                                Text("App Info")
                            }
                        }
                    }
                }
            }
        }

        // 2. Simple App Filter Card (Allowed Recent Apps + Collapsible Turned Off Dropdown)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "App Filter",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (canClearRecent) {
                            TextButton(
                                onClick = onClearRecentHistory,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Clear Recent", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Text(
                        text = "Toggle an app off to fully blacklist it, or tap Auto only to show it while playing without cluttering the top-right switcher.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    if (allowedApps.isNotEmpty()) {
                        allowedApps.forEach { (appInfo, trackSubtitle) ->
                            val isAutoOnly = appInfo.packageName in hiddenFromCyclePackages
                            SimpleAppFilterRow(
                                app = appInfo,
                                subtitleOverride = if (isAutoOnly) {
                                    "Auto only · Hidden from top-right button"
                                } else {
                                    trackSubtitle
                                },
                                isAutoOnly = isAutoOnly,
                                onToggleAutoOnly = { autoOnly ->
                                    onToggleHiddenFromCycle(appInfo.packageName, autoOnly)
                                },
                                onToggleAllowed = { allowed -> onToggleAppAllowed(appInfo.packageName, allowed) }
                            )
                        }
                    } else {
                        Text(
                            text = if (turnedOffApps.isEmpty()) {
                                "Play audio in any app and it will appear here so you can toggle it on or off."
                            } else {
                                "No active allowed apps right now."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }

                    // Collapsible Dropdown for Turned-Off (Blacklisted) Apps
                    if (turnedOffApps.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(Modifier.height(4.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showTurnedOffDropdown = !showTurnedOffDropdown }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Turned Off (${turnedOffApps.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showTurnedOffDropdown) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showTurnedOffDropdown) "Collapse turned off apps" else "Show turned off apps",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showTurnedOffDropdown) {
                            Column {
                                turnedOffApps.forEach { (appInfo, _) ->
                                    SimpleAppFilterRow(
                                        app = appInfo,
                                        subtitleOverride = "Blacklisted · Hidden everywhere",
                                        isAutoOnly = false,
                                        onToggleAutoOnly = null,
                                        onToggleAllowed = { allowed -> onToggleAppAllowed(appInfo.packageName, allowed) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Music Clients & Top-Right Quick Switcher Management
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Music Clients & Source Lock",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Current Mode: " + if (currentSourceMode == SourceSelectionMode.AUTO) {
                            "Auto (Follows whichever app is playing)"
                        } else {
                            "Locked to ${currentPinnedLabel ?: "Pinned App"}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Star favorite apps (like Nori, Symfonium, Auxio, Spotify) so the widget's top-right app icon cycles cleanly through them — or lock directly to one app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onOpenSourcePicker) {
                        Text("Choose Source & Favorites ($favoriteCount starred)")
                    }
                }
            }
        }

        // 4. Battery Optimization Engine
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Battery Optimization",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Zero alarms, zero wakeups when paused or screen off, native launcher spin animations, and partial Binder updates for progress ticks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    BatteryMode.entries.forEach { mode ->
                        val selected = batteryMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectBatteryMode(mode) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectBatteryMode(mode) }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleKeepScreenAwake(!keepScreenAwakeFullscreen) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep Screen Awake in Full-Screen Deck", fontWeight = FontWeight.Medium)
                            Text(
                                "Useful when using Cadence as a desk turntable or iPod dock",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = keepScreenAwakeFullscreen,
                            onCheckedChange = onToggleKeepScreenAwake
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Session IPC stats · Full renders: $fullRenderCount · Lightweight progress ticks: $partialTickCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5. FOSS & 100% Offline Guarantee
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "100% Offline & FOSS",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Cadence does not declare the INTERNET permission in AndroidManifest. Zero ads, zero trackers, zero network calls — everything runs locally on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun buildAppRowModel(
    context: android.content.Context,
    pkg: String,
    live: MediaTrackState?,
    cached: MediaTrackState?,
    isAllowed: Boolean
): Pair<InstalledAppInfo, String?> {
    val label = live?.appLabel?.takeIf { it.isNotBlank() }
        ?: cached?.appLabel?.takeIf { it.isNotBlank() }
        ?: InstalledPlayersScanner.resolveAppLabel(context, pkg)
    val subtitle = (live ?: cached)?.title?.takeIf { it.isNotBlank() }?.let { "Last: $it" }
    return InstalledAppInfo(
        packageName = pkg,
        label = label,
        isDetectedMusicPlayer = false,
        isActiveSession = live != null,
        isFavorite = false,
        isCachedRecent = cached != null,
        isAllowed = isAllowed
    ) to subtitle
}

@Composable
private fun SimpleAppFilterRow(
    app: InstalledAppInfo,
    subtitleOverride: String?,
    isAutoOnly: Boolean,
    onToggleAutoOnly: ((Boolean) -> Unit)?,
    onToggleAllowed: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val iconBitmap: Bitmap? = remember(app.packageName) {
        InstalledPlayersScanner.loadAppIconBitmap(context, app.packageName, 96)
    }
    val rowAlpha = if (app.isAllowed) 1f else 0.58f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggleAllowed(!app.isAllowed) }
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconBitmap != null && !iconBitmap.isRecycled) {
            Image(
                bitmap = iconBitmap.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .alpha(rowAlpha)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .alpha(rowAlpha),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f).alpha(rowAlpha)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.label,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (app.isAllowed && app.isActiveSession) {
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

        if (app.isAllowed && onToggleAutoOnly != null) {
            Spacer(Modifier.width(6.dp))
            val pillShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(
                        if (isAutoOnly) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isAutoOnly) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = pillShape
                    )
                    .clickable { onToggleAutoOnly(!isAutoOnly) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Auto only",
                    fontSize = 10.5.sp,
                    fontWeight = if (isAutoOnly) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isAutoOnly) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Switch(
            checked = app.isAllowed,
            onCheckedChange = onToggleAllowed
        )
    }
}
