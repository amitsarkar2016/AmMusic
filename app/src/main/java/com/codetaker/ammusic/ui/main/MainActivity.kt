package com.codetaker.ammusic.ui.main

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.ActivityMainBinding
import com.codetaker.ammusic.extensions.replaceFragment
import com.codetaker.ammusic.services.MusicService
import com.codetaker.ammusic.ui.home.HomeFragment
import com.codetaker.ammusic.ui.player.PlayerViewModel
import com.codetaker.ammusic.ui.playsong.PlaySongFragment
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val playerViewModel: PlayerViewModel by viewModels()
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            playerViewModel.setService(binder.getService())
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playerViewModel.clearService()
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val systemBars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if (savedInstanceState == null) {
            replaceFragment(HomeFragment(), R.id.mainContainer, false)
        }
        if (findViewById<View?>(R.id.playerContainer) != null &&
            supportFragmentManager.findFragmentById(R.id.playerContainer) == null
        ) {
            replaceFragment(PlaySongFragment(), R.id.playerContainer, false)
        }

        // Bind to MusicService — single connection shared via PlayerViewModel
        val serviceIntent = Intent(this, MusicService::class.java)
        startService(serviceIntent)
        val bindIntent = Intent(this, MusicService::class.java).apply {
            action = MusicService.ACTION_LOCAL_BIND
        }
        bindService(bindIntent, serviceConnection, BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        playerViewModel.clearService()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
        super.onDestroy()
    }
}