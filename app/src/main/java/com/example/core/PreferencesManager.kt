package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiStudyMode
import com.example.data.model.AppAccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.AppWallpaperStyle
import com.example.data.model.SeasonalEffectMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ltbDataStore by preferencesDataStore(name = "ltb_preferences")

data class UserAppPreferences(
    val language: AppLanguage = AppLanguage.FR,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val aiRelayUrl: String = "",
    val aiApiKey: String = "",
    val aiStudyMode: AiStudyMode = AiStudyMode.COACH,
    val aiCachedRoute: String = "",
    val seasonalEffectMode: SeasonalEffectMode = SeasonalEffectMode.AUTO,
    val accentPalette: AppAccentPalette = AppAccentPalette.COBALT,
    val fontStyle: AppFontStyle = AppFontStyle.MODERN,
    val wallpaperStyle: AppWallpaperStyle = AppWallpaperStyle.SEASONAL,
    val animationsEnabled: Boolean = true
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
        val AI_STUDY_MODE = stringPreferencesKey("ai_study_mode")
        val AI_CACHED_ROUTE = stringPreferencesKey("ai_cached_route")
        val SEASONAL_EFFECT_MODE = stringPreferencesKey("seasonal_effect_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.ltbDataStore.data.map { prefs ->
        UserAppPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            aiRelayUrl = prefs[Keys.AI_RELAY_URL].orEmpty(),
            aiApiKey = normalizeGeminiApiKey(prefs[Keys.AI_API_KEY].orEmpty()),
            aiStudyMode = AiStudyMode.fromKey(prefs[Keys.AI_STUDY_MODE]),
            aiCachedRoute = prefs[Keys.AI_CACHED_ROUTE].orEmpty(),
            seasonalEffectMode = SeasonalEffectMode.fromKey(prefs[Keys.SEASONAL_EFFECT_MODE]),
            accentPalette = AppAccentPalette.fromKey(prefs[Keys.ACCENT_PALETTE]),
            fontStyle = AppFontStyle.fromKey(prefs[Keys.FONT_STYLE]),
            wallpaperStyle = AppWallpaperStyle.fromKey(prefs[Keys.WALLPAPER_STYLE]),
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true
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
        context.ltbDataStore.edit {
            it[Keys.AI_API_KEY] = clean
            it[Keys.AI_CACHED_ROUTE] = ""
        }
    }

    suspend fun setAiStudyMode(mode: AiStudyMode) {
        context.ltbDataStore.edit { it[Keys.AI_STUDY_MODE] = mode.storageKey }
    }

    suspend fun setAiCachedRoute(route: String) {
        context.ltbDataStore.edit { it[Keys.AI_CACHED_ROUTE] = route.trim() }
    }

    suspend fun setSeasonalEffectMode(mode: SeasonalEffectMode) {
        context.ltbDataStore.edit { it[Keys.SEASONAL_EFFECT_MODE] = mode.storageKey }
    }

    suspend fun setAccentPalette(palette: AppAccentPalette) {
        context.ltbDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.storageKey }
    }

    suspend fun setFontStyle(style: AppFontStyle) {
        context.ltbDataStore.edit { it[Keys.FONT_STYLE] = style.storageKey }
    }

    suspend fun setWallpaperStyle(style: AppWallpaperStyle) {
        context.ltbDataStore.edit { it[Keys.WALLPAPER_STYLE] = style.storageKey }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.ltbDataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled }
    }
}
