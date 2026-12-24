package com.bindasb.music.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.MediaBrowserServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.bindasb.music.MainActivity
import com.bindasb.music.R
import com.bindasb.music.data.LikedSongsStore
import com.bindasb.music.data.LocalMusicRepository
import com.bindasb.music.data.StreamResolverService
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamHomeSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object PlaybackBridge {
    @Volatile
    var controller: MusicPlayerController? = null

    private val lock = Any()

    fun getOrCreate(context: Context): MusicPlayerController {
        controller?.let { return it }
        synchronized(lock) {
            controller?.let { return it }
            val created = MusicPlayerController(context.applicationContext)
            controller = created
            return created
        }
    }
}

class MusicPlaybackService : MediaBrowserServiceCompat() {
    companion object {
        const val CHANNEL_ID = "bindas_music_playback"
        const val NOTIFICATION_ID = 1043
        const val ACTION_SYNC = "com.bindasb.music.ACTION_SYNC"
        const val ACTION_PREV = "com.bindasb.music.ACTION_PREV"
        const val ACTION_PLAY_PAUSE = "com.bindasb.music.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.bindasb.music.ACTION_NEXT"
        const val ACTION_STOP = "com.bindasb.music.ACTION_STOP"

        private const val ROOT_ID = "bindas_auto_root"
        private const val TAB_TRENDING = "tab_trending"
        private const val TAB_CATEGORIES = "tab_categories"
        private const val TAB_LIKED = "tab_liked"
        private const val TAB_LOCAL = "tab_local"
        private const val CAT_PREFIX = "cat:"

        private const val CONTENT_STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val CONTENT_STYLE_BROWSABLE_HINT = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
        private const val CONTENT_STYLE_PLAYABLE_HINT = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        private const val CONTENT_STYLE_LIST_ITEM_HINT_VALUE = 1

        fun syncNotification(context: Context) {
            runCatching {
                val intent = Intent(context, MusicPlaybackService::class.java).apply {
                    action = ACTION_SYNC
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    private lateinit var mediaSession: MediaSessionCompat
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var lastArtTrackId: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var artJob: Job? = null

    // Track lookup map for Android Auto tap-to-play & queue building
    private val autoLists = ConcurrentHashMap<String, List<AudioTrack>>()
    private val trackParentMap = ConcurrentHashMap<String, String>()
    private var cachedSections: List<StreamHomeSection> = emptyList()

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val controller = PlaybackBridge.getOrCreate(applicationContext)
        controller.ensureScope(serviceScope)

        mediaSession = MediaSessionCompat(this, "BindasMusicSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    val c = PlaybackBridge.getOrCreate(applicationContext)
                    c.ensureScope(serviceScope)
                    if (c.currentTrack == null) {
                        serviceScope.launch {
                            val sections = StreamResolverService.loadHomeSections(false)
                            val first = sections.firstOrNull()?.tracks
                                ?: LikedSongsStore.load(applicationContext).ifEmpty { LocalMusicRepository.scanDeviceLibrary(applicationContext) }
                            if (first.isNotEmpty()) {
                                c.playQueue(first, 0, "Bindas Music", 2, serviceScope)
                            }
                        }
                    } else if (!c.isPlaying) {
                        c.togglePlayPause()
                    }
                }

                override fun onPause() {
                    val c = PlaybackBridge.controller ?: return
                    if (c.isPlaying) c.togglePlayPause()
                }

                override fun onSkipToNext() {
                    PlaybackBridge.controller?.skipNext()
                }

                override fun onSkipToPrevious() {
                    PlaybackBridge.controller?.skipPrev()
                }

                override fun onSeekTo(pos: Long) {
                    PlaybackBridge.controller?.seekToMs(pos)
                }

                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    if (mediaId.isNullOrBlank()) return
                    val c = PlaybackBridge.getOrCreate(applicationContext)
                    c.ensureScope(serviceScope)
                    val parentKey = trackParentMap[mediaId]
                    val list = parentKey?.let { autoLists[it] }
                    if (list != null && list.isNotEmpty()) {
                        val idx = list.indexOfFirst { it.id == mediaId }.coerceAtLeast(0)
                        c.playQueue(list, idx, "Android Auto", 2, serviceScope)
                        return
                    }
                    // Fallback: search cached lists
                    for ((_, tracks) in autoLists) {
                        val idx = tracks.indexOfFirst { it.id == mediaId }
                        if (idx >= 0) {
                            c.playQueue(tracks, idx, "Android Auto", 2, serviceScope)
                            return
                        }
                    }
                }

                override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                    val c = PlaybackBridge.getOrCreate(applicationContext)
                    c.ensureScope(serviceScope)
                    val clean = query?.trim().orEmpty()
                    serviceScope.launch {
                        val results = if (clean.isNotEmpty()) {
                            StreamResolverService.searchAll(clean)
                        } else {
                            val sections = StreamResolverService.loadHomeSections(false)
                            sections.firstOrNull()?.tracks
                                ?: LikedSongsStore.load(applicationContext)
                        }
                        if (results.isNotEmpty()) {
                            c.playQueue(results, 0, if (clean.isNotEmpty()) "Search · $clean" else "Bindas Music", 2, serviceScope)
                        }
                    }
                }

                override fun onStop() {
                    val c = PlaybackBridge.controller
                    if (c != null && c.isPlaying) c.togglePlayPause()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            })
            isActive = true
        }
        sessionToken = mediaSession.sessionToken
    }

    // -------------------------------------------------------------------------
    // Android Auto MediaBrowserServiceCompat Browse & Search Tree
    // -------------------------------------------------------------------------

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot {
        val extras = Bundle().apply {
            putBoolean(CONTENT_STYLE_SUPPORTED, true)
            putInt(CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_LIST_ITEM_HINT_VALUE)
            putInt(CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_LIST_ITEM_HINT_VALUE)
        }
        return BrowserRoot(ROOT_ID, extras)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        when (parentId) {
            ROOT_ID -> {
                val tabs = mutableListOf(
                    browsableItem(TAB_TRENDING, "Trending", "Top JioSaavn & YT Music hits"),
                    browsableItem(TAB_CATEGORIES, "Categories", "Hindi, Telugu, Global, Lo-Fi & more"),
                    browsableItem(TAB_LIKED, "Liked Songs", "Your saved favorites"),
                    browsableItem(TAB_LOCAL, "Local", "Songs & downloads on phone")
                )
                result.sendResult(tabs)
            }

            TAB_TRENDING -> {
                result.detach()
                serviceScope.launch {
                    val sections = StreamResolverService.loadHomeSections(false)
                    cachedSections = sections
                    val tracks = sections.firstOrNull()?.tracks.orEmpty()
                    registerTrackList(TAB_TRENDING, tracks)
                    result.sendResult(tracks.map { playableItem(it) }.toMutableList())
                }
            }

            TAB_CATEGORIES -> {
                result.detach()
                serviceScope.launch {
                    val sections = StreamResolverService.loadHomeSections(false)
                    cachedSections = sections
                    val items = sections.map { sec ->
                        registerTrackList("$CAT_PREFIX${sec.id}", sec.tracks)
                        browsableItem("$CAT_PREFIX${sec.id}", sec.title, "${sec.tracks.size} songs · ${sec.source.label}")
                    }.toMutableList()
                    result.sendResult(items)
                }
            }

            TAB_LIKED -> {
                result.detach()
                serviceScope.launch {
                    val liked = LikedSongsStore.load(applicationContext)
                    registerTrackList(TAB_LIKED, liked)
                    result.sendResult(liked.map { playableItem(it) }.toMutableList())
                }
            }

            TAB_LOCAL -> {
                result.detach()
                serviceScope.launch {
                    val local = LocalMusicRepository.scanDeviceLibrary(applicationContext)
                    registerTrackList(TAB_LOCAL, local)
                    result.sendResult(local.map { playableItem(it) }.toMutableList())
                }
            }

            else -> {
                if (parentId.startsWith(CAT_PREFIX)) {
                    val secId = parentId.removePrefix(CAT_PREFIX)
                    val existing = autoLists[parentId]
                    if (existing != null) {
                        result.sendResult(existing.map { playableItem(it) }.toMutableList())
                    } else {
                        result.detach()
                        serviceScope.launch {
                            val sections = cachedSections.ifEmpty { StreamResolverService.loadHomeSections(false) }
                            val tracks = sections.firstOrNull { it.id == secId }?.tracks.orEmpty()
                            registerTrackList(parentId, tracks)
                            result.sendResult(tracks.map { playableItem(it) }.toMutableList())
                        }
                    }
                } else {
                    result.sendResult(mutableListOf())
                }
            }
        }
    }

    override fun onSearch(
        query: String,
        extras: Bundle?,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        result.detach()
        serviceScope.launch {
            val tracks = StreamResolverService.searchAll(query)
            registerTrackList("search:$query", tracks)
            result.sendResult(tracks.map { playableItem(it) }.toMutableList())
        }
    }

    private fun registerTrackList(parentKey: String, tracks: List<AudioTrack>) {
        autoLists[parentKey] = tracks
        tracks.forEach { t -> trackParentMap[t.id] = parentKey }
    }

    private fun browsableItem(id: String, title: String, subtitle: String): MediaBrowserCompat.MediaItem {
        val desc = MediaDescriptionCompat.Builder()
            .setMediaId(id)
            .setTitle(title)
            .setSubtitle(subtitle)
            .build()
        return MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE)
    }

    private fun playableItem(track: AudioTrack): MediaBrowserCompat.MediaItem {
        val builder = MediaDescriptionCompat.Builder()
            .setMediaId(track.id)
            .setTitle(track.title)
            .setSubtitle("${track.artist} · ${track.sourceType.label}")
            .setDescription(track.album)
        if (!track.albumArtUri.isNullOrBlank()) {
            builder.setIconUri(Uri.parse(track.albumArtUri))
        }
        return MediaBrowserCompat.MediaItem(builder.build(), MediaBrowserCompat.MediaItem.FLAG_PLAYABLE)
    }

    // -------------------------------------------------------------------------
    // Foreground Service & Control Centre MediaStyle Notification
    // -------------------------------------------------------------------------

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = PlaybackBridge.getOrCreate(applicationContext)
        controller.ensureScope(serviceScope)
        when (intent?.action) {
            ACTION_PREV -> controller.skipPrev()
            ACTION_PLAY_PAUSE -> controller.togglePlayPause()
            ACTION_NEXT -> controller.skipNext()
            ACTION_STOP -> {
                if (controller.isPlaying) controller.togglePlayPause()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val track = controller.currentTrack
        if (track == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            return START_NOT_STICKY
        }

        updateSessionAndNotification(track, controller)
        return START_STICKY
    }

    private fun updateSessionAndNotification(track: AudioTrack, controller: MusicPlayerController) {
        if (lastArtTrackId != track.id) {
            lastArtTrackId = track.id
            cachedArtBitmap = null
            artJob?.cancel()
            val artUri = track.albumArtUri
            if (!artUri.isNullOrBlank()) {
                artJob = ioScope.launch {
                    val bmp = loadBitmap(artUri)
                    if (bmp != null && lastArtTrackId == track.id) {
                        cachedArtBitmap = bmp
                        serviceScope.launch {
                            val active = PlaybackBridge.controller ?: return@launch
                            val activeTrack = active.currentTrack ?: return@launch
                            if (activeTrack.id == track.id) {
                                pushMediaNotification(activeTrack, active)
                            }
                        }
                    }
                }
            }
        }
        pushMediaNotification(track, controller)
    }

    private fun pushMediaNotification(track: AudioTrack, controller: MusicPlayerController) {
        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, track.id)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.album.ifBlank { track.sourceType.label })
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, controller.durationMs.coerceAtLeast(track.durationMs))

        if (!track.albumArtUri.isNullOrBlank()) {
            metaBuilder.putString(MediaMetadataCompat.METADATA_KEY_ALBUM_ART_URI, track.albumArtUri)
        }
        cachedArtBitmap?.let {
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it)
        }
        mediaSession.setMetadata(metaBuilder.build())

        val stateCode = when {
            controller.isResolving -> PlaybackStateCompat.STATE_BUFFERING
            controller.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            else -> PlaybackStateCompat.STATE_PAUSED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
            PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(stateCode, controller.positionMs, if (controller.isPlaying) controller.playbackSpeed else 0f)
                .build()
        )

        val notification = buildNotification(track, controller)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(track: AudioTrack, controller: MusicPlayerController): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = serviceActionIntent(ACTION_PREV, 1)
        val playPausePending = serviceActionIntent(ACTION_PLAY_PAUSE, 2)
        val nextPending = serviceActionIntent(ACTION_NEXT, 3)

        val playPauseIcon = if (controller.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (controller.isPlaying) "Pause" else "Play"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(track.title)
            .setContentText(track.artist)
            .setSubText(track.sourceType.label)
            .setContentIntent(openAppIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(controller.isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(playPauseIcon, playPauseLabel, playPausePending)
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )

        cachedArtBitmap?.let { builder.setLargeIcon(it) }
        return builder.build()
    }

    private fun serviceActionIntent(actionName: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MusicPlaybackService::class.java).apply { action = actionName }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun loadBitmap(uriStr: String): Bitmap? = runCatching {
        if (uriStr.startsWith("http")) {
            val conn = (URL(uriStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } else null
            } finally {
                conn.disconnect()
            }
        } else {
            contentResolver.openInputStream(Uri.parse(uriStr))?.use { BitmapFactory.decodeStream(it) }
        }
    }.getOrNull()

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Bindas Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Control Centre, lock screen & Android Auto playback controls"
                setShowBadge(false)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        artJob?.cancel()
        ioScope.cancel()
        serviceScope.cancel()
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }
}
