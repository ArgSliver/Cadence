package app.cadence.musicwidget.media

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import app.cadence.musicwidget.model.InstalledAppInfo

object InstalledPlayersScanner {

    private val iconCache = LruCache<String, Bitmap>(48)

    private val knownMusicKeywords = listOf(
        "nori", "music", "audio", "player", "spotify", "tidal", "qobuz", "deezer",
        "soundcloud", "bandcamp", "plexamp", "symfonium", "auxio", "musicolet",
        "poweramp", "neutron", "foobar", "vlc", "finamp", "jellyfin", "outertune",
        "innertune", "metrolist", "rimusic", "vimusic", "namida", "vinyl", "retro",
        "phonograph", "gramophone", "booming", "blackplayer", "pulsar", "aimp",
        "subsonic", "navidrome", "audiobookshelf", "antennapod", "pocketcasts",
        "podcast", "apple.android.music", "youtube.music", "amazon.mp3", "pandora",
        "mp3", "flac", "sonos", "hiby", "fiio", "usb.audio", "uapp", "oto"
    )

    fun scanInstalledApps(
        context: Context,
        activePackages: Set<String>,
        favoritePackages: Set<String>,
        cachedPackages: Set<String> = emptySet(),
        extraTrackedPackages: Set<String> = emptySet(),
        isAllowedPredicate: (String) -> Boolean = { true }
    ): List<InstalledAppInfo> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val detectedMusicPackages = mutableSetOf<String>()

        // 1. MediaBrowserService implementations (official Android media apps)
        runCatching {
            val mediaBrowserIntent = Intent("android.media.browse.MediaBrowserService")
            pm.queryIntentServices(mediaBrowserIntent, 0).forEach { info ->
                info.serviceInfo?.packageName?.let { detectedMusicPackages.add(it) }
            }
        }

        // 2. Apps declaring CATEGORY_APP_MUSIC
        runCatching {
            val musicCatIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
            pm.queryIntentActivities(musicCatIntent, 0).forEach { info ->
                info.activityInfo?.packageName?.let { detectedMusicPackages.add(it) }
            }
        }

        // 3. Apps capable of opening audio/* files
        runCatching {
            val audioIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse("content://cadence.dummy/track.mp3"), "audio/*")
            }
            pm.queryIntentActivities(audioIntent, 0).forEach { info ->
                info.activityInfo?.packageName?.let { detectedMusicPackages.add(it) }
            }
        }

        // 4. All launchable apps (so user can pick Nori or block any browser/video app!)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherActivities = runCatching {
            pm.queryIntentActivities(launcherIntent, 0)
        }.getOrDefault(emptyList())

        val seen = LinkedHashMap<String, InstalledAppInfo>()
        for (resolveInfo in launcherActivities) {
            val pkg = resolveInfo.activityInfo?.packageName ?: continue
            if (pkg == selfPkg || seen.containsKey(pkg)) continue
            val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            val lowerPkg = pkg.lowercase()
            val lowerLabel = label.lowercase()
            val isMusic = pkg in detectedMusicPackages ||
                knownMusicKeywords.any { kw -> lowerPkg.contains(kw) || lowerLabel.contains(kw) }

            seen[pkg] = InstalledAppInfo(
                packageName = pkg,
                label = label,
                isDetectedMusicPlayer = isMusic,
                isActiveSession = pkg in activePackages,
                isFavorite = pkg in favoritePackages,
                isCachedRecent = pkg in cachedPackages,
                isAllowed = isAllowedPredicate(pkg)
            )
        }

        // Ensure active, cached, favorite, or explicitly tracked packages without launcher entries still show up
        (activePackages + cachedPackages + favoritePackages + extraTrackedPackages).forEach { pkg ->
            if (pkg != selfPkg && !seen.containsKey(pkg)) {
                val label = resolveAppLabel(context, pkg)
                seen[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isDetectedMusicPlayer = pkg in detectedMusicPackages,
                    isActiveSession = pkg in activePackages,
                    isFavorite = pkg in favoritePackages,
                    isCachedRecent = pkg in cachedPackages,
                    isAllowed = isAllowedPredicate(pkg)
                )
            }
        }

        return seen.values.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isActiveSession }
                .thenByDescending { it.isCachedRecent }
                .thenByDescending { it.isFavorite }
                .thenByDescending { it.isDetectedMusicPlayer }
                .thenBy { it.label.lowercase() }
        )
    }

    fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrElse {
            packageName.substringAfterLast('.').replaceFirstChar { c -> c.uppercase() }
        }
    }

    fun loadAppIconBitmap(context: Context, packageName: String, sizePx: Int = 96): Bitmap? {
        val key = "$packageName@$sizePx"
        iconCache.get(key)?.let { if (!it.isRecycled) return it }

        val drawable: Drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null

        val bmp = drawableToBitmap(drawable, sizePx)
        iconCache.put(key, bmp)
        return bmp
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
