package io.github.smicca.lector.feature.main.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedStepTest {

    @Test
    fun stepsByFiveHundredthsInBothDirections() {
        assertEquals(1.05f, SpeedStep.increase(1.00f), 0f)
        assertEquals(0.95f, SpeedStep.decrease(1.00f), 0f)
        assertEquals(1.30f, SpeedStep.increase(1.25f), 0f)
        assertEquals(0.70f, SpeedStep.decrease(0.75f), 0f)
    }

    @Test
    fun resultsLandExactlyOnPresets() {
        var speed = 0.5f
        repeat(5) { speed = SpeedStep.increase(speed) }
        assertEquals(0.75f, speed, 0f)
        repeat(5) { speed = SpeedStep.increase(speed) }
        assertEquals(1.00f, speed, 0f)
        repeat(10) { speed = SpeedStep.increase(speed) }
        assertEquals(1.50f, speed, 0f)
    }

    @Test
    fun roundsAccumulatedFloatErrorToTwoDecimals() {
        // 1.1f from the slider is stored as 1.10000002f.
        assertEquals(1.15f, SpeedStep.increase(1.1f), 0f)
        assertEquals(1.05f, SpeedStep.decrease(1.1f), 0f)
        assertEquals(1.10f, SpeedStep.increase(1.0499999f), 0f)
    }

    @Test
    fun snapsOffGridValuesToTheNextGridPoint() {
        assertEquals(1.10f, SpeedStep.increase(1.07f), 0f)
        assertEquals(1.05f, SpeedStep.decrease(1.07f), 0f)
    }

    @Test
    fun clampsToSupportedRange() {
        assertEquals(0.5f, SpeedStep.decrease(0.5f), 0f)
        assertEquals(2.0f, SpeedStep.increase(2.0f), 0f)
        assertEquals(2.0f, SpeedStep.increase(1.98f), 0f)
        assertEquals(0.5f, SpeedStep.decrease(0.52f), 0f)
    }

    @Test
    fun reportsWhenStepsAreAvailable() {
        assertFalse(SpeedStep.canDecrease(0.5f))
        assertTrue(SpeedStep.canIncrease(0.5f))
        assertTrue(SpeedStep.canDecrease(2.0f))
        assertFalse(SpeedStep.canIncrease(2.0f))
        assertTrue(SpeedStep.canDecrease(0.55f))
        assertTrue(SpeedStep.canIncrease(1.95f))
    }

    @Test
    fun sliderValuesKeepTenthPrecision() {
        assertEquals(1.0f, SpeedStep.fromSlider(1.04f), 0f)
        assertEquals(1.1f, SpeedStep.fromSlider(1.06f), 0f)
        assertEquals(0.5f, SpeedStep.fromSlider(0.5f), 0f)
        assertEquals(2.0f, SpeedStep.fromSlider(1.97f), 0f)
    }
}
