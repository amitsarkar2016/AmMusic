package com.codetaker.ammusic.core

import android.app.Application
import com.codetaker.ammusic.utils.PreferencesManager
import com.codetaker.ammusic.utils.ThemeHelper
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MyApp : Application() {
    @Inject
    lateinit var preferencesManager: PreferencesManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            ThemeHelper.applyTheme(preferencesManager.getThemeModeOnce())
        }
    }
}
