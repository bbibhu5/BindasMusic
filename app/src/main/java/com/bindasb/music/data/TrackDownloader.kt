package com.bindasb.music.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object TrackDownloader {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    suspend fun downloadTrack(
        context: Context,
        track: AudioTrack,
        quality: StreamQuality
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!track.isRemote) {
                return@runCatching "Already saved locally on device"
            }

            val streamUrl = StreamResolverService.resolvePlayableUrl(track, quality)
                ?: throw IllegalStateException("Could not resolve audio stream for download")

            val safeTitle = track.title.replace(Regex("[^a-zA-Z0-9 ._-]"), "").trim().take(50).ifBlank { "Track" }
            val safeArtist = track.artist.replace(Regex("[^a-zA-Z0-9 ._-]"), "").trim().take(35).ifBlank { "BindasMusic" }
            val fileName = "$safeTitle - $safeArtist.m4a"

            val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 25000
                setRequestProperty("User-Agent", USER_AGENT)
            }

            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Download failed (HTTP ${conn.responseCode})")
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                        put(MediaStore.Audio.Media.TITLE, track.title)
                        put(MediaStore.Audio.Media.ARTIST, track.artist)
                        put(MediaStore.Audio.Media.ALBUM, track.album.ifBlank { "Bindas Music" })
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/BindasMusic")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Could not create MediaStore entry")

                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            conn.inputStream.use { input ->
                                input.copyTo(out, bufferSize = 16 * 1024)
                            }
                        } ?: throw IllegalStateException("Could not open output stream")

                        val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                        resolver.update(uri, done, null, null)
                    } catch (e: Throwable) {
                        resolver.delete(uri, null, null)
                        throw e
                    }
                    "Music/BindasMusic/$fileName"
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                        "BindasMusic"
                    )
                    dir.mkdirs()
                    val outFile = File(dir, fileName)
                    FileOutputStream(outFile).use { out ->
                        conn.inputStream.use { input ->
                            input.copyTo(out, bufferSize = 16 * 1024)
                        }
                    }
                    "Music/BindasMusic/$fileName"
                }
            } finally {
                conn.disconnect()
            }
        }
    }
}
