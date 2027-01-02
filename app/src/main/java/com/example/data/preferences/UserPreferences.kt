package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kuz_chat_prefs")

class UserPreferences(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyLanguage = stringPreferencesKey("language")
    private val keyWallpaper = stringPreferencesKey("wallpaper_style")
    private val keyLastBackupAt = stringPreferencesKey("last_backup_at")

    val themeMode: Flow<String> = context.dataStore.data.map { it[keyTheme] ?: "system" }
    val language: Flow<String> = context.dataStore.data.map { "en" }
    val wallpaperStyle: Flow<String> = context.dataStore.data.map { it[keyWallpaper] ?: "classic" }
    val lastBackupAt: Flow<String> = context.dataStore.data.map { it[keyLastBackupAt] ?: "" }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[keyTheme] = mode }
    }

    suspend fun setLanguage(code: String) {
        context.dataStore.edit { it[keyLanguage] = code }
    }

    suspend fun setWallpaperStyle(style: String) {
        context.dataStore.edit { it[keyWallpaper] = style }
    }

    suspend fun setLastBackupAt(label: String) {
        context.dataStore.edit { it[keyLastBackupAt] = label }
    }
}
