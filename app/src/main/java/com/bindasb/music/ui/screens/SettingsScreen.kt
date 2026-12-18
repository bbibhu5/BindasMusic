package com.bindasb.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.bindasb.music.data.LocalRemoteServer
import com.bindasb.music.data.MusicSettings
import com.bindasb.music.data.ThemeMode
import com.bindasb.music.model.StreamQuality
import com.bindasb.music.model.WavefoldPlugin
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.ExpressiveEmerald
import com.bindasb.music.ui.theme.ExpressiveViolet
import com.bindasb.music.ui.theme.FrostedCard

@Composable
fun SettingsScreen(
    settings: MusicSettings,
    plugins: List<WavefoldPlugin>,
    onTogglePlugin: (String, Boolean) -> Unit,
    onUpdateSettings: ((MusicSettings) -> MusicSettings) -> Unit,
    onExportSync: () -> Unit
) {
    val localIp = remember { LocalRemoteServer.getLocalIpAddress() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 195.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Text("Streaming Quality, Theme, Plugins & Remote", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Stream Quality", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StreamQuality.entries.forEach { q ->
                            FilterChip(
                                selected = settings.streamQuality == q,
                                onClick = { onUpdateSettings { it.copy(streamQuality = q) } },
                                label = { Text(q.label) }
                            )
                        }
                    }
                    Text("Crossfade Duration · ${settings.crossfadeSec}s", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = settings.crossfadeSec.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(crossfadeSec = v.toInt()) } },
                        valueRange = 0f..8f
                    )
                }
            }
        }

        item {
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monet Dynamic Color", style = MaterialTheme.typography.titleMedium)
                            Text("Extract wallpaper palette on Android 12+", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.dynamicMonet, onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicMonet = v) } })
                    }
                    Text("Corner Roundness · ${settings.cornerRadiusDp}dp", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = settings.cornerRadiusDp.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(cornerRadiusDp = v.toInt()) } },
                        valueRange = 14f..32f
                    )
                }
            }
        }

        item {
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Local HTTP Remote API", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (settings.remoteServerEnabled) "Active at http://$localIp:8765/status"
                                else "Control playback over Wi-Fi from browser or terminal",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (settings.remoteServerEnabled) ExpressiveCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = settings.remoteServerEnabled, onCheckedChange = { v -> onUpdateSettings { it.copy(remoteServerEnabled = v) } })
                    }
                    Button(onClick = onExportSync, modifier = Modifier.fillMaxWidth()) {
                        Text("Export Offline CRDT Sync Snapshot")
                    }
                }
            }
        }

        item {
            Text("Resolver & Engine Plugins", style = MaterialTheme.typography.titleMedium)
        }

        items(plugins, key = { it.id }) { plugin ->
            FrostedCard(modifier = Modifier.fillMaxWidth(), tint = if (plugin.enabled) ExpressiveEmerald else null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(ExpressiveViolet.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Extension, contentDescription = null, tint = ExpressiveViolet)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(plugin.name, style = MaterialTheme.typography.titleMedium)
                        Text("${plugin.category} · ${plugin.description}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = plugin.enabled, onCheckedChange = { onTogglePlugin(plugin.id, it) })
                }
            }
        }

        item {
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Bindas Music v1.3.1", style = MaterialTheme.typography.titleLarge)
                    Text("Created by Bhupati Sahu (Bindas B)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Native multi-source ad-free streaming (JioSaavn + YouTube Music with SmartReplace fallback), local library, Playlist-as-Code YAML mixes, waveform scrubber, LRCLIB lyrics, and offline CRDT sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
