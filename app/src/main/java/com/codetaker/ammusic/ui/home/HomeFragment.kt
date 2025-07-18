package com.codetaker.ammusic.ui.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import coil.transform.RoundedCornersTransformation
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.FragmentHomeBinding
import com.codetaker.ammusic.extensions.replaceFragment
import com.codetaker.ammusic.extensions.replaceFragmentIfNeeded
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.ui.player.PlayerViewModel
import com.codetaker.ammusic.ui.player.PlaylistDialogs
import com.codetaker.ammusic.ui.player.PlaylistViewModel
import com.codetaker.ammusic.ui.playsong.PlaySongFragment
import com.codetaker.ammusic.ui.searchsong.SearchSongFragment
import com.codetaker.ammusic.utils.SwipeTouchListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home), SongListCallBack {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var songListAdapter: SongListAdapter
    private var isUserSeeking = false

    private val viewModel: HomeViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by activityViewModels()
    private val playlistViewModel: PlaylistViewModel by activityViewModels()

    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val requiredPermissions: Array<String>
        get() = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()

    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results[audioPermission] == true) {
                viewModel.refreshSongs()
            } else if (ContextCompat.checkSelfPermission(requireContext(), audioPermission)
                != PackageManager.PERMISSION_GRANTED
            ) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.permission_audio_required),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        songListAdapter = SongListAdapter(this)
        binding.songsRV.adapter = songListAdapter

        ensureAudioPermission()
        observeState()
        clickListeners()

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) playerViewModel.seekTo(progress.toLong())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
            }
        })
    }

    private fun ensureAudioPermission() {
        val missing = requiredPermissions.filter { perm ->
            ContextCompat.checkSelfPermission(requireContext(), perm) !=
                PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.songsList.collect { songs ->
                        songListAdapter.submitList(songs)
                        binding.emptyState.isVisible = songs.isEmpty() && !viewModel.isLoading.value
                        binding.songsRV.isVisible = songs.isNotEmpty()
                        if (songs.isNotEmpty()) {
                            playerViewModel.restoreLastPlayedIfNeeded(songs)
                        }
                    }
                }
                launch {
                    viewModel.isLoading.collect { loading ->
                        binding.swipeRefresh.isRefreshing = loading
                        binding.loadingBar.isVisible = loading && songListAdapter.currentList.isEmpty()
                        if (loading) binding.emptyState.isVisible = false
                    }
                }
                launch {
                    playerViewModel.currentSong.collect { song ->
                        binding.musicPlayLL.isVisible = song != null
                        if (song != null) {
                            binding.songName.text = song.title
                            binding.songArtist.text = song.artist
                            binding.albumArt.load(song.albumArtPath?.let { Uri.parse(it) }) {
                                crossfade(true)
                                placeholder(R.drawable.logo)
                                error(R.drawable.logo)
                                transformations(RoundedCornersTransformation(12f))
                            }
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
                            binding.seekBar.progress = progress.coerceAtLeast(0L).toInt()
                        }
                    }
                }
                launch {
                    playerViewModel.duration.collect { duration ->
                        if (duration > 0) binding.seekBar.max = duration.toInt()
                    }
                }
                launch {
                    playlistViewModel.playlists.collect {
                        // Keep playlists StateFlow active while HomeFragment is visible
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun clickListeners() {
        binding.playPauseBtn.setOnClickListener {
            playerViewModel.playPause()
        }
        binding.nextBtn.setOnClickListener {
            playerViewModel.next()
        }
        binding.musicPlayLL.setOnTouchListener(
            SwipeTouchListener(
                context = requireContext(),
                onTap = { replaceFragmentIfNeeded(PlaySongFragment(), R.id.mainContainer) },
                onSwipeLeft = { playerViewModel.next() },
                onSwipeRight = { playerViewModel.previous() },
                onSwipeDown = { playerViewModel.stopPlayback() }
            )
        )

        binding.searchBtn.setOnClickListener {
            replaceFragment(SearchSongFragment(), R.id.mainContainer, true)
        }

        binding.sortBtn.setOnClickListener {
            showSortDialog()
        }

        binding.playlistsBtn.setOnClickListener {
            PlaylistDialogs.showPlaylistsDialog(this, playlistViewModel, playerViewModel)
        }

        binding.swipeRefresh.setOnRefreshListener {
            if (ContextCompat.checkSelfPermission(requireContext(), audioPermission)
                == PackageManager.PERMISSION_GRANTED
            ) {
                viewModel.refreshSongs()
            } else {
                binding.swipeRefresh.isRefreshing = false
                requestPermissionsLauncher.launch(arrayOf(audioPermission))
            }
        }
    }

    private fun showSortDialog() {
        val sortOptions = arrayOf(
            "Title (A-Z)",
            "Artist (A-Z)",
            "Date Added (Newest)",
            "Favorites Only"
        )
        AlertDialog.Builder(requireContext())
            .setTitle("Sort Songs")
            .setItems(sortOptions) { _, which ->
                when (which) {
                    0 -> viewModel.setSortOrder("title")
                    1 -> viewModel.setSortOrder("artist")
                    2 -> viewModel.setSortOrder("date")
                    3 -> viewModel.setSortOrder("favorites")
                }
            }
            .show()
    }

    override fun onClick(song: Song) {
        val list = songListAdapter.currentList
        val index = list.indexOf(song)
        if (index >= 0) {
            playerViewModel.setQueue(list, index)
        }
    }

    override fun onLongClick(song: Song) {
        val options = arrayOf(
            getString(R.string.play_next),
            getString(R.string.add_to_queue),
            getString(R.string.add_to_playlist)
        )
        AlertDialog.Builder(requireContext())
            .setTitle(song.title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        playerViewModel.playNext(song)
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.added_to_play_next),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    1 -> {
                        playerViewModel.addToQueue(song)
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.added_to_queue),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    2 -> PlaylistDialogs.showAddToPlaylistDialog(this, song, playlistViewModel)
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
