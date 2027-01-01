package mini.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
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
enum class MiniConfirmStyle { CARD, FULLSCREEN }

/** 供 [MiniUi.dialog] 与 [MiniUi.actionPage] 复用的动作描述。 */
data class MiniAction(
    val label: CharSequence,
    val style: MiniButtonStyle = MiniButtonStyle.SECONDARY,
    val useGradient: Boolean = false,
    val enabled: Boolean = true,
    val dismissOnClick: Boolean = true,
    val onClick: () -> Unit,
)

/** 通用可滚动页面脚手架；宿主通过 [scroll] 绑定表冠与滚动恢复，向 [body] 追加行项。 */
data class MiniPageScaffold(
    val page: MiniPage,
    val header: View?,
    val scroll: ScrollView,
    val body: LinearLayout,
)

/** 创建 Android 原生 View；应用状态、导航和持久化由宿主管理。 */
class MiniUi(val context: Context, val tokens: MiniTokens = MiniTokens.Dark) {
    private val d = tokens.dimensions
    private val c = tokens.colors
    private val palette = MiniUiPalette(tokens)
    private val cardDialogCancelFill by lazy { compositeOver(c.neutralRipple, c.surface) }

    fun page(): MiniPage = MiniPage(context, tokens).also { it.disableForceDark() }

    /** 使用零绘制分隔占位符的纵向列容器，默认间距为 `spaceXs`。 */
    fun column(gapDp: Int = d.spaceXs): LinearLayout = LinearLayout(context).apply {
        disableForceDark()
        orientation = LinearLayout.VERTICAL
        if (gapDp > 0) {
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            dividerDrawable = GapDrawable(context.dp(gapDp))
        }
    }

    /** 面向手表的轻量纵向滚动容器（隐藏滚动条与边缘发光）。 */
    fun scroll(content: View, fillViewport: Boolean = true): ScrollView = ScrollView(context).apply {
        disableForceDark()
        isFillViewport = fillViewport
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    /** 常用「安全区页面 + 顶部标题 + 可滚动列」样板。 */
    fun scrollPage(
        title: CharSequence,
        action: View? = null,
        leadingAction: View? = null,
        fillViewport: Boolean = true,
        gapDp: Int = d.spaceXs,
        maxLines: Int = 2,
        onTitleClick: (() -> Unit)? = null,
    ): MiniPageScaffold {
        val root = page()
        val headerView = header(title, action = action, leadingAction = leadingAction, maxLines = maxLines, onTitleClick = onTitleClick)
        val body = column(gapDp)
        val scroller = scroll(body, fillViewport = fillViewport)
        root.addView(headerView, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(scroller, LayoutParams(MATCH_PARENT, 0, 1f))
        return MiniPageScaffold(root, headerView, scroller, body)
    }

    /** 常用「操作按钮栈」页面模板；无标题时垂直居中，有标题时顶部固定标题并可滚动。 */
    fun actionPage(
        actions: List<MiniAction>,
        title: CharSequence? = null,
        leadingAction: View? = null,
        gapDp: Int = d.spaceXs,
    ): MiniPageScaffold {
        val root = page()
        val headerView = title?.let { header(it, leadingAction = leadingAction) }
        val body = column(gapDp)
        actions.forEach { action ->
            body.addView(createButton(action.label, action.style, action.useGradient, onClick = action.onClick).apply {
                isEnabled = action.enabled
            }, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val scroller = scroll(body, fillViewport = headerView == null)
        if (headerView != null) {
            root.addView(headerView, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            root.addView(scroller, LayoutParams(MATCH_PARENT, 0, 1f))
        } else {
            root.gravity = Gravity.CENTER
            (body.layoutParams as FrameLayout.LayoutParams).gravity = Gravity.CENTER_VERTICAL
            root.addView(scroller, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        return MiniPageScaffold(root, headerView, scroller, body)
    }

    /** 统一分区小标题（带无障碍 heading 语义）。 */
    fun sectionHeader(title: CharSequence): TextView = label(title, d.captionSp, c.muted, true).apply {
        disableForceDark()
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), 0)
    }

    /** 调用方最多可在标题前后各提供一个操作视图；默认最多两行并以省略号截断。 */
    fun header(
        title: CharSequence,
        action: View? = null,
        leadingAction: View? = null,
        maxLines: Int = 2,
        onTitleClick: (() -> Unit)? = null,
    ): View = LinearLayout(context).apply {
        disableForceDark()
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(d.touchMin)
        if (leadingAction != null) addView(leadingAction, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        addView(label(title, d.titleSp, c.onBackground, true).apply {
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            this.maxLines = maxLines
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPaddingRelative(
                if (leadingAction != null) context.dp(d.spaceXs) else if (onTitleClick != null) context.dp(d.spaceXs) else 0,
                context.dp(d.spaceXs),
                if (action != null) context.dp(d.spaceXs) else if (onTitleClick != null) context.dp(d.spaceXs) else 0,
                context.dp(d.spaceXs),
            )
            if (onTitleClick != null) {
                minimumHeight = context.dp(d.touchMin)
                isFocusable = true
                background = interactionBackground(
                    context,
                    tokens,
                    fill = Color.TRANSPARENT,
                    radiusDp = d.radius,
                    palette = palette,
                )
                setOnClickListener { onTitleClick() }
            }
        }, LayoutParams(0, WRAP_CONTENT, 1f))
        if (action != null) addView(action, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
    }

    /** 静态渐变需显式启用，且仅用于深色主题的主按钮。 */
    fun button(
        label: CharSequence,
        style: MiniButtonStyle = MiniButtonStyle.PRIMARY,
        useGradient: Boolean = false,
        onClick: () -> Unit,
    ): Button = createButton(label, style, useGradient, onClick = onClick)

    private fun createButton(
        label: CharSequence,
        style: MiniButtonStyle = MiniButtonStyle.PRIMARY,
        useGradient: Boolean = false,
        fillOverride: Int? = null,
        textColorOverride: Int? = null,
        onClick: () -> Unit,
    ): Button = Button(context).apply {
        disableForceDark()
        val primary = style == MiniButtonStyle.PRIMARY
        val textColorState = when {
            textColorOverride != null -> when (textColorOverride) {
                c.onAccent -> palette.onAccentState
                c.onSurface -> palette.onSurfaceState
                c.danger -> palette.dangerState
                else -> stateColor(textColorOverride, c.muted)
            }
            style == MiniButtonStyle.PRIMARY -> palette.onAccentState
            style == MiniButtonStyle.SECONDARY -> palette.onSurfaceState
            else -> palette.dangerState
        }
        val fill = fillOverride ?: if (primary) c.accent else c.surface
        val gradient = tokens.gradient.takeIf { primary && useGradient && tokens.isDark && fillOverride == null }
        text = label
        setSingleLine(false)
        isAllCaps = false
        gravity = Gravity.CENTER
        miniText(d.bodySp, textColorState.defaultColor, bold = true, palette = palette)
        setTextColor(textColorState)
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
            fill,
            primary = primary,
            gradient = gradient,
            palette = palette,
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
            imageTintList = palette.onSurfaceState
            backgroundTintList = null
            background = interactionBackground(
                context,
                tokens,
                radiusDp = (d.touchMin * 0.75f / 2f).roundToInt(),
                palette = palette,
            )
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
    ): View = buildRow(title, subtitle, leading = null, trailing = null, onLongClick = onLongClick, onClick = onClick)

    /** 带前置/后置插槽（如缩略图、徽标或箭头）的列表行，保持与 [row] 一致的触控与无障碍语义。 */
    fun itemRow(
        title: CharSequence,
        subtitle: CharSequence? = null,
        leading: View? = null,
        trailing: View? = null,
        onLongClick: (() -> Boolean)? = null,
        onClick: () -> Unit,
    ): View = buildRow(title, subtitle, leading = leading, trailing = trailing, onLongClick = onLongClick, onClick = onClick)

    private fun buildRow(
        title: CharSequence,
        subtitle: CharSequence?,
        leading: View?,
        trailing: View?,
        onLongClick: (() -> Boolean)?,
        onClick: () -> Unit,
    ): View {
        val textColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            isDuplicateParentStateEnabled = true
            addView(label(title, d.bodySp, c.onSurface, true).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(palette.onSurfaceState)
                isDuplicateParentStateEnabled = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            if (!subtitle.isNullOrEmpty()) {
                addView(label(subtitle, d.captionSp, c.muted).apply {
                    isDuplicateParentStateEnabled = true
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(d.spaceXs) })
            }
        }
        val row = if (leading == null && trailing == null) {
            textColumn.apply { isDuplicateParentStateEnabled = false }
        } else {
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                if (leading != null) {
                    val lp = leading.layoutParams
                    addView(leading, LayoutParams(lp?.width ?: WRAP_CONTENT, lp?.height ?: WRAP_CONTENT).apply {
                        marginEnd = context.dp(d.spaceSm)
                    })
                }
                addView(textColumn, LayoutParams(0, WRAP_CONTENT, 1f))
                if (trailing != null) {
                    val lp = trailing.layoutParams
                    addView(trailing, LayoutParams(lp?.width ?: WRAP_CONTENT, lp?.height ?: WRAP_CONTENT).apply {
                        marginStart = context.dp(d.spaceSm)
                    })
                }
            }
        }
        return row.apply {
            disableForceDark()
            minimumWidth = context.dp(d.touchMin)
            minimumHeight = context.dp(d.touchMin)
            isFocusable = true
            background = interactionBackground(context, tokens, palette = palette)
            setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
            contentDescription = if (subtitle.isNullOrEmpty()) title else TextUtils.concat(title, "\n", subtitle)
            setOnClickListener { onClick() }
            if (onLongClick != null) setOnLongClickListener { onLongClick() }
        }
    }

    /** 遵循 `MiniTokens` 的无描边输入框；可在深色宿主主题下安全呈现浅色配色。 */
    fun textField(
        initialText: CharSequence = "",
        hint: CharSequence? = null,
        singleLine: Boolean = true,
        inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
    ): EditText = EditText(context).apply {
        disableForceDark()
        this.inputType = inputType
        setSingleLine(singleLine)
        setText(initialText)
        setSelection(length())
        this.hint = hint
        miniText(d.bodySp, c.onSurface, palette = palette)
        setTextColor(palette.onSurfaceState)
        setHintTextColor(c.muted)
        highlightColor = withAlpha(c.accent, 0x55)
        minimumHeight = context.dp(d.touchMin)
        backgroundTintList = null
        // 与 CARD 弹窗取消按钮同阶的纯色底面，确保在页面 background 与弹窗 surface 上均可辨识。
        val fieldFill = cardDialogCancelFill
        val radius = context.dp(d.radius).toFloat()
        val focusStroke = context.dp(2).coerceAtLeast(1)
        background = GradientDrawable().apply {
            cornerRadius = radius
            setColor(fieldFill)
            setStroke(focusStroke, palette.focusNormalState)
        }
        if (Build.VERSION.SDK_INT >= 29) {
            textCursorDrawable = GradientDrawable().apply {
                setColor(c.accent)
                setSize(context.dp(2).coerceAtLeast(1), textSize.roundToInt().coerceAtLeast(context.dp(14)))
            }
        }
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
    }

    fun switchRow(title: CharSequence, checked: Boolean, onChange: (Boolean) -> Unit): MiniSwitchRow =
        MiniSwitchRow(context, tokens, title, checked, onChange, palette)

    /** 跨 ROM 动效一致的自绘开关行（基于 `MiniTokens.motion` 驱动），保留原生 `Switch` 无障碍语义。 */
    fun motionSwitchRow(title: CharSequence, checked: Boolean, onChange: (Boolean) -> Unit): MiniMotionSwitchRow =
        MiniMotionSwitchRow(context, tokens, title, checked, onChange, palette)

    fun seekRow(
        title: CharSequence,
        range: IntRange,
        value: Int,
        valueText: (Int) -> CharSequence = { it.toString() },
        onChange: (Int) -> Unit,
    ): MiniSeekRow = MiniSeekRow(context, tokens, title, range, value, valueText, onChange, palette)

    /** 传入 `-1` 时，单选组不预选任何项。 */
    fun radioGroup(options: List<CharSequence>, selectedIndex: Int, onChange: (Int) -> Unit): MiniRadioGroup =
        MiniRadioGroup(context, tokens, options, selectedIndex, onChange, palette)

    fun mediaCard(): MiniMediaCard = MiniMediaCard(context, tokens, palette)

    fun status(kind: MiniStatus, title: CharSequence, detail: CharSequence? = null, action: View? = null): View =
        LinearLayout(context).apply {
            disableForceDark()
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPaddingRelative(context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd))
            if (kind == MiniStatus.LOADING) {
                addView(ProgressBar(context).apply {
                    isIndeterminate = true
                    indeterminateTintList = palette.accentColorState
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
     * 通用无描边弹窗外壳，统一圆屏/系统栏安全区、深浅遮罩浓度、键盘避让与入退场窗口动画。
     * 调用方需提供 Activity（或带窗口令牌的界面）Context，不可传入 Application Context。
     */
    fun dialog(
        title: CharSequence,
        content: View? = null,
        message: CharSequence? = null,
        actions: List<MiniAction> = emptyList(),
        style: MiniConfirmStyle = MiniConfirmStyle.CARD,
        canceledOnTouchOutside: Boolean = false,
    ): Dialog = buildDialog(
        title = title,
        message = message,
        customContent = content,
        actions = actions,
        destructivePrimary = false,
        style = style,
        canceledOnTouchOutside = canceledOnTouchOutside,
    )

    /**
     * 返回尚未显示的对话框；返回或取消均不会调用 [onConfirm]。
     *
     * 默认 [MiniConfirmStyle.CARD] 为无描边 `surface` 圆角卡片配合系统遮罩与色面分层按钮；
     * [MiniConfirmStyle.FULLSCREEN] 为全屏纯 `background` 确认页，按钮与普通页面完全一致。
     * 调用方需提供 Activity（或带窗口令牌的界面）Context，不可传入 Application Context。
     */
    fun confirm(
        title: CharSequence,
        message: CharSequence,
        confirmLabel: CharSequence,
        cancelLabel: CharSequence,
        destructive: Boolean = false,
        style: MiniConfirmStyle = MiniConfirmStyle.CARD,
        onConfirm: () -> Unit,
    ): Dialog {
        var confirmed = false
        val dialogRef = arrayOfNulls<Dialog>(1)
        val confirmAction = MiniAction(
            label = confirmLabel,
            style = if (destructive) MiniButtonStyle.DANGER else MiniButtonStyle.PRIMARY,
            dismissOnClick = false,
            onClick = {
                if (confirmed) return@MiniAction
                confirmed = true
                dialogRef[0]?.dismiss()
                onConfirm()
            },
        )
        val cancelAction = MiniAction(
            label = cancelLabel,
            style = MiniButtonStyle.SECONDARY,
            dismissOnClick = false,
            onClick = {
                if (!confirmed) dialogRef[0]?.cancel()
            },
        )
        return buildDialog(
            title = title,
            message = message,
            customContent = null,
            actions = listOf(confirmAction, cancelAction),
            destructivePrimary = destructive,
            style = style,
            canceledOnTouchOutside = false,
        ).also { dialogRef[0] = it }
    }

    private fun buildDialog(
        title: CharSequence,
        message: CharSequence?,
        customContent: View?,
        actions: List<MiniAction>,
        destructivePrimary: Boolean,
        style: MiniConfirmStyle,
        canceledOnTouchOutside: Boolean,
    ): Dialog {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val fullscreen = style == MiniConfirmStyle.FULLSCREEN
        val dp12 = context.dp(d.spaceMd)
        val textColor = if (fullscreen) c.onBackground else c.onSurface
        var actionHandled = false
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp12, dp12, dp12, dp12)
            addView(label(title, d.titleSp, textColor, true).apply {
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            })
            if (message != null) {
                addView(label(message, d.bodySp, textColor), LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    topMargin = context.dp(d.spaceXs)
                    if (customContent == null && actions.isNotEmpty()) bottomMargin = context.dp(d.spaceMd)
                })
            }
            if (customContent != null) {
                addView(customContent, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    topMargin = context.dp(d.spaceSm)
                    if (actions.isNotEmpty()) bottomMargin = context.dp(d.spaceMd)
                })
            }
            actions.forEachIndexed { index, action ->
                val isDestructiveCard = !fullscreen && (action.style == MiniButtonStyle.DANGER || (destructivePrimary && index == 0))
                val button = when {
                    fullscreen -> createButton(action.label, action.style, action.useGradient) {
                        if (action.dismissOnClick) {
                            if (actionHandled) return@createButton
                            actionHandled = true
                            dialog.dismiss()
                        }
                        action.onClick()
                    }
                    action.style == MiniButtonStyle.PRIMARY || isDestructiveCard -> createButton(
                        label = action.label,
                        style = MiniButtonStyle.PRIMARY,
                        useGradient = action.useGradient && !isDestructiveCard,
                        fillOverride = if (isDestructiveCard) c.danger else c.accent,
                        textColorOverride = c.onAccent,
                    ) {
                        if (action.dismissOnClick) {
                            if (actionHandled) return@createButton
                            actionHandled = true
                            dialog.dismiss()
                        }
                        action.onClick()
                    }
                    else -> createButton(
                        label = action.label,
                        style = MiniButtonStyle.SECONDARY,
                        fillOverride = cardDialogCancelFill,
                    ) {
                        if (action.dismissOnClick) {
                            if (actionHandled) return@createButton
                            actionHandled = true
                            dialog.dismiss()
                        }
                        action.onClick()
                    }
                }.apply { isEnabled = action.enabled }
                addView(button, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    if (index > 0) topMargin = context.dp(d.spaceXs)
                })
            }
        }
        val scroll = ScrollView(context).apply {
            disableForceDark()
            isFillViewport = fullscreen
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            if (!fullscreen) {
                background = rounded(c.surface, context.dp(d.radius).toFloat())
            }
            val lp = FrameLayout.LayoutParams(
                MATCH_PARENT,
                WRAP_CONTENT,
                if (fullscreen) Gravity.CENTER_VERTICAL else Gravity.NO_GRAVITY,
            )
            addView(content, lp)
        }
        val outer = if (fullscreen) {
            page().apply {
                addView(scroll, LayoutParams(MATCH_PARENT, MATCH_PARENT))
                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        syncFullscreenBars(dialog.window)
                    }

                    override fun onViewDetachedFromWindow(v: View) = Unit
                })
            }
        } else {
            DialogSafeContainer(context, d).apply {
                disableForceDark()
                addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
            }
        }
        dialog.setTitle(title)
        dialog.setContentView(outer)
        dialog.setCanceledOnTouchOutside(canceledOnTouchOutside)
        dialog.window?.apply {
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setWindowAnimations(
                if (fullscreen) R.style.MiniUiDialogFullscreenAnim else R.style.MiniUiDialogCardAnim,
            )
            if (fullscreen) {
                setBackgroundDrawable(ColorDrawable(c.background))
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setLayout(MATCH_PARENT, MATCH_PARENT)
                if (Build.VERSION.SDK_INT >= 30) {
                    setDecorFitsSystemWindows(false)
                }
            } else {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setDimAmount(if (tokens.isDark) tokens.motion.dialogDimDark else tokens.motion.dialogDimLight)
                setGravity(Gravity.CENTER)
                setLayout(MATCH_PARENT, WRAP_CONTENT)
            }
        }
        return dialog
    }

    private fun label(text: CharSequence, size: Int, color: Int, bold: Boolean = false): TextView =
        TextView(context).apply {
            this.text = text
            miniText(size, color, bold, palette = palette)
        }

    @Suppress("DEPRECATION")
    private fun syncFullscreenBars(window: Window?) {
        window ?: return
        val light = !tokens.isDark
        if (Build.VERSION.SDK_INT >= 30) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (light) mask else 0, mask)
        } else {
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (light) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (light && Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = flags
        }
        if (Build.VERSION.SDK_INT < 35) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }
}

private class DialogSafeContainer(context: Context, private val dimensions: MiniDimensions) : FrameLayout(context) {
    private val baseHorizontal = context.dp(dimensions.pageMargin)
    private val baseVertical = context.dp(dimensions.spaceXs)
    private val system = Rect()
    private var measuring = false

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    override fun requestLayout() {
        if (!measuring) super.requestLayout()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets =
        consumeSafeWindowInsets(insets, system) { requestLayout() }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val config = resources.configuration
        val width = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            context.dp(config.screenWidthDp)
        } else MeasureSpec.getSize(widthMeasureSpec)
        val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            context.dp(config.screenHeightDp)
        } else MeasureSpec.getSize(heightMeasureSpec)
        val safe = computeSafePadding(width, height, config.isScreenRound, dimensions, baseHorizontal, baseVertical, system)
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
