package com.codetaker.ammusic.ui.searchsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchUiStateTest {

    @Test
    fun searchUiState_defaultsToEmptyQueryAndResults() {
        val state = SearchUiState()
        assertEquals("", state.query)
        assertTrue(state.results.isEmpty())
    }
}
