package com.bindasb.music.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class EqPreset(val label: String, val gainsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS("Bass", listOf(7f, 4f, 0f, 1f, 3f)),
    POP("Pop", listOf(-1f, 3f, 5f, 3f, -1f)),
    ROCK("Rock", listOf(5f, 2f, -1f, 3f, 5f)),
    VOCAL("Vocal", listOf(-2f, 1f, 5f, 4f, 1f)),
    CLUB("Club", listOf(6f, 4f, 1f, 3f, 5f)),
    NIGHT("Night", listOf(3f, 1f, -1f, -2f, 1f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f))
}

enum class RoomReverbMode(val label: String, val preset: Short) {
    NONE("Off", PresetReverb.PRESET_NONE),
    SMALL_ROOM("Small Room", PresetReverb.PRESET_SMALLROOM),
    MEDIUM_ROOM("Medium Room", PresetReverb.PRESET_MEDIUMROOM),
    LARGE_HALL("Large Hall", PresetReverb.PRESET_LARGEHALL),
    PLATE("Studio Plate", PresetReverb.PRESET_PLATE)
}

/**
 * Hardware-accelerated Android DSP Sound Studio attached to ExoPlayer's audio session:
 * - 5-Band Graphic Equalizer + 7 curated presets
 * - 3D Spatial Surround (Virtualizer)
 * - Bass Boost
 * - Sound Gain / Volume Booster (LoudnessEnhancer, up to +15 dB)
 * - 3D Room Reverb (PresetReverb)
 */
class AudioEffectsEngine {
    var effectsEnabled by mutableStateOf(true)
        private set
    var selectedPreset by mutableStateOf(EqPreset.FLAT)
        private set
    var bandLabels by mutableStateOf(listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz"))
        private set
    var bandLevelsDb by mutableStateOf(listOf(0f, 0f, 0f, 0f, 0f))
        private set
    var surround3dStrength by mutableIntStateOf(0) // 0..100
        private set
    var bassBoostStrength by mutableIntStateOf(0) // 0..100
        private set
    var soundGainDb by mutableFloatStateOf(0f) // 0f..15f dB
        private set
    var reverbMode by mutableStateOf(RoomReverbMode.NONE)
        private set

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null

    private var minEqMb: Short = -1200
    private var maxEqMb: Short = 1200

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffectsOnly()
        currentSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val range = eq.bandLevelRange
            if (range != null && range.size >= 2) {
                minEqMb = range[0]
                maxEqMb = range[1]
            }
            val bands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val labels = (0 until bands).map { b ->
                val hz = eq.getCenterFreq(b.toShort()) / 1000
                if (hz >= 1000) "${"%.1f".format(hz / 1000f).removeSuffix(".0")} kHz" else "$hz Hz"
            }
            bandLabels = labels
            if (bandLevelsDb.size != bands) {
                bandLevelsDb = List(bands) { idx -> bandLevelsDb.getOrElse(idx) { 0f } }
            }
            equalizer = eq
        }

        runCatching { virtualizer = Virtualizer(0, audioSessionId) }
        runCatching { bassBoost = BassBoost(0, audioSessionId) }
        runCatching { loudnessEnhancer = LoudnessEnhancer(audioSessionId) }
        runCatching { presetReverb = PresetReverb(0, audioSessionId) }

        applyAll()
    }

    fun setMasterEnabled(enabled: Boolean) {
        effectsEnabled = enabled
        applyAll()
    }

    fun applyPreset(preset: EqPreset) {
        selectedPreset = preset
        if (preset != EqPreset.CUSTOM) {
            val count = bandLabels.size.coerceAtLeast(5)
            bandLevelsDb = List(count) { idx ->
                preset.gainsDb.getOrElse(idx) { preset.gainsDb.lastOrNull() ?: 0f }
            }
        }
        applyAll()
    }

    fun setBandDb(index: Int, db: Float) {
        if (index !in bandLevelsDb.indices) return
        val clamped = db.coerceIn(-12f, 12f)
        bandLevelsDb = bandLevelsDb.toMutableList().also { it[index] = clamped }
        selectedPreset = EqPreset.CUSTOM
        applyEqualizer()
    }

    fun set3dSurround(percent: Int) {
        surround3dStrength = percent.coerceIn(0, 100)
        applyVirtualizer()
    }

    fun setBassBoost(percent: Int) {
        bassBoostStrength = percent.coerceIn(0, 100)
        applyBassBoost()
    }

    fun setSoundGain(db: Float) {
        soundGainDb = db.coerceIn(0f, 15f)
        applyLoudness()
    }

    fun setReverb(mode: RoomReverbMode) {
        reverbMode = mode
        applyReverb()
    }

    fun resetAll() {
        selectedPreset = EqPreset.FLAT
        bandLevelsDb = List(bandLevelsDb.size.coerceAtLeast(5)) { 0f }
        surround3dStrength = 0
        bassBoostStrength = 0
        soundGainDb = 0f
        reverbMode = RoomReverbMode.NONE
        applyAll()
    }

    private fun applyAll() {
        applyEqualizer()
        applyVirtualizer()
        applyBassBoost()
        applyLoudness()
        applyReverb()
    }

    private fun applyEqualizer() {
        runCatching {
            val eq = equalizer ?: return
            eq.enabled = effectsEnabled
            val bands = eq.numberOfBands.toInt()
            for (i in 0 until bands) {
                val db = bandLevelsDb.getOrElse(i) { 0f }
                val mb = (db * 100f).toInt().coerceIn(minEqMb.toInt(), maxEqMb.toInt()).toShort()
                eq.setBandLevel(i.toShort(), mb)
            }
        }
    }

    private fun applyVirtualizer() {
        runCatching {
            val v = virtualizer ?: return
            val active = effectsEnabled && surround3dStrength > 0
            v.enabled = active
            if (active && v.strengthSupported) {
                v.setStrength((surround3dStrength * 10).coerceIn(0, 1000).toShort())
            }
        }
    }

    private fun applyBassBoost() {
        runCatching {
            val b = bassBoost ?: return
            val active = effectsEnabled && bassBoostStrength > 0
            b.enabled = active
            if (active && b.strengthSupported) {
                b.setStrength((bassBoostStrength * 10).coerceIn(0, 1000).toShort())
            }
        }
    }

    private fun applyLoudness() {
        runCatching {
            val l = loudnessEnhancer ?: return
            val active = effectsEnabled && soundGainDb > 0.1f
            l.enabled = active
            if (active) {
                l.setTargetGain((soundGainDb * 100f).toInt().coerceIn(0, 1500))
            }
        }
    }

    private fun applyReverb() {
        runCatching {
            val r = presetReverb ?: return
            val active = effectsEnabled && reverbMode != RoomReverbMode.NONE
            r.preset = if (active) reverbMode.preset else PresetReverb.PRESET_NONE
            r.enabled = active
        }
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { virtualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        virtualizer = null
        bassBoost = null
        loudnessEnhancer = null
        presetReverb = null
    }

    fun release() {
        releaseEffectsOnly()
        currentSessionId = 0
    }
}
