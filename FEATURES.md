# Kazo v2.0.0 — feature status

Fork-and-rebrand rebuild: every engine/screen from the upstream GPL-3.0
codebase kept working, rebranded to Kazo (package
com.kailashkhatiwada.kazo, developer Kailash Khatiwada), plus Kazo extras.

## Kept from upstream (all engines)
- Playback: tiered stream resolver (NewPipe, InnerTube clients, Piped,
  JioSaavn, FLAC/HiFi mirrors), PO-token WebView, ExoPlayer/Media3 session,
  background + lock-screen + Bluetooth, queue, crossfade, sleep timer
- Sign-in: YouTube WebView login, Google sign-in + Drive appDataFolder sync,
  Last.fm
- Home feed/Quick Picks/trending/personalisation, search + voice search,
  artist/album/playlist pages, onboarding
- Lyrics: multi-source aggregator, karaoke glow, romanization, translation
- AI finder: text/photo/hum with user's own Gemini key
- Downloads (concurrent, Wi-Fi only, quality), local library, playlist
  maker wizard, Spotify import, ringtone trimmer
- Theming: Material You, accents, AMOLED; floating mini-player, biometric
  lock, widget, equalizer/bass boost

## Kazo extras added
- Mood picker cards on Home (Happy/Romantic/Sad/Chill/Workout/Party/Focus/
  Sleep/Devotional/Nepali/Hindi Hits/Old Classics)
- Cloud download folder: pick a Google Drive (or any SAF) folder in
  Settings > Downloads & Storage; completed downloads are copied there
  (local copy kept for offline playback)

## Removed
- Upstream update checker/self-installer, telemetry ping, follow prompt,
  UPI support banner, upstream website/app-links (kazo:// scheme kept)

## Known setup needed
- Google sign-in/Drive sync needs paras's own Google OAuth web client ID
  (placeholder in KazoAccountManager.GOOGLE_WEB_CLIENT_ID) registered for
  package com.kailashkhatiwada.kazo + signing SHA-1. YouTube WebView
  sign-in does not need it.

## Deferred extras (risk to build/playback parity)
- Listening stats screen, smart shuffle, smart downloads, duplicate
  cleaner, Android Auto browsing — next round after phone playback test.
