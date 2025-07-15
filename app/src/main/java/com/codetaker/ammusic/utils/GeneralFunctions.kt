package com.codetaker.ammusic.utils

import java.util.Locale
import java.util.concurrent.TimeUnit

object GeneralFunctions {
    fun formatTime(time: Long): String {
        val safeTime = time.coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(safeTime)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(safeTime) % TimeUnit.MINUTES.toSeconds(1)
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}
