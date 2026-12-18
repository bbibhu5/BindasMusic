package com.bindasb.music.player

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.bindasb.music.model.AudioTrack
import kotlinx.coroutines.CoroutineScope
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

    val recentPlayTimestamps = mutableMapOf<String, Long>()
    val playCounts = mutableMapOf<String, Int>()
    var ratings by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    val currentTrack: AudioTrack?
        get() = queue.getOrNull(currentIndex)

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (repeatOne) {
                        exoPlayer.seekTo(0)
                        exoPlayer.play()
                    } else {
                        skipNext()
                    }
                }
            }
        })
    }

    fun startProgressLoop(scope: CoroutineScope) {
        scope.launch {
            while (true) {
                if (exoPlayer.isPlaying) {
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
                delay(350L)
            }
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int = 0, mixLabel: String? = null, crossfadeSec: Int = 0, scope: CoroutineScope? = null) {
        if (tracks.isEmpty()) return
        queue = tracks
        activeMixName = mixLabel
        playAt(startIndex.coerceIn(0, tracks.lastIndex), crossfadeSec, scope)
    }

    fun playAt(index: Int, crossfadeSec: Int = 0, scope: CoroutineScope? = null) {
        val target = queue.getOrNull(index) ?: return
        currentIndex = index
        recentPlayTimestamps[target.id] = System.currentTimeMillis()
        playCounts[target.id] = (playCounts[target.id] ?: 0) + 1
        exoPlayer.setMediaItem(MediaItem.fromUri(target.uri))
        exoPlayer.prepare()
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        if (crossfadeSec > 0 && scope != null) {
            exoPlayer.volume = 0.08f
            exoPlayer.play()
            scope.launch {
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
        positionMs = 0L
        durationMs = target.durationMs
    }

    fun togglePlayPause() {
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
        exoPlayer.release()
    }
}
