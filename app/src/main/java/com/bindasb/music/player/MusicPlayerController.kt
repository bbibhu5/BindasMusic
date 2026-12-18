package com.bindasb.music.player

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.bindasb.music.data.StreamResolverService
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MusicPlayerController(context: Context) {
    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    var queue by mutableStateOf<List<AudioTrack>>(emptyList())
        private set
    var currentIndex by mutableIntStateOf(-1)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isResolving by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var playbackSpeed by mutableFloatStateOf(1.0f)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set
    var repeatOne by mutableStateOf(false)
        private set
    var activeMixName by mutableStateOf<String?>(null)
        private set
    var streamQuality: StreamQuality = StreamQuality.HIGH

    val recentPlayTimestamps = mutableMapOf<String, Long>()
    val playCounts = mutableMapOf<String, Int>()
    var ratings by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    val currentTrack: AudioTrack?
        get() = queue.getOrNull(currentIndex)

    private var boundScope: CoroutineScope? = null
    private var resolveJob: Job? = null
    private var crossfadeJob: Job? = null
    private var lastCrossfadeSec: Int = 2
    private var smartReplaceAttemptedTrackId: String? = null
    private var statusCallback: ((String) -> Unit)? = null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    isResolving = false
                    val dur = exoPlayer.duration
                    if (dur > 0L) durationMs = dur
                } else if (playbackState == Player.STATE_ENDED) {
                    if (repeatOne) {
                        exoPlayer.seekTo(0)
                        exoPlayer.play()
                    } else {
                        skipNext()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val track = currentTrack ?: return
                if (track.isRemote && smartReplaceAttemptedTrackId != track.id) {
                    smartReplaceAttemptedTrackId = track.id
                    statusCallback?.invoke("Stream hiccup — running SmartReplace...")
                    playAt(currentIndex, lastCrossfadeSec, boundScope, forceSmartReplace = true)
                } else {
                    isResolving = false
                    statusCallback?.invoke("Unable to play ${track.title}")
                }
            }
        })
    }

    fun attachScope(scope: CoroutineScope, onStatus: (String) -> Unit) {
        boundScope = scope
        statusCallback = onStatus
        scope.launch {
            while (true) {
                if (exoPlayer.isPlaying) {
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val d = exoPlayer.duration
                    if (d > 0L) durationMs = d
                }
                delay(350L)
            }
        }
    }

    fun playQueue(
        tracks: List<AudioTrack>,
        startIndex: Int = 0,
        mixLabel: String? = null,
        crossfadeSec: Int = 2,
        scope: CoroutineScope? = boundScope
    ) {
        if (tracks.isEmpty()) return
        queue = tracks
        activeMixName = mixLabel
        lastCrossfadeSec = crossfadeSec
        playAt(startIndex.coerceIn(0, tracks.lastIndex), crossfadeSec, scope ?: boundScope, forceSmartReplace = false)
    }

    fun addPlayNext(track: AudioTrack) {
        if (queue.isEmpty() || currentIndex < 0) {
            playQueue(listOf(track), 0, track.sourceType.label, lastCrossfadeSec, boundScope)
            return
        }
        val mutable = queue.toMutableList()
        val insertAt = (currentIndex + 1).coerceIn(0, mutable.size)
        mutable.add(insertAt, track)
        queue = mutable
    }

    fun removeFromQueue(index: Int) {
        if (index !in queue.indices || index == currentIndex) return
        val mutable = queue.toMutableList()
        mutable.removeAt(index)
        if (index < currentIndex) currentIndex -= 1
        queue = mutable
    }

    fun jumpToQueueIndex(index: Int) {
        if (index in queue.indices) {
            playAt(index, lastCrossfadeSec, boundScope, forceSmartReplace = false)
        }
    }

    fun playAt(
        index: Int,
        crossfadeSec: Int = lastCrossfadeSec,
        scope: CoroutineScope? = boundScope,
        forceSmartReplace: Boolean = false
    ) {
        val target = queue.getOrNull(index) ?: return
        currentIndex = index
        lastCrossfadeSec = crossfadeSec
        if (!forceSmartReplace) smartReplaceAttemptedTrackId = null

        recentPlayTimestamps[target.id] = System.currentTimeMillis()
        playCounts[target.id] = (playCounts[target.id] ?: 0) + 1
        positionMs = 0L
        durationMs = target.durationMs

        resolveJob?.cancel()
        crossfadeJob?.cancel()

        if (!target.isRemote) {
            isResolving = false
            startMediaUri(target.uri, crossfadeSec, scope)
            return
        }

        val activeScope = scope ?: boundScope ?: return
        isResolving = true
        exoPlayer.pause()

        resolveJob = activeScope.launch {
            val resolvedUrl = StreamResolverService.resolvePlayableUrl(
                track = target,
                quality = streamQuality,
                forceSmartReplace = forceSmartReplace
            )
            if (currentTrack?.id != target.id) return@launch
            if (resolvedUrl.isNullOrBlank()) {
                isResolving = false
                statusCallback?.invoke("Could not resolve stream for ${target.title}")
                return@launch
            }
            startMediaUri(Uri.parse(resolvedUrl), crossfadeSec, activeScope)
        }
    }

    private fun startMediaUri(uri: Uri, crossfadeSec: Int, scope: CoroutineScope?) {
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        if (crossfadeSec > 0 && scope != null) {
            exoPlayer.volume = 0.08f
            exoPlayer.play()
            crossfadeJob = scope.launch {
                val steps = 12
                val stepDelay = (crossfadeSec * 1000L / steps).coerceIn(40L, 400L)
                for (i in 1..steps) {
                    exoPlayer.volume = (i.toFloat() / steps).coerceIn(0.08f, 1f)
                    delay(stepDelay)
                }
            }
        } else {
            exoPlayer.volume = 1f
            exoPlayer.play()
        }
    }

    fun togglePlayPause() {
        if (isResolving) {
            resolveJob?.cancel()
            isResolving = false
            exoPlayer.pause()
            return
        }
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun skipNext() {
        if (queue.isEmpty()) return
        val next = if (shuffleEnabled && queue.size > 1) {
            queue.indices.filter { it != currentIndex }.random()
        } else {
            (currentIndex + 1) % queue.size
        }
        playAt(next)
    }

    fun skipPrev() {
        if (queue.isEmpty()) return
        if (exoPlayer.currentPosition > 3500L) {
            exoPlayer.seekTo(0)
        } else {
            val prev = if (currentIndex <= 0) queue.lastIndex else currentIndex - 1
            playAt(prev)
        }
    }

    fun seekToFraction(fraction: Float) {
        val dur = exoPlayer.duration
        if (dur > 0L) {
            val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
            exoPlayer.seekTo(target)
            positionMs = target
        }
    }

    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
        val idx = (speeds.indexOf(playbackSpeed) + 1) % speeds.size
        playbackSpeed = speeds[idx]
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    fun toggleShuffle() { shuffleEnabled = !shuffleEnabled }
    fun toggleRepeat() { repeatOne = !repeatOne }

    fun setRating(trackId: String, stars: Int) {
        ratings = ratings + (trackId to stars.coerceIn(0, 5))
    }

    fun release() {
        resolveJob?.cancel()
        crossfadeJob?.cancel()
        exoPlayer.release()
    }
}
