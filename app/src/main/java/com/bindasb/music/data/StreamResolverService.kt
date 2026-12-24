package com.bindasb.music.data

import android.util.Base64
import com.bindasb.music.model.AudioSourceType
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamHomeSection
import com.bindasb.music.model.StreamQuality
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * BloomeeTunes-inspired multi-source streaming resolver:
 * - Zero API keys / zero login required
 * - Native JioSaavn + YouTube Music (Piped multi-mirror) resolvers
 * - Rich multi-category home feed (20-30 songs per list) + Load More pagination
 * - L1 response cache + in-flight deduplication + SmartReplace cross-source fallback
 */
object StreamResolverService {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val DES_KEY = "38346591"
    private const val HOME_CACHE_TTL_MS = 2 * 60 * 60 * 1000L

    private val pipedMirrors = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee",
        "https://pipedapi.r4fo.com"
    )

    @Volatile
    private var cachedHomeSections: List<StreamHomeSection> = emptyList()
    @Volatile
    private var homeCachedAtMs: Long = 0L

    private val inFlightResolutions = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    suspend fun loadHomeSections(forceRefresh: Boolean = false): List<StreamHomeSection> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedHomeSections.isNotEmpty() && (now - homeCachedAtMs) < HOME_CACHE_TTL_MS) {
            return@withContext cachedHomeSections
        }

        val sections = coroutineScope {
            val jioLaunch = async { fetchJioSaavnLaunchSections() }
            val hindiHits = async { searchJioSaavn("hindi bollywood top hits", page = 1, limit = 25) }
            val teluguHits = async { searchJioSaavn("telugu latest hits", page = 1, limit = 25) }
            val globalPop = async { searchJioSaavn("english pop top hits", page = 1, limit = 25) }
            val lofiChill = async { searchJioSaavn("lofi chill beats instrumental", page = 1, limit = 25) }
            val ytTrending = async { fetchYouTubeMusicTrending() }

            val out = mutableListOf<StreamHomeSection>()
            out.addAll(jioLaunch.await())

            val hindi = hindiHits.await()
            if (hindi.isNotEmpty()) {
                out.add(
                    StreamHomeSection(
                        id = "cat_hindi",
                        title = "Bollywood & Hindi Hits",
                        subtitle = "JioSaavn · ${hindi.size}+ songs",
                        source = AudioSourceType.JIOSAAVN,
                        tracks = hindi,
                        queryHint = "hindi bollywood top hits"
                    )
                )
            }

            val telugu = teluguHits.await()
            if (telugu.isNotEmpty()) {
                out.add(
                    StreamHomeSection(
                        id = "cat_telugu",
                        title = "Telugu & South Hits",
                        subtitle = "JioSaavn · ${telugu.size}+ songs",
                        source = AudioSourceType.JIOSAAVN,
                        tracks = telugu,
                        queryHint = "telugu latest hits"
                    )
                )
            }

            val global = globalPop.await()
            if (global.isNotEmpty()) {
                out.add(
                    StreamHomeSection(
                        id = "cat_global",
                        title = "Global & English Pop",
                        subtitle = "JioSaavn · ${global.size}+ songs",
                        source = AudioSourceType.JIOSAAVN,
                        tracks = global,
                        queryHint = "english pop top hits"
                    )
                )
            }

            val lofi = lofiChill.await()
            if (lofi.isNotEmpty()) {
                out.add(
                    StreamHomeSection(
                        id = "cat_lofi",
                        title = "Lo-Fi, Chill & Focus",
                        subtitle = "Coding & Late-Night Beats",
                        source = AudioSourceType.JIOSAAVN,
                        tracks = lofi,
                        queryHint = "lofi chill beats instrumental"
                    )
                )
            }

            val ytTracks = ytTrending.await()
            if (ytTracks.isNotEmpty()) {
                out.add(
                    StreamHomeSection(
                        id = "yt_trending",
                        title = "YouTube Music Trending",
                        subtitle = "Top streams via Piped",
                        source = AudioSourceType.YOUTUBE_MUSIC,
                        tracks = ytTracks,
                        queryHint = "trending music songs"
                    )
                )
            }
            out
        }

        if (sections.isNotEmpty()) {
            cachedHomeSections = sections
            homeCachedAtMs = now
        }
        sections
    }

    suspend fun loadMoreForSection(section: StreamHomeSection, page: Int): List<AudioTrack> = withContext(Dispatchers.IO) {
        val hint = section.queryHint.ifBlank { section.title }
        when (section.source) {
            AudioSourceType.JIOSAAVN -> searchJioSaavn(hint, page = page, limit = 25)
            AudioSourceType.YOUTUBE_MUSIC -> searchYouTubeMusic("$hint $page")
            AudioSourceType.LOCAL -> emptyList()
        }
    }

    suspend fun searchAll(
        query: String,
        filter: AudioSourceType? = null,
        page: Int = 1
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        coroutineScope {
            val jioDeferred = if (filter == null || filter == AudioSourceType.JIOSAAVN) {
                async { searchJioSaavn(clean, page = page, limit = 25) }
            } else null
            val ytDeferred = if (page == 1 && (filter == null || filter == AudioSourceType.YOUTUBE_MUSIC)) {
                async { searchYouTubeMusic(clean) }
            } else null

            val jioList = jioDeferred?.await().orEmpty()
            val ytList = ytDeferred?.await().orEmpty()

            if (filter == null && ytList.isNotEmpty()) {
                val merged = mutableListOf<AudioTrack>()
                val max = maxOf(jioList.size, ytList.size)
                for (i in 0 until max) {
                    if (i < jioList.size) merged.add(jioList[i])
                    if (i < ytList.size) merged.add(ytList[i])
                }
                merged
            } else {
                jioList + ytList
            }
        }
    }

    suspend fun resolvePlayableUrl(
        track: AudioTrack,
        quality: StreamQuality = StreamQuality.HIGH,
        forceSmartReplace: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        if (!track.isRemote) return@withContext track.uriString

        val key = "${track.id}:${quality.kbps}:$forceSmartReplace"
        val existing = inFlightResolutions[key]
        if (existing != null) return@withContext existing.await()

        val deferred = CompletableDeferred<String?>()
        val prev = inFlightResolutions.putIfAbsent(key, deferred)
        if (prev != null) return@withContext prev.await()

        try {
            val primary = if (!forceSmartReplace) {
                when (track.sourceType) {
                    AudioSourceType.JIOSAAVN -> resolveJioSaavnUrl(track, quality)
                    AudioSourceType.YOUTUBE_MUSIC -> resolveYouTubeMusicUrl(track, quality)
                    AudioSourceType.LOCAL -> track.uriString
                }
            } else null

            val resolved = primary ?: smartReplaceStream(track, quality)
            deferred.complete(resolved)
            resolved
        } catch (_: Throwable) {
            val fallback = runCatching { smartReplaceStream(track, quality) }.getOrNull()
            deferred.complete(fallback)
            fallback
        } finally {
            inFlightResolutions.remove(key)
        }
    }

    private suspend fun smartReplaceStream(track: AudioTrack, quality: StreamQuality): String? {
        val searchQuery = "${track.title} ${track.artist}".trim()
        return when (track.sourceType) {
            AudioSourceType.YOUTUBE_MUSIC -> {
                val alt = searchJioSaavn(searchQuery, page = 1, limit = 5).firstOrNull() ?: return null
                resolveJioSaavnUrl(alt, quality)
            }
            AudioSourceType.JIOSAAVN -> {
                val alt = searchYouTubeMusic(searchQuery).firstOrNull() ?: return null
                resolveYouTubeMusicUrl(alt, quality)
            }
            AudioSourceType.LOCAL -> track.uriString
        }
    }

    // -------------------------------------------------------------------------
    // JioSaavn Native Resolver
    // -------------------------------------------------------------------------

    private fun fetchJioSaavnLaunchSections(): List<StreamHomeSection> {
        val url = "https://www.jiosaavn.com/api.php?__call=webapi.getLaunchData&api_version=4&_format=json&_marker=0&ctx=web6dot0"
        val body = httpGet(url)
        val json = if (body != null) runCatching { JSONObject(body) }.getOrNull() else null
        val sections = mutableListOf<StreamHomeSection>()

        val launchTrending = json?.optJSONArray("new_trending")?.let { parseJioSaavnSongArray(it) }.orEmpty()
        val extraTrending = searchJioSaavn("trending top songs 2026", page = 1, limit = 25)
        val combinedTrending = (launchTrending + extraTrending).distinctBy { it.id }
        if (combinedTrending.isNotEmpty()) {
            sections.add(
                StreamHomeSection(
                    id = "jio_trending",
                    title = "Trending Now",
                    subtitle = "JioSaavn Live Charts · 320 kbps",
                    source = AudioSourceType.JIOSAAVN,
                    tracks = combinedTrending,
                    queryHint = "trending top songs"
                )
            )
        }

        val launchNew = json?.optJSONArray("new_albums")?.let { parseJioSaavnSongArray(it) }.orEmpty()
        val extraNew = searchJioSaavn("latest new release songs", page = 1, limit = 25)
        val combinedNew = (launchNew + extraNew).distinctBy { it.id }
        if (combinedNew.isNotEmpty()) {
            sections.add(
                StreamHomeSection(
                    id = "jio_new_releases",
                    title = "Fresh Releases",
                    subtitle = "New drops on JioSaavn",
                    source = AudioSourceType.JIOSAAVN,
                    tracks = combinedNew,
                    queryHint = "latest new release songs"
                )
            )
        }
        return sections
    }

    private fun searchJioSaavn(query: String, page: Int = 1, limit: Int = 25): List<AudioTrack> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://www.jiosaavn.com/api.php?p=$page&q=$q&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=$limit&__call=search.getResults"
        val body = httpGet(url) ?: return emptyList()
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val results = json.optJSONArray("results") ?: return emptyList()
        return parseJioSaavnSongArray(results)
    }

    private fun parseJioSaavnSongArray(arr: JSONArray): List<AudioTrack> {
        val out = mutableListOf<AudioTrack>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val type = item.optString("type", "song")
            if (type.isNotBlank() && type != "song") continue

            val id = item.optString("id")
            if (id.isBlank()) continue
            val title = decodeHtml(item.optString("title", item.optString("song", "Unknown")))
            val more = item.optJSONObject("more_info")
            val encUrl = more?.optString("encrypted_media_url").orEmpty()
                .ifBlank { item.optString("encrypted_media_url") }
            if (encUrl.isBlank()) continue

            val durationSec = more?.optString("duration")?.toLongOrNull()
                ?: item.optString("duration").toLongOrNull() ?: 0L
            val album = decodeHtml(more?.optString("album").orEmpty().ifBlank { item.optString("album", "JioSaavn") })
            val artist = extractJioArtist(item, more)
            val art = item.optString("image")
                .replace("150x150", "500x500")
                .replace("50x50", "500x500")
                .ifBlank { null }

            val seed = abs((title + artist).hashCode())
            out.add(
                AudioTrack(
                    id = "jio_$id",
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationSec * 1000L,
                    uriString = "",
                    albumArtUri = art,
                    sourceType = AudioSourceType.JIOSAAVN,
                    remoteId = id,
                    encryptedMediaUrl = encUrl,
                    estimatedBpm = 80 + (seed % 65),
                    estimatedEnergy = 0.35f + ((seed % 60) / 100f)
                )
            )
        }
        return out
    }

    private fun extractJioArtist(item: JSONObject, more: JSONObject?): String {
        val artistMap = more?.optJSONObject("artistMap")
        val primary = artistMap?.optJSONArray("primary_artists")
        if (primary != null && primary.length() > 0) {
            val names = (0 until primary.length())
                .mapNotNull { primary.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
                .distinct()
            if (names.isNotEmpty()) return decodeHtml(names.joinToString(", "))
        }
        val subtitle = item.optString("subtitle")
        if (subtitle.isNotBlank()) return decodeHtml(subtitle.substringBefore(" - "))
        return decodeHtml(more?.optString("music").orEmpty().ifBlank { "Unknown Artist" })
    }

    private fun resolveJioSaavnUrl(track: AudioTrack, quality: StreamQuality): String? {
        var enc = track.encryptedMediaUrl
        if (enc.isNullOrBlank() && !track.remoteId.isNullOrBlank()) {
            val detailsUrl = "https://www.jiosaavn.com/api.php?__call=song.getDetails&pids=${track.remoteId}&_format=json&_marker=0&api_version=4&ctx=web6dot0"
            val body = httpGet(detailsUrl)
            if (body != null) {
                val root = runCatching { JSONObject(body) }.getOrNull()
                val songs = root?.optJSONArray("songs")
                val obj = songs?.optJSONObject(0) ?: root?.optJSONObject(track.remoteId)
                enc = obj?.optJSONObject("more_info")?.optString("encrypted_media_url")
                    ?.ifBlank { obj.optString("encrypted_media_url") }
            }
        }
        if (enc.isNullOrBlank()) return null
        return decryptJioMediaUrl(enc, quality)
    }

    private fun decryptJioMediaUrl(encrypted: String, quality: StreamQuality): String? = runCatching {
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        val keySpec = SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec)
        val decodedBytes = Base64.decode(encrypted.trim(), Base64.DEFAULT)
        var decrypted = String(cipher.doFinal(decodedBytes), Charsets.UTF_8)
            .replace("http://", "https://")

        val targetSuffix = when (quality) {
            StreamQuality.HIGH -> "_320.mp4"
            StreamQuality.MEDIUM -> "_160.mp4"
            StreamQuality.LOW -> "_96.mp4"
        }
        decrypted = decrypted
            .replace("_96.mp4", targetSuffix)
            .replace("_160.mp4", targetSuffix)
            .replace("_320.mp4", targetSuffix)
        decrypted
    }.getOrNull()

    // -------------------------------------------------------------------------
    // YouTube Music Native Resolver (Multi-Mirror Piped API)
    // -------------------------------------------------------------------------

    private fun fetchYouTubeMusicTrending(): List<AudioTrack> {
        for (mirror in pipedMirrors) {
            val body = httpGet("$mirror/trending?region=IN", timeoutMs = 6500) ?: continue
            val arr = runCatching { JSONArray(body) }.getOrNull() ?: continue
            val tracks = parsePipedItems(arr).take(25)
            if (tracks.isNotEmpty()) return tracks
        }
        return emptyList()
    }

    private fun searchYouTubeMusic(query: String): List<AudioTrack> {
        val q = URLEncoder.encode(query, "UTF-8")
        for (mirror in pipedMirrors) {
            val body = httpGet("$mirror/search?q=$q&filter=music_songs", timeoutMs = 7000) ?: continue
            val json = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val items = json.optJSONArray("items") ?: continue
            val tracks = parsePipedItems(items)
            if (tracks.isNotEmpty()) return tracks
        }
        return emptyList()
    }

    private fun parsePipedItems(arr: JSONArray): List<AudioTrack> {
        val out = mutableListOf<AudioTrack>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val rawUrl = item.optString("url")
            val videoId = when {
                rawUrl.contains("v=") -> rawUrl.substringAfter("v=").substringBefore("&")
                rawUrl.startsWith("/watch/") -> rawUrl.removePrefix("/watch/")
                else -> ""
            }
            if (videoId.isBlank()) continue

            val title = item.optString("title")
            if (title.isBlank()) continue
            val artist = item.optString("uploaderName", "YouTube Music")
                .removeSuffix(" - Topic")
            val durationSec = item.optLong("duration", 0L).coerceAtLeast(0L)
            val thumb = item.optString("thumbnail").ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
            val seed = abs((title + artist).hashCode())

            out.add(
                AudioTrack(
                    id = "yt_$videoId",
                    title = title,
                    artist = artist,
                    album = "YouTube Music",
                    durationMs = durationSec * 1000L,
                    uriString = "",
                    albumArtUri = thumb,
                    sourceType = AudioSourceType.YOUTUBE_MUSIC,
                    remoteId = videoId,
                    estimatedBpm = 85 + (seed % 60),
                    estimatedEnergy = 0.40f + ((seed % 55) / 100f)
                )
            )
        }
        return out
    }

    private fun resolveYouTubeMusicUrl(track: AudioTrack, quality: StreamQuality): String? {
        val videoId = track.remoteId ?: return null
        val targetBitrate = quality.kbps * 1000

        for (mirror in pipedMirrors) {
            val body = httpGet("$mirror/streams/$videoId", timeoutMs = 8000) ?: continue
            val json = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val streams = json.optJSONArray("audioStreams") ?: continue

            var bestMp4Url: String? = null
            var bestMp4Diff = Int.MAX_VALUE
            var fallbackUrl: String? = null
            var fallbackBitrate = -1

            for (i in 0 until streams.length()) {
                val s = streams.optJSONObject(i) ?: continue
                val streamUrl = s.optString("url")
                if (!streamUrl.startsWith("http")) continue
                val mime = s.optString("mimeType").lowercase()
                val bitrate = s.optInt("bitrate", 128000)

                if (mime.contains("mp4") || mime.contains("m4a")) {
                    val diff = abs(bitrate - targetBitrate)
                    if (diff < bestMp4Diff) {
                        bestMp4Diff = diff
                        bestMp4Url = streamUrl
                    }
                }
                if (bitrate > fallbackBitrate) {
                    fallbackBitrate = bitrate
                    fallbackUrl = streamUrl
                }
            }
            val chosen = bestMp4Url ?: fallbackUrl
            if (chosen != null) return chosen
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    fun fetchSyncedLyrics(title: String, artist: String): String? {
        val t = URLEncoder.encode(title.trim(), "UTF-8")
        val a = URLEncoder.encode(artist.substringBefore(",").trim(), "UTF-8")
        val body = httpGet("https://lrclib.net/api/get?track_name=$t&artist_name=$a", timeoutMs = 5500) ?: return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val synced = json.optString("syncedLyrics")
        if (synced.isNotBlank()) return synced
        val plain = json.optString("plainLyrics")
        return plain.ifBlank { null }
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 8000): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun decodeHtml(input: String): String = input
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#039;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
