package com.codetaker.ammusic.ui.searchsong

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.codetaker.ammusic.R
import com.codetaker.ammusic.databinding.FragmentSearchSongBinding
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.ui.home.SongListAdapter
import com.codetaker.ammusic.ui.home.SongListCallBack
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SearchSongFragment : Fragment(R.layout.fragment_search_song), SongListCallBack {
    private var _binding: FragmentSearchSongBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SearchSongViewModel by viewModels()
    private lateinit var searchAdapter: SongListAdapter

    var onSongSelected: ((List<Song>, Int) -> Unit)? = null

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
                viewModel.searchResults.collect { results ->
                    searchAdapter.submitList(results)

                    val queryIsEmpty = viewModel.searchQuery.value.isBlank()
                    binding.emptyState.isVisible = results.isEmpty()
                    binding.searchResultsRV.isVisible = results.isNotEmpty()

                    if (queryIsEmpty) {
                        binding.emptyStateText.text = getString(R.string.search_hint)
                    } else if (results.isEmpty()) {
                        binding.emptyStateText.text = getString(R.string.no_results_found)
                    }
                }
            }
        }
    }

    override fun onClick(song: Song) {
        val index = searchAdapter.currentList.indexOf(song)
        onSongSelected?.invoke(searchAdapter.currentList, index)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}