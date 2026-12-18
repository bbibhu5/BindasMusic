# Bindas Music (Wavefold Engine)

**Bindas Music** is a local-first, plugin-extensible Android music player and generative mix engine built with **Material 3 Expressive** design, frosted zero-border surfaces, a blurred floating dock, and full **Light/Dark Monet** dynamic theming — created by **Bhupati Sahu (Bindas B)**.

## Highlights

- **Local-First Audio Library**: Scans your device's music folders via `MediaStore`, preserving album art, artist, album, duration, and instant search.
- **Built-in Streaming Hub (No API Login)**: Stream directly from **YouTube Music**, **Spotify**, and **JioSaavn** inside the app's Stream tab with instant service switching, Desktop/Mobile web-player toggle, DRM media playback support, and zero API keys or OAuth setup.
- **Playlist-as-Code (YAML Mixes)**: Define listening moods as portable `.yaml` configs (`coding`, `walking`, `sleeping`, `workout`, `focus`) with energy curves (`steady`, `ramp_up`, `wind_down`, `wave`), BPM targets, crossfade duration, and no-repeat windows (`no_repeat_minutes: 120`). Saved to `Documents/BindasMusic/mixes/` so you can version or share them in Git.
- **Generative Endless Mix Engine**: Automatically scores and orders tracks along your YAML energy curve so long sessions morph naturally without repeating a vibe.
- **Plugin & Source Architecture**:
  - **Local Library Source**: Instant on-device audio indexing.
  - **Zero-API Web Streaming**: Embedded YouTube Music, Spotify & JioSaavn web players.
  - **Lyrics & Tag Sidecar Plugin**: Read and edit `.lrc` lyrics and track notes directly in the player.
  - **Offline-First CRDT Sync & Scrobbler Plugin**: Tracks play counts, 1–5 star ratings, and listening history locally with conflict-free JSON state export/import.
- **Waveform Player + Crossfade**: Media3 ExoPlayer with interactive waveform scrubber, smooth crossfade transitions, playback speed (`0.75x`–`1.5x`), and sleep timer.
- **Built-in HTTP Remote Control**: Optional local Wi-Fi API (`http://<phone-ip>:8765`) for controlling playback from a browser or terminal widget.

## Example Mix (`examples/mixes/coding-flow.yaml`)

```yaml
name: Deep Coding Flow
activity: coding
energy_curve: wave
bpm_min: 85
bpm_max: 122
no_repeat_minutes: 120
crossfade_sec: 4
include_keywords: ambient, synth, lofi, instrumental, chill
exclude_keywords: live, speech, podcast
```

## Download

Download the latest signed APK from the [GitHub Releases](../../releases) page.

## License

MIT License — Copyright (c) 2026 **Bhupati Sahu (Bindas B)**.
