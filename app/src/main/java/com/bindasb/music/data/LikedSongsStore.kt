package com.bindasb.music.data

import android.content.Context
import com.bindasb.music.model.AudioSourceType
import com.bindasb.music.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object LikedSongsStore {
    private const val FILE_NAME = "liked_songs.json"

    suspend fun load(context: Context): List<AudioTrack> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            val out = mutableListOf<AudioTrack>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val sourceName = o.optString("sourceType", AudioSourceType.LOCAL.name)
                val source = runCatching { AudioSourceType.valueOf(sourceName) }.getOrDefault(AudioSourceType.LOCAL)
                out.add(
                    AudioTrack(
                        id = id,
                        title = o.optString("title", "Unknown"),
                        artist = o.optString("artist", "Unknown Artist"),
                        album = o.optString("album", ""),
                        durationMs = o.optLong("durationMs", 0L),
                        uriString = o.optString("uriString", ""),
                        albumArtUri = o.optString("albumArtUri").ifBlank { null },
                        filePath = o.optString("filePath").ifBlank { null },
                        sourceType = source,
                        remoteId = o.optString("remoteId").ifBlank { null },
                        encryptedMediaUrl = o.optString("encryptedMediaUrl").ifBlank { null },
                        estimatedBpm = o.optInt("estimatedBpm", 105),
                        estimatedEnergy = o.optDouble("estimatedEnergy", 0.55).toFloat()
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun save(context: Context, tracks: List<AudioTrack>) = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            tracks.forEach { t ->
                val o = JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("durationMs", t.durationMs)
                    put("uriString", t.uriString)
                    put("albumArtUri", t.albumArtUri ?: "")
                    put("filePath", t.filePath ?: "")
                    put("sourceType", t.sourceType.name)
                    put("remoteId", t.remoteId ?: "")
                    put("encryptedMediaUrl", t.encryptedMediaUrl ?: "")
                    put("estimatedBpm", t.estimatedBpm)
                    put("estimatedEnergy", t.estimatedEnergy.toDouble())
                }
                arr.put(o)
            }
            File(context.filesDir, FILE_NAME).writeText(arr.toString())
        }
    }
}
