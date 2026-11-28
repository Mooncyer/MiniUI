package mini.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

private fun checkColors(tokens: MiniTokens, checked: Int, unchecked: Int): ColorStateList = ColorStateList(
    arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_checked), intArrayOf()),
    intArrayOf(tokens.colors.outline, checked, unchecked),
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
        thumbTintList = checkColors(tokens, c.accent, c.muted)
        trackTintList = checkColors(tokens, c.outline, c.outline)
        backgroundTintList = null
        background = interactionBackground(context, tokens)
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
        isChecked = checked
        setOnCheckedChangeListener { _, value -> if (handlingInput) onChange(value) }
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
            thumbTintList = stateColor(c.accent, c.outline)
            progressTintList = stateColor(c.accent, c.outline)
            progressBackgroundTintList = ColorStateList.valueOf(c.outline)
            isEnabled = steps > 0
            backgroundTintList = null
            background = interactionBackground(context, tokens, radiusDp = d.radius)
            val padding = context.dp(d.spaceSm)
            setPaddingRelative(padding, padding, padding, padding)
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
            addView(RadioButton(context).apply {
                id = View.generateViewId()
                text = label
                miniText(d.bodySp, c.onSurface)
                setTextColor(stateColor(c.onSurface, c.muted))
                minimumWidth = context.dp(d.touchMin)
                minimumHeight = context.dp(d.touchMin)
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

    private class CoverView(context: Context) : ImageView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
            setMeasuredDimension(width, resolveSize(percent(width, 75), heightMeasureSpec))
        }
    }
}
