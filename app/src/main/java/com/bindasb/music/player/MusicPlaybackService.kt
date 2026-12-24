package com.bindasb.music.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.bindasb.music.MainActivity
import com.bindasb.music.R
import com.bindasb.music.model.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

object PlaybackBridge {
    @Volatile
    var controller: MusicPlayerController? = null
}

class MusicPlaybackService : Service() {
    companion object {
        const val CHANNEL_ID = "bindas_music_playback"
        const val NOTIFICATION_ID = 1043
        const val ACTION_SYNC = "com.bindasb.music.ACTION_SYNC"
        const val ACTION_PREV = "com.bindasb.music.ACTION_PREV"
        const val ACTION_PLAY_PAUSE = "com.bindasb.music.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.bindasb.music.ACTION_NEXT"
        const val ACTION_STOP = "com.bindasb.music.ACTION_STOP"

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
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastArtTrackId: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var artJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        mediaSession = MediaSessionCompat(this, "BindasMusicSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    val c = PlaybackBridge.controller ?: return
                    if (!c.isPlaying) c.togglePlayPause()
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

                override fun onStop() {
                    val c = PlaybackBridge.controller
                    if (c != null && c.isPlaying) c.togglePlayPause()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = PlaybackBridge.controller
        when (intent?.action) {
            ACTION_PREV -> controller?.skipPrev()
            ACTION_PLAY_PAUSE -> controller?.togglePlayPause()
            ACTION_NEXT -> controller?.skipNext()
            ACTION_STOP -> {
                if (controller != null && controller.isPlaying) controller.togglePlayPause()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val track = controller?.currentTrack
        if (track == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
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
                artJob = serviceScope.launch {
                    val bmp = loadBitmap(artUri)
                    if (bmp != null && lastArtTrackId == track.id) {
                        cachedArtBitmap = bmp
                        launch(Dispatchers.Main) {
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
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.album.ifBlank { track.sourceType.label })
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, controller.durationMs.coerceAtLeast(track.durationMs))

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
                description = "Control Centre & lock screen playback controls"
                setShowBadge(false)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        artJob?.cancel()
        serviceScope.cancel()
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }
}
