package io.github.smicca.lector.feature.main.presentation

import kotlin.math.roundToInt

/**
 * Speed arithmetic for the Listen screen controls. Works in whole hundredths so stepped values
 * land exactly on the presets instead of drifting through float error.
 */
object SpeedStep {
    const val MIN = 0.5f
    const val MAX = 2.0f
    private const val MIN_HUNDREDTHS = 50
    private const val MAX_HUNDREDTHS = 200
    private const val STEP_HUNDREDTHS = 5

    private fun hundredths(speed: Float) = (speed * 100).roundToInt()

    private fun fromHundredths(value: Int) = value.coerceIn(MIN_HUNDREDTHS, MAX_HUNDREDTHS) / 100f

    /** Next 0.05x grid point above [speed], clamped to [MAX]. */
    fun increase(speed: Float): Float =
        fromHundredths((Math.floorDiv(hundredths(speed), STEP_HUNDREDTHS) + 1) * STEP_HUNDREDTHS)

    /** Next 0.05x grid point below [speed], clamped to [MIN]. */
    fun decrease(speed: Float): Float =
        fromHundredths((Math.floorDiv(hundredths(speed) + STEP_HUNDREDTHS - 1, STEP_HUNDREDTHS) - 1) * STEP_HUNDREDTHS)

    fun canIncrease(speed: Float) = hundredths(speed) < MAX_HUNDREDTHS

    fun canDecrease(speed: Float) = hundredths(speed) > MIN_HUNDREDTHS

    /** Slider drags keep the original 0.1x precision. */
    fun fromSlider(value: Float): Float = ((value * 10).roundToInt() / 10f).coerceIn(MIN, MAX)
}
