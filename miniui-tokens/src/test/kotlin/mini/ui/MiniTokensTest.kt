package mini.ui

import kotlin.math.pow
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
            // 无描边卡片弹窗：升阶取消按钮与 surface 需可区分，且实色危险按钮需保证文字可读。
            assertNotEquals(c.background, c.surface)
            val dialogCancel = over(c.neutralRipple, c.surface)
            assertTrue("dialog cancel surface contrast on surface", contrast(dialogCancel, c.surface) >= 1.2)
            for (foreground in listOf(c.onSurface, c.muted, c.danger)) {
                assertTrue("dialog cancel text contrast", contrast(foreground, dialogCancel) >= 4.5)
            }
            assertTrue(contrast(c.focus, dialogCancel) >= 3)
            assertTrue(contrast(c.onAccent, c.danger) >= 4.5)
            assertTrue(contrast(c.onAccent, over(c.pressOverlay, c.danger)) >= 4.5)
            assertTrue(contrast(c.danger, c.surface) >= 4.5)
            val disabledTrack = over((c.outline and 0x00FFFFFF) or (0x61 shl 24), c.surface)
            assertTrue(contrast(c.muted, disabledTrack) >= 3)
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
        assertEquals(1, MiniLayout.columns(Float.POSITIVE_INFINITY, 1f, false))
        assertEquals(1, MiniLayout.columns(-100f, 1f, false))
        assertEquals(1, MiniLayout.columns(200f, 0f, false))
        assertEquals(1, MiniLayout.columns(200f, -1f, false))
    }

    @Test(expected = IllegalArgumentException::class)
    fun gradientRejectsNanAngle() { MiniGradient(Float.NaN, 0xFF000000.toInt(), 0xFFFFFFFF.toInt()) }

    @Test(expected = IllegalArgumentException::class)
    fun gradientRejectsInfiniteAngle() { MiniGradient(Float.POSITIVE_INFINITY, 0xFF000000.toInt(), 0xFFFFFFFF.toInt()) }

    @Test(expected = IllegalArgumentException::class)
    fun dimensionsRejectInvalidTouchTarget() { MiniDimensions(touchMin = 0) }

    @Test(expected = IllegalArgumentException::class)
    fun dimensionsRejectExcessiveRoundMargin() { MiniDimensions(roundHorizontalPercent = 50) }

    @Test(expected = IllegalArgumentException::class)
    fun dimensionsRejectNegativeSpacing() { MiniDimensions(spaceSm = -1) }

    @Test(expected = IllegalArgumentException::class)
    fun easingRejectsOutOfRangeX() { MiniEasing(1.1f, 0f, 0.5f, 1f) }

    @Test(expected = IllegalArgumentException::class)
    fun easingRejectsNanControlPoint() { MiniEasing(0.2f, Float.NaN, 0f, 1f) }

    @Test(expected = IllegalArgumentException::class)
    fun motionRejectsNegativeDuration() { MiniMotion(pageExitMs = -1) }

    @Test(expected = IllegalArgumentException::class)
    fun motionRejectsInvalidAlpha() { MiniMotion(enterStartAlpha = 1.2f) }

    @Test(expected = IllegalArgumentException::class)
    fun motionRejectsZeroScale() { MiniMotion(dialogEnterScale = 0f) }

    @Test(expected = IllegalArgumentException::class)
    fun motionRejectsExcessivePressScale() { MiniMotion(pressScale = 1.05f) }

    @Test(expected = IllegalArgumentException::class)
    fun motionRejectsInvalidDim() { MiniMotion(dialogDimLight = -0.1f) }

    @Test fun exportedSchemaIsValidJsonWithStableRolesAndUnits() {
        val raw = TokenExport.render()
        @Suppress("UNCHECKED_CAST")
        val root = StrictJsonParser(raw).parse() as Map<String, Any?>
        assertEquals(2.0, root["schemaVersion"])
        assertEquals("#AARRGGBB", root["colorFormat"])
        val hexPattern = Regex("^#[0-9A-F]{8}$")
        val expectedRoles = setOf(
            "background", "surface", "onBackground", "onSurface", "muted", "accent",
            "onAccent", "outline", "focus", "danger", "pressOverlay", "neutralRipple",
        )
        for (theme in listOf("dark", "light")) {
            @Suppress("UNCHECKED_CAST")
            val colors = root[theme] as Map<String, Any?>
            assertEquals(expectedRoles, colors.keys)
            colors.values.forEach { value ->
                assertTrue("Expected ARGB hex, got $value", value is String && hexPattern.matches(value))
            }
        }
        @Suppress("UNCHECKED_CAST")
        val dims = root["dimensionsDp"] as Map<String, Any?>
        assertEquals(48.0, dims["touchMin"])
        @Suppress("UNCHECKED_CAST")
        val text = root["textSp"] as Map<String, Any?>
        assertEquals(20.0, text["title"])
        @Suppress("UNCHECKED_CAST")
        val safe = root["safeMarginPercent"] as Map<String, Any?>
        assertEquals(14.0, safe["roundHorizontal"])
        @Suppress("UNCHECKED_CAST")
        val motion = root["motion"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val durations = motion["durationsMs"] as Map<String, Any?>
        assertEquals(200.0, durations["pageEnter"])
        assertEquals(155.0, durations["pageExit"])
        assertEquals(45.0, durations["minSettle"])
        assertEquals(160.0, durations["dialogEnter"])
        assertEquals(120.0, durations["dialogExit"])
        assertEquals(140.0, durations["stateFade"])
        @Suppress("UNCHECKED_CAST")
        val offsets = motion["offsetsDp"] as Map<String, Any?>
        assertEquals(8.0, offsets["enter"])
        @Suppress("UNCHECKED_CAST")
        val alpha = motion["alpha"] as Map<String, Any?>
        assertEquals(0.92, alpha["enterStart"] as Double, 0.0001)
        @Suppress("UNCHECKED_CAST")
        val scale = motion["scale"] as Map<String, Any?>
        assertEquals(0.95, scale["dialogEnter"] as Double, 0.0001)
        assertEquals(0.97, scale["press"] as Double, 0.0001)
        @Suppress("UNCHECKED_CAST")
        val dialogDim = motion["dialogDim"] as Map<String, Any?>
        assertEquals(0.72, dialogDim["dark"] as Double, 0.0001)
        assertEquals(0.50, dialogDim["light"] as Double, 0.0001)
        @Suppress("UNCHECKED_CAST")
        val easings = motion["easings"] as Map<String, Any?>
        assertEquals(setOf("standard", "enter", "exit"), easings.keys)
        for (name in listOf("standard", "enter", "exit")) {
            @Suppress("UNCHECKED_CAST")
            val curve = easings[name] as Map<String, Any?>
            assertEquals(setOf("x1", "y1", "x2", "y2"), curve.keys)
        }
        @Suppress("UNCHECKED_CAST")
        val gradients = root["primaryGradient"] as Map<String, Any?>
        assertNull(gradients["light"])
        @Suppress("UNCHECKED_CAST")
        val darkGradient = gradients["dark"] as Map<String, Any?>
        assertEquals(120.0, darkGradient["angleDegreesCss"])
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

    private class StrictJsonParser(private val text: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            require(pos == text.length) { "Unexpected trailing content at index $pos" }
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            require(pos < text.length) { "Unexpected end of JSON" }
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                'n' -> { expect("null"); null }
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect("{")
            skipWhitespace()
            val result = linkedMapOf<String, Any?>()
            if (peek() == '}') { pos++; return result }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(":")
                result[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> { pos++; return result }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect("[")
            skipWhitespace()
            val result = mutableListOf<Any?>()
            if (peek() == ']') { pos++; return result }
            while (true) {
                result.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> { pos++; return result }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            expect("\"")
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    require(pos < text.length) { "Incomplete escape" }
                    sb.append(text[pos++])
                } else sb.append(ch)
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNumber(): Double {
            val start = pos
            if (peek() == '-') pos++
            while (pos < text.length && text[pos] in "0123456789.eE+-") pos++
            require(pos > start) { "Expected number at index $pos" }
            return text.substring(start, pos).toDouble()
        }

        private fun expect(token: String) {
            require(text.startsWith(token, pos)) { "Expected '$token' at index $pos" }
            pos += token.length
        }

        private fun peek(): Char = if (pos < text.length) text[pos] else '\u0000'
        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }
    }
}
