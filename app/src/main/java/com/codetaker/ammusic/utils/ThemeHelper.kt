package com.codetaker.ammusic.utils

import androidx.appcompat.app.AppCompatDelegate

object ThemeHelper {
    fun applyTheme(mode: String) {
        val nightMode = when (mode) {
            PreferencesManager.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            PreferencesManager.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }
}
