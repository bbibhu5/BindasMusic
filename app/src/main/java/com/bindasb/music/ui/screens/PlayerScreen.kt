package com.bindasb.music.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bindasb.music.data.PluginRegistry
import com.bindasb.music.player.MusicPlayerController
import com.bindasb.music.ui.theme.ExpressiveAmber
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.FrostedCard
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun PlayerScreen(
    controller: MusicPlayerController,
    onCollapse: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val track = controller.currentTrack ?: return
    val scope = rememberCoroutineScope()
    var showLyrics by remember { mutableStateOf(false) }
    var lyricsText by remember { mutableStateOf("") }

    LaunchedEffect(track.id) {
        lyricsText = PluginRegistry.loadLyricsForTrack(track)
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
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onCollapse) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", modifier = Modifier.size(30.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = controller.activeMixName ?: track.sourceType.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = ExpressiveCyan
                )
                Text("${track.estimatedBpm} BPM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showLyrics = true }) {
                Icon(Icons.Rounded.Lyrics, contentDescription = "Lyrics & Notes")
            }
        }

        // Artwork Card
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(84.dp))
            if (track.albumArtUri != null) {
                AsyncImage(
                    model = track.albumArtUri,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Track Title, Artist & 1-5 Star CRDT Rating
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${track.artist} · ${track.album}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val stars = controller.ratings[track.id] ?: 0
                for (s in 1..5) {
                    IconButton(onClick = { controller.setRating(track.id, s) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Rate $s",
                            tint = if (s <= stars) ExpressiveAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { controller.cycleSpeed() }) {
                    Text("${controller.playbackSpeed}x")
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
                    .height(54.dp)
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
                Text(if (controller.durationMs > 0L) formatMs(controller.durationMs) else "LIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Playback Controls
        FrostedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 10.dp),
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
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(onClick = { controller.togglePlayPause() }) {
                        Icon(
                            if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp)
                        )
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
    }

    if (showLyrics) {
        AlertDialog(
            onDismissRequest = { showLyrics = false },
            title = { Text("Lyrics & Track Notes (.lrc)") },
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
                        showLyrics = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showLyrics = false }) { Text("Close") } }
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
}
