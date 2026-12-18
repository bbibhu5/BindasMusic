package com.bindasb.music.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bindasb.music.model.StreamQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.musicPrefs by preferencesDataStore(name = "bindas_music_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

data class MusicSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicMonet: Boolean = true,
    val glassIntensity: Float = 0.55f,
    val cornerRadiusDp: Int = 24,
    val crossfadeSec: Int = 2,
    val streamQuality: StreamQuality = StreamQuality.HIGH,
    val remoteServerEnabled: Boolean = false
)

object ThemePreferences {
    private val KEY_THEME = intPreferencesKey("theme_mode")
    private val KEY_MONET = booleanPreferencesKey("dynamic_monet")
    private val KEY_GLASS = floatPreferencesKey("glass_intensity")
    private val KEY_CORNER = intPreferencesKey("corner_radius")
    private val KEY_XFADE = intPreferencesKey("crossfade_sec")
    private val KEY_QUALITY = intPreferencesKey("stream_quality")
    private val KEY_REMOTE = booleanPreferencesKey("remote_server")

    fun observe(context: Context): Flow<MusicSettings> = context.musicPrefs.data.map { p ->
        val modeIdx = (p[KEY_THEME] ?: ThemeMode.DARK.ordinal).coerceIn(0, ThemeMode.entries.lastIndex)
        val qualityIdx = (p[KEY_QUALITY] ?: StreamQuality.HIGH.ordinal).coerceIn(0, StreamQuality.entries.lastIndex)
        MusicSettings(
            themeMode = ThemeMode.entries[modeIdx],
            dynamicMonet = p[KEY_MONET] ?: true,
            glassIntensity = p[KEY_GLASS] ?: 0.55f,
            cornerRadiusDp = p[KEY_CORNER] ?: 24,
            crossfadeSec = p[KEY_XFADE] ?: 2,
            streamQuality = StreamQuality.entries[qualityIdx],
            remoteServerEnabled = p[KEY_REMOTE] ?: false
        )
    }

    suspend fun update(context: Context, transform: (MusicSettings) -> MusicSettings) {
        context.musicPrefs.edit { p ->
            val current = MusicSettings(
                themeMode = ThemeMode.entries[(p[KEY_THEME] ?: ThemeMode.DARK.ordinal).coerceIn(0, ThemeMode.entries.lastIndex)],
                dynamicMonet = p[KEY_MONET] ?: true,
                glassIntensity = p[KEY_GLASS] ?: 0.55f,
                cornerRadiusDp = p[KEY_CORNER] ?: 24,
                crossfadeSec = p[KEY_XFADE] ?: 2,
                streamQuality = StreamQuality.entries[(p[KEY_QUALITY] ?: StreamQuality.HIGH.ordinal).coerceIn(0, StreamQuality.entries.lastIndex)],
                remoteServerEnabled = p[KEY_REMOTE] ?: false
            )
            val next = transform(current)
            p[KEY_THEME] = next.themeMode.ordinal
            p[KEY_MONET] = next.dynamicMonet
            p[KEY_GLASS] = next.glassIntensity
            p[KEY_CORNER] = next.cornerRadiusDp
            p[KEY_XFADE] = next.crossfadeSec
            p[KEY_QUALITY] = next.streamQuality.ordinal
            p[KEY_REMOTE] = next.remoteServerEnabled
        }
    }
}
