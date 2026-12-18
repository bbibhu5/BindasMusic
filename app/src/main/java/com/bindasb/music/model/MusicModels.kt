package com.bindasb.music.model

import android.net.Uri

enum class AudioSourceType(val label: String, val accentArgb: Long) {
    JIOSAAVN("JioSaavn", 0xFF2BC5B4),
    YOUTUBE_MUSIC("YT Music", 0xFFFF3B5C),
    LOCAL("Local Library", 0xFF6366F1)
}

enum class StreamQuality(val label: String, val kbps: Int) {
    HIGH("High · 320k", 320),
    MEDIUM("Medium · 160k", 160),
    LOW("Data Saver · 96k", 96)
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
    val remoteId: String? = null,
    val encryptedMediaUrl: String? = null,
    val estimatedBpm: Int = 105,
    val estimatedEnergy: Float = 0.55f,
    val rating: Int = 0
) {
    val isRemote: Boolean get() = sourceType != AudioSourceType.LOCAL
    val uri: Uri get() = Uri.parse(uriString)
    val formattedDuration: String
        get() {
            if (durationMs <= 0L) return "STREAM"
            val totalSec = durationMs / 1000L
            val min = totalSec / 60L
            val sec = totalSec % 60L
            return "%d:%02d".format(min, sec)
        }
}

data class StreamHomeSection(
    val id: String,
    val title: String,
    val subtitle: String,
    val source: AudioSourceType,
    val tracks: List<AudioTrack>,
    val queryHint: String = ""
)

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
