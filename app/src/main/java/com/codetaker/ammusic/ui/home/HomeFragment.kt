package com.codetaker.ammusic.ui.home

import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.FragmentHomeBinding
import com.codetaker.ammusic.extensions.replaceFragment
import com.codetaker.ammusic.extensions.replaceFragmentIfNeeded
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.ui.player.PlayerViewModel
import com.codetaker.ammusic.ui.playsong.PlaySongFragment
import com.codetaker.ammusic.ui.searchsong.SearchSongFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home), SongListCallBack {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var songListAdapter: SongListAdapter

    private val viewModel: HomeViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        songListAdapter = SongListAdapter(this)
        binding.songsRV.adapter = songListAdapter

        observeState()
        clickListeners()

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
                    viewModel.songsList.collect { songs ->
                        songListAdapter.submitList(songs)
                        binding.emptyState.isVisible = songs.isEmpty() && !viewModel.isLoading.value
                        binding.songsRV.isVisible = songs.isNotEmpty()
                    }
                }
                launch {
                    viewModel.isLoading.collect { loading ->
                        binding.loadingBar.isVisible = loading
                        if (loading) binding.emptyState.isVisible = false
                    }
                }
                launch {
                    playerViewModel.currentSong.collect { song ->
                        if (song != null) {
                            binding.songName.text = song.title
                            binding.songArtist.text = song.artist
                            binding.musicPlayLL.isVisible = true
                        }
                    }
                }
                launch {
                    playerViewModel.isPlaying.collect { playing ->
                        binding.playPauseBtn.setImageResource(
                            if (playing) R.drawable.ic_pause_button else R.drawable.ic_play_button
                        )
                        if (playerViewModel.currentSong.value != null) {
                            binding.musicPlayLL.isVisible = true
                        }
                    }
                }
                launch {
                    playerViewModel.progress.collect { progress ->
                        binding.seekBar.progress = progress.toInt()
                    }
                }
                launch {
                    playerViewModel.duration.collect { duration ->
                        if (duration > 0) binding.seekBar.max = duration.toInt()
                    }
                }
            }
        }
    }

    private fun clickListeners() {
        binding.playPauseBtn.setOnClickListener {
            playerViewModel.playPause()
        }
        binding.nextBtn.setOnClickListener {
            playerViewModel.next()
        }
        binding.musicPlayLL.setOnClickListener {
            replaceFragmentIfNeeded(PlaySongFragment(), R.id.mainContainer)
        }

        binding.searchBtn.setOnClickListener {
            val searchFragment = SearchSongFragment().apply {
                onSongSelected = { songs, index ->
                    playerViewModel.setQueue(songs, index)
                }
            }
            replaceFragment(searchFragment, R.id.mainContainer, true)
        }

        binding.sortBtn.setOnClickListener {
            showSortDialog()
        }

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.refreshSongs()
            binding.swipeRefresh.isRefreshing = false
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
        playerViewModel.setQueue(songListAdapter.currentList, songListAdapter.currentList.indexOf(song))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
