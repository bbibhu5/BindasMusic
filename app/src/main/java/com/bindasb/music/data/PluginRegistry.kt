package com.bindasb.music.data

import android.os.Environment
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.WavefoldPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object PluginRegistry {
    val defaultPlugins = listOf(
        WavefoldPlugin("source_local", "Local Folder Scanner", "Source", "Indexes device audio & embedded artwork via MediaStore", true),
        WavefoldPlugin("source_stream", "YT Music / Spotify / JioSaavn", "Streaming", "Zero-API-login embedded web players for online music streaming", true),
        WavefoldPlugin("plugin_yaml", "Playlist-as-Code (YAML)", "Mix Engine", "Generates endless energy-curved mixes from Git-ready .yaml files", true),
        WavefoldPlugin("plugin_lyrics", "LRC Lyrics & Metadata Editor", "Plugin", "Read & edit sidecar .lrc lyrics and track notes offline", true),
        WavefoldPlugin("plugin_crdt", "Offline CRDT Sync & Scrobbler", "Sync", "Tracks play counts & ratings; exports conflict-free sync snapshots", true)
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
