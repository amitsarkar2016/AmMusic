package com.codetaker.ammusic.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class GeneralFunctionsTest {

    @Test
    fun formatTime_zeroMillis_returnsZeroZero() {
        assertEquals("00:00", GeneralFunctions.formatTime(0L))
    }

    @Test
    fun formatTime_negativeOrUnsetMillis_clampsToZeroZero() {
        assertEquals("00:00", GeneralFunctions.formatTime(-5000L))
        assertEquals("00:00", GeneralFunctions.formatTime(Long.MIN_VALUE + 1))
    }

    @Test
    fun formatTime_secondsAndMinutes_formatsWithLeadingZeros() {
        assertEquals("00:09", GeneralFunctions.formatTime(9_000L))
        assertEquals("03:45", GeneralFunctions.formatTime(225_000L))
    }

    @Test
    fun formatTime_overSixtyMinutes_formatsTotalMinutes() {
        assertEquals("65:05", GeneralFunctions.formatTime(3_905_000L))
    }
}
