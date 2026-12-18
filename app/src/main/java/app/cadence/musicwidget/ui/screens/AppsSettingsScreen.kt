package app.cadence.musicwidget.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cadence.musicwidget.media.InstalledPlayersScanner
import app.cadence.musicwidget.model.AppFilterMode
import app.cadence.musicwidget.model.BatteryMode
import app.cadence.musicwidget.model.InstalledAppInfo
import app.cadence.musicwidget.model.MediaTrackState
import app.cadence.musicwidget.model.SourceSelectionMode
import app.cadence.musicwidget.ui.AppFilterToggleRow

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
    appFilterMode: AppFilterMode,
    excludedPackages: Set<String>,
    includedPackages: Set<String>,
    onSelectBatteryMode: (BatteryMode) -> Unit,
    onToggleKeepScreenAwake: (Boolean) -> Unit,
    onOpenSourcePicker: () -> Unit,
    onSelectAppFilterMode: (AppFilterMode) -> Unit,
    onToggleAppAllowed: (String, Boolean) -> Unit,
    onOpenAppFilterSheet: () -> Unit,
    onClearRecentHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var sessionPinnedPackages by remember { mutableStateOf<List<String>>(emptyList()) }

    // Quick inline rows: active sessions, cached recent apps (like a browser that played once!), & filtered apps.
    // Preserves toggled rows in place during this visit so toggling OFF -> back ON never makes a row vanish under your finger.
    val quickFilterApps = remember(
        activeSessions,
        cachedTracks,
        appFilterMode,
        excludedPackages,
        includedPackages,
        sessionPinnedPackages
    ) {
        val orderedPkgs = LinkedHashSet<String>()
        sessionPinnedPackages.forEach { orderedPkgs.add(it) }
        activeSessions.values.sortedByDescending { it.lastUpdatedWallMs }.forEach { orderedPkgs.add(it.packageName) }
        cachedTracks.values.sortedByDescending { it.lastUpdatedWallMs }.forEach { orderedPkgs.add(it.packageName) }
        when (appFilterMode) {
            AppFilterMode.EXCLUDE_SELECTED -> excludedPackages.sorted().forEach { orderedPkgs.add(it) }
            AppFilterMode.INCLUDE_ONLY -> includedPackages.sorted().forEach { orderedPkgs.add(it) }
        }
        orderedPkgs.take(8).map { pkg ->
            val live = activeSessions[pkg]
            val cached = cachedTracks[pkg]
            val label = live?.appLabel?.takeIf { it.isNotBlank() }
                ?: cached?.appLabel?.takeIf { it.isNotBlank() }
                ?: InstalledPlayersScanner.resolveAppLabel(context, pkg)
            val isAllowed = when (appFilterMode) {
                AppFilterMode.EXCLUDE_SELECTED -> pkg !in excludedPackages
                AppFilterMode.INCLUDE_ONLY -> pkg in includedPackages
            }
            val trackSubtitle = (live ?: cached)?.title?.takeIf { it.isNotBlank() }?.let { "Last: $it" }
            InstalledAppInfo(
                packageName = pkg,
                label = label,
                isDetectedMusicPlayer = false,
                isActiveSession = live != null,
                isFavorite = false,
                isCachedRecent = cached != null,
                isAllowed = isAllowed
            ) to trackSubtitle
        }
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
                text = "Manage music clients, app include/exclude filters, permissions, and battery efficiency.",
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

        // 2. App Filter (Include / Exclude Specific Apps)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "App Filter (Include / Exclude)",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = appFilterMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = appFilterMode == mode,
                                onClick = {
                                    sessionPinnedPackages = emptyList()
                                    onSelectAppFilterMode(mode)
                                },
                                label = { Text(mode.shortName) }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val summaryText = when (appFilterMode) {
                        AppFilterMode.EXCLUDE_SELECTED ->
                            if (excludedPackages.isEmpty()) "All apps allowed · 0 excluded"
                            else "${excludedPackages.size} app(s) excluded from widgets & Auto mode"
                        AppFilterMode.INCLUDE_ONLY ->
                            if (includedPackages.isEmpty()) "No apps included yet — toggle your music apps on below"
                            else "Only ${includedPackages.size} included app(s) will appear"
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (quickFilterApps.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Active, Recent & Filtered Apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        quickFilterApps.forEach { (appInfo, trackSubtitle) ->
                            AppFilterToggleRow(
                                app = appInfo,
                                subtitleOverride = trackSubtitle,
                                onToggleAllowed = { allowed ->
                                    val currentOrder = quickFilterApps.map { it.first.packageName }
                                    sessionPinnedPackages = (sessionPinnedPackages + currentOrder + appInfo.packageName).distinct()
                                    onToggleAppAllowed(appInfo.packageName, allowed)
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onOpenAppFilterSheet) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manage All Apps")
                        }
                        if (cachedTracks.isNotEmpty()) {
                            OutlinedButton(onClick = {
                                sessionPinnedPackages = emptyList()
                                onClearRecentHistory()
                            }) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear Recent")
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

        // 3. Battery Optimization Engine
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

        // 4. FOSS & 100% Offline Guarantee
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
