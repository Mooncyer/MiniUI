package mini.ui

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

enum class MiniButtonStyle { PRIMARY, SECONDARY, DANGER }
enum class MiniStatus { EMPTY, LOADING, ERROR }

/** 创建 Android 原生 View；应用状态、导航和持久化由宿主管理。 */
class MiniUi(val context: Context, val tokens: MiniTokens = MiniTokens.Dark) {
    private val d = tokens.dimensions
    private val c = tokens.colors

    fun page(): MiniPage = MiniPage(context, tokens).also { it.disableForceDark() }

    /** 调用方最多可在标题前后各提供一个操作视图。 */
    fun header(title: CharSequence, action: View? = null, leadingAction: View? = null): View =
        LinearLayout(context).apply {
            disableForceDark()
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(d.touchMin)
            if (leadingAction != null) addView(leadingAction, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            addView(label(title, d.titleSp, c.onBackground, true).apply {
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                setPaddingRelative(
                    if (leadingAction != null) context.dp(d.spaceXs) else 0,
                    context.dp(d.spaceXs),
                    if (action != null) context.dp(d.spaceXs) else 0,
                    context.dp(d.spaceXs),
                )
            }, LayoutParams(0, WRAP_CONTENT, 1f))
            if (action != null) addView(action, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }

    /** 静态渐变需显式启用，且仅用于深色主题的主按钮。 */
    fun button(
        label: CharSequence,
        style: MiniButtonStyle = MiniButtonStyle.PRIMARY,
        useGradient: Boolean = false,
        onClick: () -> Unit,
    ): Button = createButton(label, style, useGradient, outlineColor = null, onClick = onClick)

    private fun createButton(
        label: CharSequence,
        style: MiniButtonStyle = MiniButtonStyle.PRIMARY,
        useGradient: Boolean = false,
        outlineColor: Int? = null,
        onClick: () -> Unit,
    ): Button = Button(context).apply {
        disableForceDark()
        val primary = style == MiniButtonStyle.PRIMARY
        val textColor = when (style) {
            MiniButtonStyle.PRIMARY -> c.onAccent
            MiniButtonStyle.SECONDARY -> c.onSurface
            MiniButtonStyle.DANGER -> c.danger
        }
        val gradient = tokens.gradient.takeIf { primary && useGradient && tokens.isDark }
        text = label
        setSingleLine(false)
        isAllCaps = false
        gravity = Gravity.CENTER
        miniText(d.bodySp, textColor, bold = true)
        setTextColor(stateColor(textColor, c.muted))
        minimumWidth = context.dp(d.touchMin)
        minimumHeight = context.dp(d.touchMin)
        minWidth = minimumWidth
        minHeight = minimumHeight
        stateListAnimator = null
        elevation = 0f
        backgroundTintList = null
        background = interactionBackground(
            context,
            tokens,
            if (primary) c.accent else c.surface,
            primary = primary,
            gradient = gradient,
            outlineColor = outlineColor,
        )
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
        setOnClickListener { onClick() }
    }

    fun iconButton(icon: Drawable, description: CharSequence, onClick: () -> Unit): ImageButton =
        MiniIconButton(context, (context.dp(d.touchMin) * 0.75f).roundToInt()).apply {
            disableForceDark()
            val size = (context.dp(d.touchMin) * 0.75f).roundToInt()
            val padding = (size - context.dp(24)).coerceAtLeast(0) / 2
            setPadding(padding, padding, padding, padding)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = description
            if (Build.VERSION.SDK_INT >= 26) tooltipText = description
            setImageDrawable(icon)
            imageTintList = stateColor(c.onSurface, c.muted)
            backgroundTintList = null
            background = interactionBackground(context, tokens, radiusDp = (d.touchMin * 0.75f / 2f).roundToInt())
            stateListAnimator = null
            elevation = 0f
            isFocusable = true
            setOnClickListener { onClick() }
        }

    fun row(
        title: CharSequence,
        subtitle: CharSequence? = null,
        onLongClick: (() -> Boolean)? = null,
        onClick: () -> Unit,
    ): View = LinearLayout(context).apply {
        disableForceDark()
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumWidth = context.dp(d.touchMin)
        minimumHeight = context.dp(d.touchMin)
        isFocusable = true
        setBackground(interactionBackground(context, tokens))
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
        addView(label(title, d.bodySp, c.onSurface, true).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(stateColor(c.onSurface, c.muted))
            isDuplicateParentStateEnabled = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        if (!subtitle.isNullOrEmpty()) {
            addView(label(subtitle, d.captionSp, c.muted).apply {
                isDuplicateParentStateEnabled = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(d.spaceXs) })
        }
        contentDescription = if (subtitle.isNullOrEmpty()) title else TextUtils.concat(title, "\n", subtitle)
        setOnClickListener { onClick() }
        if (onLongClick != null) setOnLongClickListener { onLongClick() }
    }

    fun switchRow(title: CharSequence, checked: Boolean, onChange: (Boolean) -> Unit): MiniSwitchRow =
        MiniSwitchRow(context, tokens, title, checked, onChange)

    fun seekRow(
        title: CharSequence,
        range: IntRange,
        value: Int,
        valueText: (Int) -> CharSequence = { it.toString() },
        onChange: (Int) -> Unit,
    ): MiniSeekRow = MiniSeekRow(context, tokens, title, range, value, valueText, onChange)

    /** 传入 `-1` 时，单选组不预选任何项。 */
    fun radioGroup(options: List<CharSequence>, selectedIndex: Int, onChange: (Int) -> Unit): MiniRadioGroup =
        MiniRadioGroup(context, tokens, options, selectedIndex, onChange)

    fun mediaCard(): MiniMediaCard = MiniMediaCard(context, tokens)

    fun status(kind: MiniStatus, title: CharSequence, detail: CharSequence? = null, action: View? = null): View =
        LinearLayout(context).apply {
            disableForceDark()
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPaddingRelative(context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd))
            if (kind == MiniStatus.LOADING) {
                addView(ProgressBar(context).apply {
                    isIndeterminate = true
                    indeterminateTintList = ColorStateList.valueOf(c.accent)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LayoutParams(context.dp(24), context.dp(24)).apply { bottomMargin = context.dp(d.spaceSm) })
            }
            addView(label(title, d.bodySp, if (kind == MiniStatus.ERROR) c.danger else c.onBackground, true).apply {
                gravity = Gravity.CENTER
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            if (!detail.isNullOrEmpty()) {
                addView(label(detail, d.captionSp, c.muted).apply { gravity = Gravity.CENTER },
                    LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(d.spaceXs) })
            }
            if (action != null) addView(action, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                topMargin = context.dp(d.spaceSm)
            })
        }

    /**
     * 返回尚未显示的对话框；返回或取消均不会调用 [onConfirm]。
     *
     * 调用方需提供 Activity（或带窗口令牌的界面）Context，不可传入 Application Context。
     */
    fun confirm(
        title: CharSequence,
        message: CharSequence,
        confirmLabel: CharSequence,
        cancelLabel: CharSequence,
        destructive: Boolean = false,
        onConfirm: () -> Unit,
    ): Dialog {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val dp12 = context.dp(d.spaceMd)
        val border = context.dp(1).coerceAtLeast(1)
        var confirmed = false
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp12, dp12, dp12, dp12)
            addView(label(title, d.titleSp, c.onSurface, true).apply {
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            })
            addView(label(message, d.bodySp, c.onSurface), LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                topMargin = context.dp(d.spaceXs)
                bottomMargin = context.dp(d.spaceMd)
            })
            addView(
                createButton(
                    confirmLabel,
                    if (destructive) MiniButtonStyle.DANGER else MiniButtonStyle.PRIMARY,
                    outlineColor = if (destructive) c.outline else null,
                ) {
                    if (confirmed) return@createButton
                    confirmed = true
                    dialog.dismiss()
                    onConfirm()
                },
                LayoutParams(MATCH_PARENT, WRAP_CONTENT),
            )
            addView(
                createButton(cancelLabel, MiniButtonStyle.SECONDARY, outlineColor = c.outline) {
                    if (!confirmed) dialog.cancel()
                },
                LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(d.spaceXs) },
            )
        }
        val scroll = ScrollView(context).apply {
            disableForceDark()
            background = rounded(c.background, context.dp(d.radius).toFloat(), border, c.outline)
            addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val outer = DialogSafeContainer(context, d)
        outer.disableForceDark()
        outer.addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
        dialog.setTitle(title)
        dialog.setContentView(outer)
        dialog.setCanceledOnTouchOutside(false)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout(MATCH_PARENT, WRAP_CONTENT)
        }
        return dialog
    }

    private fun label(text: CharSequence, size: Int, color: Int, bold: Boolean = false): TextView =
        TextView(context).apply {
            this.text = text
            miniText(size, color, bold)
        }
}

private class DialogSafeContainer(context: Context, private val dimensions: MiniDimensions) : FrameLayout(context) {
    private val baseHorizontal = context.dp(dimensions.pageMargin)
    private val baseVertical = context.dp(dimensions.spaceXs)
    private val emptyRect = android.graphics.Rect()
    private var measuring = false

    override fun requestLayout() {
        if (!measuring) super.requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val config = resources.configuration
        val width = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            context.dp(config.screenWidthDp)
        } else MeasureSpec.getSize(widthMeasureSpec)
        val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            context.dp(config.screenHeightDp)
        } else MeasureSpec.getSize(heightMeasureSpec)
        val safe = computeSafePadding(width, height, config.isScreenRound, dimensions, baseHorizontal, baseVertical, emptyRect)
        if (paddingLeft != safe.left || paddingTop != safe.top || paddingRight != safe.right || paddingBottom != safe.bottom) {
            measuring = true
            try {
                setPadding(safe.left, safe.top, safe.right, safe.bottom)
            } finally {
                measuring = false
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}

private class MiniIconButton(context: Context, private val size: Int) : ImageButton(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }
}

internal fun View.disableForceDark() {
    if (Build.VERSION.SDK_INT >= 29) isForceDarkAllowed = false
}
