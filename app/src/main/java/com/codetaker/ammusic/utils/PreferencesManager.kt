package com.codetaker.ammusic.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "am_music_prefs")

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.dataStore

    companion object {
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("isOnBoardingDone")
        private val KEY_SORT_ORDER = stringPreferencesKey("sortOrder")
        private val KEY_LAST_PLAYED_PATH = stringPreferencesKey("lastPlayedPath")
        private val KEY_LAST_PLAYED_POSITION = longPreferencesKey("lastPlayedPosition")
    }

    // --- Onboarding ---

    val onboardingDone: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_DONE] ?: false
    }

    suspend fun isOnboardingDone(): Boolean {
        return dataStore.data.first()[KEY_ONBOARDING_DONE] ?: false
    }

    suspend fun setOnboardingDone(done: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_DONE] = done
        }
    }

    // --- Sort Order ---

    val sortOrder: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_SORT_ORDER] ?: "title"
    }

    suspend fun setSortOrder(order: String) {
        dataStore.edit { prefs ->
            prefs[KEY_SORT_ORDER] = order
        }
    }

    // --- Last Played ---

    suspend fun getLastPlayedPath(): String? {
        return dataStore.data.first()[KEY_LAST_PLAYED_PATH]
    }

    suspend fun setLastPlayedPath(path: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_PLAYED_PATH] = path
        }
    }

    suspend fun getLastPlayedPosition(): Long {
        return dataStore.data.first()[KEY_LAST_PLAYED_POSITION] ?: 0L
    }

    suspend fun setLastPlayedPosition(position: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_PLAYED_POSITION] = position.coerceAtLeast(0L)
        }
    }
}
