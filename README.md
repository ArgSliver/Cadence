<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_cadence_logo.png" alt="Cadence Logo" width="128" />
</p>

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
- **9 Widget & Full-Screen Deck Styles**:
  - **Vinyl Side Deck** — Album cover sleeve paired with a spinning grooved vinyl record & dynamic tonearm.
  - **Vinyl Center** — Centered spinning turntable platter with circular album label & tonearm.
  - **iPod Classic** — Anodized body (8 hardware finishes), recessed LCD screen, progress bar & tactile clickable wheel.
  - **iPod Side Wheel** — Compact horizontal iPod with the LCD display on the left and the circular click wheel on the right for shorter widgets.
  - **Cassette Deck** — Retro tape shell with dual spinning reels & mechanical deck keys.
  - **Cassette Side Deck** — Compact horizontal cassette deck on the left with dual spinning reels & cover art paired with track info and mechanical controls on the right.
  - **Cassette Center Art** — Centered album cover framed by spinning left and right cassette reels, with mechanical deck transport controls docked underneath.
  - **Minimal Card** — Clean album artwork card with progress bar, timestamps & controls.
  - **Full-Bleed Poster** — Edge-to-edge album cover with readability scrim & floating transport controls.
- **Top-Right Source Switcher (Auto vs. Locked App)**:
  - **Auto Mode** displays the dedicated Auto icon in the top-right corner and automatically follows whichever allowed music client is playing.
  - **Pinned Mode** locks any widget (or the full-screen deck) to a single client (e.g., *Nori only*) and displays that app's real launcher icon with an accent lock ring — even while other media apps play.
  - Configurable between **1-Tap Cycle** (`Auto → Active/Starred Apps`) and **Quick Picker**.
- **Simple App Filter**:
  - Recently used media apps appear automatically in **Sources → App Filter** — toggle an app **OFF** to fully blacklist it (immediately clearing its cached track and tucking it into the collapsible **Turned Off** dropdown), or tap **Auto only** so it still shows while playing in Auto mode without cluttering the top-right source switcher.
  - Includes 1-tap **Clear Recent** in the card header to tidy up idle history anytime.
- **Tap Widget to Open Active Player**: Tapping the widget opens whichever music app is currently open/playing (or your pinned player), while dedicated transport buttons control Play/Pause, Skip, and Seek directly from the home screen.
- **Deep Customization, Responsive Auto-Scale & Offline Theming**:
  - 9 built-in themes: **Album Dynamic** (offline palette extraction from current cover art), **Material You**, **AMOLED Pitch**, **Nord Frost**, **Catppuccin Mocha**, **Gruvbox Retro**, **Tokyo Night**, **Paper Light**, and **Custom Palette**.
  - **Responsive Auto-Scale & Per-Part Manual Scaling**: Automatically scales artwork, typography, transport buttons, vinyl platters, cassette reels, and iPod click wheels to fit any widget size — or independently scale **Picture**, **Text**, **Buttons**, and **Hardware Elements** per widget.
  - **True-to-Size Widget Studio**: Shows each placed widget's real dimensions (`dp` & approximate grid cells) and renders a proportional live preview matching its actual size on your home screen.
  - 8 hardware shell finishes, corner radius, background opacity, art corner radius, font style, visibility toggles, custom 4th button actions, per-widget overrides, and offline JSON theme export/import.
- **Full-Screen Companion App**: Interactive 60fps spinning vinyl & animated tonearm, seekable progress bar, immersive desk-dock mode, and optional keep-screen-awake setting.

## First-Time Setup (Android 13+ Restricted Settings)
Because Cadence uses Android's `NotificationListenerService` solely to read active `MediaSession` playback locally, Android 13/14/15/16 initially locks **Notification Access** as a **"Restricted Setting"** for APKs sideloaded outside the Play Store (including Obtainium & GitHub Releases).

To enable it once (~10 seconds):
1. Open **Cadence** and tap **Grant** (or **Sources → Notification Access**) → tap **Cadence** → tap the grayed-out **Allow notification access** switch once *(Android only reveals the unlock option after you tap it once)*.
2. Open **Cadence's App Info**: long-press the **Cadence** icon → **App info (ⓘ)** *(or tap **App Info** inside Cadence's Sources tab, or go to **Settings → Apps → See all apps → Cadence**)*.
3. Tap the **three-dot menu (`⋮`)** in the top-right corner → **Allow restricted settings** *(on Android 15/16+, you may alternatively see an **Allow restricted settings** toggle near the bottom of App Info)* and confirm with your PIN or fingerprint.
4. Return to **Notification Access → Cadence** and toggle **Allow notification access** **ON**.

## Release & Obtainium Auto-Updates
Tap the **Get it on Obtainium** badge above to add Cadence directly to Obtainium for automatic signed updates, or download the latest APK from [Releases](https://github.com/ArgSliver/Cadence/releases).

See [RELEASE_AND_OBTAINIUM.md](RELEASE_AND_OBTAINIUM.md) for the full walkthrough on setting up your permanent Android signing keystore in GitHub Actions Secrets so Obtainium auto-updates work cleanly on every `v*` tag push.

## Building Locally
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

## Credits & Icon Attribution
- **App Logo**: Audio waveform / voice-message app icon (`voice-message-app`) from [Flaticon](https://www.flaticon.com), used under the Flaticon License:
  - Permitted for commercial and personal projects
  - Permitted on digital or printed media
  - Permitted for an unlimited number of times and perpetually
  - Permitted anywhere in the world
  - Permitted to make modifications and derived works
- **Auto Mode Icon**: Left-bars layout icon (`left-bars_3603081`) sourced from [Magnific](https://www.magnific.com/icon/left-bars_3603081).
- See [NOTICE.md](NOTICE.md) for complete third-party notices and attributions.

## License
- **Source Code**: Cadence source code is licensed under the [MIT License](LICENSE).
