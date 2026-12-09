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
}
