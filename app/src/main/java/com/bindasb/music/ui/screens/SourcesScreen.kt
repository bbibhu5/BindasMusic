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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.bindasb.music.data.PluginRegistry
import com.bindasb.music.model.AudioSourceType
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.WavefoldPlugin
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.ExpressiveEmerald
import com.bindasb.music.ui.theme.ExpressiveViolet
import com.bindasb.music.ui.theme.FrostedCard

@Composable
fun SourcesScreen(
    plugins: List<WavefoldPlugin>,
    onTogglePlugin: (String, Boolean) -> Unit,
    onPlayStream: (AudioTrack) -> Unit
) {
    var customStreams by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var showAddStream by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 195.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Radio & Plugins", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Stream ad-free radio, public audio, or toggle modular Wavefold plugins",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Radio & Public Streams", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddStream = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Add URL")
                }
            }
        }

        items(PluginRegistry.curatedRadioStreams + customStreams, key = { it.id }) { station ->
            FrostedCard(
                modifier = Modifier.fillMaxWidth(),
                tint = ExpressiveCyan,
                onClick = { onPlayStream(station) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(ExpressiveCyan.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Radio, contentDescription = null, tint = ExpressiveCyan)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(station.title, style = MaterialTheme.typography.titleMedium)
                        Text(station.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Stream", tint = ExpressiveCyan)
                }
            }
        }

        item {
            Text("Installed Plugins", style = MaterialTheme.typography.titleMedium)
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
    }

    if (showAddStream) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStream = false },
            title = { Text("Add Radio / Public Stream") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Station Name") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Stream URL (MP3/AAC/M3U8)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.startsWith("http")) {
                        val track = AudioTrack(
                            id = "custom_${System.currentTimeMillis()}",
                            title = name.ifBlank { "Custom Stream" },
                            artist = "Public Audio Stream",
                            album = "Live Stream",
                            durationMs = 0L,
                            uriString = url.trim(),
                            sourceType = AudioSourceType.PUBLIC_STREAM
                        )
                        customStreams = customStreams + track
                        showAddStream = false
                        onPlayStream(track)
                    }
                }) { Text("Play & Add") }
            },
            dismissButton = { TextButton(onClick = { showAddStream = false }) { Text("Cancel") } }
        )
    }
}
