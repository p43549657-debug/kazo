# Kazo

**Kazo** is a free, open-source, ad-free music player for Android — stream, play and
download music with no ads, no tracking and no account required.

Developed by **Kailash Khatiwada**.

## Features

- Ad-free background playback with notification, lock-screen and Bluetooth controls
- Home feed with Quick Picks, mood picker, trending and personalised rails
- Search songs, artists, albums and playlists, with voice search
- Synchronised lyrics with karaoke word glow, romanization and translation
- AI song finder (your own Gemini API key): describe it, photograph it, or hum it
- Offline downloads, local music library, playlist maker wizard, Spotify import
- Cloud storage: copy downloads to a Google Drive folder you choose, plus
  Google Drive backup/sync of your library
- Last.fm scrobbling, 5-band equalizer with bass boost, sleep timer, crossfade
- Material You dynamic colours, accent colours and AMOLED pure-black theme
- Floating mini-player, biometric app lock, home-screen widget, ringtone trimmer
- Optional YouTube/Google sign-in for your own library and subscriptions

## Building

Requires JDK 17 and Gradle 9.1 (see `gradle/wrapper/gradle-wrapper.properties`).
The GitHub Actions workflow in `.github/workflows/build.yml` builds a debug APK
on every push to `main` and uploads it as the `kazo-debug-apk` artifact.

```bash
gradle :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Minimum Android version: 7.0 (API 24).

## Privacy

No ads, no analytics, no telemetry. Keys, cookies and your library stay on your
device unless you explicitly enable cloud backup.

## Credits

Kazo is built on open-source libraries, including
[NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0),
AndroidX Media3, Jetpack Compose, Room, Coil, OkHttp, Ktor and Retrofit.
See `NOTICE.md` for upstream copyright notices.

## License

GNU General Public License v3.0 — see [LICENSE](LICENSE).
