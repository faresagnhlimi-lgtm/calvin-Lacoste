package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemePack
import com.example.data.model.RepeatMode
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.spotymeDataStore: DataStore<Preferences> by preferencesDataStore(name = "spotyme_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PACK = stringPreferencesKey("theme_pack")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_SPEED = floatPreferencesKey("last_speed")
        val LAST_SHUFFLE = booleanPreferencesKey("last_shuffle")
        val LAST_REPEAT = stringPreferencesKey("last_repeat")
    }

    val preferences: Flow<AppPreferences> = context.spotymeDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.DARK,
            themePack = prefs[Keys.THEME_PACK]?.let { name ->
                AppThemePack.entries.firstOrNull { it.name == name }
            } ?: AppThemePack.VIOLET_CORE,
            language = prefs[Keys.APP_LANGUAGE]?.let { name ->
                AppLanguage.entries.firstOrNull { it.name == name }
            } ?: AppLanguage.SYSTEM,
            lastSpeed = (prefs[Keys.LAST_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            lastShuffle = prefs[Keys.LAST_SHUFFLE] ?: false,
            lastRepeat = prefs[Keys.LAST_REPEAT]?.let { name ->
                RepeatMode.entries.firstOrNull { it.name == name }
            } ?: RepeatMode.OFF
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.spotymeDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemePack(pack: AppThemePack) {
        context.spotymeDataStore.edit { it[Keys.THEME_PACK] = pack.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.spotymeDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setLastSpeed(speed: Float) {
        context.spotymeDataStore.edit { it[Keys.LAST_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setLastShuffle(enabled: Boolean) {
        context.spotymeDataStore.edit { it[Keys.LAST_SHUFFLE] = enabled }
    }

    suspend fun setLastRepeat(mode: RepeatMode) {
        context.spotymeDataStore.edit { it[Keys.LAST_REPEAT] = mode.name }
    }
}
