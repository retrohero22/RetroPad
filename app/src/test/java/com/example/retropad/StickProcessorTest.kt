package com.example.retropad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StickProcessorTest {
    @Before
    fun reset() {
        StickProcessor.resetForTests()
    }

    @Test
    fun deadzoneDropsMovementInsideTheRadius() {
        StickProcessor.deadzone = 0.2f
        StickProcessor.invertLY = false

        val inside = StickProcessor.process(0.1f, 0f, isLeft = true)
        assertEquals(0f, inside.first, 0.001f)
        assertEquals(0f, inside.second, 0.001f)

        val edge = StickProcessor.process(0.6f, 0f, isLeft = true)
        assertEquals(0.5f, edge.first, 0.001f)
        assertEquals(0f, edge.second, 0.001f)
    }

    @Test
    fun fullDeflectionStillReachesTheEdge() {
        StickProcessor.deadzone = 0.18f
        StickProcessor.invertLY = false

        val pushed = StickProcessor.process(1f, 0f, isLeft = true)
        assertEquals(1f, pushed.first, 0.001f)
        assertEquals(0f, pushed.second, 0.001f)
    }

    @Test
    fun invertFlipsOnlyTheSelectedAxis() {
        StickProcessor.deadzone = 0f
        StickProcessor.invertLX = true
        StickProcessor.invertLY = true
        StickProcessor.invertRX = false
        StickProcessor.invertRY = true

        val left = StickProcessor.process(0.5f, 0.25f, isLeft = true)
        assertEquals(-0.5f, left.first, 0.001f)
        assertEquals(-0.25f, left.second, 0.001f)

        val right = StickProcessor.process(0.5f, 0.25f, isLeft = false)
        assertEquals(0.5f, right.first, 0.001f)
        assertEquals(-0.25f, right.second, 0.001f)
    }

    @Test
    fun centerUsesTheLatestRestPosition() {
        StickProcessor.deadzone = 0f
        StickProcessor.invertLX = false
        StickProcessor.invertLY = false
        assertFalse(StickProcessor.centerFromLatest())

        StickProcessor.noteRaw(0.2f, -0.1f, -0.3f, 0.4f)
        assertTrue(StickProcessor.centerFromLatest())

        val left = StickProcessor.process(0.2f, -0.1f, isLeft = true)
        assertEquals(0f, left.first, 0.001f)
        assertEquals(0f, left.second, 0.001f)

        val right = StickProcessor.process(-0.3f, 0.4f, isLeft = false)
        assertEquals(0f, right.first, 0.001f)
        assertEquals(0f, right.second, 0.001f)

        val fullLeft = StickProcessor.process(1f, -0.1f, isLeft = true)
        assertEquals(1f, fullLeft.first, 0.001f)
        assertEquals(0f, fullLeft.second, 0.001f)
    }

    @Test
    fun zeroInputDoesNotProduceAValue() {
        StickProcessor.deadzone = 0f
        StickProcessor.invertLY = true

        val origin = StickProcessor.process(0f, 0f, isLeft = true)
        assertEquals(0f, origin.first, 0.001f)
        assertEquals(0f, origin.second, 0.001f)
    }
}
