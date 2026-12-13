<h1 align="center">Cadence</h1>

<p align="center">
  <strong>Offline, Battery-First Universal Music Widget &amp; Full-Screen Deck for Android</strong>
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22app.cadence.musicwidget%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FArgSliver%2FCadence%22%2C%22author%22%3A%22ArgSliver%22%2C%22name%22%3A%22Cadence%22%7D">
    <img src="https://github.com/ImranR98/Obtainium/blob/main/assets/graphics/badge_obtainium.png?raw=true" alt="Get it on Obtainium" height="54" />
  </a>
</p>

Cadence is a 100% offline, battery-optimized, open-source (MIT) Android music display widget and full-screen player companion built with Kotlin, Jetpack Compose, and lightweight `RemoteViews`. It connects locally to Android's `MediaSessionManager` so you get one deeply customizable widget and full-screen deck across **every** music client you use (Nori, Spotify, Symfonium, Auxio, Poweramp, Musicolet, Plexamp, OuterTune, VLC, Jellyfin, YouTube Music, and more) without playing audio itself.

## Why Cadence?
- **Zero Internet Permission**: Provably offline (`AndroidManifest.xml` does not request `INTERNET` or `ACCESS_NETWORK_STATE`).
- **Battery Optimized**: `updatePeriodMillis="0"`, pure event-driven `MediaSessionManager` callbacks, instant sleep on pause or `ACTION_SCREEN_OFF`, zero-CPU-wakeup native launcher `<rotate>` spin animations, and lightweight `partiallyUpdateAppWidget()` progress updates (zero repeated album-art bitmap IPC transfers).
- **6 Widget & Full-Screen Deck Styles**:
  - **Vinyl Side Deck** — Album cover sleeve paired with a spinning grooved vinyl record & dynamic tonearm.
  - **Vinyl Center** — Centered spinning turntable platter with circular album label & tonearm.
  - **iPod Classic** — Anodized body (8 hardware finishes), recessed LCD screen, progress bar & tactile clickable wheel.
  - **Cassette Deck** — Retro tape shell with dual spinning reels & mechanical deck keys.
  - **Minimal Card** — Clean album artwork card with progress bar, timestamps & controls.
  - **Full-Bleed Poster** — Edge-to-edge album cover with readability scrim & floating transport controls.
- **Top-Right Source Switcher (Auto vs. Locked App)**:
  - Displays the active music app's real launcher icon in the top-right corner.
  - **Auto Mode** follows whichever app is currently playing; **Pinned Mode** locks any widget or the full-screen deck to a single client (e.g., *Nori only*) even while other media apps play.
  - Configurable between **1-Tap Cycle** (`Auto → Active/Starred Apps`) and **Quick Picker**.
- **Deep Customization & Offline Theming**:
  - 9 built-in themes: **Album Dynamic** (offline palette extraction from current cover art), **Material You**, **AMOLED Pitch**, **Nord Frost**, **Catppuccin Mocha**, **Gruvbox Retro**, **Tokyo Night**, **Paper Light**, and **Custom Palette**.
  - 8 hardware shell finishes, corner radius, background opacity, art corner radius, font style, text scale, visibility toggles, custom 4th button actions, per-widget overrides, and offline JSON theme export/import.
- **Full-Screen Companion App**: Interactive 60fps spinning vinyl & animated tonearm, seekable progress bar, immersive desk-dock mode, and optional keep-screen-awake setting.

## Release & Obtainium Auto-Updates
Tap the **Get it on Obtainium** badge above to add Cadence directly to Obtainium for automatic signed updates, or download the latest APK from [Releases](https://github.com/ArgSliver/Cadence/releases).

See [RELEASE_AND_OBTAINIUM.md](RELEASE_AND_OBTAINIUM.md) for the full walkthrough on setting up your permanent Android signing keystore in GitHub Actions Secrets so Obtainium auto-updates work cleanly on every `v*` tag push.

## Building Locally
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

## License
Cadence source code is licensed under the [MIT License](LICENSE).
