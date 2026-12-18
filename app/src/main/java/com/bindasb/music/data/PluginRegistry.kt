package com.bindasb.music.data

import android.os.Environment
import com.bindasb.music.model.AudioSourceType
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.WavefoldPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object PluginRegistry {
    val defaultPlugins = listOf(
        WavefoldPlugin("source_local", "Local Folder Scanner", "Source", "Indexes device audio & embedded artwork via MediaStore", true),
        WavefoldPlugin("source_radio", "Radio Paradise & SomaFM", "Source", "Curated ad-free listener-supported internet radio streams", true),
        WavefoldPlugin("plugin_yaml", "Playlist-as-Code (YAML)", "Mix Engine", "Generates endless energy-curved mixes from Git-ready .yaml files", true),
        WavefoldPlugin("plugin_lyrics", "LRC Lyrics & Metadata Editor", "Plugin", "Read & edit sidecar .lrc lyrics and track notes offline", true),
        WavefoldPlugin("plugin_crdt", "Offline CRDT Sync & Scrobbler", "Sync", "Tracks play counts & ratings; exports conflict-free sync snapshots", true)
    )

    val curatedRadioStreams = listOf(
        AudioTrack(
            id = "radio_rp_main",
            title = "Radio Paradise — Main Mix",
            artist = "Listener-Supported Eclectic Rock",
            album = "Live 320k Stream",
            durationMs = 0L,
            uriString = "https://stream.radioparadise.com/aac-320",
            sourceType = AudioSourceType.RADIO,
            estimatedBpm = 112,
            estimatedEnergy = 0.68f
        ),
        AudioTrack(
            id = "radio_rp_mellow",
            title = "Radio Paradise — Mellow Mix",
            artist = "Acoustic, Indie & Chill",
            album = "Live 320k Stream",
            durationMs = 0L,
            uriString = "https://stream.radioparadise.com/mellow-320",
            sourceType = AudioSourceType.RADIO,
            estimatedBpm = 88,
            estimatedEnergy = 0.35f
        ),
        AudioTrack(
            id = "radio_soma_groove",
            title = "SomaFM — Groove Salad",
            artist = "Ambient & Downtempo Beats",
            album = "Coding & Focus Stream",
            durationMs = 0L,
            uriString = "https://ice1.somafm.com/groovesalad-128-mp3",
            sourceType = AudioSourceType.RADIO,
            estimatedBpm = 96,
            estimatedEnergy = 0.45f
        ),
        AudioTrack(
            id = "radio_soma_drone",
            title = "SomaFM — Drone Zone",
            artist = "Deep Atmospheric Textures",
            album = "Sleep & Deep Work Stream",
            durationMs = 0L,
            uriString = "https://ice1.somafm.com/dronezone-128-mp3",
            sourceType = AudioSourceType.RADIO,
            estimatedBpm = 64,
            estimatedEnergy = 0.20f
        ),
        AudioTrack(
            id = "radio_soma_defcon",
            title = "SomaFM — DEF CON Radio",
            artist = "Music for Hacking & Coding",
            album = "Live Stream",
            durationMs = 0L,
            uriString = "https://ice1.somafm.com/defcon-128-mp3",
            sourceType = AudioSourceType.RADIO,
            estimatedBpm = 124,
            estimatedEnergy = 0.78f
        ),
        AudioTrack(
            id = "radio_nightride",
            title = "Nightride FM — Synthwave",
            artist = "Retrowave & Outrun",
            album = "Live Stream",
            durationMs = 0L,
            uriString = "https://stream.nightride.fm/nightride.m4a",
            sourceType = AudioSourceType.RADIO,
            estimatedBpm = 118,
            estimatedEnergy = 0.72f
        )
    )

    private val notesDir: File
        get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "BindasMusic/lyrics")

    suspend fun loadLyricsForTrack(track: AudioTrack): String = withContext(Dispatchers.IO) {
        val sidecar = track.filePath?.let { path ->
            val f = File(path.substringBeforeLast(".") + ".lrc")
            if (f.exists()) f else null
        }
        if (sidecar != null) return@withContext runCatching { sidecar.readText() }.getOrDefault("")
        val fallback = File(notesDir, "${track.id}.lrc")
        if (fallback.exists()) runCatching { fallback.readText() }.getOrDefault("") else ""
    }

    suspend fun saveLyricsForTrack(track: AudioTrack, lyrics: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            notesDir.mkdirs()
            val out = File(notesDir, "${track.id}.lrc")
            out.writeText(lyrics)
            out
        }
    }

    suspend fun exportCrdtSnapshot(ratings: Map<String, Int>, playCounts: Map<String, Int>): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "BindasMusic")
            dir.mkdirs()
            val out = File(dir, "wavefold-sync-state.json")
            val sb = StringBuilder("{\n  \"timestamp\": ${System.currentTimeMillis()},\n  \"ratings\": {")
            sb.append(ratings.entries.joinToString(",") { "\"${it.key}\":${it.value}" })
            sb.append("},\n  \"playCounts\": {")
            sb.append(playCounts.entries.joinToString(",") { "\"${it.key}\":${it.value}" })
            sb.append("}\n}\n")
            out.writeText(sb.toString())
            out
        }
    }
}
