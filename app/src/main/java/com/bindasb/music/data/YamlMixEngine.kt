package com.bindasb.music.data

import android.os.Environment
import com.bindasb.music.model.AudioTrack
import com.bindasb.music.model.EnergyCurve
import com.bindasb.music.model.YamlMixConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

object YamlMixEngine {
    val mixesDir: File
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "BindasMusic/mixes"
        )

    private val builtInYamls = listOf(
        "coding-flow.yaml" to """
name: Deep Coding Flow
activity: coding
energy_curve: wave
bpm_min: 85
bpm_max: 122
no_repeat_minutes: 120
crossfade_sec: 4
include_keywords: ambient, synth, lofi, instrumental, chill, focus
exclude_keywords: live, speech, podcast
        """.trimIndent(),
        "morning-walk.yaml" to """
name: Morning Walk Groove
activity: walking
energy_curve: ramp_up
bpm_min: 100
bpm_max: 135
no_repeat_minutes: 90
crossfade_sec: 3
include_keywords: groove, indie, pop, upbeat, funk, dance
exclude_keywords: sleep, drone
        """.trimIndent(),
        "late-night-sleep.yaml" to """
name: Late Night Wind-Down
activity: sleeping
energy_curve: wind_down
bpm_min: 55
bpm_max: 90
no_repeat_minutes: 180
crossfade_sec: 6
include_keywords: sleep, piano, soft, acoustic, calm, rain
exclude_keywords: metal, remix, workout
        """.trimIndent(),
        "high-energy.yaml" to """
name: Endless Energy Surge
activity: workout
energy_curve: steady
bpm_min: 118
bpm_max: 155
no_repeat_minutes: 120
crossfade_sec: 2
include_keywords: rock, edm, bass, workout, hip, beat
exclude_keywords: sleep, piano, ambient
        """.trimIndent()
    )

    suspend fun loadAllMixes(): List<YamlMixConfig> = withContext(Dispatchers.IO) {
        val result = mutableListOf<YamlMixConfig>()
        val diskFiles = runCatching {
            mixesDir.mkdirs()
            mixesDir.listFiles()?.filter { it.extension.equals("yaml", true) || it.extension.equals("yml", true) }.orEmpty()
        }.getOrDefault(emptyList())

        val existingNames = diskFiles.map { it.name.lowercase() }.toSet()
        builtInYamls.forEach { (fileName, yaml) ->
            if (fileName.lowercase() !in existingNames) {
                runCatching { File(mixesDir, fileName).writeText(yaml) }
                result.add(parseYaml(fileName, yaml))
            }
        }
        diskFiles.sortedBy { it.name.lowercase() }.forEach { file ->
            runCatching { result.add(parseYaml(file.name, file.readText())) }
        }
        result.distinctBy { it.fileName.lowercase() }
    }

    suspend fun saveMixYaml(fileName: String, yamlText: String): Result<YamlMixConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = if (fileName.endsWith(".yaml", true) || fileName.endsWith(".yml", true)) fileName else "$fileName.yaml"
            mixesDir.mkdirs()
            File(mixesDir, clean).writeText(yamlText.trim() + "\n")
            parseYaml(clean, yamlText)
        }
    }

    fun parseYaml(fileName: String, raw: String): YamlMixConfig {
        val map = mutableMapOf<String, String>()
        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && trimmed.contains(":")) {
                val k = trimmed.substringBefore(":").trim().lowercase()
                val v = trimmed.substringAfter(":").trim().removeSurrounding("\"").removeSurrounding("'")
                map[k] = v
            }
        }
        val curve = EnergyCurve.entries.firstOrNull { it.key == map["energy_curve"]?.lowercase() } ?: EnergyCurve.WAVE
        val inc = map["include_keywords"]?.split(",")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }.orEmpty()
        val exc = map["exclude_keywords"]?.split(",")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }.orEmpty()

        return YamlMixConfig(
            id = fileName.lowercase(),
            fileName = fileName,
            name = map["name"]?.ifBlank { fileName.substringBeforeLast(".") } ?: fileName.substringBeforeLast("."),
            activity = map["activity"]?.ifBlank { "focus" } ?: "focus",
            energyCurve = curve,
            bpmMin = map["bpm_min"]?.toIntOrNull() ?: 80,
            bpmMax = map["bpm_max"]?.toIntOrNull() ?: 130,
            noRepeatMinutes = map["no_repeat_minutes"]?.toIntOrNull() ?: 120,
            crossfadeSec = map["crossfade_sec"]?.toIntOrNull() ?: 3,
            includeKeywords = inc,
            excludeKeywords = exc,
            rawYaml = raw
        )
    }

    /**
     * Generative Mix / AI DJ Sequencer:
     * Scores library tracks against BPM range, keywords, no-repeat window, and orders them
     * along the YAML mix's energy curve.
     */
    fun buildEndlessQueue(
        mix: YamlMixConfig,
        library: List<AudioTrack>,
        recentPlayTimestamps: Map<String, Long>
    ): List<AudioTrack> {
        if (library.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val cooldownMs = mix.noRepeatMinutes * 60_000L

        val eligible = library.filter { t ->
            val hay = "${t.title} ${t.artist} ${t.album}".lowercase()
            val excluded = mix.excludeKeywords.any { kw -> hay.contains(kw) }
            val playedRecently = (recentPlayTimestamps[t.id]?.let { now - it < cooldownMs } == true)
            !excluded && !playedRecently
        }.ifEmpty { library }

        val scored = eligible.map { t ->
            val hay = "${t.title} ${t.artist} ${t.album}".lowercase()
            var score = 0f
            if (t.estimatedBpm in mix.bpmMin..mix.bpmMax) score += 2.0f
            else score -= abs(t.estimatedBpm - (mix.bpmMin + mix.bpmMax) / 2f) / 60f
            if (mix.includeKeywords.any { hay.contains(it) }) score += 3.0f
            score += t.rating * 0.4f
            t to score
        }.sortedByDescending { it.second }.map { it.first }

        val pool = scored.take(40)
        val n = pool.size.coerceAtLeast(1)
        val remaining = pool.toMutableList()
        val ordered = mutableListOf<AudioTrack>()

        for (i in 0 until pool.size) {
            val progress = i.toFloat() / n.toFloat()
            val targetEnergy = when (mix.energyCurve) {
                EnergyCurve.STEADY -> 0.65f
                EnergyCurve.RAMP_UP -> 0.25f + progress * 0.70f
                EnergyCurve.WIND_DOWN -> 0.85f - progress * 0.70f
                EnergyCurve.WAVE -> 0.52f + 0.35f * sin(progress * Math.PI * 2.0).toFloat()
            }
            val best = remaining.minByOrNull { abs(it.estimatedEnergy - targetEnergy) } ?: break
            ordered.add(best)
            remaining.remove(best)
        }
        return ordered
    }
}
