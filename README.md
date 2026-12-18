# Bindas Music (Wavefold Engine)

**Bindas Music** is an ad-free, multi-source streaming and local-first Android music player built with **Material 3 Expressive** design, frosted zero-border surfaces, a blurred floating dock, and full **Light/Dark Monet** dynamic theming — created by **Bhupati Sahu (Bindas B)**.

## Highlights

- **Stream-First Native Audio Engine (Zero API Login)**:
  - **Multi-Source Content Resolvers**: Native **JioSaavn** (320 kbps DES-decrypted direct streams + trending charts) and **YouTube Music** (multi-mirror Piped search & audio streaming) playing directly inside Media3 ExoPlayer—no WebView, no ads, and zero API keys or login required.
  - **SmartReplace Auto-Fallback**: If a stream URL fails or gets blocked, the engine automatically searches and resolves a working match from another enabled source.
  - **L1 Chart Cache & In-Flight Deduplication**: Trending sections load immediately from cache with stale-while-revalidate refresh, and concurrent stream resolutions are deduplicated.
  - **Selectable Stream Quality**: Switch between **High (320k)**, **Medium (160k)**, and **Data Saver (96k)** in Settings.
- **Local-First Audio Library**: Scans your device's music folders via `MediaStore`, preserving album art, artist, album, duration, and instant search alongside online streams.
- **Playlist-as-Code (YAML Mixes)**: Define listening moods as portable `.yaml` configs (`coding`, `walking`, `sleeping`, `workout`, `focus`) with energy curves (`steady`, `ramp_up`, `wind_down`, `wave`), BPM targets, crossfade duration, and no-repeat windows (`no_repeat_minutes: 120`). Saved to `Documents/BindasMusic/mixes/` for Git sharing.
- **Waveform Player + Crossfade & Synced Lyrics**: Media3 ExoPlayer with interactive waveform scrubber, smooth crossfade transitions, playback speed (`0.75x`–`1.5x`), 1–5 star ratings, and automatic **LRCLIB** synced `.lrc` lyrics + offline sidecar editor.
- **Offline CRDT Sync & HTTP Remote Control**: Conflict-free JSON sync snapshot export plus an optional local Wi-Fi API (`http://<phone-ip>:8765`) for controlling playback from a browser or terminal.

## Download

Download the latest signed APK from the [GitHub Releases](../../releases) page.

## License

MIT License — Copyright (c) 2026 **Bhupati Sahu (Bindas B)**.
