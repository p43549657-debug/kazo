# Kazo feature status

Honest status as of the first build. "Implemented" = code is in the app and
compiles; runtime behavior (especially YouTube playback) can only be proven
by testing on a real phone. Nothing here is claimed to work on-device until
paras tests it.

## P0 — Core

| # | Feature | Status | Notes |
|---|---------|--------|-------|
| 1 | Project, Gradle, GitHub Actions workflow, crash catcher | ✅ Implemented | Crash screen shows copyable stack trace. Workflow builds debug APK artifact; optional signed-release job guarded by secrets/variable. |
| 2 | Search songs/artists/albums/playlists + live suggestions (debounced) | ✅ Implemented | YouTube Music filters (`music_songs`, `music_artists`, `music_albums`, `music_playlists`) + SoundCloud source switch. Cover/title/artist/duration shown. |
| 3 | Streaming playback via extractor audio URL | ✅ Implemented | Quality-aware stream picking (data saver/normal/high). Real error text shown on failure. |
| 4 | PO token (BotGuard WebView) | ⚠️ Partial — see below | Provider registered + visitorData/cookie capture; extractor v0.27.1 ignores the provider (documented no-op). |
| 5 | Optional Google sign-in WebView, cookie on device only | ✅ Implemented | Cookie + origin-bound SAPISIDHASH authorization attached to YouTube requests only (merged with extractor headers, never sent to CDNs/other services); excluded from backup; sign-out deletes it. |
| 6 | SoundCloud fallback source | ✅ Implemented | Search, trending, playback, playlist import. |
| 7 | Background playback, notification, lock screen, Bluetooth/headset, audio focus | ✅ Implemented | Media3 `MediaLibraryService` + ExoPlayer audio-focus handling, noisy-audio handling, wake lock. |
| 8 | Now Playing (cover, seek, times, next/prev, shuffle, repeat off/all/one) | ✅ Implemented | |
| 9 | Mini player on every screen | ✅ Implemented | With progress bar. |
| 10 | Queue: add, remove, reorder, play next | ✅ Implemented | Reorder via up/down buttons (no drag yet). |
| 11 | Playlists CRUD + add/remove songs | ✅ Implemented | |
| 12 | Liked songs | ✅ Implemented | |
| 13 | Listening history | ✅ Implemented | Auto-recorded on track change; clear/remove. |
| 14 | Downloads with progress + offline library + offline playback | ✅ Implemented | App-private storage; downloaded file is used automatically when playing. |
| 15 | Local files scan (MediaStore) + play | ✅ Implemented | Runtime permission requested. |
| 16 | Home: recently played, liked, trending | ✅ Implemented | Trending via extractor `trending_music` kiosk, curated-search fallback, SoundCloud fallback. "Recommendations" = recently played + liked + trending (no account-based recommendations). |
| 17 | Settings (DataStore) | ✅ Implemented | Theme, quality, crossfade, smart downloads, biometric, floating player, Last.fm toggle. |
| 18 | Credits screen (NewPipe) | ✅ Implemented | Also credited in README. |

### PO token — exact status

Verified against NewPipe Extractor **v0.27.1** sources:
`YoutubeStreamExtractor.setPoTokenProvider(...)` exists, but its body is a
documented **no-op** ("the extractor doesn't use any client supporting
poTokens until SABR support is added"). A BotGuard-minted token would never
be read by this extractor version.

What Kazo does today:
- Registers a `PoTokenProvider` returning the stored token/visitorData, so a
  future extractor bump that enables PO tokens works with no code change.
- Captures `visitorData` from a real YouTube WebView session and the
  optional Google sign-in cookie (device-only) — the inputs BotGuard
  minting needs, and the cookie itself helps with bot checks.
- Shows the real "Sign in to confirm you're not a bot" error with guidance,
  and offers SoundCloud as a working fallback.

Remaining step (when the extractor consumes tokens): port NewPipe's
BotGuard hidden-WebView minting (attestation challenge → integrity token)
into `data/PoToken.kt`. Deliberately not faked before then.

## P1 — Polish

| Feature | Status | Notes |
|---------|--------|-------|
| Synced lyrics (LRCLIB) + romanization + translation | ✅ Implemented | Karaoke highlighting, tap line to seek. Romanization on-device (ICU). Translation best-effort via MyMemory (first ~450 chars). |
| 5-band equalizer + bass boost | ✅ Implemented | Device band count; attached to player audio session; persisted. Needs a song playing first. |
| Themes: Material You / dark / AMOLED | ✅ Implemented | Dynamic color needs Android 12+. |
| Sleep timer | ✅ Implemented | 5–60 min, from Now Playing. |
| Crossfade | ⚠️ Partial | Volume fade-out/fade-in around track change (single player). True overlap needs a second player — planned. |
| Voice search | ✅ Implemented | Speech recognizer intent. |
| Audio quality choice | ✅ Implemented | Picks stream by bitrate/format. |
| Home-screen widget | ✅ Implemented | Title/artist + prev/play/next. |
| On-device stats | ✅ Implemented | Plays, listening time, most-played. Never leaves phone; clearable. |
| Smart shuffle | ✅ Implemented | Favors less-played songs, avoids same-artist repeats. |
| Duplicate cleaner | ⚠️ Partial | Finds duplicate groups in local files; deletion is left to the file manager (no accidental data loss). |
| Android Auto | ⚠️ Partial | Media library browsing (liked/recent/downloads/playlists) + automotive metadata. Untested in a car/head unit. |

## P2 — Power features

| Feature | Status | Notes |
|---------|--------|-------|
| AI song finder (own Gemini key) | ✅ Implemented | Key/model in Settings, device-only; suggestions matched on YouTube Music. Default model `gemini-2.0-flash` (editable if Google renames it). |
| Import playlists (YouTube Music / SoundCloud / Spotify) | ✅ Implemented (Spotify best-effort) | Spotify public playlist page parsing is fragile by nature; failures show a clear error. |
| Last.fm scrobbling (own keys) | ✅ Implemented | Signed `track.scrobble`; needs user's API key/secret/session key. |
| Cloud storage: Drive backup/restore | ✅ Implemented via file picker | Export/import JSON through Storage Access Framework — user picks Google Drive (or any cloud/local) in the system picker. No OAuth client needed; no secrets in backup. Direct Drive API sync is planned. |
| Biometric app lock | ✅ Implemented | Fingerprint/face/PIN via AndroidX Biometric. |
| Floating mini-player | ✅ Implemented | Overlay permission flow in Settings. |
| Smart downloads on Wi-Fi | ✅ Implemented | Auto-downloads newly liked songs on Wi-Fi when enabled. |
| Release keystore via GitHub Secrets | ✅ Implemented (workflow + docs) | No keystore committed; job runs only when `KAZO_RELEASE_ENABLED=true` and secrets exist. |

## Planned / known gaps

- True overlapping crossfade (dual player).
- Drag-to-reorder queue.
- Full BotGuard PO-token minting once extractor consumes tokens (above).
- Direct Google Drive API sync (today: file-picker backup/restore).
- Account-based recommendations / YouTube Music library sync after sign-in.
- Download whole playlist in one tap; download notifications.
- Album/artist pages richer than track lists (discography sections).
- App icon is a simple vector placeholder; proper adaptive icon later.

## Verification status

- Kotlin/Compose source compiles cleanly against the real dependency jars
  (manual kotlinc compile-check, including NewPipe Extractor v0.27.1) and
  resources/manifest link with aapt2. See the build report for why a full
  local `assembleDebug` could not run in the build sandbox (Java network
  restrictions block the Gradle daemon + dependency downloads there).
- The GitHub Actions workflow is the canonical `assembleDebug` build.
- Playback, PO-token/bot behavior, sign-in, downloads, EQ, widget, Auto:
  **untested on a real phone** until paras installs the APK.
