package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ComparisonLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "game_settings")

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultLayout: ComparisonLayout = ComparisonLayout.VERTICAL_STACK,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.85f
)

class SettingsPreferences(private val context: Context) {
    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DEFAULT_LAYOUT = stringPreferencesKey("default_layout")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val HINT_INVENTORY = intPreferencesKey("hint_inventory")
    }

    companion object {
        const val DEFAULT_HINT_INVENTORY = 3
        const val MAX_HINT_INVENTORY = 99
    }

    val settingsFlow: Flow<GameSettings> = context.dataStore.data.map { prefs ->
        val layoutStr = prefs[Keys.DEFAULT_LAYOUT] ?: ComparisonLayout.VERTICAL_STACK.name
        val layout = runCatching { ComparisonLayout.valueOf(layoutStr) }
            .getOrDefault(ComparisonLayout.VERTICAL_STACK)
        GameSettings(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            defaultLayout = layout,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.55f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.85f
        )
    }

    val hintInventoryFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.HINT_INVENTORY] ?: DEFAULT_HINT_INVENTORY).coerceIn(0, MAX_HINT_INVENTORY)
    }

    suspend fun getHintInventoryOnce(): Int {
        return hintInventoryFlow.first()
    }

    suspend fun consumeHint(): Boolean {
        var consumed = false
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.HINT_INVENTORY] ?: DEFAULT_HINT_INVENTORY).coerceIn(0, MAX_HINT_INVENTORY)
            if (current > 0) {
                prefs[Keys.HINT_INVENTORY] = current - 1
                consumed = true
            }
        }
        return consumed
    }

    suspend fun replenishHints(amount: Int): Int {
        if (amount <= 0) return getHintInventoryOnce()
        var updated = 0
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.HINT_INVENTORY] ?: DEFAULT_HINT_INVENTORY).coerceIn(0, MAX_HINT_INVENTORY)
            updated = (current + amount).coerceAtMost(MAX_HINT_INVENTORY)
            prefs[Keys.HINT_INVENTORY] = updated
        }
        return updated
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDefaultLayout(layout: ComparisonLayout) {
        context.dataStore.edit { it[Keys.DEFAULT_LAYOUT] = layout.name }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.dataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSfxVolume(volume: Float) {
        context.dataStore.edit { it[Keys.SFX_VOLUME] = volume.coerceIn(0f, 1f) }
    }
}
