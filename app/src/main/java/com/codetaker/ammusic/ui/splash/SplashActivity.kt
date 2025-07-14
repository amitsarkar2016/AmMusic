package com.codetaker.ammusic.ui.splash

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Bundle
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.codetaker.ammusic.R
import com.codetaker.ammusic.ui.main.MainActivity
import com.codetaker.ammusic.ui.onboard.OnBoardingActivity
import com.codetaker.ammusic.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject
    lateinit var preferencesManager: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemUI()
        setContentView(R.layout.activity_splash)

        val tv = findViewById<TextView>(R.id.tv_app_name)
        val textShader: Shader = LinearGradient(
            0f, 0f, tv.paint.measureText(tv.text.toString()), tv.textSize, intArrayOf(
                Color.parseColor("#FE8A80"),
                Color.parseColor("#FE80AB"),
                Color.parseColor("#8B9DFE"),
                Color.parseColor("#80D7FE"),
                Color.parseColor("#01E4FE"),
            ), null, Shader.TileMode.CLAMP
        )
        tv.paint.setShader(textShader)

        lifecycleScope.launch {
            delay(1500)
            if (!preferencesManager.isOnboardingDone()) {
                startActivity(Intent(this@SplashActivity, OnBoardingActivity::class.java))
            } else {
                startActivity(Intent(this@SplashActivity, MainActivity::class.java))
            }
            finishAffinity()
        }
    }

    private fun hideSystemUI() {
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}