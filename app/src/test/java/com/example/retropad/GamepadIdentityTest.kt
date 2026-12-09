package com.example.retropad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadIdentityTest {
    @Test
    fun advertisedClassIsAGamepadRatherThanAPhone() {
        val paired = GamepadIdentity.classOfDevice(discoverable = false)
        val pairing = GamepadIdentity.classOfDevice(discoverable = true)

        assertEquals(0x0508, paired)
        assertEquals(0x2508, pairing)
        assertFalse(GamepadIdentity.isPhone(paired))
        assertFalse(GamepadIdentity.isPhone(pairing))
        assertTrue(GamepadIdentity.isPhone(0x5A020C))
    }
}
