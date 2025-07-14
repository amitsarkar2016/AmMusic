package com.codetaker.ammusic.ui.playsong

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import coil.load
import coil.transform.RoundedCornersTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.codetaker.ammusic.R
import com.codetaker.ammusic.core.RepeatMode
import com.codetaker.ammusic.databinding.FragmentPlaySongBinding
import com.codetaker.ammusic.ui.player.PlayerViewModel
import com.codetaker.ammusic.utils.GeneralFunctions.formatTime
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PlaySongFragment : Fragment(R.layout.fragment_play_song) {
    private var _binding: FragmentPlaySongBinding? = null
    private val binding get() = _binding!!

    private val playerViewModel: PlayerViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlaySongBinding.bind(view)

        clickListeners()
        observeState()

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) playerViewModel.seekTo(progress.toLong())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    playerViewModel.currentSong.collect { song ->
                        song ?: return@collect
                        binding.songName.text = song.title
                        binding.songArtist.text = song.artist
                        binding.finalDuration.text = formatTime(song.duration)
                        binding.seekBar.max = song.duration.toInt()
                        binding.albumArt.load(Uri.parse(song.albumArtPath)) {
                            crossfade(true)
                            placeholder(R.drawable.logo)
                            error(R.drawable.logo)
                            transformations(RoundedCornersTransformation(24f))
                        }
                    }
                }
                launch {
                    playerViewModel.isPlaying.collect { playing ->
                        binding.playPauseBtn.setImageResource(
                            if (playing) R.drawable.ic_pause_button else R.drawable.ic_play_button
                        )
                    }
                }
                launch {
                    playerViewModel.progress.collect { progress ->
                        binding.seekBar.progress = progress.toInt()
                        binding.currentDuration.text = formatTime(progress)
                    }
                }
                launch {
                    playerViewModel.duration.collect { duration ->
                        if (duration > 0) {
                            binding.seekBar.max = duration.toInt()
                            binding.finalDuration.text = formatTime(duration)
                        }
                    }
                }
                launch {
                    playerViewModel.isFavorite.collect { fav ->
                        binding.favoriteBtn.setImageResource(
                            if (fav) R.drawable.ic_favorite else R.drawable.ic_favorite_border
                        )
                    }
                }
                launch {
                    playerViewModel.repeatMode.collect { mode ->
                        binding.repeatBtn.setImageResource(
                            when (mode) {
                                RepeatMode.NONE -> R.drawable.ic_repeat
                                RepeatMode.ONE -> R.drawable.ic_repeat_one
                                RepeatMode.ALL -> R.drawable.ic_repeat_all
                            }
                        )
                    }
                }
                launch {
                    playerViewModel.isShuffleOn.collect { shuffleOn ->
                        binding.shuffleBtn.setImageResource(
                            if (shuffleOn) R.drawable.ic_shuffle_on else R.drawable.ic_shuffle_off
                        )
                    }
                }
            }
        }
    }

    private fun clickListeners() {
        binding.playPauseBtn.setOnClickListener { playerViewModel.playPause() }
        binding.nextBtn.setOnClickListener { playerViewModel.next() }
        binding.prevBtn.setOnClickListener { playerViewModel.previous() }
        binding.favoriteBtn.setOnClickListener { playerViewModel.toggleFavorite() }
        binding.shuffleBtn.setOnClickListener { playerViewModel.shuffle() }
        binding.repeatBtn.setOnClickListener { playerViewModel.repeat() }
        binding.backBtn.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        binding.shareBtn.setOnClickListener {
            playerViewModel.currentSong.value?.let { song ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "audio/*"
                    putExtra(Intent.EXTRA_SUBJECT, song.title)
                    putExtra(Intent.EXTRA_TEXT, "${song.title} by ${song.artist}")
                    val fileUri = Uri.parse(song.filePath)
                    putExtra(Intent.EXTRA_STREAM, fileUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, "Share Song"))
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
