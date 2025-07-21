package com.codetaker.ammusic.ui.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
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
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.FragmentHomeBinding
import com.codetaker.ammusic.extensions.replaceFragment
import com.codetaker.ammusic.extensions.replaceFragmentIfNeeded
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.ui.player.PlayerViewModel
import com.codetaker.ammusic.ui.player.PlaylistDialogs
import com.codetaker.ammusic.ui.player.PlaylistViewModel
import com.codetaker.ammusic.ui.player.TrackDetailsDialog
import com.codetaker.ammusic.ui.playsong.PlaySongFragment
import com.codetaker.ammusic.ui.searchsong.SearchSongFragment
import com.codetaker.ammusic.ui.settings.SettingsFragment
import com.codetaker.ammusic.utils.AudioMetadataHelper
import com.codetaker.ammusic.utils.LibraryTab
import com.codetaker.ammusic.utils.M3uPlaylistHelper
import com.codetaker.ammusic.utils.SongGroup
import com.codetaker.ammusic.utils.SwipeTouchListener
import com.google.android.material.tabs.TabLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home), SongListCallBack {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var songListAdapter: SongListAdapter
    private lateinit var groupListAdapter: GroupListAdapter
    private var isUserSeeking = false

    private val viewModel: HomeViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by activityViewModels()
    private val playlistViewModel: PlaylistViewModel by activityViewModels()
    private var pendingM3uSongsToExport: List<Song> = emptyList()

    private val createM3uLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
            val targetUri = uri ?: return@registerForActivityResult
            val songs = pendingM3uSongsToExport
            pendingM3uSongsToExport = emptyList()
            runCatching {
                requireContext().contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(M3uPlaylistHelper.exportToM3u(songs).toByteArray())
                }
                Toast.makeText(requireContext(), getString(R.string.m3u_exported), Toast.LENGTH_SHORT).show()
            }
        }

    private val openM3uLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val sourceUri = uri ?: return@registerForActivityResult
            val content = runCatching {
                requireContext().contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use {
                    it.readText()
                }
            }.getOrNull().orEmpty()
            val name = sourceUri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.ifBlank { "Imported Playlist" }
                ?: "Imported Playlist"
            playlistViewModel.importM3uPlaylist(name, content) { matchedCount ->
                val msg = if (matchedCount > 0) {
                    getString(R.string.m3u_imported, matchedCount)
                } else {
                    getString(R.string.m3u_no_matches)
                }
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        }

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

        songListAdapter = SongListAdapter(this) { selectedCount ->
            binding.selectionBar.isVisible = selectedCount > 0
            binding.selectionCountTv.text = getString(R.string.selected_count, selectedCount)
        }
        groupListAdapter = GroupListAdapter { group ->
            viewModel.selectGroup(group)
        }
        binding.songsRV.adapter = songListAdapter

        setupLibraryTabs()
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

    private fun setupLibraryTabs() {
        val tabs = listOf(
            LibraryTab.SONGS to R.string.tab_songs,
            LibraryTab.ALBUMS to R.string.tab_albums,
            LibraryTab.ARTISTS to R.string.tab_artists,
            LibraryTab.FOLDERS to R.string.tab_folders,
            LibraryTab.SMART to R.string.tab_smart
        )
        binding.libraryTabs.removeAllTabs()
        tabs.forEach { (tab, titleRes) ->
            binding.libraryTabs.addTab(
                binding.libraryTabs.newTab().setText(titleRes).setTag(tab)
            )
        }
        binding.libraryTabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                val chosen = tab?.tag as? LibraryTab ?: LibraryTab.SONGS
                viewModel.selectTab(chosen)
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {
                viewModel.selectGroup(null)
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
                    combine(
                        viewModel.selectedTab,
                        viewModel.selectedGroup,
                        viewModel.songsList,
                        viewModel.groupsList
                    ) { tab, group, songs, groups ->
                        LibraryBrowseState(tab, group, songs, groups)
                    }.collect { state ->
                        val tab = state.tab
                        val group = state.group
                        val songs = state.songs
                        val groups = state.groups

                        if (songs.isNotEmpty()) {
                            playerViewModel.restoreLastPlayedIfNeeded(songs)
                        }

                        val showingSongs = tab == LibraryTab.SONGS || group != null
                        binding.activeFilterBar.isVisible = group != null
                        binding.activeFilterTitle.text = group?.title.orEmpty()

                        if (showingSongs) {
                            val displayedSongs = group?.songs ?: songs
                            if (binding.songsRV.adapter !== songListAdapter) {
                                binding.songsRV.adapter = songListAdapter
                            }
                            songListAdapter.submitList(displayedSongs)
                            binding.emptyState.isVisible =
                                displayedSongs.isEmpty() && !viewModel.isLoading.value
                            binding.songsRV.isVisible = displayedSongs.isNotEmpty()
                        } else {
                            if (binding.songsRV.adapter !== groupListAdapter) {
                                binding.songsRV.adapter = groupListAdapter
                            }
                            groupListAdapter.submitList(groups)
                            binding.emptyState.isVisible =
                                groups.isEmpty() && !viewModel.isLoading.value
                            binding.songsRV.isVisible = groups.isNotEmpty()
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
                    viewModel.showMiniProgress.collect { showProgress ->
                        binding.seekBar.isVisible = showProgress
                    }
                }
                launch {
                    playerViewModel.currentSong.collect { song ->
                        binding.musicPlayLL.isVisible = song != null
                        if (song != null) {
                            binding.songName.text = song.title
                            binding.songArtist.text = song.artist
                            AudioMetadataHelper.loadSongArtwork(binding.albumArt, song, 12f)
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
        binding.clearFilterBtn.setOnClickListener {
            viewModel.selectGroup(null)
        }
        binding.playPauseBtn.setOnClickListener {
            playerViewModel.playPause()
        }
        binding.nextBtn.setOnClickListener {
            playerViewModel.next()
        }
        binding.musicPlayLL.setOnTouchListener(
            SwipeTouchListener(
                context = requireContext(),
                onTap = {
                    val isTwoPane = requireActivity().findViewById<View?>(R.id.playerContainer) != null
                    if (!isTwoPane) {
                        replaceFragmentIfNeeded(PlaySongFragment(), R.id.mainContainer)
                    }
                },
                onSwipeLeft = { playerViewModel.next() },
                onSwipeRight = { playerViewModel.previous() },
                onSwipeDown = { playerViewModel.stopPlayback() }
            )
        )

        binding.settingsBtn.setOnClickListener {
            replaceFragment(SettingsFragment(), R.id.mainContainer, true)
        }

        binding.searchBtn.setOnClickListener {
            replaceFragment(SearchSongFragment(), R.id.mainContainer, true)
        }

        binding.sortBtn.setOnClickListener {
            showSortDialog()
        }

        binding.playlistsBtn.setOnClickListener {
            PlaylistDialogs.showPlaylistsDialog(
                fragment = this,
                playlistViewModel = playlistViewModel,
                playerViewModel = playerViewModel,
                onExportPlaylist = { playlist, songs ->
                    pendingM3uSongsToExport = songs
                    createM3uLauncher.launch("${playlist.name}.m3u")
                },
                onImportM3u = {
                    openM3uLauncher.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "text/plain", "*/*"))
                }
            )
        }

        binding.selectionSelectAllBtn.setOnClickListener {
            songListAdapter.selectAll()
        }
        binding.selectionCancelBtn.setOnClickListener {
            songListAdapter.exitSelectionMode()
        }
        binding.selectionAddQueueBtn.setOnClickListener {
            val selected = songListAdapter.getSelectedSongs()
            selected.forEach { playerViewModel.addToQueue(it) }
            songListAdapter.exitSelectionMode()
            Toast.makeText(requireContext(), getString(R.string.added_to_queue), Toast.LENGTH_SHORT).show()
        }
        binding.selectionAddPlaylistBtn.setOnClickListener {
            val selected = songListAdapter.getSelectedSongs()
            PlaylistDialogs.showAddSongsToPlaylistDialog(this, selected, playlistViewModel)
            songListAdapter.exitSelectionMode()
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
            "Favorites Only",
            "Most Played",
            "Recently Played"
        )
        AlertDialog.Builder(requireContext())
            .setTitle("Sort Songs")
            .setItems(sortOptions) { _, which ->
                when (which) {
                    0 -> viewModel.setSortOrder("title")
                    1 -> viewModel.setSortOrder("artist")
                    2 -> viewModel.setSortOrder("date")
                    3 -> viewModel.setSortOrder("favorites")
                    4 -> viewModel.setSortOrder("most_played")
                    5 -> viewModel.setSortOrder("recently_played")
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
            getString(R.string.add_to_playlist),
            getString(R.string.select_multiple),
            getString(R.string.song_info)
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
                    3 -> songListAdapter.enterSelectionMode(song)
                    4 -> TrackDetailsDialog.show(requireContext(), viewLifecycleOwner.lifecycleScope, song)
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class LibraryBrowseState(
        val tab: LibraryTab,
        val group: SongGroup?,
        val songs: List<Song>,
        val groups: List<SongGroup>,
    )
}
