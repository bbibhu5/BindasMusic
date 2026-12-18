package com.bindasb.music.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.bindasb.music.data.YamlMixEngine
import com.bindasb.music.model.YamlMixConfig
import com.bindasb.music.ui.theme.ExpressiveAmber
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.ExpressiveEmerald
import com.bindasb.music.ui.theme.ExpressivePink
import com.bindasb.music.ui.theme.ExpressiveViolet
import com.bindasb.music.ui.theme.FrostedCard
import kotlinx.coroutines.launch

@Composable
fun MixesScreen(
    mixes: List<YamlMixConfig>,
    onStartMix: (YamlMixConfig) -> Unit,
    onMixSaved: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var editingMix by remember { mutableStateOf<Pair<String, String>?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 195.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Wavefold Mixes", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "Playlist-as-code YAML mixes · Morphs endless sessions by energy & BPM",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(mixes, key = { it.id }) { mix ->
                val accent = when (mix.activity.lowercase()) {
                    "coding" -> ExpressiveCyan
                    "walking" -> ExpressiveEmerald
                    "sleeping" -> ExpressiveViolet
                    "workout" -> ExpressivePink
                    else -> ExpressiveAmber
                }
                FrostedCard(
                    modifier = Modifier.fillMaxWidth(),
                    tint = accent,
                    onClick = { onStartMix(mix) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mix.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${mix.activity.uppercase()} · ${mix.energyCurve.label} · ${mix.bpmMin}-${mix.bpmMax} BPM",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Text(
                                "${mix.fileName} · No repeat ${mix.noRepeatMinutes}m · Crossfade ${mix.crossfadeSec}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { editingMix = mix.fileName to mix.rawYaml }) {
                            Icon(Icons.Rounded.Code, contentDescription = "Edit YAML")
                        }
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Start Mix", tint = accent)
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingMix = "custom-mix.yaml" to """
name: Custom Mood Mix
activity: focus
energy_curve: wave
bpm_min: 90
bpm_max: 125
no_repeat_minutes: 120
crossfade_sec: 4
include_keywords: chill, indie
exclude_keywords: live
                """.trimIndent()
            },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 185.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "New YAML Mix")
        }
    }

    editingMix?.let { (initialName, initialYaml) ->
        var fName by remember(initialName) { mutableStateOf(initialName) }
        var yamlText by remember(initialYaml) { mutableStateOf(initialYaml) }
        AlertDialog(
            onDismissRequest = { editingMix = null },
            title = { Text("YAML Mix Editor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fName,
                        onValueChange = { fName = it },
                        label = { Text("YAML Filename") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = yamlText,
                        onValueChange = { yamlText = it },
                        label = { Text("Mix Config (YAML)") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        minLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        YamlMixEngine.saveMixYaml(fName, yamlText)
                            .onSuccess {
                                onShowMessage("Saved ${it.fileName} to Documents/BindasMusic/mixes")
                                editingMix = null
                                onMixSaved()
                            }
                            .onFailure { onShowMessage("Save failed: ${it.message}") }
                    }
                }) { Text("Save YAML") }
            },
            dismissButton = { TextButton(onClick = { editingMix = null }) { Text("Cancel") } }
        )
    }
}
