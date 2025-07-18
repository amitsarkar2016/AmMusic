package com.codetaker.ammusic.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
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
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("isOnBoardingDone")
        private val KEY_SORT_ORDER = stringPreferencesKey("sortOrder")
        private val KEY_LAST_PLAYED_PATH = stringPreferencesKey("lastPlayedPath")
        private val KEY_LAST_PLAYED_POSITION = longPreferencesKey("lastPlayedPosition")
        private val KEY_THEME_MODE = stringPreferencesKey("themeMode")
        private val KEY_MIN_DURATION_SEC = intPreferencesKey("minDurationSec")
        private val KEY_EXCLUDED_FOLDERS = stringSetPreferencesKey("excludedFolders")
        private val KEY_SHOW_MINI_PROGRESS = booleanPreferencesKey("showMiniProgress")
        private val KEY_EQ_ENABLED = booleanPreferencesKey("eqEnabled")
        private val KEY_EQ_PRESET = intPreferencesKey("eqPreset")
        private val KEY_BASS_STRENGTH = intPreferencesKey("bassStrength")
        private val KEY_AUTO_RESUME_HEADSET = booleanPreferencesKey("autoResumeHeadset")
    }

    // --- Onboarding ---

    val onboardingDone: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_DONE] ?: false
    }

    suspend fun isOnboardingDone(): Boolean = dataStore.data.first()[KEY_ONBOARDING_DONE] ?: false

    suspend fun setOnboardingDone(done: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ONBOARDING_DONE] = done }
    }

    // --- Sort Order ---

    val sortOrder: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_SORT_ORDER] ?: "title"
    }

    suspend fun setSortOrder(order: String) {
        dataStore.edit { prefs -> prefs[KEY_SORT_ORDER] = order }
    }

    // --- Last Played ---

    suspend fun getLastPlayedPath(): String? = dataStore.data.first()[KEY_LAST_PLAYED_PATH]

    suspend fun setLastPlayedPath(path: String) {
        dataStore.edit { prefs -> prefs[KEY_LAST_PLAYED_PATH] = path }
    }

    suspend fun getLastPlayedPosition(): Long =
        dataStore.data.first()[KEY_LAST_PLAYED_POSITION] ?: 0L

    suspend fun setLastPlayedPosition(position: Long) {
        dataStore.edit { prefs -> prefs[KEY_LAST_PLAYED_POSITION] = position.coerceAtLeast(0L) }
    }

    // --- Appearance & Library Settings ---

    val themeMode: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_THEME_MODE] ?: THEME_SYSTEM
    }

    suspend fun getThemeModeOnce(): String = dataStore.data.first()[KEY_THEME_MODE] ?: THEME_SYSTEM

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode }
    }

    val minDurationSec: Flow<Int> = dataStore.data.map { prefs ->
        prefs[KEY_MIN_DURATION_SEC] ?: 10
    }

    suspend fun getMinDurationSecOnce(): Int = dataStore.data.first()[KEY_MIN_DURATION_SEC] ?: 10

    suspend fun setMinDurationSec(seconds: Int) {
        dataStore.edit { prefs -> prefs[KEY_MIN_DURATION_SEC] = seconds.coerceAtLeast(0) }
    }

    val excludedFolders: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_EXCLUDED_FOLDERS] ?: emptySet()
    }

    suspend fun getExcludedFoldersOnce(): Set<String> =
        dataStore.data.first()[KEY_EXCLUDED_FOLDERS] ?: emptySet()

    suspend fun addExcludedFolder(folderPath: String) {
        val clean = folderPath.trim().trimEnd('/', '\\')
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_EXCLUDED_FOLDERS].orEmpty().toMutableSet()
            current.add(clean)
            prefs[KEY_EXCLUDED_FOLDERS] = current
        }
    }

    suspend fun removeExcludedFolder(folderPath: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_EXCLUDED_FOLDERS].orEmpty().toMutableSet()
            current.remove(folderPath)
            prefs[KEY_EXCLUDED_FOLDERS] = current
        }
    }

    val showMiniProgress: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SHOW_MINI_PROGRESS] ?: true
    }

    suspend fun setShowMiniProgress(show: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_SHOW_MINI_PROGRESS] = show }
    }

    // --- Audio Effects & Headset ---

    suspend fun isEqualizerEnabled(): Boolean = dataStore.data.first()[KEY_EQ_ENABLED] ?: false

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_EQ_ENABLED] = enabled }
    }

    suspend fun getEqualizerPreset(): Int = dataStore.data.first()[KEY_EQ_PRESET] ?: 0

    suspend fun setEqualizerPreset(preset: Int) {
        dataStore.edit { prefs -> prefs[KEY_EQ_PRESET] = preset }
    }

    suspend fun getBassStrength(): Int = dataStore.data.first()[KEY_BASS_STRENGTH] ?: 0

    suspend fun setBassStrength(strength: Int) {
        dataStore.edit { prefs -> prefs[KEY_BASS_STRENGTH] = strength.coerceIn(0, 1000) }
    }

    val autoResumeHeadset: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_AUTO_RESUME_HEADSET] ?: false
    }

    suspend fun isAutoResumeHeadsetOnce(): Boolean =
        dataStore.data.first()[KEY_AUTO_RESUME_HEADSET] ?: false

    suspend fun setAutoResumeHeadset(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_AUTO_RESUME_HEADSET] = enabled }
    }
}
