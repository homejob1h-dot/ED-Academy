package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.edAcademyDataStore by preferencesDataStore(name = "ed_academy_prefs")

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> = context.edAcademyDataStore.data.map { prefs ->
        ThemeMode.fromRaw(prefs[themeModeKey])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.edAcademyDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }
}
