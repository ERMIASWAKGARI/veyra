# Veyra

A fast, lightweight, offline-first Android audio and video player built with **Kotlin**, **Jetpack Compose**, **Room**, and **Jetpack Media3**.

## Features

- **Unified Media Playback (Jetpack Media3)** — Background audio playback with notification controls, audio focus handling, becoming-noisy detection, sleep timer, playback speed, shuffle/repeat modes, and seamless video playback with subtitle selection and resume position tracking.
- **Offline Library & Zero-Permission Import** — Scan device media via MediaStore or import individual files and folders via the Android Storage Access Framework (including Downloads).
- **Music & Video Browsing** — Browse songs, artists, albums, folders, favorites, recently played, and continue watching with sorting options across both music and video lists.
- **Playlists & Search** — Create, rename, and manage custom playlists and quickly search across songs, videos, artists, and albums.
- **Customizable Appearance**
  - Dark, Light, and System Default themes applied consistently across all screens including the audio player.
  - Selectable bundled Google Fonts (**System Default**, **Plus Jakarta Sans**, **Space Grotesk**, **Outfit**, **DM Sans**, **JetBrains Mono**) with live in-app previews.
  - Custom subtle background photo via the zero-permission Android Photo Picker with adjustable visibility slider (`5%–45%`).
  - Stylized **Veyra** wordmark (Syne display typeface + flat indigo accent dot) paired with the Sliced V-Play + Dot adaptive icon.
- **Mini-Player** — Persistent bottom playback bar with previous, play/pause, next, and close controls.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3 (Edge-to-Edge)
- **Media Engine:** AndroidX Media3 (`exoplayer`, `session`, `ui`, `common`)
- **Database & Preferences:** Room (SQLite) + Jetpack DataStore Preferences
- **Image Loading:** Coil Compose
- **Navigation:** Navigation Compose
- **Build System:** Gradle (Kotlin DSL) with Version Catalog (`gradle/libs.versions.toml`)

## Project Structure

```text
app/src/main/
├── java/com/example/
│   ├── data/
│   │   ├── db/            # Room entities, DAO, database
│   │   ├── preferences/   # DataStore user settings
│   │   ├── repository/    # Unified repository layer
│   │   └── scanner/       # MediaStore & SAF media scanner
│   ├── playback/          # VeyraMediaService & PlaybackController
│   ├── ui/
│   │   ├── components/    # Reusable UI, MiniPlayer, VeyraWordmark, dialogs
│   │   ├── screens/       # Home, Music, Videos, Playlists, Search, Settings, Players
│   │   └── theme/         # Colors, typography, bundled font families, VeyraTheme
│   ├── util/              # Formatting & filename helpers
│   ├── MainActivity.kt
│   └── VeyraApplication.kt
└── res/
    ├── drawable/          # Logo & adaptive icon layers
    ├── font/              # Locally bundled Google Fonts (.ttf)
    ├── mipmap-*/          # Launcher icons (adaptive + legacy + round)
    └── values/            # Strings, colors, themes
```

## Getting Started

### Option 1: Open in Android Studio

1. Clone this repository:
   ```bash
   git clone https://github.com/ERMIASWAKGARI/veyra.git
   cd veyra
   ```
2. Open the project in Android Studio (JDK 21 / AGP 9.x compatible).
3. If building outside AI Studio without `debug.keystore`, generate a local debug keystore in the project root:
   ```bash
   keytool -genkey -v -keystore debug.keystore -storepass android \
     -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
     -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   ```
4. Sync Gradle and run the `app` configuration on a device or emulator (Android 7.0 / API 24+).

### Option 2: Build from Command Line

```bash
./gradlew assembleDebug
```

Optional: run unit / Robolectric tests with:

```bash
./gradlew :app:testDebugUnitTest
```

### Environment Variables

The project includes `.env.example` for the Secrets Gradle Plugin. No API keys are required for offline playback. If you later add external services, copy `.env.example` to `.env` (which is gitignored) and configure your keys there.

## Notes

- `google-services.json` is optional (missing config only emits a Gradle warning).
- Media permissions are requested only when scanning device storage; SAF file/folder picking and background photo selection use zero-permission Android system pickers.
