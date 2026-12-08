package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "merchai_session_prefs")

data class SessionPreferences(
    val loggedInUserId: Long = -1L,
    val isDarkTheme: Boolean = false
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val LOGGED_IN_USER_ID = longPreferencesKey("logged_in_user_id")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
    }

    val sessionFlow: Flow<SessionPreferences> = context.dataStore.data.map { prefs ->
        SessionPreferences(
            loggedInUserId = prefs[Keys.LOGGED_IN_USER_ID] ?: -1L,
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: false
        )
    }

    suspend fun setLoggedInUserId(userId: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USER_ID] = userId
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USER_ID] = -1L
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_DARK_THEME] = isDark
        }
    }
}
