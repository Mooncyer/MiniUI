package mini.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Insets
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test fun rectPageAllowsHostListenerToDelegateToOnApplyWindowInsets() = onMain { base ->
        val context = configured(base, round = false)
        val page = MiniUi(context).page()
        var delegated = false
        page.setOnApplyWindowInsetsListener { view, insets ->
            delegated = true
            view.onApplyWindowInsets(insets)
        }
        val side = context.dp(200)
        size(page, side, context.dp(250))
        assertEquals(0, page.paddingLeft)
        assertEquals(context.dp(4), page.paddingTop)
        if (Build.VERSION.SDK_INT >= 30) {
            val insetLeft = context.dp(24)
            val insetTop = context.dp(32)
            val insets = WindowInsets.Builder()
                .setInsets(WindowInsets.Type.systemBars(), Insets.of(insetLeft, insetTop, 0, 0))
                .setVisible(WindowInsets.Type.systemBars(), true)
                .build()
            val remaining = page.dispatchApplyWindowInsets(insets)
            assertTrue(delegated)
            assertEquals(Insets.NONE, remaining.getInsets(WindowInsets.Type.systemBars()))
            size(page, side, context.dp(250))
            assertEquals(insetLeft, page.paddingLeft)
            assertEquals(insetTop, page.paddingTop)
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
        val iconSize = (large.dp(largeUi.tokens.dimensions.touchMin) * 0.75f).roundToInt()
        size(icon, iconSize, iconSize)
        assertEquals(iconSize, icon.measuredWidth)
        assertEquals(iconSize, icon.measuredHeight)
        assertEquals((iconSize - large.dp(24)) / 2, icon.paddingLeft)
        listOf(largeRow, normalRow, largeUi.button("Confirm long action") {},
            largeUi.switchRow("Show details", true) {}, largeUi.mediaCard()).forEach {
            size(it, width)
            assertTrue(it.measuredHeight >= min)
        }
        assertTrue(largeRow.measuredHeight > normalRow.measuredHeight)
        assertEquals("$title\n$subtitle", largeRow.contentDescription.toString())
        assertEquals("Settings", icon.contentDescription.toString())
        if (Build.VERSION.SDK_INT >= 26) assertEquals("Settings", icon.tooltipText.toString())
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
        val dark = radios.getChildAt(0) as RadioButton
        assertEquals(base.dp(MiniTokens.Dark.dimensions.spaceSm), dark.paddingStart)
        val insetIndicator = dark.buttonDrawable as InsetDrawable
        assertEquals(base.dp(MiniTokens.Dark.dimensions.spaceMd), insetIndicator.intrinsicWidth - checkNotNull(insetIndicator.drawable).intrinsicWidth)
        size(dark, base.dp(160), base.dp(48))
        val bitmap = Bitmap.createBitmap(dark.width, dark.height, Bitmap.Config.ARGB_8888)
        dark.draw(Canvas(bitmap))
        bitmap.recycle()
        val indicatorBounds = Rect(checkNotNull(dark.buttonDrawable).bounds)
        assertTrue(!indicatorBounds.isEmpty)
        dark.drawableHotspotChanged(0f, 0f)
        val hotspotBounds = Rect()
        checkNotNull(dark.buttonDrawable).getHotspotBounds(hotspotBounds)
        assertEquals(indicatorBounds, hotspotBounds)
        radios.selectedIndex = 1
        assertTrue(selected.isEmpty())
        (radios.getChildAt(0) as RadioButton).performClick()
        assertEquals(listOf(0), selected)
        assertTrue((radios.getChildAt(0) as RadioButton).isChecked)
        radios.selectedIndex = -1
        assertEquals(-1, radios.selectedIndex)
        assertEquals(listOf(0), selected)
        radios.isEnabled = false
        assertFalse(radios.getChildAt(0).isEnabled)

        val values = mutableListOf<Int>()
        val seek = ui.seekRow("Level", -3..4, 0, { "$it%" }, values::add)
        assertEquals(0, seek.value)
        seek.value = -50
        assertEquals(-3, seek.value)
        assertTrue(values.isEmpty())
        val slider = seek.getChildAt(1) as SeekBar
        assertEquals(7, slider.max)
        val info = AccessibilityNodeInfo.obtain()
        try {
            slider.onInitializeAccessibilityNodeInfo(info)
            assertNotNull(info.rangeInfo)
            assertEquals(-3f, info.rangeInfo.min, 0f)
            assertEquals(4f, info.rangeInfo.max, 0f)
            assertEquals(-3f, info.rangeInfo.current, 0f)
        } finally {
            info.recycle()
        }
        val right = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(slider.onKeyDown(right.keyCode, right))
        assertEquals(listOf(-2), values)
        if (Build.VERSION.SDK_INT >= 30) assertEquals("-2%", slider.stateDescription.toString())
        else assertEquals("Level\n-2%", slider.contentDescription.toString())
        seek.isEnabled = false
        assertFalse(slider.isEnabled)

        val singleton = ui.seekRow("Fixed", 7..7, 7) {}
        assertFalse((singleton.getChildAt(1) as SeekBar).isEnabled)
    }

    @Test fun switchReentrancyGuardAndEmptyRadioGroupWork() = onMain { base ->
        val ui = MiniUi(base)
        val calls = mutableListOf<Boolean>()
        lateinit var guarded: MiniSwitchRow
        guarded = ui.switchRow("Locked", false) { next ->
            calls.add(next)
            guarded.isChecked = false
        }
        guarded.performClick()
        assertEquals(listOf(true), calls)
        assertFalse(guarded.isChecked)

        guarded.isEnabled = false
        assertFalse(guarded.performClick())
        assertEquals(listOf(true), calls)

        val empty = ui.radioGroup(emptyList(), -1) {}
        assertEquals(-1, empty.selectedIndex)
        var threw = false
        try { empty.selectedIndex = 0 } catch (_: IllegalArgumentException) { threw = true }
        assertTrue(threw)
    }

    @Test fun headerStatusRowAndIconActionsWork() = onMain { base ->
        val ui = MiniUi(base)
        var leadingClicks = 0
        var trailingClicks = 0
        val leading = ui.iconButton(ColorDrawable(Color.WHITE), "Back") { leadingClicks++ }
        val trailing = ui.iconButton(ColorDrawable(Color.WHITE), "More") { trailingClicks++ }
        val header = ui.header("Title", action = trailing, leadingAction = leading) as LinearLayout
        assertEquals(3, header.childCount)
        if (Build.VERSION.SDK_INT >= 28) assertTrue(header.getChildAt(1).isAccessibilityHeading)
        assertTrue(leading.performClick())
        assertTrue(trailing.performClick())
        assertEquals(1, leadingClicks)
        assertEquals(1, trailingClicks)

        var rowClicks = 0
        var rowLongClicks = 0
        val row = ui.row("Item", null, onLongClick = { rowLongClicks++; true }) { rowClicks++ }
        assertEquals("Item", row.contentDescription.toString())
        assertTrue(row.performClick())
        assertTrue(row.performLongClick())
        assertEquals(1, rowClicks)
        assertEquals(1, rowLongClicks)

        val loading = ui.status(MiniStatus.LOADING, "Loading", "Please wait") as LinearLayout
        assertTrue(loading.getChildAt(0) is ProgressBar)
        val error = ui.status(MiniStatus.ERROR, "Failed", action = ui.button("Retry") {}) as LinearLayout
        val errorTitle = error.getChildAt(0) as TextView
        assertEquals(MiniTokens.Dark.colors.danger, errorTitle.currentTextColor)
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, errorTitle.accessibilityLiveRegion)
    }

    @Test fun confirmDialogSupportsTonalCardAndFullscreenWithoutStrokes() = onMain { base ->
        val context = configured(base, round = true)
        val darkUi = MiniUi(context, MiniTokens.Dark)
        var confirms = 0
        val dialog = darkUi.confirm("Delete", "Confirm action", "Delete", "Cancel", destructive = true) { confirms++ }
        val window = checkNotNull(dialog.window)
        assertEquals(R.style.MiniUiDialogCardAnim, window.attributes.windowAnimations)
        assertTrue((window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0)
        assertEquals(0.72f, window.attributes.dimAmount, 0.01f)
        val outer = window.decorView.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        val side = context.dp(200)
        size(outer, side, context.dp(200))
        assertEquals(percent(side, 14), outer.paddingLeft)
        assertEquals(percent(side, 16), outer.paddingTop)
        val scroll = outer.getChildAt(0) as ScrollView
        val cardBg = scroll.background as GradientDrawable
        assertEquals(MiniTokens.Dark.colors.surface, cardBg.color?.defaultColor)
        val content = scroll.getChildAt(0) as LinearLayout
        val confirmButton = content.getChildAt(2) as Button
        val cancelButton = content.getChildAt(3) as Button
        val confirmFill = (confirmButton.background as RippleDrawable).getDrawable(0) as GradientDrawable
        val cancelFill = (cancelButton.background as RippleDrawable).getDrawable(0) as GradientDrawable
        assertEquals(MiniTokens.Dark.colors.danger, confirmFill.color?.defaultColor)
        assertEquals(MiniTokens.Dark.colors.onAccent, confirmButton.currentTextColor)
        assertEquals(compositeOver(MiniTokens.Dark.colors.neutralRipple, MiniTokens.Dark.colors.surface), cancelFill.color?.defaultColor)
        assertTrue(confirmButton.performClick())
        assertTrue(confirmButton.performClick())
        assertEquals(1, confirms)

        val lightUi = MiniUi(context, MiniTokens.Light)
        val lightDialog = lightUi.confirm("Reset", "Reset now?", "Reset", "Cancel") {}
        assertEquals(0.50f, checkNotNull(lightDialog.window).attributes.dimAmount, 0.01f)
        val lightScroll = (lightDialog.window!!.decorView.findViewById<ViewGroup>(android.R.id.content)
            .getChildAt(0) as ViewGroup).getChildAt(0) as ScrollView
        assertEquals(MiniTokens.Light.colors.surface, (lightScroll.background as GradientDrawable).color?.defaultColor)
        val lightContent = lightScroll.getChildAt(0) as LinearLayout
        val lightCancelFill = ((lightContent.getChildAt(3) as Button).background as RippleDrawable).getDrawable(0) as GradientDrawable
        assertEquals(compositeOver(MiniTokens.Light.colors.neutralRipple, MiniTokens.Light.colors.surface), lightCancelFill.color?.defaultColor)

        var canceledConfirms = 0
        val fullscreen = darkUi.confirm(
            "Delete",
            "Delete permanently?",
            "Delete",
            "Cancel",
            destructive = true,
            style = MiniConfirmStyle.FULLSCREEN,
        ) { canceledConfirms++ }
        val fullWindow = checkNotNull(fullscreen.window)
        assertEquals(R.style.MiniUiDialogFullscreenAnim, fullWindow.attributes.windowAnimations)
        assertEquals(0, fullWindow.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        assertEquals(MiniTokens.Dark.colors.background, (fullWindow.decorView.background as ColorDrawable).color)
        val fullOuter = fullWindow.decorView.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as MiniPage
        val fullScroll = fullOuter.getChildAt(0) as ScrollView
        assertNull(fullScroll.background)
        val fullContent = fullScroll.getChildAt(0) as LinearLayout
        val fullConfirm = fullContent.getChildAt(2) as Button
        val fullCancel = fullContent.getChildAt(3) as Button
        assertEquals(MiniTokens.Dark.colors.surface, ((fullConfirm.background as RippleDrawable).getDrawable(0) as GradientDrawable).color?.defaultColor)
        assertEquals(MiniTokens.Dark.colors.danger, fullConfirm.currentTextColor)
        assertTrue(fullCancel.performClick())
        assertEquals(0, canceledConfirms)
    }

    @Test fun templatesHeaderSlotRowTextFieldAndDialogWork() = onMain { base ->
        val darkHostLightUi = MiniUi(configured(base, round = false), MiniTokens.Light)
        val column = darkHostLightUi.column(4)
        assertEquals(LinearLayout.SHOW_DIVIDER_MIDDLE, column.showDividers)
        assertEquals(base.dp(4), checkNotNull(column.dividerDrawable).intrinsicHeight)

        var titleClicks = 0
        val scaffold = darkHostLightUi.scrollPage("Very long watch title", maxLines = 1, onTitleClick = { titleClicks++ })
        val header = checkNotNull(scaffold.header) as LinearLayout
        val headerTitle = header.getChildAt(0) as TextView
        assertEquals(1, headerTitle.maxLines)
        assertEquals(android.text.TextUtils.TruncateAt.END, headerTitle.ellipsize)
        assertTrue(headerTitle.background is RippleDrawable)
        assertTrue(headerTitle.performClick())
        assertEquals(1, titleClicks)

        val section = darkHostLightUi.sectionHeader("Appearance")
        if (Build.VERSION.SDK_INT >= 28) assertTrue(section.isAccessibilityHeading)

        var actionClicks = 0
        val actionScaffold = darkHostLightUi.actionPage(
            actions = listOf(
                MiniAction("Rename", MiniButtonStyle.SECONDARY) { actionClicks++ },
                MiniAction("Delete", MiniButtonStyle.DANGER) { actionClicks++ },
            ),
        )
        assertNull(actionScaffold.header)
        assertEquals(2, actionScaffold.body.childCount)

        var slotClicks = 0
        val badge = TextView(base).apply { text = "3" }
        val item = darkHostLightUi.itemRow("Photos", "Today", leading = View(base), trailing = badge) { slotClicks++ } as LinearLayout
        assertEquals(3, item.childCount)
        assertEquals("Photos\nToday", item.contentDescription.toString())
        assertTrue(item.performClick())
        assertEquals(1, slotClicks)

        val field = darkHostLightUi.textField("Hello", hint = "Name")
        assertEquals("Hello", field.text.toString())
        assertEquals(MiniTokens.Light.colors.onSurface, field.currentTextColor)
        assertEquals(MiniTokens.Light.colors.muted, field.currentHintTextColor)
        assertEquals(
            compositeOver(MiniTokens.Light.colors.neutralRipple, MiniTokens.Light.colors.surface),
            (field.background as GradientDrawable).color?.defaultColor,
        )

        var saveAttempts = 0
        val inputDialog = darkHostLightUi.dialog(
            title = "Rename",
            content = field,
            actions = listOf(
                MiniAction("Save", MiniButtonStyle.PRIMARY, dismissOnClick = false) { saveAttempts++ },
                MiniAction("Cancel", MiniButtonStyle.SECONDARY) {},
            ),
        )
        val inputContent = ((checkNotNull(inputDialog.window).decorView
            .findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup)
            .getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout
        val saveButton = inputContent.getChildAt(2) as Button
        assertTrue(saveButton.performClick())
        assertTrue(saveButton.performClick())
        assertEquals(2, saveAttempts)
    }

    @Test fun crownDispatcherHandlesModesBoundaryAndSubPixels() = onMain { base ->
        val scroll = object : View(base) {
            var scrolledY = 0
            var canScrollDown = true
            var canScrollUp = true
            override fun isAttachedToWindow(): Boolean = true
            override fun isShown(): Boolean = true
            override fun canScrollVertically(direction: Int): Boolean =
                if (direction > 0) canScrollDown else canScrollUp
            override fun scrollBy(x: Int, y: Int) { scrolledY += y }
        }
        val wheel = CrownDispatcher(CrownMode.VERTICAL_WHEEL, pixelsPerUnit = 4f).apply { target = scroll }
        assertFalse(wheel.dispatch(motionEvent(MotionEvent.ACTION_HOVER_MOVE, InputDevice.SOURCE_MOUSE)))
        // 垂直模式绝不回退 AXIS_HSCROLL，也不读取 AXIS_SCROLL。
        assertFalse(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, hscroll = -2f)))
        assertFalse(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_ROTARY_ENCODER, scroll = -2f)))
        // 两次 -0.09375 * 4 = -0.375 -> 向下滚动 +0.75 -> 四舍五入为 +1px。
        assertTrue(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, vscroll = -0.09375f)))
        assertEquals(0, scroll.scrolledY)
        assertTrue(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, vscroll = -0.09375f)))
        assertEquals(1, scroll.scrolledY)
        // 到达底部边界后必须返回 false 且清零余量。
        scroll.canScrollDown = false
        assertFalse(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, vscroll = -2f)))
        assertEquals(1, scroll.scrolledY)
        scroll.canScrollDown = true
        assertFalse(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE)))
        wheel.target = null
        assertFalse(wheel.dispatch(motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, vscroll = -2f)))

        val standard = CrownDispatcher.fromDp(CrownMode.STANDARD, base, dpPerUnit = 2f).apply { target = scroll }
        val vscrollMouse = motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, vscroll = -2f)
        val axisScrollRotary = motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_ROTARY_ENCODER, scroll = -2f)
        val axisScrollMouse = motionEvent(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE, scroll = -2f)
        val beforeMouse = scroll.scrolledY
        assertTrue(standard.dispatch(vscrollMouse))
        assertTrue(scroll.scrolledY > beforeMouse)
        assertFalse(standard.dispatch(axisScrollMouse))
        val beforeRotary = scroll.scrolledY
        assertTrue(standard.dispatch(axisScrollRotary))
        assertTrue(scroll.scrolledY > beforeRotary)

        val rotaryOnly = CrownDispatcher(CrownMode.ROTARY_ENCODER, pixelsPerUnit = 2f).apply { target = scroll }
        assertFalse(rotaryOnly.dispatch(vscrollMouse))
        val beforeOnly = scroll.scrolledY
        assertTrue(rotaryOnly.dispatch(axisScrollRotary))
        assertTrue(scroll.scrolledY > beforeOnly)
        assertTrue(CrownDiagnostics.describe(vscrollMouse).contains("v=-2.0"))
    }

    @Test fun mediaRebindReplacesImageAndCallbackAndDisabledDimsCover() = onMain { base ->
        val card = MiniUi(base).mediaCard()
        val calls = mutableListOf<String>()
        card.bind("First", ColorDrawable(Color.RED)) { calls.add("first") }
        card.bind("Second", ColorDrawable(Color.BLUE)) { calls.add("second") }
        card.performClick()
        assertEquals(listOf("second"), calls)
        assertEquals("Second", card.contentDescription.toString())
        assertEquals(Color.BLUE, ((card.getChildAt(0) as ImageView).drawable as ColorDrawable).color)
        card.isEnabled = false
        assertEquals(0.5f, card.getChildAt(0).alpha, 0.01f)
        card.isEnabled = true
        assertEquals(1f, card.getChildAt(0).alpha, 0.01f)
        card.bind("No image or action")
        assertNull((card.getChildAt(0) as ImageView).drawable)
        assertFalse(card.isClickable)
        assertFalse(card.isFocusable)
    }

    @Test fun iceGradientIsDarkPrimaryOptInOnlyAndAlphaClamps() = onMain { base ->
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
        val ripple = primary.background as RippleDrawable
        val fill = ripple.getDrawable(0) as GradientDrawable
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

        val drawable = MiniGradientDrawable(checkNotNull(MiniTokens.Dark.gradient), 8f, 2, 0x80FFFFFF.toInt())
        drawable.setBounds(0, 0, 0, 0)
        drawable.setAlpha(128)
        assertEquals(128, drawable.alpha)
        drawable.setAlpha(500)
        assertEquals(255, drawable.alpha)
        drawable.setAlpha(-20)
        assertEquals(0, drawable.alpha)
    }

    private fun motionEvent(
        action: Int,
        source: Int,
        vscroll: Float = 0f,
        scroll: Float = 0f,
        hscroll: Float = 0f,
    ): MotionEvent {
        val now = SystemClock.uptimeMillis()
        val pointer = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_UNKNOWN }
        val coords = MotionEvent.PointerCoords().apply {
            setAxisValue(MotionEvent.AXIS_VSCROLL, vscroll)
            setAxisValue(MotionEvent.AXIS_SCROLL, scroll)
            setAxisValue(MotionEvent.AXIS_HSCROLL, hscroll)
        }
        return MotionEvent.obtain(now, now, action, 1, arrayOf(pointer), arrayOf(coords), 0, 0, 1f, 1f, 0, 0, source, 0)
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
