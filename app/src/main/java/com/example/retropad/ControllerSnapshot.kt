package com.example.retropad

import android.view.KeyEvent
import kotlin.math.hypot

data class ControllerSnapshot(
    val lx: Float = 0f,
    val ly: Float = 0f,
    val rx: Float = 0f,
    val ry: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    val buttons: Int = 0,
)

object Pad {
    const val A = 1 shl 0
    const val B = 1 shl 1
    const val X = 1 shl 2
    const val Y = 1 shl 3
    const val L1 = 1 shl 4
    const val R1 = 1 shl 5
    const val L2 = 1 shl 6
    const val R2 = 1 shl 7
    const val SELECT = 1 shl 8
    const val START = 1 shl 9
    const val L3 = 1 shl 10
    const val R3 = 1 shl 11
    const val UP = 1 shl 12
    const val DOWN = 1 shl 13
    const val LEFT = 1 shl 14
    const val RIGHT = 1 shl 15

    fun buttonBit(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> A
        KeyEvent.KEYCODE_BUTTON_B -> B
        KeyEvent.KEYCODE_BUTTON_X -> X
        KeyEvent.KEYCODE_BUTTON_Y -> Y
        KeyEvent.KEYCODE_BUTTON_L1 -> L1
        KeyEvent.KEYCODE_BUTTON_R1 -> R1
        KeyEvent.KEYCODE_BUTTON_L2 -> L2
        KeyEvent.KEYCODE_BUTTON_R2 -> R2
        KeyEvent.KEYCODE_BUTTON_SELECT -> SELECT
        KeyEvent.KEYCODE_BUTTON_START -> START
        KeyEvent.KEYCODE_BUTTON_THUMBL -> L3
        KeyEvent.KEYCODE_BUTTON_THUMBR -> R3
        KeyEvent.KEYCODE_DPAD_UP -> UP
        KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
        else -> null
    }

    fun hatBits(hatX: Float, hatY: Float): Int {
        var bits = 0
        if (hatY < -0.5f) bits = bits or UP
        if (hatY > 0.5f) bits = bits or DOWN
        if (hatX < -0.5f) bits = bits or LEFT
        if (hatX > 0.5f) bits = bits or RIGHT
        return bits
    }

    /** 0 is north and values proceed clockwise. 8 means the hat is centered. */
    fun hidHat(buttons: Int): Int {
        val up = (buttons and UP) != 0 && (buttons and DOWN) == 0
        val down = (buttons and DOWN) != 0 && (buttons and UP) == 0
        val left = (buttons and LEFT) != 0 && (buttons and RIGHT) == 0
        val right = (buttons and RIGHT) != 0 && (buttons and LEFT) == 0
        return when {
            up && right -> 1
            down && right -> 3
            down && left -> 5
            up && left -> 7
            up -> 0
            right -> 2
            down -> 4
            left -> 6
            else -> 8
        }
    }
}

fun pickRightStick(z: Float, rz: Float, rx: Float, ry: Float): Pair<Float, Float> {
    val zMag = hypot(z.toDouble(), rz.toDouble())
    val rMag = hypot(rx.toDouble(), ry.toDouble())
    return if (rMag > zMag) rx to ry else z to rz
}

fun triggerAxis(primary: Float, alternate: Float): Float {
    return maxOf(normalizeTrigger(primary), normalizeTrigger(alternate))
}

private fun normalizeTrigger(value: Float): Float {
    if (value.isNaN()) return 0f
    if (value < 0f) return ((value + 1f) / 2f).coerceIn(0f, 1f)
    return value.coerceIn(0f, 1f)
}

object ControllerInput {
    private val lock = Any()
    private var lx = 0f
    private var ly = 0f
    private var rx = 0f
    private var ry = 0f
    private var leftTrigger = 0f
    private var rightTrigger = 0f
    private var keyButtons = 0
    private var hatButtons = 0

    fun updateAxes(
        lx: Float,
        ly: Float,
        rx: Float,
        ry: Float,
        leftTrigger: Float,
        rightTrigger: Float,
        hatButtons: Int,
    ) {
        synchronized(lock) {
            this.lx = lx
            this.ly = ly
            this.rx = rx
            this.ry = ry
            this.leftTrigger = leftTrigger
            this.rightTrigger = rightTrigger
            this.hatButtons = hatButtons
        }
    }

    fun setKey(bit: Int, down: Boolean) {
        synchronized(lock) {
            keyButtons = if (down) keyButtons or bit else keyButtons and bit.inv()
        }
    }

    fun clear() {
        synchronized(lock) {
            lx = 0f
            ly = 0f
            rx = 0f
            ry = 0f
            leftTrigger = 0f
            rightTrigger = 0f
            keyButtons = 0
            hatButtons = 0
        }
    }

    fun snapshot(): ControllerSnapshot {
        synchronized(lock) {
            return ControllerSnapshot(
                lx, ly, rx, ry, leftTrigger, rightTrigger, keyButtons or hatButtons,
            )
        }
    }
}
