package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ltbDataStore by preferencesDataStore(name = "ltb_preferences")

data class UserAppPreferences(
    val language: AppLanguage = AppLanguage.FR,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.ltbDataStore.data.map { prefs ->
        UserAppPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.ltbDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ltbDataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.ltbDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }
}
