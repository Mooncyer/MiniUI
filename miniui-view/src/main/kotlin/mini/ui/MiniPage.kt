package mini.ui

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import kotlin.math.roundToInt

/** 占满窗口且自身不滚动的纵向容器；若需滚动，由宿主添加滚动子视图。 */
class MiniPage internal constructor(context: Context, tokens: MiniTokens) : LinearLayout(context) {
    private val dimensions = tokens.dimensions
    private val system = Rect()
    private val horizontal = context.dp(dimensions.pageMargin)
    private val vertical = context.dp(dimensions.spaceXs)

    init {
        orientation = VERTICAL
        setBackgroundColor(tokens.colors.background)
        setPadding(horizontal, vertical, horizontal, vertical)
        setOnApplyWindowInsetsListener { _, insets -> applySafeInsets(insets) }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val config = resources.configuration
        val round = config.isScreenRound
        val width = availableSize(widthMeasureSpec, config.screenWidthDp)
        val height = availableSize(heightMeasureSpec, config.screenHeightDp)
        val shortSide = minOf(width, height)
        val x = if (round) maxOf(horizontal, percent(shortSide, dimensions.roundHorizontalPercent)) else horizontal
        val y = if (round) maxOf(vertical, percent(shortSide, dimensions.roundVerticalPercent)) else vertical
        val left = maxOf(system.left, x)
        val top = maxOf(system.top, y)
        val right = maxOf(system.right, x)
        val bottom = maxOf(system.bottom, y)
        if (paddingLeft != left || paddingTop != top || paddingRight != right || paddingBottom != bottom) {
            setPadding(left, top, right, bottom)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun availableSize(spec: Int, fallbackDp: Int): Int = when (MeasureSpec.getMode(spec)) {
        MeasureSpec.UNSPECIFIED -> context.dp(fallbackDp)
        else -> MeasureSpec.getSize(spec)
    }

    @Suppress("DEPRECATION")
    private fun applySafeInsets(insets: WindowInsets): WindowInsets {
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        val remaining: WindowInsets
        if (Build.VERSION.SDK_INT >= 30) {
            val types = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            val safe = insets.getInsets(types)
            left = safe.left
            top = safe.top
            right = safe.right
            bottom = safe.bottom
            remaining = WindowInsets.Builder(insets)
                .setInsets(types, android.graphics.Insets.NONE)
                .setInsetsIgnoringVisibility(types, android.graphics.Insets.NONE)
                .setDisplayCutout(null)
                .build()
        } else {
            val safeCutout = if (Build.VERSION.SDK_INT >= 28) insets.displayCutout?.let {
                Rect(it.safeInsetLeft, it.safeInsetTop, it.safeInsetRight, it.safeInsetBottom)
            } else null
            // 在旧版 API 中，通过稳定边距区分导航栏和输入法。
            left = maxOf(insets.systemWindowInsetLeft.coerceAtMost(insets.stableInsetLeft), safeCutout?.left ?: 0)
            top = maxOf(insets.systemWindowInsetTop.coerceAtMost(insets.stableInsetTop), safeCutout?.top ?: 0)
            right = maxOf(insets.systemWindowInsetRight.coerceAtMost(insets.stableInsetRight), safeCutout?.right ?: 0)
            bottom = maxOf(insets.systemWindowInsetBottom.coerceAtMost(insets.stableInsetBottom), safeCutout?.bottom ?: 0)
            remaining = insets.replaceSystemWindowInsets(
                (insets.systemWindowInsetLeft - left).coerceAtLeast(0),
                (insets.systemWindowInsetTop - top).coerceAtLeast(0),
                (insets.systemWindowInsetRight - right).coerceAtLeast(0),
                (insets.systemWindowInsetBottom - bottom).coerceAtLeast(0),
            ).consumeStableInsets()
            if (Build.VERSION.SDK_INT >= 28) {
                return updateInsets(left, top, right, bottom, remaining.consumeDisplayCutout())
            }
        }
        return updateInsets(left, top, right, bottom, remaining)
    }

    private fun updateInsets(left: Int, top: Int, right: Int, bottom: Int, remaining: WindowInsets): WindowInsets {
        if (system.left != left || system.top != top || system.right != right || system.bottom != bottom) {
            system.set(left, top, right, bottom)
            requestLayout()
        }
        return remaining
    }
}

internal fun percent(value: Int, percentage: Int): Int = (value * (percentage / 100f)).roundToInt()
