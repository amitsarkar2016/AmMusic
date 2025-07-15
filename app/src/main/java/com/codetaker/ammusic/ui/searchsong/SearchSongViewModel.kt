package com.codetaker.ammusic.ui.searchsong

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val results: List<Song> = emptyList(),
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchSongViewModel @Inject constructor(
    private val repository: SongsRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<SearchUiState> = searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            flow {
                val results = if (query.isBlank()) {
                    emptyList()
                } else {
                    repository.searchSongs(query.trim())
                }
                emit(SearchUiState(query = query, results = results))
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, SearchUiState())

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }
}
