package com.example.retropad

import android.content.Context
import kotlin.math.sqrt

data class StickSample(
    val lx: Float,
    val ly: Float,
    val rx: Float,
    val ry: Float,
)

object StickProcessor {
    @Volatile var deadzone = 0.18f
    @Volatile var invertLX = false
    @Volatile var invertLY = true
    @Volatile var invertRX = false
    @Volatile var invertRY = false
    @Volatile var swapSticks = false

    @Volatile var centerLX = 0f
    @Volatile var centerLY = 0f
    @Volatile var centerRX = 0f
    @Volatile var centerRY = 0f

    private val sampleLock = Any()
    private var latestLX = 0f
    private var latestLY = 0f
    private var latestRX = 0f
    private var latestRY = 0f
    private var hasSample = false

    fun process(rawX: Float, rawY: Float, isLeft: Boolean): Pair<Float, Float> {
        var x = applyCenter(rawX, if (isLeft) centerLX else centerRX)
        var y = applyCenter(rawY, if (isLeft) centerLY else centerRY)

        val mag = sqrt(x * x + y * y)
        if (mag == 0f || mag < deadzone) {
            x = 0f
            y = 0f
        } else {
            val scale = ((mag - deadzone) / (1f - deadzone).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
            x = (x / mag) * scale
            y = (y / mag) * scale
        }

        if (isLeft) {
            if (invertLX) x = -x
            if (invertLY) y = -y
        } else {
            if (invertRX) x = -x
            if (invertRY) y = -y
        }

        return x.coerceIn(-1f, 1f) to y.coerceIn(-1f, 1f)
    }

    fun noteRaw(lx: Float, ly: Float, rx: Float, ry: Float) {
        synchronized(sampleLock) {
            latestLX = lx
            latestLY = ly
            latestRX = rx
            latestRY = ry
            hasSample = true
        }
    }

    /** Uses the latest raw stick position as the center. Returns false if none has been read. */
    fun centerFromLatest(): Boolean {
        synchronized(sampleLock) {
            if (!hasSample) return false
            centerLX = latestLX.coerceIn(-0.9f, 0.9f)
            centerLY = latestLY.coerceIn(-0.9f, 0.9f)
            centerRX = latestRX.coerceIn(-0.9f, 0.9f)
            centerRY = latestRY.coerceIn(-0.9f, 0.9f)
            return true
        }
    }

    fun latestSample(): StickSample? {
        synchronized(sampleLock) {
            if (!hasSample) return null
            return StickSample(latestLX, latestLY, latestRX, latestRY)
        }
    }

    fun load(context: Context) {
        val p = context.getSharedPreferences("retroidpad", Context.MODE_PRIVATE)
        deadzone = p.getFloat("deadzone", 0.18f).coerceIn(0f, 0.4f)
        invertLX = p.getBoolean("invertLX", false)
        invertLY = p.getBoolean("invertLY", true)
        invertRX = p.getBoolean("invertRX", false)
        invertRY = p.getBoolean("invertRY", false)
        swapSticks = p.getBoolean("swapSticks", false)
        centerLX = p.getFloat("centerLX", 0f).finiteCenter()
        centerLY = p.getFloat("centerLY", 0f).finiteCenter()
        centerRX = p.getFloat("centerRX", 0f).finiteCenter()
        centerRY = p.getFloat("centerRY", 0f).finiteCenter()
    }

    fun save(context: Context) {
        context.getSharedPreferences("retroidpad", Context.MODE_PRIVATE).edit().apply {
            putFloat("deadzone", deadzone)
            putBoolean("invertLX", invertLX)
            putBoolean("invertLY", invertLY)
            putBoolean("invertRX", invertRX)
            putBoolean("invertRY", invertRY)
            putBoolean("swapSticks", swapSticks)
            putFloat("centerLX", centerLX)
            putFloat("centerLY", centerLY)
            putFloat("centerRX", centerRX)
            putFloat("centerRY", centerRY)
            apply()
        }
    }

    internal fun resetForTests() {
        deadzone = 0.18f
        invertLX = false
        invertLY = true
        invertRX = false
        invertRY = false
        swapSticks = false
        centerLX = 0f
        centerLY = 0f
        centerRX = 0f
        centerRY = 0f
        synchronized(sampleLock) {
            latestLX = 0f
            latestLY = 0f
            latestRX = 0f
            latestRY = 0f
            hasSample = false
        }
    }

    private fun applyCenter(raw: Float, center: Float): Float {
        val shifted = raw - center
        val range = if (shifted >= 0f) 1f - center else 1f + center
        if (range < 0.05f) return 0f
        return (shifted / range).coerceIn(-1f, 1f)
    }
}

private fun Float.finiteCenter(): Float {
    if (!isFinite()) return 0f
    return coerceIn(-0.9f, 0.9f)
}
