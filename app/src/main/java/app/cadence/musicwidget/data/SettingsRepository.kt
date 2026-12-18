package app.cadence.musicwidget.data

import android.content.Context
import android.content.SharedPreferences
import app.cadence.musicwidget.model.AppSettings
import app.cadence.musicwidget.model.BatteryMode
import app.cadence.musicwidget.model.CachedTrackRecord
import app.cadence.musicwidget.model.SourceSelectionMode
import app.cadence.musicwidget.model.WidgetConfig
import app.cadence.musicwidget.model.WidgetStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SettingsRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS_JSON, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrElse { AppSettings() }
    }

    private fun saveSettings(updated: AppSettings) {
        _settings.value = updated
        prefs.edit().putString(KEY_SETTINGS_JSON, json.encodeToString(updated)).apply()
    }

    fun getConfigForWidget(appWidgetId: Int): WidgetConfig {
        val current = _settings.value
        return current.widgetConfigs[appWidgetId] ?: current.globalConfig
    }

    fun hasWidgetOverride(appWidgetId: Int): Boolean {
        return _settings.value.widgetConfigs.containsKey(appWidgetId)
    }

    fun updateGlobalConfig(transform: (WidgetConfig) -> WidgetConfig) {
        val current = _settings.value
        saveSettings(current.copy(globalConfig = transform(current.globalConfig)))
    }

    fun updateWidgetConfig(appWidgetId: Int, transform: (WidgetConfig) -> WidgetConfig) {
        val current = _settings.value
        val base = current.widgetConfigs[appWidgetId] ?: current.globalConfig
        val updatedMap = current.widgetConfigs.toMutableMap()
        updatedMap[appWidgetId] = transform(base)
        saveSettings(current.copy(widgetConfigs = updatedMap))
    }

    fun clearWidgetOverride(appWidgetId: Int) {
        val current = _settings.value
        if (!current.widgetConfigs.containsKey(appWidgetId)) return
        val updatedMap = current.widgetConfigs.toMutableMap()
        updatedMap.remove(appWidgetId)
        saveSettings(current.copy(widgetConfigs = updatedMap))
    }

    fun setWidgetSource(appWidgetId: Int, mode: SourceSelectionMode, packageName: String?) {
        if (appWidgetId == GLOBAL_WIDGET_ID) {
            updateGlobalConfig { it.copy(sourceMode = mode, pinnedPackageName = packageName) }
        } else {
            updateWidgetConfig(appWidgetId) { it.copy(sourceMode = mode, pinnedPackageName = packageName) }
        }
    }

    fun cycleWidgetStyle(appWidgetId: Int): WidgetStyle {
        val styles = WidgetStyle.entries
        val currentStyle = getConfigForWidget(appWidgetId).style
        val nextStyle = styles[(styles.indexOf(currentStyle) + 1) % styles.size]
        if (appWidgetId == GLOBAL_WIDGET_ID) {
            updateGlobalConfig { it.copy(style = nextStyle) }
        } else {
            updateWidgetConfig(appWidgetId) { it.copy(style = nextStyle) }
        }
        return nextStyle
    }

    fun toggleFavoritePlayer(packageName: String) {
        val current = _settings.value
        val updated = if (packageName in current.favoritePlayerPackages) {
            current.favoritePlayerPackages - packageName
        } else {
            current.favoritePlayerPackages + packageName
        }
        saveSettings(current.copy(favoritePlayerPackages = updated))
    }

    fun ensureFavoritePlayer(packageName: String) {
        val current = _settings.value
        if (packageName !in current.favoritePlayerPackages) {
            saveSettings(current.copy(favoritePlayerPackages = current.favoritePlayerPackages + packageName))
        }
    }

    fun recordRecentMediaPackages(packages: Collection<String>) {
        val clean = packages.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val current = _settings.value
        val merged = LinkedHashSet<String>()
        clean.forEach { merged.add(it) }
        current.recentMediaPackages.forEach { merged.add(it) }
        val updatedList = merged.take(24)
        if (updatedList != current.recentMediaPackages) {
            saveSettings(current.copy(recentMediaPackages = updatedList))
        }
    }

    fun setPackageAllowed(packageName: String, allowed: Boolean) {
        if (packageName.isBlank()) return
        val current = _settings.value
        val nextExcluded = if (allowed) {
            current.excludedPackages - packageName
        } else {
            current.excludedPackages + packageName
        }
        // Keep toggled package in recentMediaPackages so turning it OFF then back ON never makes it disappear
        val mergedRecent = buildList {
            add(packageName)
            current.recentMediaPackages.forEach { if (it != packageName) add(it) }
        }.take(24)
        val updated = current.copy(
            excludedPackages = nextExcluded,
            recentMediaPackages = mergedRecent
        )
        saveSettings(if (allowed) updated else unpinDisallowedWidgets(updated))
    }

    fun setPackageHiddenFromCycle(packageName: String, hiddenFromCycle: Boolean) {
        if (packageName.isBlank()) return
        val current = _settings.value
        val nextHidden = if (hiddenFromCycle) {
            current.hiddenFromCyclePackages + packageName
        } else {
            current.hiddenFromCyclePackages - packageName
        }
        val mergedRecent = buildList {
            add(packageName)
            current.recentMediaPackages.forEach { if (it != packageName) add(it) }
        }.take(24)
        val updated = current.copy(
            hiddenFromCyclePackages = nextHidden,
            recentMediaPackages = mergedRecent
        )
        saveSettings(if (hiddenFromCycle) unpinDisallowedWidgets(updated) else updated)
    }

    fun ensurePackageAllowed(packageName: String) {
        if (packageName.isBlank()) return
        val current = _settings.value
        val needsUnexclude = packageName in current.excludedPackages
        val needsUnhide = packageName in current.hiddenFromCyclePackages
        if (needsUnexclude || needsUnhide) {
            saveSettings(
                current.copy(
                    excludedPackages = current.excludedPackages - packageName,
                    hiddenFromCyclePackages = current.hiddenFromCyclePackages - packageName
                )
            )
        }
    }

    fun clearRecentMediaPackages(keepActivePackages: Set<String>) {
        val current = _settings.value
        val kept = current.recentMediaPackages.filter {
            it in keepActivePackages ||
                it in current.excludedPackages ||
                it in current.hiddenFromCyclePackages
        }
        if (kept != current.recentMediaPackages) {
            saveSettings(current.copy(recentMediaPackages = kept))
        }
    }

    private fun unpinDisallowedWidgets(settings: AppSettings): AppSettings {
        val fixedGlobal = if (
            settings.globalConfig.sourceMode == SourceSelectionMode.PINNED &&
            !settings.isPackageInSwitcher(settings.globalConfig.pinnedPackageName)
        ) {
            settings.globalConfig.copy(sourceMode = SourceSelectionMode.AUTO, pinnedPackageName = null)
        } else {
            settings.globalConfig
        }
        val fixedWidgets = settings.widgetConfigs.mapValues { (_, cfg) ->
            if (cfg.sourceMode == SourceSelectionMode.PINNED && !settings.isPackageInSwitcher(cfg.pinnedPackageName)) {
                cfg.copy(sourceMode = SourceSelectionMode.AUTO, pinnedPackageName = null)
            } else {
                cfg
            }
        }
        return settings.copy(globalConfig = fixedGlobal, widgetConfigs = fixedWidgets)
    }

    fun setBatteryMode(mode: BatteryMode) {
        saveSettings(_settings.value.copy(batteryMode = mode))
    }

    fun setKeepScreenAwakeFullscreen(enabled: Boolean) {
        saveSettings(_settings.value.copy(keepScreenAwakeFullscreen = enabled))
    }

    fun setUseSamplePreviewWhenIdle(enabled: Boolean) {
        saveSettings(_settings.value.copy(useSamplePreviewWhenIdle = enabled))
    }

    fun exportConfigJson(appWidgetId: Int = GLOBAL_WIDGET_ID): String {
        val config = if (appWidgetId == GLOBAL_WIDGET_ID) {
            _settings.value.globalConfig
        } else {
            getConfigForWidget(appWidgetId)
        }
        return json.encodeToString(config)
    }

    fun importConfigJson(rawJson: String, appWidgetId: Int = GLOBAL_WIDGET_ID): Result<WidgetConfig> {
        return runCatching {
            val parsed = json.decodeFromString<WidgetConfig>(rawJson.trim())
            if (appWidgetId == GLOBAL_WIDGET_ID) {
                updateGlobalConfig { parsed }
            } else {
                updateWidgetConfig(appWidgetId) { parsed }
            }
            parsed
        }
    }

    fun loadCachedTracks(): Map<String, CachedTrackRecord> {
        val raw = prefs.getString(KEY_CACHED_TRACKS_JSON, null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, CachedTrackRecord>>(raw)
        }.getOrElse { emptyMap() }
    }

    fun saveCachedTracks(records: Map<String, CachedTrackRecord>) {
        // Cap cache to 16 most recent apps to keep preferences tiny
        val trimmed = records.entries
            .sortedByDescending { it.value.lastUpdatedWallMs }
            .take(16)
            .associate { it.key to it.value }
        prefs.edit().putString(KEY_CACHED_TRACKS_JSON, json.encodeToString(trimmed)).apply()
    }

    companion object {
        const val GLOBAL_WIDGET_ID = -1
        private const val PREFS_NAME = "cadence_settings_v1"
        private const val KEY_SETTINGS_JSON = "app_settings_json"
        private const val KEY_CACHED_TRACKS_JSON = "cached_tracks_json"

        @Volatile
        private var instance: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: SettingsRepository(context).also { instance = it }
            }
        }
    }
}
