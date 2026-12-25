package com.example.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.celestialDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "equestria_celestial_preferences"
)

/**
 * Persists the user's selected celestial sky theme (Eclipse, Sun, Moon) via Jetpack DataStore
 * so every launch restores the last chosen theme automatically.
 */
class CelestialPreferencesRepository(private val context: Context) {

    private object Keys {
        val CELESTIAL_MODE = stringPreferencesKey("celestial_mode")
    }

    val celestialModeFlow: Flow<CelestialMode> = context.celestialDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawName = prefs[Keys.CELESTIAL_MODE]
            runCatching {
                if (rawName != null) CelestialMode.valueOf(rawName) else CelestialMode.ECLIPSE
            }.getOrDefault(CelestialMode.ECLIPSE)
        }

    suspend fun saveCelestialMode(mode: CelestialMode) {
        context.celestialDataStore.edit { prefs ->
            prefs[Keys.CELESTIAL_MODE] = mode.name
        }
    }
}
