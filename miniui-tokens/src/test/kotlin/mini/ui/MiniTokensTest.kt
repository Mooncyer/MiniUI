package mini.ui

import kotlin.math.pow
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniTokensTest {
    @Test fun textContrastOnPageAndSurface() {
        for (tokens in listOf(MiniTokens.Dark, MiniTokens.Light)) {
            val c = tokens.colors
            for (background in listOf(c.background, c.surface)) {
                for (foreground in listOf(c.onBackground, c.onSurface, c.muted, c.accent, c.danger)) {
                    assertTrue("text contrast: $foreground on $background", contrast(foreground, background) >= 4.5)
                    assertTrue(contrast(foreground, over(c.neutralRipple, background)) >= 4.5)
                }
                assertTrue(contrast(c.outline, background) >= 3)
                assertTrue(contrast(c.focus, background) >= 3)
            }
            assertTrue(contrast(c.onAccent, c.accent) >= 4.5)
            assertTrue(contrast(c.onAccent, over(c.pressOverlay, c.accent)) >= 4.5)
        }
    }

    @Test fun gradientRemainsLegibleAcrossStopsAndPressedState() {
        assertNull(MiniTokens.Light.gradient)
        val dark = MiniTokens.Dark
        val gradient = checkNotNull(dark.gradient)
        assertEquals(120f, gradient.angleDegrees, 0f)
        assertEquals(dark.colors.accent, gradient.startColor)
        for (step in 0..100) {
            val background = blend(gradient.startColor, gradient.endColor, step / 100.0)
            assertTrue(contrast(dark.colors.onAccent, background) >= 4.5)
            assertTrue(contrast(dark.colors.onAccent, over(dark.colors.pressOverlay, background)) >= 4.5)
        }
    }

    @Test fun watchWidthAndFontScaleBoundaries() {
        assertEquals(2, MiniLayout.columns(200f - 24f, 1.3f, false))
        assertEquals(1, MiniLayout.columns(175.99f, 1f, false))
        assertEquals(1, MiniLayout.columns(176f, 1.3001f, false))
        assertEquals(1, MiniLayout.columns(240f, 1f, true))
        assertEquals(1, MiniLayout.columns(240f, 2f, false))
        assertEquals(1, MiniLayout.columns(Float.NaN, 1f, false))
    }

    @Test fun exportedSchemaUsesStableRoleNamesAndUnits() {
        val result = TokenExport.render()
        for (part in listOf(
            "\"schemaVersion\": 1", "\"colorFormat\": \"#AARRGGBB\"", "\"dimensionsDp\"", "\"textSp\"",
            "\"touchMin\": 48", "\"title\": 20", "\"angleDegreesCss\": 120.0", "\"#FFA1C4FD\"",
            "\"#FFC2E9FB\"", "\"light\": null", "\"roundHorizontal\": 14",
        )) assertTrue("Missing $part", result.contains(part))
    }

    private fun channel(value: Int, shift: Int) = value ushr shift and 255
    private fun blend(first: Int, second: Int, fraction: Double): Int {
        var color = 0xFF000000.toInt()
        for (shift in listOf(0, 8, 16)) {
            val component = (channel(first, shift) * (1 - fraction) + channel(second, shift) * fraction).roundToInt()
            color = color or (component shl shift)
        }
        return color
    }

    private fun over(overlay: Int, background: Int) = blend(background, overlay, channel(overlay, 24) / 255.0)
    private fun contrast(a: Int, b: Int): Double {
        fun luminance(rgb: Int): Double {
            fun linear(shift: Int): Double {
                val s = channel(rgb, shift) / 255.0
                return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
        }
        val aa = luminance(a)
        val bb = luminance(b)
        return (maxOf(aa, bb) + .05) / (minOf(aa, bb) + .05)
    }
}
