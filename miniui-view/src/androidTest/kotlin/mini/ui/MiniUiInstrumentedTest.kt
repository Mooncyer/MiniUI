package mini.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Insets
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.SeekBar
import kotlin.math.abs
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MiniUiInstrumentedTest {
    @Test fun roundPageUsesMeasuredShortSideAndNewInsets() = onMain { base ->
        val context = configured(base, round = true)
        val page = MiniUi(context).page()
        val side = context.dp(200)
        size(page, side, context.dp(250))
        assertEquals(percent(side, 14), page.paddingLeft)
        assertEquals(percent(side, 16), page.paddingTop)
        assertEquals(percent(side, 14), page.paddingRight)
        assertEquals(percent(side, 16), page.paddingBottom)
        if (Build.VERSION.SDK_INT >= 30) {
            val insetLeft = context.dp(40)
            val imeBottom = context.dp(100)
            val insets = WindowInsets.Builder()
                .setInsets(WindowInsets.Type.systemBars(), Insets.of(insetLeft, 0, 0, 0))
                .setVisible(WindowInsets.Type.systemBars(), true)
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, imeBottom))
                .setVisible(WindowInsets.Type.ime(), true)
                .build()
            val remaining = page.dispatchApplyWindowInsets(insets)
            size(page, side, context.dp(250))
            assertEquals(insetLeft, page.paddingLeft)
            assertEquals(percent(side, 16), page.paddingBottom)
            assertEquals(Insets.NONE, remaining.getInsets(WindowInsets.Type.systemBars()))
            assertEquals(imeBottom, remaining.getInsets(WindowInsets.Type.ime()).bottom)
        }
    }

    @Test fun controlsMeasureAt200DpAndRespectLargerFonts() = onMain { base ->
        val normal = configured(base, round = false, scale = 1f)
        val large = configured(base, round = false, scale = 2f)
        val normalUi = MiniUi(normal)
        val largeUi = MiniUi(large)
        val title = "A longer preference that must wrap on a watch"
        val subtitle = "Secondary information"
        val min = large.dp(48)
        val width = large.dp(176)
        val largeRow = largeUi.row(title, subtitle) {}
        val normalRow = normalUi.row(title, subtitle) {}
        val icon = largeUi.iconButton(ColorDrawable(Color.WHITE), "Settings") {}
        listOf(largeRow, normalRow, icon, largeUi.button("Confirm long action") {},
            largeUi.switchRow("Show details", true) {}, largeUi.mediaCard()).forEach {
            size(it, width)
            assertTrue(it.measuredHeight >= min)
        }
        assertTrue(largeRow.measuredHeight > normalRow.measuredHeight)
        assertEquals("$title\n$subtitle", largeRow.contentDescription.toString())
        assertEquals("Settings", icon.contentDescription.toString())
    }

    @Test fun programmaticUpdatesDoNotNotifyAndNativeActionsDo() = onMain { base ->
        val ui = MiniUi(base)
        val switchValues = mutableListOf<Boolean>()
        val switch = ui.switchRow("Enabled", false, switchValues::add)
        switch.isChecked = true
        assertTrue(switchValues.isEmpty())
        switch.performClick()
        assertEquals(listOf(false), switchValues)
        assertEquals("android.widget.Switch", switch.accessibilityClassName.toString())

        val selected = mutableListOf<Int>()
        val radios = ui.radioGroup(listOf("Dark", "Light"), 0, selected::add)
        radios.selectedIndex = 1
        assertTrue(selected.isEmpty())
        (radios.getChildAt(0) as RadioButton).performClick()
        assertEquals(listOf(0), selected)
        assertTrue((radios.getChildAt(0) as RadioButton).isChecked)
        radios.selectedIndex = -1
        assertEquals(-1, radios.selectedIndex)
        assertEquals(listOf(0), selected)

        val values = mutableListOf<Int>()
        val seek = ui.seekRow("Level", -3..4, 0, { "$it%" }, values::add)
        assertEquals(0, seek.value)
        seek.value = -50
        assertEquals(-3, seek.value)
        assertTrue(values.isEmpty())
        val slider = seek.getChildAt(1) as SeekBar
        assertEquals(7, slider.max)
        val right = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(slider.onKeyDown(right.keyCode, right))
        assertEquals(listOf(-2), values)
        if (Build.VERSION.SDK_INT >= 30) assertEquals("-2%", slider.stateDescription.toString())
        seek.isEnabled = false
        assertFalse(slider.isEnabled)
    }

    @Test fun mediaRebindReplacesImageAndCallback() = onMain { base ->
        val card = MiniUi(base).mediaCard()
        val calls = mutableListOf<String>()
        card.bind("First", ColorDrawable(Color.RED)) { calls.add("first") }
        card.bind("Second", ColorDrawable(Color.BLUE)) { calls.add("second") }
        card.performClick()
        assertEquals(listOf("second"), calls)
        assertEquals("Second", card.contentDescription.toString())
        assertEquals(Color.BLUE, ((card.getChildAt(0) as ImageView).drawable as ColorDrawable).color)
        card.bind("No image or action")
        assertNull((card.getChildAt(0) as ImageView).drawable)
        assertFalse(card.isClickable)
        assertFalse(card.isFocusable)
    }

    @Test fun iceGradientIsDarkPrimaryOptInOnly() = onMain { base ->
        val dark = MiniUi(base)
        val light = MiniUi(base, MiniTokens.Light)
        val gradient = colors(dark.button("", useGradient = true) {})
        assertNearColor(Color.rgb(0xA1, 0xC4, 0xFD), gradient.first)
        assertNearColor(Color.rgb(0xC2, 0xE9, 0xFB), gradient.second)
        val primary = dark.button("") {}
        val accent = MiniTokens.Dark.colors.accent
        val surface = MiniTokens.Dark.colors.surface
        assertTrue(primary.isEnabled)
        val primaryColors = colors(primary)
        val ripple = primary.background as android.graphics.drawable.RippleDrawable
        val fill = ripple.getDrawable(0) as android.graphics.drawable.GradientDrawable
        assertEquals("view=${primary.drawableState.toList()} ripple=${ripple.state.toList()} fill=${fill.state.toList()} color=${fill.color}",
            accent to accent, primaryColors)
        primary.isEnabled = false
        assertEquals(surface to surface, colors(primary))
        primary.isEnabled = true
        assertEquals(accent to accent, colors(primary))
        val secondary = colors(dark.button("", MiniButtonStyle.SECONDARY, useGradient = true) {})
        val lightFallback = colors(light.button("", useGradient = true) {})
        assertEquals(surface to surface, secondary)
        assertEquals(MiniTokens.Light.colors.accent to MiniTokens.Light.colors.accent, lightFallback)
    }

    private fun size(view: View, width: Int, height: Int? = null) {
        val widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
        val heightSpec = if (height == null) 0 else View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        view.measure(widthSpec, heightSpec)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    private fun colors(view: View): Pair<Int, Int> {
        val width = view.context.dp(140)
        val height = view.context.dp(48)
        size(view, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val offset = view.context.dp(7)
        val result = bitmap.getPixel(offset, offset) to bitmap.getPixel(width - 1 - offset, height - 1 - offset)
        bitmap.recycle()
        return result
    }

    private fun assertNearColor(expected: Int, actual: Int) {
        assertEquals(255, Color.alpha(actual))
        val maximumDelta = maxOf(abs(Color.red(expected) - Color.red(actual)),
            abs(Color.green(expected) - Color.green(actual)), abs(Color.blue(expected) - Color.blue(actual)))
        assertTrue("Expected a color near #${Integer.toHexString(expected)}, got #${Integer.toHexString(actual)}", maximumDelta <= 5)
    }

    private fun configured(base: Context, round: Boolean, scale: Float = 1f): Context {
        val config = Configuration(base.resources.configuration).apply {
            screenLayout = (screenLayout and Configuration.SCREENLAYOUT_ROUND_MASK.inv()) or
                if (round) Configuration.SCREENLAYOUT_ROUND_YES else Configuration.SCREENLAYOUT_ROUND_NO
            fontScale = scale
        }
        return ContextThemeWrapper(base.createConfigurationContext(config), android.R.style.Theme_Material_NoActionBar)
    }

    private fun onMain(block: (Context) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var result: Result<Unit>? = null
        instrumentation.runOnMainSync { result = runCatching { block(instrumentation.targetContext) } }
        checkNotNull(result).getOrThrow()
    }
}
