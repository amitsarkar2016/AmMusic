package com.codetaker.ammusic.extensions

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat


/**
 * Modern status bar appearance control using WindowInsetsControllerCompat.
 * Replaces deprecated `window.statusBarColor` setter.
 */
fun Activity.setStatusBarAppearance(isLightStatusBar: Boolean = false) {
    val insetsController = WindowInsetsControllerCompat(window, window.decorView)
    insetsController.isAppearanceLightStatusBars = isLightStatusBar
}

/**
 * Enable edge-to-edge display with proper system bar handling.
 */
fun Activity.setupEdgeToEdge() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
}