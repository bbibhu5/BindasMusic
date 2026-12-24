package com.bindasb.music.player

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.bindasb.music.data.StreamResolverService
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
class MusicPlayerController(context: Context) {
    private val appContext = context.applicationContext
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    val audioEffects = AudioEffectsEngine()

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
    var playbackPitch by mutableFloatStateOf(1.0f)
        private set
    var skipSilenceEnabled by mutableStateOf(false)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set
    var repeatOne by mutableStateOf(false)
        private set
    var activeMixName by mutableStateOf<String?>(null)
        private set
    var streamQuality: StreamQuality = StreamQuality.HIGH

    // Sleep Timer state
    var sleepTimerRemainingMs by mutableLongStateOf(0L)
        private set
    var sleepTimerEndOfTrack by mutableStateOf(false)
        private set

    val isSleepTimerActive: Boolean
        get() = sleepTimerRemainingMs > 0L || sleepTimerEndOfTrack

    val recentPlayTimestamps = mutableMapOf<String, Long>()
    val playCounts = mutableMapOf<String, Int>()
    var ratings by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    val currentTrack: AudioTrack?
        get() = queue.getOrNull(currentIndex)

    private var boundScope: CoroutineScope? = null
    private var progressLoopJob: Job? = null
    private var resolveJob: Job? = null
    private var crossfadeJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastCrossfadeSec: Int = 2
    private var smartReplaceAttemptedTrackId: String? = null
    private var statusCallback: ((String) -> Unit)? = null

    private fun activeWorkScope(preferred: CoroutineScope? = null): CoroutineScope {
        if (preferred != null && preferred.isActive) return preferred
        val bound = boundScope
        if (bound != null && bound.isActive) return bound
        return controllerScope
    }

    init {
        PlaybackBridge.controller = this
        audioEffects.attachToSession(exoPlayer.audioSessionId)
        startProgressLoop()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffects.attachToSession(audioSessionId)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (currentTrack != null) {
                    MusicPlaybackService.syncNotification(appContext)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    isResolving = false
                    audioEffects.attachToSession(exoPlayer.audioSessionId)
                    val dur = exoPlayer.duration
                    if (dur > 0L) durationMs = dur
                    if (currentTrack != null) {
                        MusicPlaybackService.syncNotification(appContext)
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    if (sleepTimerEndOfTrack) {
                        sleepTimerEndOfTrack = false
                        exoPlayer.pause()
                        statusCallback?.invoke("Sleep timer stopped playback")
                        MusicPlaybackService.syncNotification(appContext)
                        return
                    }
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
                    playAt(currentIndex, lastCrossfadeSec, activeWorkScope(), forceSmartReplace = true)
                } else {
                    isResolving = false
                    statusCallback?.invoke("Unable to play ${track.title}")
                }
            }
        })
    }

    private fun startProgressLoop() {
        if (progressLoopJob?.isActive == true) return
        progressLoopJob = controllerScope.launch {
            while (isActive) {
                if (exoPlayer.isPlaying) {
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val d = exoPlayer.duration
                    if (d > 0L) durationMs = d
                }
                delay(350L)
            }
        }
    }

    fun attachScope(scope: CoroutineScope, onStatus: (String) -> Unit) {
        boundScope = scope
        statusCallback = onStatus
        startProgressLoop()
    }

    fun ensureScope(scope: CoroutineScope) {
        if (boundScope == null || boundScope?.isActive == false) {
            boundScope = scope
        }
        startProgressLoop()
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
        playAt(startIndex.coerceIn(0, tracks.lastIndex), crossfadeSec, activeWorkScope(scope), forceSmartReplace = false)
    }

    fun addPlayNext(track: AudioTrack) {
        if (queue.isEmpty() || currentIndex < 0) {
            playQueue(listOf(track), 0, track.sourceType.label, lastCrossfadeSec, activeWorkScope())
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
            playAt(index, lastCrossfadeSec, activeWorkScope(), forceSmartReplace = false)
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

        val activeScope = activeWorkScope(scope)

        if (!target.isRemote) {
            isResolving = false
            startMediaUri(target.uri, crossfadeSec, activeScope)
            MusicPlaybackService.syncNotification(appContext)
            return
        }

        isResolving = true
        exoPlayer.pause()
        MusicPlaybackService.syncNotification(appContext)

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
                MusicPlaybackService.syncNotification(appContext)
                return@launch
            }
            startMediaUri(Uri.parse(resolvedUrl), crossfadeSec, activeScope)
            MusicPlaybackService.syncNotification(appContext)
        }
    }

    private fun startMediaUri(uri: Uri, crossfadeSec: Int, scope: CoroutineScope?) {
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed, playbackPitch)
        exoPlayer.skipSilenceEnabled = skipSilenceEnabled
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
            MusicPlaybackService.syncNotification(appContext)
            return
        }
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.volume = 1f
            exoPlayer.play()
        }
        if (currentTrack != null) {
            MusicPlaybackService.syncNotification(appContext)
        }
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
            positionMs = 0L
            MusicPlaybackService.syncNotification(appContext)
        } else {
            val prev = if (currentIndex <= 0) queue.lastIndex else currentIndex - 1
            playAt(prev)
        }
    }

    fun seekToMs(ms: Long) {
        val dur = exoPlayer.duration
        val clamped = if (dur > 0L) ms.coerceIn(0L, dur) else ms.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        positionMs = clamped
        if (currentTrack != null) MusicPlaybackService.syncNotification(appContext)
    }

    fun seekToFraction(fraction: Float) {
        val dur = exoPlayer.duration
        if (dur > 0L) {
            seekToMs((dur * fraction.coerceIn(0f, 1f)).toLong())
        }
    }

    fun setSpeed(speed: Float) {
        playbackSpeed = speed.coerceIn(0.5f, 2.0f)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed, playbackPitch)
        if (currentTrack != null) MusicPlaybackService.syncNotification(appContext)
    }

    fun setPitch(pitch: Float) {
        playbackPitch = pitch.coerceIn(0.75f, 1.25f)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed, playbackPitch)
    }

    fun setSkipSilence(enabled: Boolean) {
        skipSilenceEnabled = enabled
        exoPlayer.skipSilenceEnabled = enabled
    }

    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
        val idx = (speeds.indexOf(playbackSpeed) + 1) % speeds.size
        setSpeed(speeds[idx])
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerEndOfTrack = false
        if (minutes <= 0) {
            sleepTimerRemainingMs = 0L
            statusCallback?.invoke("Sleep timer turned off")
            return
        }
        val activeScope = activeWorkScope()
        sleepTimerRemainingMs = minutes * 60_000L
        statusCallback?.invoke("Sleep timer set for $minutes min")
        sleepTimerJob = activeScope.launch {
            while (sleepTimerRemainingMs > 0L) {
                delay(1000L)
                sleepTimerRemainingMs = (sleepTimerRemainingMs - 1000L).coerceAtLeast(0L)
                if (sleepTimerRemainingMs in 1L..3000L && exoPlayer.isPlaying) {
                    exoPlayer.volume = (sleepTimerRemainingMs / 3000f).coerceIn(0.05f, 1f)
                }
            }
            if (exoPlayer.isPlaying) {
                exoPlayer.pause()
            }
            exoPlayer.volume = 1f
            statusCallback?.invoke("Sleep timer finished — music paused")
            if (currentTrack != null) MusicPlaybackService.syncNotification(appContext)
        }
    }

    fun setSleepTimerAtEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepTimerRemainingMs = 0L
        sleepTimerEndOfTrack = true
        statusCallback?.invoke("Music will stop after current track")
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerRemainingMs = 0L
        sleepTimerEndOfTrack = false
        exoPlayer.volume = 1f
        statusCallback?.invoke("Sleep timer cancelled")
    }

    fun toggleShuffle() { shuffleEnabled = !shuffleEnabled }
    fun toggleRepeat() { repeatOne = !repeatOne }

    fun setRating(trackId: String, stars: Int) {
        ratings = ratings + (trackId to stars.coerceIn(0, 5))
    }

    fun release() {
        progressLoopJob?.cancel()
        resolveJob?.cancel()
        crossfadeJob?.cancel()
        sleepTimerJob?.cancel()
        controllerScope.cancel()
        audioEffects.release()
        if (PlaybackBridge.controller === this) {
            PlaybackBridge.controller = null
        }
        exoPlayer.release()
    }
}
