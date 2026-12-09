package com.example.retropad

import kotlin.math.roundToInt

object HidReport {
    const val REPORT_ID = 1
    const val SIZE = 9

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
        // L2 already reaches the Mac as Brake. Accelerator does not, so R2
        // is its own Ry axis. Rx stays unused so it cannot become a second stick.
        0x05, 0x02, //     Usage Page (Simulation Controls)
        0x09, 0xC5.toByte(), // Brake, left trigger
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x02,
        0x05, 0x01, //     Usage Page (Generic Desktop)
        0x09, 0x34, //     Ry, right trigger
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x02,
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
            triggerByte(mapped.leftTrigger),
            triggerByte(mapped.rightTrigger),
            (Pad.hidHat(mapped.buttons) and 0x0F).toByte(),
            (buttons and 0xFF).toByte(),
            ((buttons shr 8) and 0xFF).toByte(),
        )
    }

    /**
     * macOS treats button 7 as Select and button 8 as Start on this generic pad.
     * Those are our L2 and R2 slots, which is why the triggers paused the game
     * and opened the map. Select and Start take those slots. Digital L2 and R2
     * move to the slots Select and Start used to occupy.
     */
    internal fun macButtons(buttons: Int): Int {
        val moved = Pad.L2 or Pad.R2 or Pad.SELECT or Pad.START
        var out = buttons and moved.inv()
        if ((buttons and Pad.SELECT) != 0) out = out or Pad.L2
        if ((buttons and Pad.START) != 0) out = out or Pad.R2
        if ((buttons and Pad.L2) != 0) out = out or Pad.SELECT
        if ((buttons and Pad.R2) != 0) out = out or Pad.START
        return out
    }

    private fun axisByte(processed: Float): Byte {
        if (processed.isNaN()) return 128.toByte()
        return ((processed * 127f) + 128f).roundToInt().coerceIn(0, 255).toByte()
    }

    private fun triggerByte(trigger: Float): Byte {
        if (trigger.isNaN()) return 0
        return (trigger.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255).toByte()
    }
}
