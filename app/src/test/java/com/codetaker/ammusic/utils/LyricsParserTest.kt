package com.codetaker.ammusic.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

    @Test
    fun parse_lrcWithMultipleTimestamps_sortsChronologically() {
        val raw = """
            [00:25.50]Second chorus
            [00:05.00][01:00.25]First line
        """.trimIndent()

        val parsed = LyricsParser.parse(raw)
        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(5_000L, parsed.lines[0].timeMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(25_500L, parsed.lines[1].timeMs)
        assertEquals(60_250L, parsed.lines[2].timeMs)
    }

    @Test
    fun parse_plainTextLyrics_setsIsSyncedFalse() {
        val raw = "Line one\n\nLine two"
        val parsed = LyricsParser.parse(raw)
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals("Line two", parsed.lines[1].text)
    }

    @Test
    fun findActiveLineIndex_returnsLatestMatchingLine() {
        val parsed = LyricsParser.parse("[00:10.00]A\n[00:20.00]B\n[00:30.00]C")
        assertEquals(-1, LyricsParser.findActiveLineIndex(parsed.lines, 5_000L))
        assertEquals(0, LyricsParser.findActiveLineIndex(parsed.lines, 15_000L))
        assertEquals(1, LyricsParser.findActiveLineIndex(parsed.lines, 20_000L))
        assertEquals(2, LyricsParser.findActiveLineIndex(parsed.lines, 45_000L))
    }
}
