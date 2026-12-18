package com.bindasb.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bindasb.music.data.StreamResolverService
import com.bindasb.music.model.AudioSourceType
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamHomeSection
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.FrostedCard
import kotlinx.coroutines.launch

private val quickDiscoveryChips = listOf(
    "Arijit Singh",
    "Telugu Hits",
    "Lo-Fi Coding",
    "Top English",
    "Synthwave",
    "Anirudh"
)

@Composable
fun StreamingScreen(
    homeSections: List<StreamHomeSection>,
    currentTrackId: String?,
    isLoadingHome: Boolean,
    onRefreshHome: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int, String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableStateOf<AudioSourceType?>(null) }
    var searchResults by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }

    fun runSearch(q: String = query, filter: AudioSourceType? = sourceFilter) {
        val clean = q.trim()
        if (clean.isEmpty()) {
            searchResults = emptyList()
            hasSearched = false
            return
        }
        scope.launch {
            isSearching = true
            hasSearched = true
            searchResults = StreamResolverService.searchAll(clean, filter)
            isSearching = false
        }
    }

    LaunchedEffect(sourceFilter) {
        if (query.isNotBlank()) runSearch(query, sourceFilter)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 195.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Bindas Music",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Ad-Free Native Streaming · Zero API Login",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefreshHome) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Charts")
                }
            }
        }

        // Unified Search Bar
        item {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (it.isBlank()) {
                        searchResults = emptyList()
                        hasSearched = false
                    }
                },
                placeholder = { Text("Search songs, artists, albums...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            searchResults = emptyList()
                            hasSearched = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Source Filter Pills (All / JioSaavn / YouTube Music)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = sourceFilter == null,
                    onClick = { sourceFilter = null },
                    label = { Text("All Sources") }
                )
                FilterChip(
                    selected = sourceFilter == AudioSourceType.JIOSAAVN,
                    onClick = { sourceFilter = AudioSourceType.JIOSAAVN },
                    label = { Text("JioSaavn") }
                )
                FilterChip(
                    selected = sourceFilter == AudioSourceType.YOUTUBE_MUSIC,
                    onClick = { sourceFilter = AudioSourceType.YOUTUBE_MUSIC },
                    label = { Text("YT Music") }
                )
            }
        }

        // Quick 1-tap discovery chips when idle
        if (!hasSearched) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickDiscoveryChips) { tag ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable {
                                    query = tag
                                    runSearch(tag, sourceFilter)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(tag, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Search Results View
        if (hasSearched) {
            if (isSearching) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (searchResults.isEmpty()) {
                item {
                    FrostedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No streams found", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Try another song or artist name, or switch between All Sources, JioSaavn, and YT Music.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        "Search Results · ${searchResults.size}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                itemsIndexed(searchResults, key = { _, t -> t.id }) { idx, track ->
                    StreamTrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTracks(searchResults, idx, "Search · $query") }
                    )
                }
            }
        } else {
            // Home Sections & Charts (BloomeeTunes-style)
            if (isLoadingHome && homeSections.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator()
                            Text("Loading trending streams...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (homeSections.isEmpty()) {
                item {
                    FrostedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Couldn't reach streaming charts", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Check your internet connection or search directly above.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onRefreshHome) { Text("Retry") }
                        }
                    }
                }
            } else {
                val visibleSections = homeSections.filter { sourceFilter == null || it.source == sourceFilter }
                visibleSections.forEach { section ->
                    item(key = "header_${section.id}") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(section.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                section.subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(section.source.accentArgb)
                            )
                        }
                    }

                    // Horizontal Artwork Carousel
                    item(key = "carousel_${section.id}") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(section.tracks.take(10), key = { _, t -> "${section.id}_card_${t.id}" }) { idx, track ->
                                StreamCarouselCard(
                                    track = track,
                                    isPlaying = track.id == currentTrackId,
                                    onClick = { onPlayTracks(section.tracks, idx, section.title) }
                                )
                            }
                        }
                    }
                }

                // Quick Pick Track List from first visible section
                val firstSection = visibleSections.firstOrNull()
                if (firstSection != null) {
                    item(key = "quick_picks_header") {
                        Text("Quick Picks", style = MaterialTheme.typography.titleMedium)
                    }
                    itemsIndexed(firstSection.tracks.take(12), key = { _, t -> "qp_${t.id}" }) { idx, track ->
                        StreamTrackRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTracks(firstSection.tracks, idx, firstSection.title) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamCarouselCard(
    track: AudioTrack,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(track.sourceType.accentArgb)
    FrostedCard(
        modifier = Modifier.width(148.dp),
        tint = if (isPlaying) accent else null,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accent, modifier = Modifier.size(36.dp))
                if (track.albumArtUri != null) {
                    AsyncImage(
                        model = track.albumArtUri,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                track.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StreamTrackRow(
    track: AudioTrack,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(track.sourceType.accentArgb)
    FrostedCard(
        modifier = Modifier.fillMaxWidth(),
        tint = if (isPlaying) ExpressiveCyan else null,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accent)
                if (track.albumArtUri != null) {
                    AsyncImage(
                        model = track.albumArtUri,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isPlaying) ExpressiveCyan else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            track.sourceType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                track.formattedDuration,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
