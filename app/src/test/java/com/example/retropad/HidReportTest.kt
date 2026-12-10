package com.example.retropad

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class HidReportTest {
    @Before
    fun reset() {
        StickProcessor.resetForTests()
        StickProcessor.deadzone = 0f
        StickProcessor.invertLX = false
        StickProcessor.invertLY = false
        StickProcessor.invertRX = false
        StickProcessor.invertRY = false
        ButtonMap.resetForTests()
    }

    @Test
    fun neutralReportIsCentered() {
        val report = HidReport.encode(ControllerSnapshot())
        assertEquals(HidReport.SIZE, report.size)
        assertEquals(128, report[0].u())
        assertEquals(128, report[1].u())
        assertEquals(128, report[2].u())
        assertEquals(128, report[3].u())
        assertEquals(0, report[4].u())
        assertEquals(8, report[5].u())
        assertEquals(0, report[6].u())
        assertEquals(0, report[7].u())
    }

    @Test
    fun faceButtonAndFullStickReachTheMac() {
        val report = HidReport.encode(
            ControllerSnapshot(lx = 1f, ly = -1f, buttons = Pad.A),
        )
        val right = HidReport.encode(ControllerSnapshot(lx = 1f))
        assertEquals(128, right[0].u())
        assertEquals(255, right[1].u())
        val up = HidReport.encode(ControllerSnapshot(ly = -1f))
        assertEquals(1, up[0].u())
        assertEquals(128, up[1].u())
        assertEquals(38, report[0].u())
        assertEquals(218, report[1].u())
        assertEquals(1, report[6].u())
    }

    @Test
    fun rightTriggerFillsTheSprintBit() {
        val right = HidReport.encode(ControllerSnapshot(rightTrigger = 1f))
        assertEquals(0x01, right[4].u())
        val left = HidReport.encode(ControllerSnapshot(leftTrigger = 1f))
        assertEquals(0x02, left[4].u())
    }

    @Test
    fun triggersArePressedOrReleased() {
        val pressed = HidReport.encode(ControllerSnapshot(leftTrigger = 1f, rightTrigger = 0.5f))
        assertEquals(0x03, pressed[4].u())
        assertEquals(0, pressed[6].u())

        val digital = HidReport.encode(ControllerSnapshot(buttons = Pad.L2))
        assertEquals(0x02, digital[4].u())
        assertEquals(0, digital[6].u())
        assertEquals(Pad.L3 shr 8, digital[7].u())

        val noise = HidReport.encode(ControllerSnapshot(leftTrigger = 0.05f))
        assertEquals(0, noise[4].u())
        assertEquals(0, noise[6].u())
    }

    @Test
    fun dpadUsesTheHatSwitch() {
        assertEquals(0, Pad.hidHat(Pad.UP))
        assertEquals(1, Pad.hidHat(Pad.UP or Pad.RIGHT))
        assertEquals(4, Pad.hidHat(Pad.DOWN))
        assertEquals(8, Pad.hidHat(0))

        val report = HidReport.encode(ControllerSnapshot(buttons = Pad.UP or Pad.RIGHT))
        assertEquals(1, report[5].u())
        assertEquals(0x90, report[7].u())
    }

    @Test
    fun rightStickIgnoresLeftInvert() {
        StickProcessor.invertLX = true
        StickProcessor.invertLY = true
        val report = HidReport.encode(ControllerSnapshot(rx = 1f, ry = -1f))
        assertEquals(128, report[0].u())
        assertEquals(128, report[1].u())
        val right = HidReport.encode(ControllerSnapshot(rx = 1f))
        assertEquals(128, right[2].u())
        assertEquals(255, right[3].u())
        val up = HidReport.encode(ControllerSnapshot(ry = -1f))
        assertEquals(1, up[2].u())
        assertEquals(128, up[3].u())
    }

    @Test
    fun deadzoneStillReachesTheEdge() {
        StickProcessor.deadzone = 0.2f
        val inside = HidReport.encode(ControllerSnapshot(lx = 0.1f))
        assertEquals(128, inside[0].u())

        val full = HidReport.encode(ControllerSnapshot(lx = 1f))
        assertEquals(128, full[0].u())
        assertEquals(255, full[1].u())
    }

    @Test
    fun pocketButtonsAndAxesMapToThePad() {
        assertEquals(Pad.A, Pad.buttonBit(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(Pad.SELECT, Pad.buttonBit(KeyEvent.KEYCODE_BUTTON_SELECT))
        assertEquals(Pad.L3, Pad.buttonBit(KeyEvent.KEYCODE_BUTTON_THUMBL))
        assertNull(Pad.buttonBit(KeyEvent.KEYCODE_BACK))

        assertEquals(Pad.UP or Pad.LEFT, Pad.hatBits(-1f, -1f))
        assertEquals(0f to 0f, pickRightStick(0f, 0f, 0f, 0f))
        assertEquals(0.4f to -0.2f, pickRightStick(0.1f, 0.1f, 0.4f, -0.2f))
        assertEquals(1f, triggerAxis(1f, 0f), 0.001f)
        assertEquals(0.5f, triggerAxis(0f, 0.5f), 0.001f)
    }

    @Test
    fun mappingChangesTheButtonWithoutMovingTheStick() {
        ButtonMap.setButton(0, 1)
        val report = HidReport.encode(ControllerSnapshot(lx = 1f, buttons = Pad.A))
        assertEquals(128, report[0].u())
        assertEquals(255, report[1].u())
        assertEquals(Pad.B, report[6].u())
    }

    @Test
    fun remappedDpadLeavesTheHat() {
        ButtonMap.setButton(12, 0)
        val report = HidReport.encode(ControllerSnapshot(buttons = Pad.UP))
        assertEquals(8, report[5].u())
        assertEquals(Pad.A, report[6].u())
        assertEquals(0, report[7].u())
    }

    @Test
    fun triggerCanBecomeTheOtherAnalogOrADigitalButton() {
        ButtonMap.leftTrigger = ButtonMap.TriggerMode.ANALOG_RIGHT
        val swapped = HidReport.encode(ControllerSnapshot(leftTrigger = 1f))
        assertEquals(0x01, swapped[4].u())
        assertEquals(0, swapped[6].u())

        ButtonMap.leftTrigger = ButtonMap.TriggerMode.DIGITAL_R2
        val digital = HidReport.encode(ControllerSnapshot(leftTrigger = 1f))
        assertEquals(0, digital[4].u())
        assertEquals(0, digital[6].u())
        assertEquals(Pad.R3 shr 8, digital[7].u())

        val light = HidReport.encode(ControllerSnapshot(leftTrigger = 0.05f))
        assertEquals(0, light[4].u())
        assertEquals(0, light[6].u())
    }

    @Test
    fun unmappedR2StillPullsTheTriggerAndNotStart() {
        ButtonMap.setButton(7, ButtonMap.UNMAPPED)
        val report = HidReport.encode(ControllerSnapshot(buttons = Pad.R2))
        assertEquals(0x01, report[4].u())
        assertEquals(0, report[6].u())
        assertEquals(0, report[7].u())
    }

    @Test
    fun selectAndStartUseTheButtonsTheMacReads() {
        val select = HidReport.encode(ControllerSnapshot(buttons = Pad.SELECT))
        assertEquals(Pad.L2, select[6].u())
        assertEquals(0, select[7].u())

        val start = HidReport.encode(ControllerSnapshot(buttons = Pad.START))
        assertEquals(Pad.R2, start[6].u())
        assertEquals(0, start[7].u())

        assertEquals(Pad.L3 shr 8, HidReport.macButtons(Pad.L2) shr 8)
        assertEquals(Pad.R3 shr 8, HidReport.macButtons(Pad.R2) shr 8)
    }

    @Test
    fun stickClicksUseTheButtonsTheMacReads() {
        val left = HidReport.encode(ControllerSnapshot(buttons = Pad.L3))
        assertEquals(0, left[6].u())
        assertEquals(Pad.SELECT shr 8, left[7].u())

        val right = HidReport.encode(ControllerSnapshot(buttons = Pad.R3))
        assertEquals(0, right[6].u())
        assertEquals(Pad.START shr 8, right[7].u())
        assertEquals(0, right[4].u())
    }

    @Test
    fun descriptorRemainsAGamepad() {
        assertEquals(0x05, HidReport.descriptor[0].u())
        assertEquals(0x01, HidReport.descriptor[1].u())
        assertEquals(0x09, HidReport.descriptor[2].u())
        assertEquals(0x05, HidReport.descriptor[3].u())
        assertEquals(0x08.toByte(), HidReport.SUBCLASS)
    }

    @Test
    fun triggersAreIdenticalOnOffControls() {
        val descriptor = HidReport.descriptor.map { it.u() }
        val triggers = listOf(0x09, 0xC5, 0x09, 0xC4, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x02)
        assertEquals(true, descriptor.windowed(triggers.size).any { it == triggers })
        assertEquals(false, descriptor.windowed(2).any { it == listOf(0x09, 0x33) })
        assertEquals(false, descriptor.windowed(2).any { it == listOf(0x09, 0x34) })
    }
}

private fun Byte.u(): Int = toInt() and 0xFF
