package com.bindasb.music

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.bindasb.music.data.LikedSongsStore
import com.bindasb.music.data.LocalMusicRepository
import com.bindasb.music.data.LocalRemoteServer
import com.bindasb.music.data.MusicSettings
import com.bindasb.music.data.PluginRegistry
import com.bindasb.music.data.StreamResolverService
import com.bindasb.music.data.ThemePreferences
import com.bindasb.music.data.TrackDownloader
import com.bindasb.music.data.YamlMixEngine
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.StreamHomeSection
import com.bindasb.music.model.YamlMixConfig
import com.bindasb.music.player.MusicPlayerController
import com.bindasb.music.ui.screens.LibraryScreen
import com.bindasb.music.ui.screens.MixesScreen
import com.bindasb.music.ui.screens.PlayerScreen
import com.bindasb.music.ui.screens.SettingsScreen
import com.bindasb.music.ui.screens.StreamingScreen
import com.bindasb.music.ui.theme.BindasMusicTheme
import com.bindasb.music.ui.theme.FrostedCard
import com.bindasb.music.ui.theme.WavefoldBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private enum class MusicTab(val label: String, val icon: ImageVector) {
    STREAM("Stream", Icons.Rounded.GraphicEq),
    LOCAL("Local", Icons.Rounded.LibraryMusic),
    MIXES("Mixes", Icons.Rounded.AutoAwesome),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val settings by ThemePreferences.observe(context).collectAsState(initial = MusicSettings())

            BindasMusicTheme(settings = settings) {
                BindasMusicRoot(
                    settings = settings,
                    onUpdateSettings = { transform ->
                        scope.launch { ThemePreferences.update(context, transform) }
                    }
                )
            }
        }
    }
}

@Composable
private fun BindasMusicRoot(
    settings: MusicSettings,
    onUpdateSettings: ((MusicSettings) -> MusicSettings) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val controller = remember { MusicPlayerController(context) }
    val remoteServer = remember {
        LocalRemoteServer { path ->
            scope.launch(Dispatchers.Main) {
                when (path) {
                    "/play" -> if (!controller.isPlaying) controller.togglePlayPause()
                    "/pause" -> if (controller.isPlaying) controller.togglePlayPause()
                    "/next" -> controller.skipNext()
                    "/prev" -> controller.skipPrev()
                }
            }
            val t = controller.currentTrack
            """{"playing":${controller.isPlaying},"title":"${t?.title ?: ""}","artist":"${t?.artist ?: ""}"}"""
        }
    }

    var selectedTab by remember { mutableStateOf(MusicTab.STREAM) }
    var playerExpanded by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var likedTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var downloadingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var downloadedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var homeSections by remember { mutableStateOf<List<StreamHomeSection>>(emptyList()) }
    var isLoadingHome by remember { mutableStateOf(true) }
    var mixes by remember { mutableStateOf<List<YamlMixConfig>>(emptyList()) }
    var plugins by remember { mutableStateOf(PluginRegistry.defaultPlugins) }

    val likedIds = remember(likedTracks) { likedTracks.map { it.id }.toSet() }

    fun showMsg(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun toggleLike(track: AudioTrack) {
        val exists = likedTracks.any { it.id == track.id }
        val updated = if (exists) {
            likedTracks.filterNot { it.id == track.id }
        } else {
            listOf(track) + likedTracks
        }
        likedTracks = updated
        scope.launch { LikedSongsStore.save(context, updated) }
        showMsg(if (exists) "Removed from Liked Songs" else "Added ${track.title} to Liked Songs")
    }

    fun checkAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    var hasPermission by remember { mutableStateOf(checkAudioPermission()) }

    fun downloadTrack(track: AudioTrack) {
        if (!track.isRemote) {
            showMsg("Track is already on your device")
            return
        }
        if (track.id in downloadingIds) return
        downloadingIds = downloadingIds + track.id
        showMsg("Downloading ${track.title}...")
        scope.launch {
            val result = TrackDownloader.downloadTrack(context, track, settings.streamQuality)
            downloadingIds = downloadingIds - track.id
            result
                .onSuccess { path ->
                    downloadedIds = downloadedIds + track.id
                    showMsg("Saved to $path")
                    if (hasPermission) {
                        tracks = LocalMusicRepository.scanDeviceLibrary(context)
                    }
                }
                .onFailure { err ->
                    showMsg("Download failed: ${err.message}")
                }
        }
    }

    fun playNextTrack(track: AudioTrack) {
        controller.addPlayNext(track)
        showMsg("Playing next: ${track.title}")
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || checkAudioPermission()
        if (hasPermission) {
            scope.launch { tracks = LocalMusicRepository.scanDeviceLibrary(context) }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun requestAudioPermission() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permLauncher.launch(perm)
    }

    LaunchedEffect(settings.streamQuality) {
        controller.streamQuality = settings.streamQuality
    }

    DisposableEffect(Unit) {
        controller.attachScope(scope, ::showMsg)
        onDispose {
            remoteServer.stop()
            controller.release()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = checkAudioPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(settings.remoteServerEnabled) {
        if (settings.remoteServerEnabled) remoteServer.start(scope) else remoteServer.stop()
    }

    LaunchedEffect(Unit) {
        likedTracks = LikedSongsStore.load(context)
        mixes = YamlMixEngine.loadAllMixes()
        isLoadingHome = true
        homeSections = StreamResolverService.loadHomeSections(forceRefresh = false)
        isLoadingHome = false
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            tracks = LocalMusicRepository.scanDeviceLibrary(context)
        }
    }

    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    BackHandler(enabled = true) {
        when {
            playerExpanded -> playerExpanded = false
            selectedTab != MusicTab.STREAM -> selectedTab = MusicTab.STREAM
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    val activity = context as? Activity
                    if (controller.isPlaying) {
                        activity?.moveTaskToBack(true)
                    } else {
                        activity?.finish()
                    }
                } else {
                    lastBackPressMs = now
                    showMsg("Press back again to exit")
                }
            }
        }
    }

    WavefoldBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = playerExpanded,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "player_switch"
            ) { expanded ->
                val activeTrack = controller.currentTrack
                if (expanded && activeTrack != null) {
                    PlayerScreen(
                        controller = controller,
                        isLiked = activeTrack.id in likedIds,
                        isDownloading = activeTrack.id in downloadingIds,
                        isDownloaded = activeTrack.id in downloadedIds,
                        onToggleLike = ::toggleLike,
                        onDownloadTrack = ::downloadTrack,
                        onCollapse = { playerExpanded = false },
                        onShowMessage = ::showMsg
                    )
                } else {
                    when (selectedTab) {
                        MusicTab.STREAM -> StreamingScreen(
                            homeSections = homeSections,
                            likedTracks = likedTracks,
                            likedIds = likedIds,
                            downloadingIds = downloadingIds,
                            downloadedIds = downloadedIds,
                            currentTrackId = controller.currentTrack?.id,
                            isLoadingHome = isLoadingHome,
                            onRefreshHome = {
                                scope.launch {
                                    isLoadingHome = true
                                    homeSections = StreamResolverService.loadHomeSections(forceRefresh = true)
                                    isLoadingHome = false
                                }
                            },
                            onPlayTracks = { list, idx, label ->
                                controller.playQueue(list, idx, label, settings.crossfadeSec, scope)
                            },
                            onToggleLike = ::toggleLike,
                            onDownloadTrack = ::downloadTrack,
                            onPlayNext = ::playNextTrack
                        )
                        MusicTab.LOCAL -> LibraryScreen(
                            tracks = tracks,
                            likedTracks = likedTracks,
                            likedIds = likedIds,
                            currentTrackId = controller.currentTrack?.id,
                            hasAudioPermission = hasPermission,
                            onRequestPermission = ::requestAudioPermission,
                            onRefresh = {
                                scope.launch {
                                    tracks = LocalMusicRepository.scanDeviceLibrary(context)
                                    showMsg("Scanned ${tracks.size} local tracks")
                                }
                            },
                            onPlayTrack = { list, idx ->
                                controller.playQueue(list, idx, null, settings.crossfadeSec, scope)
                            },
                            onToggleLike = ::toggleLike,
                            onPlayNext = ::playNextTrack,
                            onOpenMixes = { selectedTab = MusicTab.MIXES }
                        )
                        MusicTab.MIXES -> MixesScreen(
                            mixes = mixes,
                            onStartMix = { mix ->
                                val streamPool = homeSections.flatMap { it.tracks }
                                val pool = tracks.ifEmpty { streamPool }
                                if (pool.isEmpty()) {
                                    showMsg("Load streaming charts or add local songs first")
                                } else {
                                    val ordered = YamlMixEngine.buildEndlessQueue(mix, pool, controller.recentPlayTimestamps)
                                    controller.playQueue(ordered, 0, mix.name, mix.crossfadeSec, scope)
                                    showMsg("Started ${mix.name} (${ordered.size} tracks)")
                                    playerExpanded = true
                                }
                            },
                            onMixSaved = { scope.launch { mixes = YamlMixEngine.loadAllMixes() } },
                            onShowMessage = ::showMsg
                        )
                        MusicTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            controller = controller,
                            plugins = plugins,
                            onTogglePlugin = { id, enabled ->
                                plugins = plugins.map { if (it.id == id) it.copy(enabled = enabled) else it }
                            },
                            onUpdateSettings = onUpdateSettings,
                            onExportSync = {
                                scope.launch {
                                    PluginRegistry.exportCrdtSnapshot(controller.ratings, controller.playCounts)
                                        .onSuccess { showMsg("Exported CRDT snapshot to Documents/BindasMusic/${it.name}") }
                                        .onFailure { showMsg("Export failed: ${it.message}") }
                                }
                            }
                        )
                    }
                }
            }

            // Mini-Player + Bigger Blurred Floating Bottom Dock
            if (!playerExpanded) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.84f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    controller.currentTrack?.let { active ->
                        FrostedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { playerExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    if (active.albumArtUri != null) {
                                        AsyncImage(
                                            model = active.albumArtUri,
                                            contentDescription = active.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(active.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (controller.isResolving) "Resolving ${active.sourceType.label} stream..." else "${active.artist} · ${active.sourceType.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (controller.isResolving) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                } else {
                                    IconButton(onClick = { controller.togglePlayPause() }) {
                                        Icon(if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause")
                                    }
                                }
                                IconButton(onClick = { controller.skipNext() }) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                                }
                            }
                        }
                    }

                    // Bigger Blurred Dock (Stream -> Local -> Mixes -> Settings)
                    val dockShape = RoundedCornerShape(36.dp)
                    val dockTint = MaterialTheme.colorScheme.surfaceContainerHigh
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(dockShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(dockTint.copy(alpha = 0.88f), MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                                    )
                                )
                                .blur(28.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent)))
                        )
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MusicTab.entries.forEach { tab ->
                                val active = selectedTab == tab
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color.Transparent)
                                        .clickable { selectedTab = tab }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(25.dp)
                                    )
                                    if (active) {
                                        Text(tab.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 170.dp)
            )
        }
    }
}
