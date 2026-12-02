package com.tarteel.light.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Small settings only — DataStore, no extra dependency weight. */
class SettingsStore(private val context: Context) {

    companion object {
        private val FONT_SIZE = floatPreferencesKey("font_size_sp")
        private val DARK_MODE = intPreferencesKey("dark_mode") // 0 = system, 1 = light, 2 = dark
        private val LAST_SURAH = intPreferencesKey("last_surah")
        private val LAST_AYAH = intPreferencesKey("last_ayah")
        private val RECITER = stringPreferencesKey("reciter_id")
        private val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        private val DAILY_GOAL = intPreferencesKey("daily_goal_ayahs")
        private val HIDE_MODE = booleanPreferencesKey("memorize_hide")
    }

    data class Settings(
        val fontSizeSp: Float = 24f,
        val darkMode: Int = 0,
        val lastSurah: Int = 1,
        val lastAyah: Int = 1,
        val reciterId: String = "alafasy",
        val playbackSpeed: Float = 1f,
        val dailyGoalAyahs: Int = 10
    )

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            fontSizeSp = p[FONT_SIZE] ?: 24f,
            darkMode = p[DARK_MODE] ?: 0,
            lastSurah = p[LAST_SURAH] ?: 1,
            lastAyah = p[LAST_AYAH] ?: 1,
            reciterId = p[RECITER] ?: "alafasy",
            playbackSpeed = p[PLAYBACK_SPEED] ?: 1f,
            dailyGoalAyahs = p[DAILY_GOAL] ?: 10
        )
    }

    suspend fun setFontSize(sp: Float) = context.dataStore.edit { it[FONT_SIZE] = sp.coerceIn(16f, 36f) }
    suspend fun setDarkMode(mode: Int) = context.dataStore.edit { it[DARK_MODE] = mode }
    suspend fun saveLastPosition(surah: Int, ayah: Int) = context.dataStore.edit {
        it[LAST_SURAH] = surah; it[LAST_AYAH] = ayah
    }
    suspend fun setReciter(id: String) = context.dataStore.edit { it[RECITER] = id }
    suspend fun setPlaybackSpeed(speed: Float) = context.dataStore.edit { it[PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2f) }
    suspend fun setDailyGoal(n: Int) = context.dataStore.edit { it[DAILY_GOAL] = n.coerceIn(1, 100) }
}
