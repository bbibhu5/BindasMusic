package com.bindasb.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bindasb.music.data.LocalRemoteServer
import com.bindasb.music.data.MusicSettings
import com.bindasb.music.data.ThemeMode
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.FrostedCard

@Composable
fun SettingsScreen(
    settings: MusicSettings,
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
            Text("Theme, Audio Engine & Remote Control", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                }
            }
        }

        item {
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Crossfade Duration · ${settings.crossfadeSec}s", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = settings.crossfadeSec.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(crossfadeSec = v.toInt()) } },
                        valueRange = 0f..8f
                    )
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
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Bindas Music v1.0.0", style = MaterialTheme.typography.titleLarge)
                    Text("Created by Bhupati Sahu (Bindas B)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Wavefold Engine: local-first music player with Playlist-as-Code YAML mixes, live radio & plugin architecture, waveform scrubber, LRC lyrics editor, and offline CRDT sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
