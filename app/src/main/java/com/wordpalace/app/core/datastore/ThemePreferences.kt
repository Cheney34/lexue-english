package com.wordpalace.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 轻量设置（主题）走 DataStore Preferences；业务数据（Room）在 Phase 2 才引入
private val Context.lexueSettings: DataStore<Preferences> by preferencesDataStore(name = "lexue_settings")

class ThemePreferences(private val context: Context) {

    private val modeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")

    val state: Flow<ThemeState> = context.lexueSettings.data.map { prefs ->
        ThemeState(
            mode = ThemeMode.fromKey(prefs[modeKey]),
            dynamicColor = prefs[dynamicColorKey] ?: true,
        )
    }

    suspend fun setMode(mode: ThemeMode) {
        context.lexueSettings.edit { prefs -> prefs[modeKey] = mode.key }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.lexueSettings.edit { prefs -> prefs[dynamicColorKey] = enabled }
    }
}
