package mini.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

private fun checkColors(
    tokens: MiniTokens,
    checked: Int,
    unchecked: Int,
    disabled: Int = tokens.colors.outline,
): ColorStateList = ColorStateList(
    arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_checked), intArrayOf()),
    intArrayOf(disabled, checked, unchecked),
)

@SuppressLint("UseSwitchCompatOrMaterialCode") // 两种宿主都可使用平台原生控件。
class MiniSwitchRow internal constructor(
    context: Context,
    tokens: MiniTokens,
    title: CharSequence,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) : Switch(context) {
    private var handlingInput = false
    private var notifying = false

    init {
        disableForceDark()
        val d = tokens.dimensions
        val c = tokens.colors
        minimumHeight = context.dp(d.touchMin)
        minimumWidth = context.dp(d.touchMin)
        text = title
        miniText(d.bodySp, c.onSurface)
        setTextColor(stateColor(c.onSurface, c.muted))
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        showText = false
        switchPadding = context.dp(d.spaceSm)
        thumbTintList = checkColors(tokens, c.accent, c.muted, disabled = c.muted)
        trackTintList = checkColors(tokens, c.outline, c.outline, disabled = c.outline)
        backgroundTintList = null
        background = interactionBackground(context, tokens)
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
        isChecked = checked
        setOnCheckedChangeListener { _, value ->
            // 回调内同步回滚 isChecked 时不应重入触发 onChange。
            if (handlingInput && !notifying) {
                notifying = true
                try { onChange(value) } finally { notifying = false }
            }
        }
    }

    override fun performClick(): Boolean = isEnabled && withInput { super.performClick() }

    override fun onTouchEvent(ev: MotionEvent): Boolean = withInput { super.onTouchEvent(ev) }

    private inline fun withInput(action: () -> Boolean): Boolean {
        val old = handlingInput
        handlingInput = true
        return try { action() } finally { handlingInput = old }
    }
}

/** 纵向排列标签与原生离散滑块；超出范围的值会限制在范围内。 */
class MiniSeekRow internal constructor(
    context: Context,
    tokens: MiniTokens,
    private val title: CharSequence,
    private val range: IntRange,
    value: Int,
    private val valueText: (Int) -> CharSequence,
    onChange: (Int) -> Unit,
) : LinearLayout(context) {
    private val steps = seekSteps(range)
    private val seek = SeekBar(context)
    private val displayedValue = TextView(context)

    var value: Int
        get() = range.first + seek.progress
        set(value) { seek.progress = value.coerceIn(range) - range.first }

    init {
        disableForceDark()
        val d = tokens.dimensions
        val c = tokens.colors
        orientation = VERTICAL
        minimumWidth = context.dp(d.touchMin)
        background = rounded(c.surface, context.dp(d.radius).toFloat())
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), 0)
        val labels = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(context).apply {
                text = this@MiniSeekRow.title
                miniText(d.bodySp, c.onSurface, bold = true)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            displayedValue.apply {
                miniText(d.captionSp, c.accent, bold = true)
                gravity = Gravity.END
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(displayedValue, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = context.dp(d.spaceSm)
            })
        }
        addView(labels, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        seek.apply {
            max = steps
            progress = value.coerceIn(range) - range.first
            minimumHeight = context.dp(d.touchMin)
            minimumWidth = context.dp(d.touchMin)
            thumbTintList = stateColor(c.accent, c.muted)
            progressTintList = stateColor(c.accent, c.outline)
            progressBackgroundTintList = stateColor(c.outline, withAlpha(c.outline, 0x61))
            isEnabled = steps > 0
            backgroundTintList = null
            background = interactionBackground(context, tokens, radiusDp = d.radius)
            val padding = context.dp(d.spaceSm)
            setPaddingRelative(padding, padding, padding, padding)
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun performAccessibilityAction(host: View, action: Int, arguments: Bundle?): Boolean {
                    if (Build.VERSION.SDK_INT >= 24 &&
                        action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id &&
                        arguments?.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE) == true &&
                        range.first != 0
                    ) {
                        // RangeInfo uses public values; the native SeekBar uses zero-based progress.
                        val key = AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE
                        val translated = Bundle(arguments).apply { putFloat(key, arguments.getFloat(key) - range.first) }
                        return super.performAccessibilityAction(host, action, translated)
                    }
                    return super.performAccessibilityAction(host, action, arguments)
                }

                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.rangeInfo = AccessibilityNodeInfo.RangeInfo.obtain(
                        AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                        range.first.toFloat(),
                        range.last.toFloat(),
                        this@MiniSeekRow.value.toFloat(),
                    )
                }
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    refreshLabel()
                    if (fromUser) onChange(this@MiniSeekRow.value)
                }
                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        }
        addView(seek, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        refreshLabel()
    }

    private fun refreshLabel() {
        val formattedValue = valueText(value)
        displayedValue.text = formattedValue
        if (Build.VERSION.SDK_INT >= 30) {
            seek.contentDescription = title
            seek.stateDescription = formattedValue
        } else {
            seek.contentDescription = TextUtils.concat(title, "\n", formattedValue)
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        // Android 构造函数可能在子视图初始化前调用此重写方法。
        if (childCount == 2) seek.isEnabled = enabled && steps > 0
    }
}

internal fun seekSteps(range: IntRange): Int {
    val steps = range.last.toLong() - range.first
    require(steps in 0L..Int.MAX_VALUE.toLong()) { "Expected a non-empty range with at most Int.MAX_VALUE steps" }
    return steps.toInt()
}

/** 原生单选组，仅在用户选择时触发回调；程序设置 [selectedIndex] 不触发回调。 */
class MiniRadioGroup internal constructor(
    context: Context,
    tokens: MiniTokens,
    options: List<CharSequence>,
    selectedIndex: Int,
    onChange: (Int) -> Unit,
) : RadioGroup(context) {
    private var programmatic = false

    var selectedIndex: Int
        get() = indexOfChild(findViewById(checkedRadioButtonId))
        set(index) {
            require(index == -1 || index in 0 until childCount) { "Invalid radio index: $index" }
            check(if (index == -1) View.NO_ID else getChildAt(index).id)
        }

    init {
        disableForceDark()
        val d = tokens.dimensions
        val c = tokens.colors
        orientation = VERTICAL
        options.forEachIndexed { index, label ->
            addView(object : RadioButton(context) {
                override fun drawableHotspotChanged(x: Float, y: Float) {
                    super.drawableHotspotChanged(x, y)
                    val indicator = buttonDrawable ?: return
                    val bounds = indicator.bounds
                    indicator.setHotspotBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
                    indicator.setHotspot((bounds.left + bounds.right) / 2f, (bounds.top + bounds.bottom) / 2f)
                }
            }.apply {
                id = View.generateViewId()
                text = label
                miniText(d.bodySp, c.onSurface)
                setTextColor(stateColor(c.onSurface, c.muted))
                minimumWidth = context.dp(d.touchMin)
                minimumHeight = context.dp(d.touchMin)
                buttonDrawable = InsetDrawable(checkNotNull(buttonDrawable), context.dp(d.spaceMd), 0, 0, 0)
                buttonTintList = checkColors(tokens, c.accent, c.outline)
                backgroundTintList = null
                background = interactionBackground(context, tokens)
                setPaddingRelative(context.dp(d.spaceSm), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
                compoundDrawablePadding = context.dp(d.spaceSm)
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                if (index > 0) topMargin = context.dp(d.spaceXs)
            })
        }
        this.selectedIndex = selectedIndex
        setOnCheckedChangeListener { _, _ ->
            if (!programmatic && this.selectedIndex >= 0) onChange(this.selectedIndex)
        }
    }

    override fun check(id: Int) {
        val old = programmatic
        programmatic = true
        try { super.check(id) } finally { programmatic = old }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        for (i in 0 until childCount) getChildAt(i).isEnabled = enabled
    }
}

/** 不解码或持有媒体数据的所有权；重新绑定会替换图像与旧回调。 */
class MiniMediaCard internal constructor(context: Context, tokens: MiniTokens) : LinearLayout(context) {
    private val cover = CoverView(context)
    private val caption = TextView(context)
    private var click: (() -> Unit)? = null

    init {
        disableForceDark()
        val d = tokens.dimensions
        val c = tokens.colors
        orientation = VERTICAL
        minimumWidth = context.dp(d.touchMin)
        minimumHeight = context.dp(d.touchMin)
        val radius = context.dp(d.mediaRadius).toFloat()
        background = rounded(c.surface, radius)
        foreground = interactionBackground(context, tokens, fill = Color.TRANSPARENT, radiusDp = d.mediaRadius)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
                outline.alpha = 0f
            }
        }
        clipToOutline = true
        cover.scaleType = ImageView.ScaleType.CENTER_CROP
        cover.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(cover, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        caption.apply {
            miniText(d.bodySp, c.onSurface, bold = true)
            setTextColor(stateColor(c.onSurface, c.muted))
            isDuplicateParentStateEnabled = true
            ellipsize = TextUtils.TruncateAt.END
            maxLines = 2
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            val padding = context.dp(d.spaceSm)
            setPaddingRelative(padding, padding, padding, padding)
        }
        addView(caption, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        setOnClickListener { click?.invoke() }
        isClickable = false
        isFocusable = false
    }

    fun bind(title: CharSequence, image: Drawable? = null, onClick: (() -> Unit)? = null) {
        caption.text = title
        contentDescription = title
        cover.setImageDrawable(image)
        click = onClick
        isClickable = onClick != null
        isFocusable = onClick != null
        jumpDrawablesToCurrentState()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        if (childCount >= 1) cover.alpha = if (enabled) 1f else 0.5f
    }

    private class CoverView(context: Context) : ImageView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
            setMeasuredDimension(width, resolveSize(percent(width, 75), heightMeasureSpec))
        }
    }
}
