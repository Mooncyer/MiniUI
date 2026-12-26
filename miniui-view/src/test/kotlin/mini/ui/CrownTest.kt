package mini.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CrownTest {
    @Test fun firstFiniteNonzeroAxisWins() {
        assertEquals(2f, CrownAxes.first(2f, 4f, 6f), 0f)
        assertEquals(-4f, CrownAxes.first(Float.NaN, -4f, 6f), 0f)
        assertEquals(6f, CrownAxes.first(-0f, Float.POSITIVE_INFINITY, 6f), 0f)
        assertEquals(6f, CrownAxes.first(Float.NEGATIVE_INFINITY, 0f, 6f), 0f)
        assertEquals(0f, CrownAxes.first(0f, 0f, Float.NaN), 0f)
    }

    @Test fun fractionsAndDirectionAccumulateWithoutDrift() {
        val wheel = CrownAccumulator(4f)
        assertEquals(0, wheel.scrollPixels(0.0625f))
        assertEquals(-1, wheel.scrollPixels(0.0625f))
        assertEquals(1, (1..3).sumOf { wheel.scrollPixels(-0.0625f) })
    }

    @Test fun changeOrResetDropsRemainder() {
        val wheel = CrownAccumulator(4f)
        wheel.scrollPixels(0.0625f)
        wheel.pixelsPerUnit = 2f
        assertEquals(0, wheel.scrollPixels(0.125f))
        wheel.reset()
        assertEquals(0, wheel.scrollPixels(0.125f))
    }

    @Test fun unusualMagnitudeCannotWrapSign() {
        val wheel = CrownAccumulator(Float.MAX_VALUE)
        assertEquals(-Int.MAX_VALUE, wheel.scrollPixels(Float.MAX_VALUE))
        assertEquals(Int.MAX_VALUE, wheel.scrollPixels(-Float.MAX_VALUE))
        assertEquals(0, wheel.scrollPixels(Float.NaN))
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroSensitivityIsRejected() { CrownAccumulator(0f) }

    @Test(expected = IllegalArgumentException::class)
    fun negativeSensitivityIsRejected() { CrownAccumulator(-1f) }

    @Test(expected = IllegalArgumentException::class)
    fun nanSensitivityIsRejected() { CrownAccumulator(Float.NaN) }

    @Test(expected = IllegalArgumentException::class)
    fun infiniteSensitivitySetterIsRejected() {
        val wheel = CrownAccumulator(2f)
        wheel.pixelsPerUnit = Float.POSITIVE_INFINITY
    }
}
