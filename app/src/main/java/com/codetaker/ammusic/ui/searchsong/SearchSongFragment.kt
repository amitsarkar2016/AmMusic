package com.codetaker.ammusic.ui.searchsong

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.FragmentSearchSongBinding
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.ui.home.SongListAdapter
import com.codetaker.ammusic.ui.home.SongListCallBack
import com.codetaker.ammusic.ui.player.PlayerViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SearchSongFragment : Fragment(R.layout.fragment_search_song), SongListCallBack {
    private var _binding: FragmentSearchSongBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SearchSongViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by activityViewModels()
    private lateinit var searchAdapter: SongListAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSearchSongBinding.bind(view)

        searchAdapter = SongListAdapter(this)
        binding.searchResultsRV.adapter = searchAdapter

        setupSearchInput()
        setupClickListeners()
        observeResults()

        // Auto-focus the search field
        binding.searchEditText.requestFocus()
    }

    private fun setupSearchInput() {
        binding.searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty()
                viewModel.onSearchQueryChanged(query)
                binding.clearBtn.isVisible = query.isNotEmpty()
            }
        })
    }

    private fun setupClickListeners() {
        binding.backBtn.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        binding.clearBtn.setOnClickListener {
            binding.searchEditText.text?.clear()
            viewModel.onSearchQueryChanged("")
        }
    }

    private fun observeResults() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    searchAdapter.submitList(state.results)

                    val queryIsEmpty = state.query.isBlank()
                    binding.emptyState.isVisible = state.results.isEmpty()
                    binding.searchResultsRV.isVisible = state.results.isNotEmpty()

                    if (queryIsEmpty) {
                        binding.emptyStateText.text = getString(R.string.search_hint)
                    } else if (state.results.isEmpty()) {
                        binding.emptyStateText.text = getString(R.string.no_results_found)
                    }
                }
            }
        }
    }

    override fun onClick(song: Song) {
        val list = searchAdapter.currentList
        val index = list.indexOf(song)
        if (index >= 0) {
            playerViewModel.setQueue(list, index)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
