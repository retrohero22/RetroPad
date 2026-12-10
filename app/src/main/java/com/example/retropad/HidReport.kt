package com.example.retropad

import kotlin.math.roundToInt

object HidReport {
    const val REPORT_ID = 1
    const val SIZE = 8

    /**
     * SDP subclass byte written into the HID Class of Device.
     * [android.bluetooth.BluetoothHidDevice.SUBCLASS2_GAMEPAD] is 0x02, which occupies the
     * format bits instead of the peripheral type field. 0x08 sets that type to gamepad,
     * which is what macOS looks for when listing a controller.
     */
    const val SUBCLASS: Byte = 0x08

    val descriptor: ByteArray = byteArrayOf(
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x05, // Usage (Gamepad)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x85.toByte(), 0x01, //   Report ID (1)
        0xA1.toByte(), 0x00, //   Collection (Physical)
        0x09, 0x30, //     X  left stick
        0x09, 0x31, //     Y
        0x09, 0x32, //     Z  right stick
        0x09, 0x35, //     Rz
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        // L2 and R2 are the same kind of control. A press is on, a release is
        // off, and the depth of the pull is not sent. Spider-Man 2 sprints on
        // the first bit, so that bit carries R2 and the second carries L2.
        0x05, 0x02, //     Usage Page (Simulation Controls)
        0x09, 0xC5.toByte(), // Brake, carries the right trigger
        0x09, 0xC4.toByte(), // Accelerator, carries the left trigger
        0x15, 0x00,
        0x25, 0x01, //     Logical Maximum (1)
        0x75, 0x01,
        0x95.toByte(), 0x02,
        0x81.toByte(), 0x02,
        0x75, 0x06, //     Pad the two bits out to a byte
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x03,
        0x05, 0x01,
        0x09, 0x39, //     Hat switch
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01, // Physical Maximum (315)
        0x65, 0x14, // Unit (degrees)
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42, // Data, Var, Abs, Null State
        0x65, 0x00,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x03, // Constant padding
        0x05, 0x09, //     Usage Page (Button)
        0x19, 0x01,
        0x29, 0x10,
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        0xC0.toByte(),
        0xC0.toByte(),
    )

    fun encode(snapshot: ControllerSnapshot): ByteArray {
        val (lx, ly) = StickProcessor.process(snapshot.lx, snapshot.ly, isLeft = true)
        val (rx, ry) = StickProcessor.process(snapshot.rx, snapshot.ry, isLeft = false)
        val mapped = ButtonMap.apply(snapshot)
        // Both Pocket sticks report a quarter turn off: right arrives as up,
        // left as down, up as right, and down as left. Exchange each pair after
        // deadzone and invert so those settings still match the stick directions.
        val buttons = macButtons(mapped.buttons)
        return byteArrayOf(
            axisByte(ly),
            axisByte(lx),
            axisByte(ry),
            axisByte(rx),
            triggerBits(mapped.leftTrigger, mapped.rightTrigger),
            (Pad.hidHat(mapped.buttons) and 0x0F).toByte(),
            (buttons and 0xFF).toByte(),
            ((buttons shr 8) and 0xFF).toByte(),
        )
    }

    /**
     * On this Mac, button 7 is Select, button 8 is Start, and buttons 9 and 10
     * are the stick clicks. Select and Start take 7 and 8. L3 and R3 take 9 and
     * 10. A digital L2 or R2 press moves past those, so a trigger does not click
     * a stick. The trigger click bits are unchanged.
     */
    internal fun macButtons(buttons: Int): Int {
        val moved = Pad.L2 or Pad.R2 or Pad.SELECT or Pad.START or Pad.L3 or Pad.R3
        var out = buttons and moved.inv()
        if ((buttons and Pad.SELECT) != 0) out = out or Pad.L2
        if ((buttons and Pad.START) != 0) out = out or Pad.R2
        if ((buttons and Pad.L3) != 0) out = out or Pad.SELECT
        if ((buttons and Pad.R3) != 0) out = out or Pad.START
        if ((buttons and Pad.L2) != 0) out = out or Pad.L3
        if ((buttons and Pad.R2) != 0) out = out or Pad.R3
        return out
    }

    private fun axisByte(processed: Float): Byte {
        if (processed.isNaN()) return 128.toByte()
        return ((processed * 127f) + 128f).roundToInt().coerceIn(0, 255).toByte()
    }

    private fun triggerBits(left: Float, right: Float): Byte {
        var bits = 0
        if (pressed(right)) bits = bits or 0x01
        if (pressed(left)) bits = bits or 0x02
        return bits.toByte()
    }

    private fun pressed(trigger: Float): Boolean {
        if (trigger.isNaN()) return false
        return trigger >= CLICK
    }

    private const val CLICK = 0.12f
}
