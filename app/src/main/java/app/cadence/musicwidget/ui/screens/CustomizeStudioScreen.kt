package app.cadence.musicwidget.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.model.ArtworkTapAction
import app.cadence.musicwidget.model.ExtraButtonAction
import app.cadence.musicwidget.model.FontStyleOption
import app.cadence.musicwidget.model.HardwareFinish
import app.cadence.musicwidget.model.SourceButtonAction
import app.cadence.musicwidget.model.ThemePreset
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import app.cadence.musicwidget.theme.ResolvedWidgetColors
import app.cadence.musicwidget.ui.components.CadencePlayerDeck
import app.cadence.musicwidget.ui.components.DeckCallbacks
import app.cadence.musicwidget.ui.components.DeckPlaybackUiState
import app.cadence.musicwidget.widget.CadenceWidgetProvider
import app.cadence.musicwidget.widget.WidgetBoundsDp
import kotlin.math.roundToInt

private val customColorSwatches = listOf(
    0xFF000000L, 0xFF141821L, 0xFF1E1E2EL, 0xFF242933L, 0xFF282828L,
    0xFF1B2B24L, 0xFF2E1F27L, 0xFFF5F3EEL, 0xFFFFFFFFL,
    0xFFFF6B4AL, 0xFF38BDF8L, 0xFFCBA6F7L, 0xFFFE8019L, 0xFF34D399L,
    0xFFF43F5EL, 0xFFFACC15L, 0xFF818CF8L, 0xFFE2E8F0L
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeStudioScreen(
    selectedTargetWidgetId: Int,
    placedWidgetBounds: List<WidgetBoundsDp>,
    hasOverrideForSelected: Boolean,
    config: WidgetConfig,
    colors: ResolvedWidgetColors,
    previewPlayback: DeckPlaybackUiState,
    previewCallbacks: DeckCallbacks,
    useSamplePreviewWhenIdle: Boolean,
    isConfiguringWidgetFromLauncher: Boolean,
    onSelectTargetWidget: (Int) -> Unit,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onResetOverrideToGlobal: () -> Unit,
    onToggleSamplePreview: (Boolean) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Result<WidgetConfig>,
    onFinishWidgetConfigure: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableIntStateOf(0) }
    var importText by remember { mutableStateOf("") }
    var showImportBox by remember { mutableStateOf(false) }

    // Preview size presets when editing Global / App default
    val globalPreviewPresets = remember {
        listOf(
            WidgetBoundsDp(SettingsRepository.GLOBAL_WIDGET_ID, 350f, 108f),
            WidgetBoundsDp(SettingsRepository.GLOBAL_WIDGET_ID, 350f, 160f),
            WidgetBoundsDp(SettingsRepository.GLOBAL_WIDGET_ID, 350f, 232f)
        )
    }
    var globalPresetIndex by remember { mutableIntStateOf(1) }

    val selectedBounds: WidgetBoundsDp = remember(selectedTargetWidgetId, placedWidgetBounds, globalPresetIndex) {
        placedWidgetBounds.firstOrNull { it.appWidgetId == selectedTargetWidgetId }
            ?: globalPreviewPresets[globalPresetIndex]
    }

    val tabs = listOf("Style", "Theme", "Layout", "Controls")

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Pin Widget / Save Configuration button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isConfiguringWidgetFromLauncher) "Configure Widget" else "Widget Studio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (selectedTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
                        "Editing Global Default & Full-Screen Deck"
                    } else {
                        "Widget #$selectedTargetWidgetId · ${selectedBounds.detailedLabel}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isConfiguringWidgetFromLauncher && onFinishWidgetConfigure != null) {
                Button(onClick = onFinishWidgetConfigure) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Widget")
                }
            } else {
                OutlinedButton(
                    onClick = {
                        val awm = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, CadenceWidgetProvider::class.java)
                        if (awm.isRequestPinAppWidgetSupported) {
                            awm.requestPinAppWidget(provider, null, null)
                        } else {
                            Toast.makeText(
                                context,
                                "Add 'Cadence Music Player' from your launcher's widget picker.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pin Widget")
                }
            }
        }

        // Per-Widget Selector Strip showing real grid dimensions for each placed widget
        if (!isConfiguringWidgetFromLauncher && placedWidgetBounds.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID,
                        onClick = { onSelectTargetWidget(SettingsRepository.GLOBAL_WIDGET_ID) },
                        label = { Text("Global / App") }
                    )
                }
                items(placedWidgetBounds, key = { it.appWidgetId }) { bounds ->
                    FilterChip(
                        selected = selectedTargetWidgetId == bounds.appWidgetId,
                        onClick = { onSelectTargetWidget(bounds.appWidgetId) },
                        label = { Text("Widget #${bounds.appWidgetId} (${bounds.shortBadge})") }
                    )
                }
            }
        }

        // Dimension readout pill (or Global preview size switcher)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AspectRatio,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (selectedTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
                        "Preview: ${selectedBounds.detailedLabel}"
                    } else {
                        "Actual size: ${selectedBounds.detailedLabel}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (selectedTargetWidgetId == SettingsRepository.GLOBAL_WIDGET_ID) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Compact", "Med", "Large").forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (globalPresetIndex == idx) FontWeight.Bold else FontWeight.Normal,
                            color = if (globalPresetIndex == idx) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (globalPresetIndex == idx) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else Color.Transparent
                                )
                                .clickable { globalPresetIndex = idx }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Live Interactive True-to-Scale Widget Preview (reflects real aspect ratio & height!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val availableW = maxWidth.value.coerceAtLeast(220f)
            val aspect = (selectedBounds.heightDp / selectedBounds.widthDp.coerceAtLeast(120f)).coerceIn(0.24f, 1.15f)
            val targetMaxH = 240f
            val rawH = (availableW * aspect).coerceIn(88f, targetMaxH)
            val rawW = if (availableW * aspect > targetMaxH) {
                (targetMaxH / aspect).coerceIn(180f, availableW)
            } else {
                availableW
            }
            val previewScale = (rawW / selectedBounds.widthDp.coerceAtLeast(120f)).coerceIn(0.42f, 1.05f)

            val animW by animateDpAsState(targetValue = rawW.dp, label = "preview_w")
            val animH by animateDpAsState(targetValue = rawH.dp, label = "preview_h")

            CadencePlayerDeck(
                config = config,
                colors = colors,
                playback = previewPlayback,
                callbacks = previewCallbacks,
                isFullScreen = false,
                previewBoundsDp = selectedBounds,
                previewScale = previewScale,
                modifier = Modifier
                    .width(animW)
                    .height(animH)
            )
        }

        if (selectedTargetWidgetId != SettingsRepository.GLOBAL_WIDGET_ID && hasOverrideForSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onResetOverrideToGlobal,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Inherit Global Default", fontSize = 12.sp)
                }
            }
        }

        // Studio Sub-Tabs
        TabRow(selectedTabIndex = activeTab, modifier = Modifier.padding(top = 6.dp)) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label, fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (activeTab) {
                // TAB 0: STYLE & HARDWARE FINISH
                0 -> {
                    item {
                        SectionHeader("Widget & Deck Style", "Choose how your player looks on your home screen & full-screen app")
                    }
                    items(WidgetStyle.entries) { style ->
                        val selected = config.style == style
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onUpdateConfig { it.copy(style = style) } }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.displayName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeader("Hardware Finish", "Anodized body colorway for iPod Classic & Cassette shells")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HardwareFinish.entries.forEach { finish ->
                                val selected = config.hardwareFinish == finish
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateConfig { it.copy(hardwareFinish = finish) } },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(finish.shellColor))
                                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                        )
                                    },
                                    label = { Text(finish.displayName) }
                                )
                            }
                        }
                    }
                }

                // TAB 1: THEME & COLORS
                1 -> {
                    item {
                        SectionHeader("Theme Presets", "Offline color palettes & dynamic album cover extraction")
                    }
                    items(ThemePreset.entries) { preset ->
                        val selected = config.themePreset == preset
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onUpdateConfig { it.copy(themePreset = preset) } }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    if (config.themePreset == ThemePreset.CUSTOM) {
                        item {
                            SectionHeader("Custom Color Palette", "Pick colors for surface, accent, and typography")
                            Spacer(Modifier.height(10.dp))
                            ColorSwatchPicker(
                                label = "Background Surface",
                                selectedColor = config.customSurfaceColor,
                                onSelect = { c -> onUpdateConfig { it.copy(customSurfaceColor = c) } }
                            )
                            Spacer(Modifier.height(12.dp))
                            ColorSwatchPicker(
                                label = "Accent & Progress Bar",
                                selectedColor = config.customAccentColor,
                                onSelect = { c -> onUpdateConfig { it.copy(customAccentColor = c) } }
                            )
                            Spacer(Modifier.height(12.dp))
                            ColorSwatchPicker(
                                label = "Primary Text & Icons",
                                selectedColor = config.customTextPrimaryColor,
                                onSelect = { c -> onUpdateConfig { it.copy(customTextPrimaryColor = c) } }
                            )
                            Spacer(Modifier.height(12.dp))
                            ColorSwatchPicker(
                                label = "Secondary Text",
                                selectedColor = config.customTextSecondaryColor,
                                onSelect = { c -> onUpdateConfig { it.copy(customTextSecondaryColor = c) } }
                            )
                        }
                    }
                }

                // TAB 2: LAYOUT, SCALING & ELEMENTS
                2 -> {
                    item {
                        SectionHeader("Responsive & Individual Scaling", "Auto-fit to widget size or dial in each part independently")
                        Spacer(Modifier.height(6.dp))
                        SettingToggleRow(
                            title = "Auto-Scale to Widget Size",
                            subtitle = "Automatically scales picture, text, buttons & wheels to fit your widget's actual dimensions",
                            checked = config.autoScale,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(autoScale = v) } }
                        )
                        Spacer(Modifier.height(4.dp))
                        LabeledSlider(
                            label = "Picture / Album Art Scale",
                            valueText = "${(config.artworkScale * 100).roundToInt()}%",
                            value = config.artworkScale,
                            range = 0.50f..1.80f,
                            onValueChange = { v -> onUpdateConfig { it.copy(artworkScale = v) } }
                        )
                        LabeledSlider(
                            label = "Text Size Scale",
                            valueText = "${(config.textScale * 100).roundToInt()}%",
                            value = config.textScale,
                            range = 0.60f..1.70f,
                            onValueChange = { v -> onUpdateConfig { it.copy(textScale = v) } }
                        )
                        LabeledSlider(
                            label = "Buttons & Controls Scale",
                            valueText = "${(config.controlsScale * 100).roundToInt()}%",
                            value = config.controlsScale,
                            range = 0.50f..1.80f,
                            onValueChange = { v -> onUpdateConfig { it.copy(controlsScale = v) } }
                        )
                        LabeledSlider(
                            label = "Element Scale (Vinyl / iPod Wheel / Reels)",
                            valueText = "${(config.elementScale * 100).roundToInt()}%",
                            value = config.elementScale,
                            range = 0.50f..1.80f,
                            onValueChange = { v -> onUpdateConfig { it.copy(elementScale = v) } }
                        )
                        if (config.artworkScale != 1f || config.textScale != 1f ||
                            config.controlsScale != 1f || config.elementScale != 1f
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(
                                            artworkScale = 1f,
                                            textScale = 1f,
                                            controlsScale = 1f,
                                            elementScale = 1f
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset All Scales to 100%", fontSize = 12.sp)
                            }
                        }
                    }

                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        SectionHeader("Geometry & Surface", "Shape, transparency, and album cover corners")
                        Spacer(Modifier.height(8.dp))
                        LabeledSlider(
                            label = "Widget Corner Radius",
                            valueText = "${config.cornerRadiusDp} dp",
                            value = config.cornerRadiusDp.toFloat(),
                            range = 0f..36f,
                            onValueChange = { v -> onUpdateConfig { it.copy(cornerRadiusDp = v.roundToInt()) } }
                        )
                        LabeledSlider(
                            label = "Background Opacity",
                            valueText = "${(config.backgroundOpacity * 100).roundToInt()}%",
                            value = config.backgroundOpacity,
                            range = 0.15f..1.0f,
                            onValueChange = { v -> onUpdateConfig { it.copy(backgroundOpacity = v) } }
                        )
                        LabeledSlider(
                            label = "Album Art Corner Radius",
                            valueText = "${config.artCornerRadiusDp} dp",
                            value = config.artCornerRadiusDp.toFloat(),
                            range = 0f..32f,
                            onValueChange = { v -> onUpdateConfig { it.copy(artCornerRadiusDp = v.roundToInt()) } }
                        )
                    }

                    item {
                        SectionHeader("Typography", "Font personality for track titles & labels")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FontStyleOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = config.fontStyle == opt,
                                    onClick = { onUpdateConfig { it.copy(fontStyle = opt) } },
                                    label = { Text(opt.displayName) }
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader("Visible Elements", "Toggle individual components on or off")
                        Spacer(Modifier.height(4.dp))
                        SettingToggleRow(
                            title = "Top-Right Source App Button",
                            subtitle = "Displays active app logo & toggles Auto vs Specific App",
                            checked = config.showSourceButton,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showSourceButton = v) } }
                        )
                        SettingToggleRow(
                            title = "Progress Bar",
                            subtitle = "Live track progress bar",
                            checked = config.showProgressBar,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showProgressBar = v) } }
                        )
                        SettingToggleRow(
                            title = "Elapsed & Total Timestamps",
                            subtitle = "Shows mm:ss below the progress bar",
                            checked = config.showTimestamps,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showTimestamps = v) } }
                        )
                        SettingToggleRow(
                            title = "Artist Name",
                            subtitle = "Display track artist beneath title",
                            checked = config.showArtist,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showArtist = v) } }
                        )
                        SettingToggleRow(
                            title = "Album Name",
                            subtitle = "Show album subtitle when space allows",
                            checked = config.showAlbum,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showAlbum = v) } }
                        )
                        SettingToggleRow(
                            title = "Previous & Next Skip Buttons",
                            subtitle = "Show skip transport controls alongside Play/Pause",
                            checked = config.showSkipButtons,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showSkipButtons = v) } }
                        )
                        SettingToggleRow(
                            title = "Turntable Tonearm",
                            subtitle = "Moves onto the record while playing, parks when paused",
                            checked = config.showTonearm,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(showTonearm = v) } }
                        )
                        SettingToggleRow(
                            title = "Spinning Record / Reels on Widget",
                            subtitle = "Zero-CPU-wakeup native launcher spin while playing",
                            checked = config.enableWidgetSpin,
                            onCheckedChange = { v -> onUpdateConfig { it.copy(enableWidgetSpin = v) } }
                        )
                        SettingToggleRow(
                            title = "Sample Track Preview When Idle",
                            subtitle = "Show a sample song in Studio when no music is active",
                            checked = useSamplePreviewWhenIdle,
                            onCheckedChange = onToggleSamplePreview
                        )
                    }
                }

                // TAB 3: CONTROLS & OFFLINE PRESET JSON
                3 -> {
                    item {
                        SectionHeader("Top-Right Source Button Tap", "What happens when you tap the app icon on the widget")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SourceButtonAction.entries.forEach { act ->
                                FilterChip(
                                    selected = config.sourceButtonAction == act,
                                    onClick = { onUpdateConfig { it.copy(sourceButtonAction = act) } },
                                    label = { Text(act.displayName) }
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader("Album Artwork Tap Action", "Action when tapping the album cover or vinyl disc")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArtworkTapAction.entries.forEach { act ->
                                FilterChip(
                                    selected = config.artworkTapAction == act,
                                    onClick = { onUpdateConfig { it.copy(artworkTapAction = act) } },
                                    label = { Text(act.displayName) }
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader("Extra Custom Button", "Add a 4th customizable action button (or iPod center click)")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExtraButtonAction.entries.forEach { act ->
                                FilterChip(
                                    selected = config.extraButtonAction == act,
                                    onClick = { onUpdateConfig { it.copy(extraButtonAction = act) } },
                                    label = { Text(act.displayName) }
                                )
                            }
                        }
                    }

                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        SectionHeader("Offline Theme Backup & Share", "Export or import your full widget config as JSON")
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val exported = onExportJson()
                                    clipboard.setText(AnnotatedString(exported))
                                    Toast.makeText(context, "Theme JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy JSON")
                            }
                            OutlinedButton(onClick = { showImportBox = !showImportBox }) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import JSON")
                            }
                        }

                        if (showImportBox) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = importText,
                                onValueChange = { importText = it },
                                label = { Text("Paste Cadence Theme JSON") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val res = onImportJson(importText)
                                    if (res.isSuccess) {
                                        showImportBox = false
                                        importText = ""
                                        Toast.makeText(context, "Theme imported!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Invalid JSON format", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Text("Apply Imported Preset")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchPicker(
    label: String,
    selectedColor: Long,
    onSelect: (Long) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            customColorSwatches.forEach { swatch ->
                val isSelected = (swatch and 0xFFFFFFFFL) == (selectedColor and 0xFFFFFFFFL)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(swatch) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = if (swatch == 0xFFFFFFFFL || swatch == 0xFFF5F3EEL || swatch == 0xFFE2E8F0L) {
                                Color.Black
                            } else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
