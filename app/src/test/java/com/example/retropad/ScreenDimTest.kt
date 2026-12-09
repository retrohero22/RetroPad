package com.example.retropad

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenDimTest {
    @Test
    fun timeoutStaysBetweenFiveAndSixtySeconds() {
        assertEquals(ScreenDim.MIN_SECONDS, ScreenDim.clampSeconds(0))
        assertEquals(ScreenDim.MIN_SECONDS, ScreenDim.clampSeconds(ScreenDim.MIN_SECONDS))
        assertEquals(ScreenDim.DEFAULT_SECONDS, ScreenDim.clampSeconds(ScreenDim.DEFAULT_SECONDS))
        assertEquals(ScreenDim.MAX_SECONDS, ScreenDim.clampSeconds(ScreenDim.MAX_SECONDS))
        assertEquals(ScreenDim.MAX_SECONDS, ScreenDim.clampSeconds(120))
    }

    @Test
    fun defaultTimeoutIsSixtySeconds() {
        assertEquals(60, ScreenDim.DEFAULT_SECONDS)
    }

    @Test
    fun oldDefaultMovesToSixtyOnce() {
        assertEquals(
            60,
            ScreenDim.secondsAfterDefaultChange(stored = 15, migrated = false),
        )
        assertEquals(
            15,
            ScreenDim.secondsAfterDefaultChange(stored = 15, migrated = true),
        )
        assertEquals(
            30,
            ScreenDim.secondsAfterDefaultChange(stored = 30, migrated = false),
        )
        assertEquals(
            60,
            ScreenDim.secondsAfterDefaultChange(stored = 60, migrated = false),
        )
    }
}
