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
    val notificationsEnabled: Boolean = true,
    val aiRelayUrl: String = "",
    val aiApiKey: String = ""
)

fun normalizeGeminiApiKey(raw: String): String =
    raw.replace("\r", "")
        .replace("\n", "")
        .trim()
        .trim('"', '\'', '`', ' ')

fun isValidGeminiApiKeyFormat(raw: String): Boolean {
    val clean = normalizeGeminiApiKey(raw)
    return (clean.startsWith("AQ.") || clean.startsWith("AIza")) && clean.length >= 20
}

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val AI_RELAY_URL = stringPreferencesKey("ai_relay_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.ltbDataStore.data.map { prefs ->
        UserAppPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            aiRelayUrl = prefs[Keys.AI_RELAY_URL].orEmpty(),
            aiApiKey = normalizeGeminiApiKey(prefs[Keys.AI_API_KEY].orEmpty())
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

    suspend fun setAiRelayUrl(url: String) {
        val clean = url.trim()
        context.ltbDataStore.edit { it[Keys.AI_RELAY_URL] = clean }
    }

    suspend fun setAiApiKey(apiKey: String) {
        val clean = normalizeGeminiApiKey(apiKey)
        context.ltbDataStore.edit { it[Keys.AI_API_KEY] = clean }
    }
}
