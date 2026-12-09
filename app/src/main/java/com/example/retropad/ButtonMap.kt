package com.example.retropad

import android.content.Context

/**
 * Physical Pocket controls to HID gamepad outputs.
 *
 * Button indices follow [Pad] bit order: 0 is A and 15 is D-pad right. [UNMAPPED] drops the button.
 * The HID descriptor stays fixed; this only chooses which physical input fills each output.
 * Values are replaced as a whole so the report thread can read them without taking a lock.
 */
object ButtonMap {
    const val COUNT = 16
    const val UNMAPPED = -1

    enum class TriggerMode {
        ANALOG_LEFT_AND_L2,
        ANALOG_RIGHT_AND_R2,
        ANALOG_LEFT,
        ANALOG_RIGHT,
        DIGITAL_L2,
        DIGITAL_R2,
        OFF,
    }

    @Volatile
    var buttons: IntArray = identity()

    @Volatile
    var leftTrigger: TriggerMode = TriggerMode.ANALOG_LEFT

    @Volatile
    var rightTrigger: TriggerMode = TriggerMode.ANALOG_RIGHT

    fun identity(): IntArray = IntArray(COUNT) { it }

    fun setButton(physicalIndex: Int, hidIndex: Int) {
        if (physicalIndex !in 0 until COUNT) return
        if (hidIndex != UNMAPPED && hidIndex !in 0 until COUNT) return
        val next = buttons.copyOf()
        next[physicalIndex] = hidIndex
        buttons = next
    }

    fun resetToDefault() {
        buttons = identity()
        leftTrigger = TriggerMode.ANALOG_LEFT
        rightTrigger = TriggerMode.ANALOG_RIGHT
    }

    fun apply(snapshot: ControllerSnapshot): MappedControls {
        val dest = buttons
        val leftMode = leftTrigger
        val rightMode = rightTrigger
        val hidButtons = mapButtons(snapshot.buttons, dest)
        var left = 0f
        var right = 0f
        var extra = 0

        fun add(value: Float, mode: TriggerMode) {
            val amount = sanitize(value)
            if (amount <= 0f) return
            when (mode) {
                TriggerMode.OFF -> Unit
                TriggerMode.ANALOG_LEFT -> left = maxOf(left, amount)
                TriggerMode.ANALOG_RIGHT -> right = maxOf(right, amount)
                TriggerMode.DIGITAL_L2 -> if (amount >= CLICK) extra = extra or Pad.L2
                TriggerMode.DIGITAL_R2 -> if (amount >= CLICK) extra = extra or Pad.R2
                TriggerMode.ANALOG_LEFT_AND_L2 -> {
                    left = maxOf(left, amount)
                    if (amount >= CLICK) extra = extra or Pad.L2
                }
                TriggerMode.ANALOG_RIGHT_AND_R2 -> {
                    right = maxOf(right, amount)
                    if (amount >= CLICK) extra = extra or Pad.R2
                }
            }
        }

        add(snapshot.leftTrigger, leftMode)
        add(snapshot.rightTrigger, rightMode)
        // The Pocket often reports a trigger only as its button. That press still
        // counts as a click when the axis itself is at rest. The button map
        // decides whether a digital L2 or R2 button is also sent.
        if (sanitize(snapshot.leftTrigger) <= 0f && (snapshot.buttons and Pad.L2) != 0) {
            add(1f, analogPortion(leftMode))
        }
        if (sanitize(snapshot.rightTrigger) <= 0f && (snapshot.buttons and Pad.R2) != 0) {
            add(1f, analogPortion(rightMode))
        }
        return MappedControls(hidButtons or extra, left, right)
    }

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        buttons = parseButtons(prefs.getString(KEY_BUTTONS, null))
        val orderFixed = prefs.getBoolean(KEY_TRIGGER_ORDER, false)
        val corrected = modesAfterTriggerOrderFix(
            left = parseMode(prefs.getString(KEY_LEFT, null), TriggerMode.ANALOG_LEFT),
            right = parseMode(prefs.getString(KEY_RIGHT, null), TriggerMode.ANALOG_RIGHT),
            fixed = orderFixed,
        )
        leftTrigger = corrected.first
        rightTrigger = corrected.second
        if (!orderFixed) {
            prefs.edit().apply {
                putBoolean(KEY_TRIGGER_ORDER, true)
                putString(KEY_LEFT, corrected.first.name)
                putString(KEY_RIGHT, corrected.second.name)
                apply()
            }
        }
    }

    /**
     * 1.7 and earlier put R2 on the bit the game reads as the left trigger.
     * The settings workaround was Left trigger = Analog right and Right trigger = Analog left.
     * The report is corrected, so that exact pair returns to the straight default once.
     * A different saved pair is a choice and stays. Choosing the crossed pair again is kept.
     */
    internal fun modesAfterTriggerOrderFix(
        left: TriggerMode,
        right: TriggerMode,
        fixed: Boolean,
    ): Pair<TriggerMode, TriggerMode> {
        if (!fixed && left == TriggerMode.ANALOG_RIGHT && right == TriggerMode.ANALOG_LEFT) {
            return TriggerMode.ANALOG_LEFT to TriggerMode.ANALOG_RIGHT
        }
        return left to right
    }

    fun save(context: Context) {
        val encoded = buttons.joinToString(",")
        val left = leftTrigger.name
        val right = rightTrigger.name
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putString(KEY_BUTTONS, encoded)
            putString(KEY_LEFT, left)
            putString(KEY_RIGHT, right)
            apply()
        }
    }

    internal fun resetForTests() {
        resetToDefault()
    }

    internal fun parseButtons(stored: String?): IntArray {
        val fallback = identity()
        if (stored.isNullOrBlank()) return fallback
        val parts = stored.split(',')
        if (parts.size != COUNT) return fallback
        val parsed = IntArray(COUNT)
        for (index in parsed.indices) {
            val value = parts[index].trim().toIntOrNull() ?: return fallback
            if (value != UNMAPPED && value !in 0 until COUNT) return fallback
            parsed[index] = value
        }
        return parsed
    }

    internal fun parseMode(stored: String?, fallback: TriggerMode): TriggerMode {
        if (stored.isNullOrBlank()) return fallback
        return TriggerMode.entries.firstOrNull { it.name == stored } ?: fallback
    }

    private fun mapButtons(physical: Int, dest: IntArray): Int {
        var out = 0
        var bits = physical
        var index = 0
        while (bits != 0 && index < dest.size) {
            if ((bits and 1) != 0) {
                val target = dest[index]
                if (target in 0 until COUNT) out = out or (1 shl target)
            }
            bits = bits ushr 1
            index++
        }
        return out
    }

    private fun sends(dest: IntArray, physicalBit: Int, hidBit: Int): Boolean {
        val index = Integer.numberOfTrailingZeros(physicalBit)
        if (index !in dest.indices) return false
        val target = dest[index]
        return target in 0 until COUNT && (1 shl target) == hidBit
    }

    private fun analogPortion(mode: TriggerMode): TriggerMode = when (mode) {
        TriggerMode.ANALOG_LEFT, TriggerMode.ANALOG_LEFT_AND_L2 -> TriggerMode.ANALOG_LEFT
        TriggerMode.ANALOG_RIGHT, TriggerMode.ANALOG_RIGHT_AND_R2 -> TriggerMode.ANALOG_RIGHT
        else -> TriggerMode.OFF
    }

    private fun sanitize(value: Float): Float {
        if (value.isNaN()) return 0f
        return value.coerceIn(0f, 1f)
    }

    private const val CLICK = 0.12f
    private const val PREFS = "retroidpad"
    private const val KEY_BUTTONS = "buttonMap"
    private const val KEY_LEFT = "triggerLeft"
    private const val KEY_RIGHT = "triggerRight"
    private const val KEY_TRIGGER_ORDER = "triggerOrderFixed"
}

data class MappedControls(
    val buttons: Int,
    val leftTrigger: Float,
    val rightTrigger: Float,
)
