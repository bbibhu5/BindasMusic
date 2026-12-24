package com.bindasb.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bindasb.music.data.PluginRegistry
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.player.MusicPlayerController
import com.bindasb.music.ui.theme.ExpressiveAmber
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.ExpressiveEmerald
import com.bindasb.music.ui.theme.ExpressivePink
import com.bindasb.music.ui.theme.FrostedCard
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class SyncedLyricLine(
    val timeMs: Long,
    val text: String
)

private val LRC_TIME_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")

private fun parseSyncedLyrics(raw: String): List<SyncedLyricLine> {
    if (raw.isBlank()) return emptyList()
    val parsed = mutableListOf<SyncedLyricLine>()
    raw.lineSequence().forEach { line ->
        val matches = LRC_TIME_REGEX.findAll(line).toList()
        val cleanText = line.replace(LRC_TIME_REGEX, "").trim()
        if (matches.isNotEmpty() && cleanText.isNotEmpty()) {
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val ms = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                parsed.add(SyncedLyricLine(min * 60_000L + sec * 1_000L + ms, cleanText))
            }
        }
    }
    if (parsed.isNotEmpty()) return parsed.sortedBy { it.timeMs }
    return raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { SyncedLyricLine(-1L, it) }
        .toList()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    controller: MusicPlayerController,
    isLiked: Boolean,
    isDownloading: Boolean,
    isDownloaded: Boolean,
    onToggleLike: (AudioTrack) -> Unit,
    onDownloadTrack: (AudioTrack) -> Unit,
    onCollapse: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val track = controller.currentTrack ?: return
    val scope = rememberCoroutineScope()
    var showLyricsInArt by remember { mutableStateOf(false) }
    var showEditLyricsDialog by remember { mutableStateOf(false) }
    var loadingLyrics by remember { mutableStateOf(false) }
    var lyricsText by remember { mutableStateOf("") }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSoundStudio by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }

    val parsedLyrics = remember(lyricsText) { parseSyncedLyrics(lyricsText) }
    val hasSyncedTimes = remember(parsedLyrics) { parsedLyrics.any { it.timeMs >= 0L } }
    val activeLyricIndex = remember(parsedLyrics, controller.positionMs, hasSyncedTimes) {
        if (!hasSyncedTimes) -1
        else parsedLyrics.indexOfLast { it.timeMs <= controller.positionMs + 250L }
    }
    val lyricsListState = rememberLazyListState()

    LaunchedEffect(track.id) {
        loadingLyrics = true
        lyricsText = PluginRegistry.loadLyricsForTrack(track)
        loadingLyrics = false
    }

    LaunchedEffect(activeLyricIndex, showLyricsInArt) {
        if (showLyricsInArt && activeLyricIndex >= 0 && activeLyricIndex < parsedLyrics.size) {
            lyricsListState.animateScrollToItem((activeLyricIndex - 1).coerceAtLeast(0))
        }
    }

    BackHandler(enabled = showLyricsInArt || showQueueSheet || showSoundStudio || showSleepTimer) {
        when {
            showSoundStudio -> showSoundStudio = false
            showSleepTimer -> showSleepTimer = false
            showQueueSheet -> showQueueSheet = false
            showLyricsInArt -> showLyricsInArt = false
        }
    }

    val progress = if (controller.durationMs > 0L) {
        (controller.positionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val bars = remember(track.id) {
        val seed = abs(track.id.hashCode())
        List(44) { idx ->
            val v = ((seed * (idx + 7) + idx * 31) % 100) / 100f
            0.22f + v * 0.78f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header with Sleep Timer & Sound Studio (EQ/3D/Gain) quick icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onCollapse) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", modifier = Modifier.size(30.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = controller.activeMixName ?: track.sourceType.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = ExpressiveCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = when {
                    controller.isResolving -> "Resolving stream..."
                    controller.sleepTimerEndOfTrack -> "Timer · End of track"
                    controller.sleepTimerRemainingMs > 0L -> "Timer · ${formatTimerShort(controller.sleepTimerRemainingMs)}"
                    else -> "${track.estimatedBpm} BPM · ${track.sourceType.label}"
                }
                Text(
                    sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (controller.isSleepTimerActive) ExpressiveAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showSleepTimer = true }) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = "Sleep Timer",
                        tint = if (controller.isSleepTimerActive) ExpressiveAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showSoundStudio = true }) {
                    Icon(
                        Icons.Rounded.Equalizer,
                        contentDescription = "Sound Studio & EQ",
                        tint = if (controller.audioEffects.effectsEnabled) ExpressiveCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Album Art <-> Inline Synced Lyrics Card
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = showLyricsInArt,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "art_lyrics_swap"
            ) { showingLyrics ->
                if (!showingLyrics) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            .clickable { showLyricsInArt = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(80.dp)
                        )
                        if (track.albumArtUri != null) {
                            AsyncImage(
                                model = track.albumArtUri,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f))
                    ) {
                        if (loadingLyrics) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        } else if (parsedLyrics.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "No synced lyrics found yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                TextButton(onClick = { showEditLyricsDialog = true }) {
                                    Text("Add / Edit .lrc")
                                }
                            }
                        } else {
                            LazyColumn(
                                state = lyricsListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(parsedLyrics) { idx, line ->
                                    val isCurrent = idx == activeLyricIndex
                                    Text(
                                        text = line.text,
                                        style = if (isCurrent) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isCurrent -> MaterialTheme.colorScheme.primary
                                            hasSyncedTimes -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                                        },
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = line.timeMs >= 0L) {
                                                controller.seekToMs(line.timeMs)
                                            }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showEditLyricsDialog = true },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Lyrics", modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }

        // Track Title, Artist, Like & Star Rating
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.artist} · ${track.album}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onToggleLike(track) }) {
                    Icon(
                        if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        tint = if (isLiked) ExpressivePink else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val stars = controller.ratings[track.id] ?: 0
                for (s in 1..5) {
                    IconButton(onClick = { controller.setRating(track.id, s) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Rate $s",
                            tint = if (s <= stars) ExpressiveAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { controller.cycleSpeed() }) {
                    Text("${"%.2f".format(controller.playbackSpeed).trimEnd('0').trimEnd('.')}x")
                }
            }
        }

        // Interactive Waveform Scrubber
        Column(modifier = Modifier.fillMaxWidth()) {
            val activeColor = MaterialTheme.colorScheme.primary
            val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pointerInput(track.id) {
                        detectTapGestures { offset ->
                            if (size.width > 0) controller.seekToFraction(offset.x / size.width.toFloat())
                        }
                    }
            ) {
                val gap = 4.dp.toPx()
                val barWidth = ((size.width - gap * (bars.size - 1)) / bars.size).coerceAtLeast(3f)
                bars.forEachIndexed { idx, amp ->
                    val barH = size.height * amp
                    val x = idx * (barWidth + gap)
                    val y = (size.height - barH) / 2f
                    val frac = idx.toFloat() / bars.size.toFloat()
                    drawRoundRect(
                        color = if (frac <= progress) activeColor else inactiveColor,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(controller.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (controller.durationMs > 0L) formatMs(controller.durationMs) else "STREAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Main Playback Controls
        FrostedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { controller.toggleShuffle() }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (controller.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { controller.skipPrev() }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    if (controller.isResolving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        IconButton(onClick = { controller.togglePlayPause() }) {
                            Icon(
                                if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = { controller.skipNext() }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { controller.toggleRepeat() }) {
                    Icon(
                        if (controller.repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (controller.repeatOne) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bottom Player Action Row: Up Next Sheet, Inline Lyrics, EQ/FX, Download, Like
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerUtilityButton(
                icon = Icons.Rounded.QueueMusic,
                label = "Up Next (${controller.queue.size})",
                tint = ExpressiveCyan,
                onClick = { showQueueSheet = true }
            )
            PlayerUtilityButton(
                icon = Icons.Rounded.Lyrics,
                label = if (showLyricsInArt) "Cover" else "Lyrics",
                tint = if (showLyricsInArt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { showLyricsInArt = !showLyricsInArt }
            )
            PlayerUtilityButton(
                icon = Icons.Rounded.Equalizer,
                label = "EQ · 3D",
                tint = if (controller.audioEffects.effectsEnabled) ExpressiveCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { showSoundStudio = true }
            )
            if (track.isRemote) {
                if (isDownloading) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text("Saving", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    PlayerUtilityButton(
                        icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        label = if (isDownloaded) "Saved" else "Download",
                        tint = if (isDownloaded) ExpressiveEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { onDownloadTrack(track) }
                    )
                }
            }
        }
    }

    if (showSoundStudio) {
        SoundStudioSheet(controller = controller, onDismiss = { showSoundStudio = false })
    }

    if (showSleepTimer) {
        SleepTimerSheet(controller = controller, onDismiss = { showSleepTimer = false })
    }

    // Bottom Sheet (Expandable to Full Screen) for Play Next / Up Next Queue
    if (showQueueSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Up Next", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${controller.queue.size} songs in queue · Tap to play",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showQueueSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Queue")
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(controller.queue, key = { idx, item -> "q_${idx}_${item.id}" }) { idx, item ->
                        val isNow = idx == controller.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                )
                                .clickable {
                                    controller.jumpToQueueIndex(idx)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (isNow) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (item.albumArtUri != null) {
                                    AsyncImage(
                                        model = item.albumArtUri,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (isNow) "Now Playing · ${item.artist}" else "${item.artist} · ${item.formattedDuration}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isNow) ExpressiveCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isNow) {
                                IconButton(
                                    onClick = { controller.removeFromQueue(idx) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditLyricsDialog) {
        AlertDialog(
            onDismissRequest = { showEditLyricsDialog = false },
            title = { Text("Edit Lyrics (.lrc)") },
            text = {
                OutlinedTextField(
                    value = lyricsText,
                    onValueChange = { lyricsText = it },
                    placeholder = { Text("[00:12.00] Paste or edit lyrics here...") },
                    minLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        PluginRegistry.saveLyricsForTrack(track, lyricsText)
                            .onSuccess { onShowMessage("Saved lyrics to ${it.name}") }
                            .onFailure { onShowMessage("Save failed: ${it.message}") }
                        showEditLyricsDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditLyricsDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PlayerUtilityButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
}
