package com.bindasb.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bindasb.music.player.EqPreset
import com.bindasb.music.player.MusicPlayerController
import com.bindasb.music.player.RoomReverbMode
import com.bindasb.music.ui.theme.ExpressiveCyan
import com.bindasb.music.ui.theme.ExpressivePink
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundStudioSheet(
    controller: MusicPlayerController,
    onDismiss: () -> Unit
) {
    val fx = controller.audioEffects
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sound Studio", style = MaterialTheme.typography.headlineSmall)
                    Text("Equalizer · 3D Effects · Sound Gain", style = MaterialTheme.typography.labelMedium, color = ExpressiveCyan)
                }
                IconButton(onClick = {
                    fx.resetAll()
                    controller.setSpeed(1.0f)
                    controller.setPitch(1.0f)
                    controller.setSkipSilence(false)
                }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Sound")
                }
                Switch(checked = fx.effectsEnabled, onCheckedChange = { fx.setMasterEnabled(it) })
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 3D Surround, Bass Boost, Sound Gain
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("3D Spatial & Sound Gain", style = MaterialTheme.typography.titleMedium)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("3D Surround Effect", style = MaterialTheme.typography.bodyMedium)
                            Text("${fx.surround3dStrength}%", style = MaterialTheme.typography.labelLarge, color = ExpressiveCyan)
                        }
                        Slider(
                            value = fx.surround3dStrength.toFloat(),
                            onValueChange = { fx.set3dSurround(it.roundToInt()) },
                            valueRange = 0f..100f,
                            enabled = fx.effectsEnabled
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bass Boost", style = MaterialTheme.typography.bodyMedium)
                            Text("${fx.bassBoostStrength}%", style = MaterialTheme.typography.labelLarge, color = ExpressivePink)
                        }
                        Slider(
                            value = fx.bassBoostStrength.toFloat(),
                            onValueChange = { fx.setBassBoost(it.roundToInt()) },
                            valueRange = 0f..100f,
                            enabled = fx.effectsEnabled
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sound Gain (Volume Boost)", style = MaterialTheme.typography.bodyMedium)
                            Text("+${"%.1f".format(fx.soundGainDb)} dB", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = fx.soundGainDb,
                            onValueChange = { fx.setSoundGain(it) },
                            valueRange = 0f..15f,
                            enabled = fx.effectsEnabled
                        )
                    }
                }

                // 3D Room Reverb Presets
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("3D Acoustic Room Reverb", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(RoomReverbMode.entries) { mode ->
                                FilterChip(
                                    selected = fx.reverbMode == mode,
                                    onClick = { fx.setReverb(mode) },
                                    enabled = fx.effectsEnabled,
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }

                // Equalizer Presets + 5-Band Sliders
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Graphic Equalizer", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EqPreset.entries.filter { it != EqPreset.CUSTOM }) { preset ->
                                FilterChip(
                                    selected = fx.selectedPreset == preset,
                                    onClick = { fx.applyPreset(preset) },
                                    enabled = fx.effectsEnabled,
                                    label = { Text(preset.label) }
                                )
                            }
                        }

                        fx.bandLabels.forEachIndexed { idx, freqLabel ->
                            val dbVal = fx.bandLevelsDb.getOrElse(idx) { 0f }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    freqLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.fillMaxWidth(0.2f)
                                )
                                Slider(
                                    value = dbVal,
                                    onValueChange = { fx.setBandDb(idx, it) },
                                    valueRange = -12f..12f,
                                    enabled = fx.effectsEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                                val sign = if (dbVal >= 0f) "+" else ""
                                Text(
                                    "$sign${dbVal.roundToInt()} dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Speed, Pitch & Skip Silence
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Playback Tuning", style = MaterialTheme.typography.titleMedium)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Playback Speed", style = MaterialTheme.typography.bodyMedium)
                            Text("${"%.2f".format(controller.playbackSpeed)}x", style = MaterialTheme.typography.labelLarge, color = ExpressiveCyan)
                        }
                        Slider(
                            value = controller.playbackSpeed,
                            onValueChange = { controller.setSpeed((it * 20f).roundToInt() / 20f) },
                            valueRange = 0.5f..2.0f
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pitch Shift", style = MaterialTheme.typography.bodyMedium)
                            Text("${"%.2f".format(controller.playbackPitch)}x", style = MaterialTheme.typography.labelLarge, color = ExpressivePink)
                        }
                        Slider(
                            value = controller.playbackPitch,
                            onValueChange = { controller.setPitch((it * 20f).roundToInt() / 20f) },
                            valueRange = 0.75f..1.25f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Skip Silence", style = MaterialTheme.typography.bodyMedium)
                                Text("Automatically trim silent gaps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = controller.skipSilenceEnabled,
                                onCheckedChange = { controller.setSkipSilence(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    controller: MusicPlayerController,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customMinutes by remember { mutableIntStateOf(20) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Sleep Timer", style = MaterialTheme.typography.headlineSmall)
                    val status = when {
                        controller.sleepTimerEndOfTrack -> "Stops after current track"
                        controller.sleepTimerRemainingMs > 0L -> "Stopping in ${formatTimerShort(controller.sleepTimerRemainingMs)}"
                        else -> "Stop music automatically with smooth fade-out"
                    }
                    Text(status, style = MaterialTheme.typography.labelMedium, color = ExpressiveCyan)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(10, 15, 30, 45, 60, 90).forEach { mins ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            controller.setSleepTimerMinutes(mins)
                            onDismiss()
                        },
                        label = { Text("$mins min", fontWeight = FontWeight.Medium) }
                    )
                }
                FilterChip(
                    selected = controller.sleepTimerEndOfTrack,
                    onClick = {
                        controller.setSleepTimerAtEndOfTrack()
                        onDismiss()
                    },
                    label = { Text("End of Track") }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Custom Timer", style = MaterialTheme.typography.titleSmall)
                    Text("$customMinutes min", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = customMinutes.toFloat(),
                    onValueChange = { customMinutes = it.roundToInt().coerceIn(5, 120) },
                    valueRange = 5f..120f
                )
                Button(
                    onClick = {
                        controller.setSleepTimerMinutes(customMinutes)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start $customMinutes min Timer")
                }
            }

            if (controller.isSleepTimerActive) {
                OutlinedButton(
                    onClick = {
                        controller.cancelSleepTimer()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn Off Timer")
                }
            }
        }
    }
}

fun formatTimerShort(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
