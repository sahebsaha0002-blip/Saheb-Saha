package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "relay_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Midnight"),
    LIGHT("Daylight")
}

data class UserSettings(
    val loggedInUsername: String? = null,
    val displayName: String = "You",
    val notificationsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val hapticFeedback: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LOGGED_IN_USERNAME = stringPreferencesKey("logged_in_username")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val theme = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.DARK
        UserSettings(
            loggedInUsername = prefs[Keys.LOGGED_IN_USERNAME]?.takeIf { it.isNotBlank() },
            displayName = prefs[Keys.DISPLAY_NAME] ?: "You",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            themeMode = theme,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true
        )
    }

    suspend fun setLoggedInSession(username: String?, displayName: String?) {
        context.dataStore.edit { prefs ->
            if (username.isNullOrBlank()) {
                prefs.remove(Keys.LOGGED_IN_USERNAME)
            } else {
                prefs[Keys.LOGGED_IN_USERNAME] = username
                if (!displayName.isNullOrBlank()) {
                    prefs[Keys.DISPLAY_NAME] = displayName
                }
            }
        }
    }

    suspend fun setDisplayName(name: String) {
        val cleaned = name.trim().ifEmpty { "You" }.take(32)
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = cleaned }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }
}
