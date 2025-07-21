package com.codetaker.ammusic.ui.playsong

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.codetaker.ammusic.R
import com.codetaker.ammusic.core.RepeatMode
import com.codetaker.ammusic.databinding.FragmentPlaySongBinding
import com.codetaker.ammusic.ui.player.EqualizerBottomSheetDialogFragment
import com.codetaker.ammusic.ui.player.LyricsBottomSheetDialogFragment
import com.codetaker.ammusic.ui.player.PlayerViewModel
import com.codetaker.ammusic.ui.player.PlaylistDialogs
import com.codetaker.ammusic.ui.player.PlaylistViewModel
import com.codetaker.ammusic.ui.player.QueueBottomSheetDialogFragment
import com.codetaker.ammusic.ui.player.TrackDetailsDialog
import com.codetaker.ammusic.utils.AudioMetadataHelper
import com.codetaker.ammusic.utils.GeneralFunctions.formatTime
import com.codetaker.ammusic.utils.SwipeTouchListener
import com.google.android.material.color.MaterialColors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.io.File

@AndroidEntryPoint
class PlaySongFragment : Fragment(R.layout.fragment_play_song) {
    private var _binding: FragmentPlaySongBinding? = null
    private val binding get() = _binding!!
    private var isUserSeeking = false

    private val playerViewModel: PlayerViewModel by activityViewModels()
    private val playlistViewModel: PlaylistViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlaySongBinding.bind(view)

        val isTwoPane = requireActivity().findViewById<View?>(R.id.playerContainer) != null
        binding.backBtn.isVisible = !isTwoPane

        clickListeners()
        observeState()

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.currentDuration.text = formatTime(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar?.let { playerViewModel.seekTo(it.progress.toLong()) }
                isUserSeeking = false
            }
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
                        binding.seekBar.max = song.duration.coerceAtLeast(0L).toInt()
                        AudioMetadataHelper.loadSongArtwork(binding.albumArt, song, 24f) { swatchColor ->
                            applyDynamicBackground(swatchColor)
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
                        if (!isUserSeeking) {
                            val safeProgress = progress.coerceAtLeast(0L)
                            binding.seekBar.progress = safeProgress.toInt()
                            binding.currentDuration.text = formatTime(safeProgress)
                        }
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
                launch {
                    playlistViewModel.playlists.collect {
                        // Keep playlists StateFlow active while PlaySongFragment is visible
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun clickListeners() {
        binding.albumArt.setOnTouchListener(
            SwipeTouchListener(
                context = requireContext(),
                onSwipeLeft = { playerViewModel.next() },
                onSwipeRight = { playerViewModel.previous() }
            )
        )
        binding.playPauseBtn.setOnClickListener { playerViewModel.playPause() }
        binding.nextBtn.setOnClickListener { playerViewModel.next() }
        binding.prevBtn.setOnClickListener { playerViewModel.previous() }
        binding.favoriteBtn.setOnClickListener { playerViewModel.toggleFavorite() }
        binding.shuffleBtn.setOnClickListener { playerViewModel.shuffle() }
        binding.repeatBtn.setOnClickListener { playerViewModel.repeat() }
        binding.backBtn.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        binding.moreBtn.setOnClickListener {
            showPlayerOptionsDialog()
        }
        binding.shareBtn.setOnClickListener {
            playerViewModel.currentSong.value?.let { song ->
                val audioFile = File(song.filePath)
                if (!audioFile.exists()) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.share_file_missing),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                runCatching {
                    val fileUri = FileProvider.getUriForFile(
                        requireContext(),
                        "${requireContext().packageName}.fileprovider",
                        audioFile
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "audio/*"
                        putExtra(Intent.EXTRA_SUBJECT, song.title)
                        putExtra(Intent.EXTRA_TEXT, "${song.title} by ${song.artist}")
                        putExtra(Intent.EXTRA_STREAM, fileUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(shareIntent, getString(R.string.share_song)))
                }.onFailure {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.share_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun showPlayerOptionsDialog() {
        val currentSpeed = playerViewModel.playbackSpeed.value
        val remainingMs = playerViewModel.sleepTimerRemainingMs.value
        val timerLabel = if (remainingMs > 0L) {
            "${getString(R.string.sleep_timer)} (${formatTime(remainingMs)})"
        } else {
            "${getString(R.string.sleep_timer)} (${getString(R.string.sleep_timer_off)})"
        }
        val options = arrayOf(
            getString(R.string.up_next_queue),
            getString(R.string.lyrics),
            getString(R.string.add_to_playlist),
            getString(R.string.equalizer),
            "${getString(R.string.playback_speed)} (${currentSpeed}x)",
            timerLabel,
            getString(R.string.song_info)
        )
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.player_options)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> QueueBottomSheetDialogFragment().show(childFragmentManager, "QueueBottomSheet")
                    1 -> LyricsBottomSheetDialogFragment().show(childFragmentManager, "LyricsSheet")
                    2 -> playerViewModel.currentSong.value?.let { song ->
                        PlaylistDialogs.showAddToPlaylistDialog(this, song, playlistViewModel)
                    }
                    3 -> EqualizerBottomSheetDialogFragment().show(childFragmentManager, "EqualizerSheet")
                    4 -> showPlaybackSpeedDialog()
                    5 -> showSleepTimerDialog()
                    6 -> playerViewModel.currentSong.value?.let { song ->
                        TrackDetailsDialog.show(requireContext(), viewLifecycleOwner.lifecycleScope, song)
                    }
                }
            }
            .show()
    }

    private fun showPlaybackSpeedDialog() {
        val speeds = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val labels = speeds.map { "${it}x" }.toTypedArray()
        val checkedIndex = speeds.indexOfFirst { it == playerViewModel.playbackSpeed.value }.coerceAtLeast(2)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.playback_speed)
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                playerViewModel.setPlaybackSpeed(speeds[which])
                dialog.dismiss()
            }
            .show()
    }

    private fun showSleepTimerDialog() {
        val minutes = intArrayOf(0, 15, 30, 45, 60)
        val labels = arrayOf(
            getString(R.string.sleep_timer_off),
            "15 min",
            "30 min",
            "45 min",
            "60 min"
        )
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.sleep_timer)
            .setItems(labels) { _, which ->
                val chosen = minutes[which]
                if (chosen == 0) {
                    playerViewModel.cancelSleepTimer()
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.sleep_timer_cancelled),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    playerViewModel.startSleepTimer(chosen)
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.sleep_timer_set, chosen),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun applyDynamicBackground(swatchColor: Int) {
        val currentBinding = _binding ?: return
        val surfaceColor = MaterialColors.getColor(
            currentBinding.root,
            com.google.android.material.R.attr.colorSurface,
            Color.BLACK
        )
        val blendedTop = ColorUtils.blendARGB(surfaceColor, swatchColor, 0.35f)
        val gradient = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(blendedTop, surfaceColor)
        )
        currentBinding.root.background = gradient
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
