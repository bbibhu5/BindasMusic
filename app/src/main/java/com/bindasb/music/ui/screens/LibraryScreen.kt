package com.bindasb.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.ExpressivePink
import com.bindasb.music.ui.theme.FrostedCard

@Composable
fun LibraryScreen(
    tracks: List<AudioTrack>,
    likedTracks: List<AudioTrack>,
    likedIds: Set<String>,
    currentTrackId: String?,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlayTrack: (List<AudioTrack>, Int) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onOpenMixes: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showLikedOnly by remember { mutableStateOf(false) }
    var showAllExpanded by remember { mutableStateOf(false) }

    val baseList = if (showLikedOnly) likedTracks else tracks
    val filtered = remember(baseList, query) {
        if (query.isBlank()) baseList
        else baseList.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
    }
    val displayed = if (showAllExpanded || query.isNotBlank()) filtered else filtered.take(25)

    BackHandler(enabled = query.isNotBlank() || showAllExpanded || showLikedOnly) {
        when {
            query.isNotBlank() -> query = ""
            showAllExpanded -> showAllExpanded = false
            showLikedOnly -> showLikedOnly = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 195.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Local & Liked", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "${tracks.size} local · ${likedTracks.size} liked songs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                }
            }
        }

        if (!hasAudioPermission && !showLikedOnly) {
            item {
                FrostedCard(
                    modifier = Modifier.fillMaxWidth(),
                    tint = ExpressivePink,
                    onClick = onRequestPermission
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ExpressivePink)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Audio Library Access", style = MaterialTheme.typography.titleMedium)
                            Text("Tap to scan songs & downloaded tracks on your phone.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showLikedOnly,
                    onClick = { showLikedOnly = false },
                    label = { Text("Device Songs (${tracks.size})") }
                )
                FilterChip(
                    selected = showLikedOnly,
                    onClick = { showLikedOnly = true },
                    label = { Text("Liked Songs (${likedTracks.size})") }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FrostedCard(
                    modifier = Modifier.weight(1f),
                    tint = ExpressiveCyan,
                    onClick = { if (filtered.isNotEmpty()) onPlayTrack(filtered.shuffled(), 0) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = ExpressiveCyan)
                        Text("Shuffle All", style = MaterialTheme.typography.titleSmall)
                    }
                }
                FrostedCard(
                    modifier = Modifier.weight(1f),
                    tint = ExpressivePink,
                    onClick = onOpenMixes
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ExpressivePink)
                        Text("YAML Mixes", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search songs, artists, albums...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty()) {
            item {
                Spacer(Modifier.height(24.dp))
                Text(
                    if (showLikedOnly) "No liked songs yet. Tap the heart icon on any song to save it here."
                    else "No local audio tracks found yet. Download songs from the Stream tab or add audio to /Music.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (showLikedOnly) "Liked Songs (${filtered.size})" else "All Local Songs (${filtered.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!showAllExpanded && filtered.size > 25) {
                        TextButton(onClick = { showAllExpanded = true }) {
                            Text("View All")
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            itemsIndexed(displayed, key = { idx, item -> "lib_${idx}_${item.id}" }) { idx, track ->
                val isCurrent = track.id == currentTrackId
                val isLiked = track.id in likedIds
                FrostedCard(
                    modifier = Modifier.fillMaxWidth(),
                    tint = if (isCurrent) MaterialTheme.colorScheme.primary else null,
                    onClick = { onPlayTrack(filtered, idx) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            if (track.albumArtUri != null) {
                                AsyncImage(
                                    model = track.albumArtUri,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${track.artist} · ${track.formattedDuration}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleLike(track) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) ExpressivePink else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { onPlayNext(track) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.PlaylistPlay,
                                contentDescription = "Play Next",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
