# Changelog

All notable changes to **AmMusic** are documented in this file.

## [Unreleased]

### Added
- **Media3 Playback & Notification Controls**: Migrated `MusicService` to Media3 `ExoPlayer` and `MediaLibraryService` with notification transport controls, album artwork, tap-to-open app, custom Notification Favorite toggle, and Android Auto library browsing (All Songs, Favorites, Playlists).
- **Home Screen Widget**: Added `MusicWidgetProvider` with current track display and Play/Pause, Next, and Previous controls.
- **Queue & Playback Controls**: Added **Up Next** bottom sheet with drag-to-reorder (`ItemTouchHelper`), **Play Next**, **Add to Queue**, playback speed (`0.5x`–`2.0x`), sleep timer (`15`–`60` min), silent resume of last-played track and position, and swipe gestures on the mini-player and album artwork.
- **Library Tabs & Smart Playlists**: Added **Songs**, **Albums**, **Artists**, **Folders**, and **Smart** tabs (Most Played, Recently Played, Recently Added, Favorites) backed by Room `v3` playback stats (`playCount`, `lastPlayedAt`).
- **Playlists & `.m3u` Import/Export**: Added Room `v2` playlists (`Playlist`, `PlaylistSongCrossRef`), multi-select batch actions, and SAF `.m3u` playlist import/export.
- **Audio Effects, Lyrics & Track Info**: Added hardware `Equalizer` + `BassBoost` controls, synced `.lrc` and embedded ID3v2 `USLT` lyrics viewer, `TrackDetailsDialog`, and embedded album art fallback.
- **Theming, Settings & Responsive Layout**: Added dynamic `Palette` background gradient on Now Playing, `SettingsFragment` (theme mode, minimum track duration, excluded folders, mini-player progress bar toggle, headset auto-resume), and tablet/landscape two-pane layout (`sw600dp-land`).

### Fixed
- Added `FileProvider` configuration for safe song sharing on Android 7.0+ (`API 24+`).
- Preserved favorites and playback stats inside atomic Room transactions across library refreshes.
- Fixed onboarding DataStore completion race and restored full `PlayerViewModel` state on service rebind.
- Cleared service callbacks on teardown to avoid leaks, guarded queue index bounds, fixed `SearchSongFragment` rotation state loss, and added runtime audio/notification permission recovery.
- Protected internal `MusicService` binding with a per-process UUID action and aligned `activity_main.xml` root IDs across screen configurations.

### Build, CI & Tests
- Upgraded Gradle/Kotlin (`2.0.0`), KSP, Hilt, Room (`v3` with migrations `1→2` and `2→3`), Media3 (`1.5.0`), Coil, and DataStore; ignored `.idea/` and `.kotlin/`.
- Enabled R8 minification and resource shrinking for release builds and gated Play Store CI deployment to `v*` tags / manual dispatch (`internal` track default).
- Added unit tests for `GeneralFunctions`, `Song`, `Playlist`, `SearchUiState`, `LyricsParser`, `M3uPlaylistHelper`, and `LibraryGrouping`.
