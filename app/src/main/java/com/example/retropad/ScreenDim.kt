package com.example.retropad

import android.content.Context

/**
 * Turns the Pocket display black after the screen is left alone.
 * Gamepad keys and sticks are not activity: the player is looking at the Mac.
 * A touch wakes the display and restarts the timer.
 */
object ScreenDim {
    const val MIN_SECONDS = 5
    const val MAX_SECONDS = 60
    const val DEFAULT_SECONDS = 60

    /** Timeout shipped before 1.7. Only this exact saved value moves to [DEFAULT_SECONDS]. */
    internal const val PREVIOUS_DEFAULT_SECONDS = 15

    @Volatile var enabled: Boolean = true
    @Volatile var seconds: Int = DEFAULT_SECONDS

    /** Main-thread callback after [save]. The activity reschedules or wakes. */
    var listener: (() -> Unit)? = null

    fun clampSeconds(value: Int): Int = value.coerceIn(MIN_SECONDS, MAX_SECONDS)

    /**
     * A saved value other than the old 15-second default is a choice and stays.
     * The move happens once, so choosing 15 seconds later is kept.
     */
    internal fun secondsAfterDefaultChange(stored: Int, migrated: Boolean): Int {
        val chosen = if (!migrated && stored == PREVIOUS_DEFAULT_SECONDS) {
            DEFAULT_SECONDS
        } else {
            stored
        }
        return clampSeconds(chosen)
    }

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = prefs.getBoolean(KEY_ENABLED, true)
        val migrated = prefs.getBoolean(KEY_MIGRATED, false)
        seconds = secondsAfterDefaultChange(
            stored = prefs.getInt(KEY_SECONDS, DEFAULT_SECONDS),
            migrated = migrated,
        )
        if (!migrated) {
            prefs.edit().apply {
                putBoolean(KEY_MIGRATED, true)
                putInt(KEY_SECONDS, seconds)
                apply()
            }
        }
    }

    fun save(context: Context) {
        seconds = clampSeconds(seconds)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putBoolean(KEY_ENABLED, enabled)
            putInt(KEY_SECONDS, seconds)
            apply()
        }
        listener?.invoke()
    }

    private const val PREFS = "retroidpad"
    private const val KEY_ENABLED = "screenDimEnabled"
    private const val KEY_SECONDS = "screenDimSeconds"
    private const val KEY_MIGRATED = "screenDimDefault60"
}
