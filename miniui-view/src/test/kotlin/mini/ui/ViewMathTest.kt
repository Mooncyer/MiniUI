package mini.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewMathTest {
    @Test fun cssZeroDegreesRunsUpAndNinetyRunsRight() {
        val up = gradientLine(100f, 40f, 0f)
        assertEquals(50f, up.x0, 0.001f)
        assertEquals(40f, up.y0, 0.001f)
        assertEquals(50f, up.x1, 0.001f)
        assertEquals(0f, up.y1, 0.001f)
        val right = gradientLine(100f, 40f, 90f)
        assertEquals(0f, right.x0, 0.001f)
        assertEquals(20f, right.y0, 0.001f)
        assertEquals(100f, right.x1, 0.001f)
        assertEquals(20f, right.y1, 0.001f)
    }

    @Test fun css120DegreesProjectsDiagonalCornersThroughCenter() {
        val line = gradientLine(100f, 40f, 120f)
        assertTrue(line.x1 > line.x0 && line.y1 > line.y0)
        assertEquals(50f, (line.x1 + line.x0) / 2f, 0.001f)
        assertEquals(20f, (line.y1 + line.y0) / 2f, 0.001f)
        assertEquals(0.57735f, (line.y1 - line.y0) / (line.x1 - line.x0), 0.001f)
        assertEquals(106.60f, (line.x1 - line.x0) / 0.8660254f, 0.01f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun gradientLineRejectsNanAngle() { gradientLine(100f, 40f, Float.NaN) }

    @Test(expected = IllegalArgumentException::class)
    fun gradientLineRejectsInfiniteAngle() { gradientLine(100f, 40f, Float.NEGATIVE_INFINITY) }

    @Test fun withAlphaClampsBoundsAndPreservesRgb() {
        assertEquals(0x00123456, withAlpha(0xFF123456.toInt(), -5))
        assertEquals(0xFF123456.toInt(), withAlpha(0x11123456, 300))
        assertEquals(0x6164717E, withAlpha(0xFF64717E.toInt(), 0x61))
    }

    @Test fun roundGuttersAt200Dp() {
        assertEquals(28, percent(200, 14))
        assertEquals(32, percent(200, 16))
    }

    @Test fun seekSupportsNegativeValuesAndSingletonRange() {
        assertEquals(12, seekSteps(-5..7))
        assertEquals(0, seekSteps(7..7))
        assertEquals(Int.MAX_VALUE, seekSteps(Int.MIN_VALUE..-1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun seekRejectsEmptyRange() { seekSteps(2..1) }

    @Test(expected = IllegalArgumentException::class)
    fun seekRejectsMoreThanIntMaxSteps() { seekSteps(Int.MIN_VALUE..0) }
}
