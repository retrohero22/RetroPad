package com.example.retropad

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ButtonMapTest {
    @Before
    fun reset() {
        ButtonMap.resetForTests()
    }

    @Test
    fun defaultLayoutIsXbox() {
        val face = ButtonMap.apply(ControllerSnapshot(buttons = Pad.A or Pad.B))
        assertEquals(Pad.A or Pad.B, face.buttons)

        val triggers = ButtonMap.apply(ControllerSnapshot(leftTrigger = 1f, rightTrigger = 0.5f))
        assertEquals(1f, triggers.leftTrigger, 0.001f)
        assertEquals(0.5f, triggers.rightTrigger, 0.001f)
        assertEquals(0, triggers.buttons)

        val keyOnly = ButtonMap.apply(ControllerSnapshot(buttons = Pad.L2))
        assertEquals(1f, keyOnly.leftTrigger, 0.001f)
        assertEquals(Pad.L2, keyOnly.buttons)
    }

    @Test
    fun buttonsCanShareOrDropATarget() {
        ButtonMap.setButton(0, 1)
        ButtonMap.setButton(2, 1)
        ButtonMap.setButton(1, ButtonMap.UNMAPPED)
        val mapped = ButtonMap.apply(ControllerSnapshot(buttons = Pad.A or Pad.B or Pad.X))
        assertEquals(Pad.B, mapped.buttons)
    }

    @Test
    fun triggerKeyStillPullsTheAxisWhenTheButtonIsRemapped() {
        ButtonMap.setButton(6, 0)
        ButtonMap.setButton(7, ButtonMap.UNMAPPED)
        val left = ButtonMap.apply(ControllerSnapshot(buttons = Pad.L2))
        assertEquals(1f, left.leftTrigger, 0.001f)
        assertEquals(Pad.A, left.buttons)

        val right = ButtonMap.apply(ControllerSnapshot(buttons = Pad.R2))
        assertEquals(1f, right.rightTrigger, 0.001f)
        assertEquals(0, right.buttons)
    }

    @Test
    fun analogTriggerCanMoveOrBecomeDigital() {
        ButtonMap.leftTrigger = ButtonMap.TriggerMode.ANALOG_RIGHT
        val swapped = ButtonMap.apply(ControllerSnapshot(leftTrigger = 1f))
        assertEquals(0f, swapped.leftTrigger, 0.001f)
        assertEquals(1f, swapped.rightTrigger, 0.001f)
        assertEquals(0, swapped.buttons)

        ButtonMap.leftTrigger = ButtonMap.TriggerMode.DIGITAL_L2
        val digital = ButtonMap.apply(ControllerSnapshot(leftTrigger = 1f))
        assertEquals(0f, digital.leftTrigger, 0.001f)
        assertEquals(Pad.L2, digital.buttons)

        val noise = ButtonMap.apply(ControllerSnapshot(leftTrigger = 0.05f))
        assertEquals(0f, noise.leftTrigger, 0.001f)
        assertEquals(0, noise.buttons)
    }

    @Test
    fun resetRestoresXboxLayout() {
        ButtonMap.setButton(0, 4)
        ButtonMap.leftTrigger = ButtonMap.TriggerMode.OFF
        ButtonMap.rightTrigger = ButtonMap.TriggerMode.DIGITAL_L2
        ButtonMap.resetToDefault()
        assertArrayEquals(ButtonMap.identity(), ButtonMap.buttons)
        assertEquals(ButtonMap.TriggerMode.ANALOG_LEFT, ButtonMap.leftTrigger)
        assertEquals(ButtonMap.TriggerMode.ANALOG_RIGHT, ButtonMap.rightTrigger)
    }

    @Test
    fun brokenPrefsFallBackToTheDefault() {
        assertArrayEquals(ButtonMap.identity(), ButtonMap.parseButtons(null))
        assertArrayEquals(ButtonMap.identity(), ButtonMap.parseButtons("1,2"))
        assertArrayEquals(ButtonMap.identity(), ButtonMap.parseButtons("x,".repeat(16)))
        val cleared = ButtonMap.parseButtons((0 until 16).joinToString(",") { if (it == 3) "-1" else it.toString() })
        assertEquals(ButtonMap.UNMAPPED, cleared[3])
        assertEquals(0, cleared[0])
        assertEquals(
            ButtonMap.TriggerMode.ANALOG_LEFT,
            ButtonMap.parseMode("ANALOG_LEFT", ButtonMap.TriggerMode.OFF),
        )
        assertEquals(
            ButtonMap.TriggerMode.OFF,
            ButtonMap.parseMode("nope", ButtonMap.TriggerMode.OFF),
        )
    }

    @Test
    fun swappedTriggerWorkaroundReturnsToTheStraightDefaultOnce() {
        val restored = ButtonMap.modesAfterTriggerOrderFix(
            left = ButtonMap.TriggerMode.ANALOG_RIGHT,
            right = ButtonMap.TriggerMode.ANALOG_LEFT,
            fixed = false,
        )
        assertEquals(ButtonMap.TriggerMode.ANALOG_LEFT, restored.first)
        assertEquals(ButtonMap.TriggerMode.ANALOG_RIGHT, restored.second)

        val chosen = ButtonMap.modesAfterTriggerOrderFix(
            left = ButtonMap.TriggerMode.ANALOG_RIGHT,
            right = ButtonMap.TriggerMode.ANALOG_LEFT,
            fixed = true,
        )
        assertEquals(ButtonMap.TriggerMode.ANALOG_RIGHT, chosen.first)
        assertEquals(ButtonMap.TriggerMode.ANALOG_LEFT, chosen.second)

        val other = ButtonMap.modesAfterTriggerOrderFix(
            left = ButtonMap.TriggerMode.ANALOG_LEFT,
            right = ButtonMap.TriggerMode.ANALOG_RIGHT,
            fixed = false,
        )
        assertEquals(ButtonMap.TriggerMode.ANALOG_LEFT, other.first)
        assertEquals(ButtonMap.TriggerMode.ANALOG_RIGHT, other.second)
    }
}
