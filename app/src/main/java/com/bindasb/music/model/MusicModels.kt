package com.bindasb.music.model

import android.net.Uri

enum class AudioSourceType(val label: String) {
    LOCAL("Local Library"),
    WEB_STREAM("Web Stream")
}

enum class StreamingService(
    val label: String,
    val url: String,
    val accentArgb: Long,
    val defaultDesktop: Boolean
) {
    YOUTUBE_MUSIC("YouTube Music", "https://music.youtube.com", 0xFFFF0033, true),
    SPOTIFY("Spotify", "https://open.spotify.com", 0xFF1DB954, true),
    JIOSAAVN("JioSaavn", "https://www.jiosaavn.com", 0xFF2BC5B4, false)
}

data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uriString: String,
    val albumArtUri: String? = null,
    val filePath: String? = null,
    val sourceType: AudioSourceType = AudioSourceType.LOCAL,
    val estimatedBpm: Int = 105,
    val estimatedEnergy: Float = 0.55f,
    val rating: Int = 0
) {
    val uri: Uri get() = Uri.parse(uriString)
    val formattedDuration: String
        get() {
            if (durationMs <= 0L) return "LIVE"
            val totalSec = durationMs / 1000L
            val min = totalSec / 60L
            val sec = totalSec % 60L
            return "%d:%02d".format(min, sec)
        }
}

enum class EnergyCurve(val key: String, val label: String) {
    STEADY("steady", "Steady"),
    RAMP_UP("ramp_up", "Ramp Up"),
    WIND_DOWN("wind_down", "Wind Down"),
    WAVE("wave", "Wave")
}

data class YamlMixConfig(
    val id: String,
    val fileName: String,
    val name: String,
    val activity: String,
    val energyCurve: EnergyCurve,
    val bpmMin: Int,
    val bpmMax: Int,
    val noRepeatMinutes: Int,
    val crossfadeSec: Int,
    val includeKeywords: List<String>,
    val excludeKeywords: List<String>,
    val rawYaml: String
)

data class WavefoldPlugin(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val enabled: Boolean
)
