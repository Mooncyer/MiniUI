package mini.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Checkable
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import kotlin.math.abs

/**
 * 基于 `MiniTokens.motion` 自绘的开关行组件，确保在不同手表 ROM（ColorOS Watch、Flyme、AOSP）
 * 上具有一致的滑块位移与颜色过渡，并保留原生 `Switch` 无障碍语义。
 */
class MiniMotionSwitchRow internal constructor(
    context: Context,
    private val tokens: MiniTokens,
    title: CharSequence,
    initialChecked: Boolean,
    private val onChange: (Boolean) -> Unit,
    palette: MiniUiPalette = MiniUiPalette(tokens),
) : LinearLayout(context), Checkable {
    private val labelView: TextView
    private val trackView: SwitchTrackView
    private var checkedState = initialChecked
    private var progress = if (initialChecked) 1f else 0f
    private var progressAnimator: ValueAnimator? = null
    private var handlingUserToggle = false
    private var notifying = false

    val titleText: CharSequence
        get() = labelView.text

    init {
        disableForceDark()
        val d = tokens.dimensions
        val c = tokens.colors
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumWidth = context.dp(d.touchMin)
        minimumHeight = context.dp(d.touchMin)
        isClickable = true
        isFocusable = true
        setPaddingRelative(context.dp(d.spaceMd), context.dp(d.spaceSm), context.dp(d.spaceMd), context.dp(d.spaceSm))
        background = interactionBackground(context, tokens, palette = palette)

        labelView = TextView(context).apply {
            text = title
            miniText(d.bodySp, c.onSurface, palette = palette)
            setTextColor(palette.onSurfaceState)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            isDuplicateParentStateEnabled = true
        }
        addView(labelView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        trackView = SwitchTrackView(context, tokens).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setProgress(progress)
        }
        addView(
            trackView,
            LayoutParams(context.dp(44), context.dp(24)).apply {
                marginStart = context.dp(d.spaceSm)
            },
        )
    }

    fun setTitle(title: CharSequence) {
        if (labelView.text != title) labelView.text = title
    }

    override fun isChecked(): Boolean = checkedState

    override fun setChecked(checked: Boolean) {
        setChecked(checked, animate = false)
    }

    fun setChecked(checked: Boolean, animate: Boolean) {
        if (checkedState == checked) return
        checkedState = checked
        sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED)
        animateTo(if (checked) 1f else 0f, animate)
        if (handlingUserToggle && !notifying) {
            notifying = true
            try {
                onChange(checked)
            } finally {
                notifying = false
            }
        }
    }

    override fun toggle() {
        setChecked(!checkedState, animate = true)
    }

    override fun performClick(): Boolean {
        if (!isEnabled) return false
        val old = handlingUserToggle
        handlingUserToggle = true
        try {
            toggle()
        } finally {
            handlingUserToggle = old
        }
        super.performClick()
        return true
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        // Android 构造函数可能在子视图初始化前调用此重写方法。
        if (childCount == 2) {
            labelView.isEnabled = enabled
            trackView.alpha = if (enabled) 1f else 0.5f
        }
    }

    @Suppress("DEPRECATION")
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = Switch::class.java.name
        info.isCheckable = true
        info.isChecked = checkedState
        info.text = labelView.text
    }

    override fun onDetachedFromWindow() {
        cancelProgressAnimator()
        progress = if (checkedState) 1f else 0f
        trackView.setProgress(progress)
        super.onDetachedFromWindow()
    }

    private fun animateTo(target: Float, animate: Boolean) {
        cancelProgressAnimator()
        val motion = tokens.motion
        val duration = MiniTransitions.settleDuration(
            remaining = target - progress,
            span = 1f,
            fullMs = motion.stateFadeMs.toLong(),
            minMs = motion.minSettleMs.toLong(),
        )
        // 避免使用 isLaidOut：AOSP 在 detach 时会清除 PFLAG3_IS_LAID_OUT，缓存页面重挂载后可能不重跑 layout()。
        if (!animate || !isAttachedToWindow || trackView.width <= 0 || trackView.height <= 0 ||
            !MiniTransitions.isEnabled(context) || duration <= 0L || abs(target - progress) < 0.001f
        ) {
            progress = target
            trackView.setProgress(progress)
            return
        }
        val start = progress
        progressAnimator = ValueAnimator.ofFloat(start, target).apply {
            this.duration = duration
            interpolator = MiniTransitions.interpolator(motion.standardEasing)
            addUpdateListener { animator ->
                progress = animator.animatedValue as Float
                trackView.setProgress(progress)
            }
            start()
        }
    }

    private fun cancelProgressAnimator() {
        progressAnimator?.cancel()
        progressAnimator = null
    }

    private class SwitchTrackView(context: Context, tokens: MiniTokens) : View(context) {
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, 1.5f * resources.displayMetrics.density)
        }
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val trackRect = RectF()
        private val trackOffColor = withAlpha(tokens.colors.outline, 0x33)
        private val trackOnColor = withAlpha(tokens.colors.accent, 0x4D)
        private val strokeOffColor = tokens.colors.outline
        private val strokeOnColor = tokens.colors.accent
        private val thumbOffColor = tokens.colors.muted
        private val thumbOnColor = tokens.colors.accent
        private var progress = 0f

        fun setProgress(value: Float) {
            val clamped = value.coerceIn(0f, 1f)
            if (progress == clamped) return
            progress = clamped
            invalidate()
        }

        private fun lerpColor(start: Int, end: Int, t: Float): Int {
            val sa = (start ushr 24) and 0xFF
            val sr = (start ushr 16) and 0xFF
            val sg = (start ushr 8) and 0xFF
            val sb = start and 0xFF
            return ((sa + (((end ushr 24) and 0xFF) - sa) * t).toInt() shl 24) or
                ((sr + (((end ushr 16) and 0xFF) - sr) * t).toInt() shl 16) or
                ((sg + (((end ushr 8) and 0xFF) - sg) * t).toInt() shl 8) or
                (sb + ((end and 0xFF) - sb) * t).toInt()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 0 || height <= 0) return
            val inset = strokePaint.strokeWidth / 2f
            trackRect.set(inset, inset, width - inset, height - inset)
            val trackRadius = trackRect.height() / 2f
            trackPaint.color = lerpColor(trackOffColor, trackOnColor, progress)
            strokePaint.color = lerpColor(strokeOffColor, strokeOnColor, progress)
            thumbPaint.color = lerpColor(thumbOffColor, thumbOnColor, progress)
            canvas.drawRoundRect(trackRect, trackRadius, trackRadius, trackPaint)
            canvas.drawRoundRect(trackRect, trackRadius, trackRadius, strokePaint)

            val thumbRadius = height * 0.34f
            val minCx = height / 2f
            val maxCx = width - height / 2f
            val cx = minCx + (maxCx - minCx) * progress
            val cy = height / 2f
            canvas.drawCircle(cx, cy, thumbRadius, thumbPaint)
        }
    }
}
