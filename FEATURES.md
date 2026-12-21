# Kazo v2.4.0 — feature status

Fork-and-rebrand rebuild: every engine/screen from the upstream GPL-3.0
codebase kept working, rebranded to Kazo (package
com.kailashkhatiwada.kazo, developer Kailash Khatiwada), plus Kazo extras.

## v2.4.3 Screenshot matching accuracy
- Gemini now reads each row fully: title, artist below the title, album,
  cover description and duration (structured JSON, exact order). Search is
  title + artist; candidates are scored on name + artist (strong weight) +
  album + duration, with cover/remix/live/sped-up versions penalised and
  official Topic/audio uploads preferred. Close calls get a Gemini cover
  check comparing candidate covers with the screenshot. Preview shows match
  % and "From: Title — Artist"; tap to pick another candidate before
  downloading in exact list order.

## v2.4.0 Screenshot to Downloads
- Create tab card: pick a photo/screenshot of a song list -> Gemini cloud AI reads the screenshot online using your own Gemini API key (same key as AI Song Finder; no bundled models, APK stays small) -> parsed song queries -> matched on YouTube Music -> preview with checkboxes -> Download all (cloud-folder copy included) and/or Save as playlist. Paste-list fallback included.

## v2.3.0 unique UI overhaul
- New tabs: Home / Discover / Create / Library / Profile (Settings, Downloads, EQ inside Profile/Library)
- Magazine Home: hero carousel + feature grid (Artist Mix Maker, Kazo Wrapped, Stats, Smart Downloads) above song rails, mood orbs
- Discover tab: mood radio, genre tiles, daily mixes, because-you-listened, stats teaser
- Create tab: Artist Mix Maker, Playlist Wizard, AI Finder, Wrapped, Smart Downloads, Duplicate Cleaner, Spotify Import
- Profile tab: account card, Wrapped banner, stats, downloads/cloud, EQ, settings, about
- Now Playing redesigned: rotating vinyl disc, waveform seek bar, glass transport pill, action chips, next-up peek; floating pill mini player with disc thumbnail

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
- Cloud download folder (max storage): pick a Google Drive (or any SAF)
  folder in Downloads or Settings; every completed download (including
  Screenshot to Downloads) auto-copies there with verify + retry. Downloads
  screen lists phone + cloud songs together with Phone/Cloud badges; cloud
  songs play directly in the app from the folder, so storage is as big as
  your Drive. "Free phone space" removes the phone copy only after the
  cloud copy is verified. Library backup (kazo-backup.json) can be
  restored from the cloud folder (liked songs + downloads playlist).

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


## v2.2.0 — unique Kazo identity + advanced extras
- Signature identity: Kazo Wave mark, violet-magenta-cyan gradient, floating
  bottom bar with raised Kazo Lab orb, asymmetric rounded cards/artwork,
  floating mini-player with gradient play button
- Kazo Lab hub (centre orb): Artist Mix Maker (pick artists + mood/era/length
  -> generated playlist, preview, save/play), AI Daily Mixes (time-of-day +
  activity mixes, taste More/Less controls), Kazo Wrapped (month/year recap,
  badges, shareable text + card image), Listening Stats (plays, estimated
  minutes, streak, weekly chart, top songs/artists), Discover (mood radio,
  because-you-listened, new releases), Smart Downloads (liked/most-played
  auto-download, Wi-Fi only, storage cap), Duplicate Cleaner, Smart Shuffle
  (liked/recent weighted, artist spread; also in queue), Similar-song Radio,
  Car Mode, playback speed, sleep fade-out, wake-up mix, private session,
  explicit filter, discovery mode, high contrast + larger text, data export
  (JSON), share song
