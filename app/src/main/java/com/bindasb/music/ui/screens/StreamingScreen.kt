package com.bindasb.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.bindasb.music.ui.theme.ExpressiveEmerald
import com.bindasb.music.ui.theme.ExpressivePink
import com.bindasb.music.ui.theme.FrostedCard
import kotlinx.coroutines.launch

private val quickDiscoveryChips = listOf(
    "Arijit Singh",
    "Telugu Hits",
    "Anirudh",
    "Lo-Fi Coding",
    "Top English",
    "Synthwave",
    "AR Rahman",
    "DSP Hits"
)

@Composable
fun StreamingScreen(
    homeSections: List<StreamHomeSection>,
    likedTracks: List<AudioTrack>,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    downloadedIds: Set<String>,
    currentTrackId: String?,
    isLoadingHome: Boolean,
    onRefreshHome: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int, String?) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onDownloadTrack: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableStateOf<AudioSourceType?>(null) }
    var searchResults by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var searchPage by remember { mutableIntStateOf(1) }
    var isSearching by remember { mutableStateOf(false) }
    var isLoadingMoreSearch by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }

    // Dedicated "View All" Category Detail state
    var expandedSection by remember { mutableStateOf<StreamHomeSection?>(null) }
    var expandedTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var expandedPage by remember { mutableIntStateOf(1) }
    var isLoadingMoreSection by remember { mutableStateOf(false) }

    fun openSection(section: StreamHomeSection) {
        expandedSection = section
        expandedTracks = section.tracks
        expandedPage = 1
    }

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
            searchPage = 1
            searchResults = StreamResolverService.searchAll(clean, filter, page = 1)
            isSearching = false
        }
    }

    LaunchedEffect(sourceFilter) {
        if (query.isNotBlank()) runSearch(query, sourceFilter)
    }

    BackHandler(enabled = expandedSection != null || hasSearched) {
        when {
            expandedSection != null -> expandedSection = null
            hasSearched -> {
                query = ""
                searchResults = emptyList()
                hasSearched = false
            }
        }
    }

    // Full-screen Category / List "View All" Screen
    val activeSection = expandedSection
    if (activeSection != null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 195.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = { expandedSection = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeSection.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${expandedTracks.size} songs · ${activeSection.source.label}", style = MaterialTheme.typography.labelMedium, color = Color(activeSection.source.accentArgb))
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (expandedTracks.isNotEmpty()) onPlayTracks(expandedTracks, 0, activeSection.title) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Play All")
                    }
                    OutlinedButton(
                        onClick = { if (expandedTracks.isNotEmpty()) onPlayTracks(expandedTracks.shuffled(), 0, "${activeSection.title} · Shuffle") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Shuffle")
                    }
                }
            }

            itemsIndexed(expandedTracks, key = { idx, t -> "exp_${idx}_${t.id}" }) { idx, track ->
                StreamTrackRow(
                    track = track,
                    isPlaying = track.id == currentTrackId,
                    isLiked = track.id in likedIds,
                    isDownloading = track.id in downloadingIds,
                    isDownloaded = track.id in downloadedIds,
                    onClick = { onPlayTracks(expandedTracks, idx, activeSection.title) },
                    onToggleLike = { onToggleLike(track) },
                    onDownload = { onDownloadTrack(track) },
                    onPlayNext = { onPlayNext(track) }
                )
            }

            if (activeSection.queryHint.isNotBlank()) {
                item {
                    OutlinedButton(
                        onClick = {
                            if (!isLoadingMoreSection) {
                                scope.launch {
                                    isLoadingMoreSection = true
                                    val nextPage = expandedPage + 1
                                    val more = StreamResolverService.loadMoreForSection(activeSection, nextPage)
                                    if (more.isNotEmpty()) {
                                        expandedTracks = (expandedTracks + more).distinctBy { it.id }
                                        expandedPage = nextPage
                                    }
                                    isLoadingMoreSection = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isLoadingMoreSection) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("  Loading more songs...")
                        } else {
                            Text("Load More Songs")
                        }
                    }
                }
            }
        }
        return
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

        // Source Filter Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = sourceFilter == null, onClick = { sourceFilter = null }, label = { Text("All Sources") })
                FilterChip(selected = sourceFilter == AudioSourceType.JIOSAAVN, onClick = { sourceFilter = AudioSourceType.JIOSAAVN }, label = { Text("JioSaavn") })
                FilterChip(selected = sourceFilter == AudioSourceType.YOUTUBE_MUSIC, onClick = { sourceFilter = AudioSourceType.YOUTUBE_MUSIC }, label = { Text("YT Music") })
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

        // Liked Songs shortcut card when user has liked tracks
        if (!hasSearched && likedTracks.isNotEmpty()) {
            item(key = "liked_banner") {
                FrostedCard(
                    modifier = Modifier.fillMaxWidth(),
                    tint = ExpressivePink,
                    onClick = {
                        openSection(
                            StreamHomeSection(
                                id = "liked_songs",
                                title = "Liked Songs",
                                subtitle = "${likedTracks.size} favorites",
                                source = AudioSourceType.LOCAL,
                                tracks = likedTracks,
                                queryHint = ""
                            )
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(ExpressivePink.copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = ExpressivePink)
                            }
                            Column {
                                Text("Liked Songs", style = MaterialTheme.typography.titleMedium)
                                Text("${likedTracks.size} saved favorites", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("View All", style = MaterialTheme.typography.labelLarge, color = ExpressivePink)
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ExpressivePink, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Search Results View
        if (hasSearched) {
            if (isSearching) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (searchResults.isEmpty()) {
                item {
                    FrostedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Text("Search Results · ${searchResults.size}", style = MaterialTheme.typography.titleMedium)
                }
                itemsIndexed(searchResults, key = { idx, t -> "sr_${idx}_${t.id}" }) { idx, track ->
                    StreamTrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        isLiked = track.id in likedIds,
                        isDownloading = track.id in downloadingIds,
                        isDownloaded = track.id in downloadedIds,
                        onClick = { onPlayTracks(searchResults, idx, "Search · $query") },
                        onToggleLike = { onToggleLike(track) },
                        onDownload = { onDownloadTrack(track) },
                        onPlayNext = { onPlayNext(track) }
                    )
                }
                item {
                    OutlinedButton(
                        onClick = {
                            if (!isLoadingMoreSearch) {
                                scope.launch {
                                    isLoadingMoreSearch = true
                                    val nextPage = searchPage + 1
                                    val more = StreamResolverService.searchAll(query, sourceFilter, page = nextPage)
                                    if (more.isNotEmpty()) {
                                        searchResults = (searchResults + more).distinctBy { it.id }
                                        searchPage = nextPage
                                    }
                                    isLoadingMoreSearch = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isLoadingMoreSearch) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("  Loading more...")
                        } else {
                            Text("Load More Results")
                        }
                    }
                }
            }
        } else {
            // Home Categories & Lists
            if (isLoadingHome && homeSections.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 44.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator()
                            Text("Loading music categories & charts...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (homeSections.isEmpty()) {
                item {
                    FrostedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Couldn't reach streaming charts", style = MaterialTheme.typography.titleMedium)
                            Text("Check your internet connection or search directly above.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = onRefreshHome) { Text("Retry") }
                        }
                    }
                }
            } else {
                val visibleSections = homeSections.filter { sourceFilter == null || it.source == sourceFilter }
                visibleSections.forEach { section ->
                    item(key = "header_${section.id}") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(section.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(section.subtitle, style = MaterialTheme.typography.labelMedium, color = Color(section.source.accentArgb))
                            }
                            TextButton(onClick = { openSection(section) }) {
                                Text("View All")
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    item(key = "carousel_${section.id}") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(section.tracks.take(15), key = { idx, t -> "${section.id}_card_${idx}_${t.id}" }) { idx, track ->
                                StreamCarouselCard(
                                    track = track,
                                    isPlaying = track.id == currentTrackId,
                                    isLiked = track.id in likedIds,
                                    onClick = { onPlayTracks(section.tracks, idx, section.title) }
                                )
                            }
                        }
                    }
                }

                // Quick Picks with View All
                val firstSection = visibleSections.firstOrNull()
                if (firstSection != null) {
                    item(key = "quick_picks_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Quick Picks", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = { openSection(firstSection) }) {
                                Text("View All")
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    itemsIndexed(firstSection.tracks.take(15), key = { idx, t -> "qp_${idx}_${t.id}" }) { idx, track ->
                        StreamTrackRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            isLiked = track.id in likedIds,
                            isDownloading = track.id in downloadingIds,
                            isDownloaded = track.id in downloadedIds,
                            onClick = { onPlayTracks(firstSection.tracks, idx, firstSection.title) },
                            onToggleLike = { onToggleLike(track) },
                            onDownload = { onDownloadTrack(track) },
                            onPlayNext = { onPlayNext(track) }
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
    isLiked: Boolean,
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
                if (isLiked) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = ExpressivePink, modifier = Modifier.size(14.dp))
                    }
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
    isLiked: Boolean,
    isDownloading: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onPlayNext: () -> Unit
) {
    val accent = Color(track.sourceType.accentArgb)
    FrostedCard(
        modifier = Modifier.fillMaxWidth(),
        tint = if (isPlaying) ExpressiveCyan else null,
        onClick = onClick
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
                    style = MaterialTheme.typography.titleSmall,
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
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(track.sourceType.label, style = MaterialTheme.typography.labelSmall, color = accent)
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
            IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) ExpressivePink else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (track.isRemote) {
                IconButton(onClick = onDownload, modifier = Modifier.size(34.dp)) {
                    if (isDownloading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                            contentDescription = "Download",
                            tint = if (isDownloaded) ExpressiveEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onPlayNext, modifier = Modifier.size(34.dp)) {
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
