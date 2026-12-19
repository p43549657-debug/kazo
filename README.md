# Kazo 🎵

A free, open-source, **ad-free** music app for Android — stream and download
music in every language, with YouTube Music as the main source and SoundCloud
as a fallback. Dark, modern, and light enough for a budget phone
(tested target: Infinix Note 7 Lite, Android 10; supports Android 7–15).

- **No ads. No tracking. No analytics.** Your library, history, stats, API
  keys and sign-in cookie stay on your phone.
- **License:** GPL-3.0 (see `LICENSE`).
- **Package:** `com.kailashkhatiwada.kazo`

## Credits

Kazo's YouTube Music / SoundCloud search and playback is powered by
**[NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor)**,
the open-source extraction library from the
**[NewPipe](https://github.com/TeamNewPipe/NewPipe)** project (TeamNewPipe),
licensed under GPL-3.0 — the same license as Kazo. Thank you, NewPipe team! ❤

Other libraries: Kotlin, Jetpack Compose + Material 3, Media3 ExoPlayer,
Room, DataStore, Coil, OkHttp, Coroutines (Apache-2.0). Lyrics from
[LRCLIB](https://lrclib.net) (free API).

Kazo is a personal, non-commercial learning project. It is not affiliated
with YouTube, Google, Spotify, or SoundCloud.

## Features

See [FEATURES.md](FEATURES.md) for the honest implemented / partial / planned
status of every feature.

Highlights: search (songs/artists/albums/playlists, live suggestions, voice
search), streaming + background playback with notification/lock-screen/
Bluetooth controls, queue, playlists, liked songs, history, downloads with
offline library, local files, synced lyrics with romanization/translation,
5-band equalizer + bass boost, themes (dark / AMOLED / Material You), sleep
timer, crossfade, audio quality choice, home-screen widget, Android Auto
browsing, on-device listening stats, smart shuffle, duplicate finder,
optional Google sign-in, AI song finder with your own Gemini key, playlist
import (YouTube Music / SoundCloud / Spotify), Last.fm scrobbling with your
own keys, cloud backup/restore of your library via the system file picker
(Google Drive or any cloud app), biometric lock, and a floating mini-player.

## Building

You don't need Android Studio. Every push to `main` builds a debug APK in
GitHub Actions (`.github/workflows/build.yml`):

1. Open the repo's **Actions** tab.
2. Open the latest **Build Kazo APK** run.
3. Download the **kazo-debug-apk** artifact, unzip it, and install
   `app-debug.apk` on your phone.

Local build (if you have the Android SDK + JDK 17):

```bash
gradle assembleDebug
```

Tech: Kotlin, Jetpack Compose + Material 3, Media3 ExoPlayer + MediaSession,
NewPipe Extractor (JitPack), OkHttp, Coil, Coroutines, Room, DataStore,
core library desugaring (`desugar_jdk_libs_nio`, required for Android 10 and
NewPipe Extractor), minSdk 24, targetSdk 35. No RxJava.

## Release signing (optional)

Never commit a keystore or passwords. To build a signed release in CI:

1. Create a keystore on your own computer and base64-encode it.
2. Add GitHub Secrets: `KAZO_KEYSTORE_BASE64`, `KAZO_KEYSTORE_PASSWORD`,
   `KAZO_KEY_ALIAS`, `KAZO_KEY_PASSWORD`.
3. Add a repository variable `KAZO_RELEASE_ENABLED=true`.

The `build-release` job then produces a signed `kazo-release-apk` artifact.

## Privacy principles

- No ads, tracking, or analytics — ever.
- API keys (Gemini, Last.fm) and the Google sign-in cookie are stored only
  on the phone, in a private file excluded from backups, and are only sent
  to the service they belong to.
- Backups you export contain playlists/liked/downloads list only — no
  secrets.
