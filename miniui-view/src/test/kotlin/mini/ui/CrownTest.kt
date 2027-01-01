package mini.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CrownTest {
    @Test fun verticalDeltaRespectsModeAndNeverFallsBackToHorizontal() {
        assertEquals(2f, CrownAxes.verticalDelta(CrownMode.STANDARD, 2f, 4f, isRotaryEncoder = true), 0f)
        assertEquals(-4f, CrownAxes.verticalDelta(CrownMode.STANDARD, Float.NaN, -4f, isRotaryEncoder = true), 0f)
        // 非 SOURCE_ROTARY_ENCODER 不得读取通用 AXIS_SCROLL。
        assertEquals(0f, CrownAxes.verticalDelta(CrownMode.STANDARD, 0f, -4f, isRotaryEncoder = false), 0f)
        assertEquals(0f, CrownAxes.verticalDelta(CrownMode.STANDARD, Float.POSITIVE_INFINITY, 0f, isRotaryEncoder = true), 0f)

        assertEquals(3f, CrownAxes.verticalDelta(CrownMode.VERTICAL_WHEEL, 3f, 5f, isRotaryEncoder = true), 0f)
        assertEquals(0f, CrownAxes.verticalDelta(CrownMode.VERTICAL_WHEEL, 0f, 5f, isRotaryEncoder = true), 0f)

        assertEquals(0f, CrownAxes.verticalDelta(CrownMode.ROTARY_ENCODER, 3f, 5f, isRotaryEncoder = false), 0f)
        assertEquals(0f, CrownAxes.verticalDelta(CrownMode.ROTARY_ENCODER, 3f, 0f, isRotaryEncoder = true), 0f)
        assertEquals(-5f, CrownAxes.verticalDelta(CrownMode.ROTARY_ENCODER, 3f, -5f, isRotaryEncoder = true), 0f)
    }

    @Test fun fractionsDirectionAndPeekCommitWorkWithoutDrift() {
        val wheel = CrownAccumulator(4f)
        val first = wheel.peekAndAccumulate(0.0625f) // -0.25px (向上滚动方向 -1)
        assertEquals(0, first.pixels)
        assertEquals(-1, first.scrollDirection)
        // 两次 -0.25 -> -0.50（Math.round(-0.5) == 0），第三次 -0.75 -> -1。
        val second = wheel.peekAndAccumulate(0.0625f)
        assertEquals(0, second.pixels)
        assertEquals(-1, second.scrollDirection)
        val third = wheel.peekAndAccumulate(0.0625f)
        assertEquals(-1, third.pixels)
        assertEquals(-1, third.scrollDirection)
        wheel.commit(third.pixels) // 余量为 +0.25
        // 三次反向 +0.25 -> +0.50, +0.75, +1.00（Math.round(0.5) == 1，两次即达 +1）。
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
