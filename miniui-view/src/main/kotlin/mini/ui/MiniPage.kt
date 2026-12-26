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
    private val horizontal = if (resources.configuration.isScreenRound) context.dp(dimensions.pageMargin) else 0
    private val vertical = context.dp(dimensions.spaceXs)
    private var measuring = false

    init {
        orientation = VERTICAL
        setBackgroundColor(tokens.colors.background)
        setPadding(horizontal, vertical, horizontal, vertical)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    override fun requestLayout() {
        // 避免在 onMeasure 同步安全边距时向上传播二次 requestLayout。
        if (!measuring) super.requestLayout()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets = applySafeInsets(insets)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val config = resources.configuration
        val width = availableSize(widthMeasureSpec, config.screenWidthDp)
        val height = availableSize(heightMeasureSpec, config.screenHeightDp)
        val safe = computeSafePadding(width, height, config.isScreenRound, dimensions, horizontal, vertical, system)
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
            val cutout = WindowInsets.Type.displayCutout()
            val types = WindowInsets.Type.systemBars() or cutout
            val safe = insets.getInsets(types)
            left = safe.left
            top = safe.top
            right = safe.right
            bottom = safe.bottom
            val builder = WindowInsets.Builder(insets)
                .setInsets(types, android.graphics.Insets.NONE)
                .setInsetsIgnoringVisibility(cutout, android.graphics.Insets.NONE)
                .setDisplayCutout(null)
            // Query each bar type independently: combined insets are per-edge maxima.
            // Subtracting the union can attribute a hidden navigation inset to status bars.
            val bars = intArrayOf(
                WindowInsets.Type.statusBars(),
                WindowInsets.Type.navigationBars(),
                WindowInsets.Type.captionBar(),
            )
            bars.forEach { type ->
                val current = insets.getInsets(type)
                val ignoring = insets.getInsetsIgnoringVisibility(type)
                builder.setInsetsIgnoringVisibility(
                    type,
                    android.graphics.Insets.of(
                        (ignoring.left - current.left).coerceAtLeast(0),
                        (ignoring.top - current.top).coerceAtLeast(0),
                        (ignoring.right - current.right).coerceAtLeast(0),
                        (ignoring.bottom - current.bottom).coerceAtLeast(0),
                    ),
                )
            }
            remaining = builder.build()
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

internal data class SafePadding(val left: Int, val top: Int, val right: Int, val bottom: Int)

internal fun computeSafePadding(
    width: Int,
    height: Int,
    round: Boolean,
    dimensions: MiniDimensions,
    baseHorizontal: Int,
    baseVertical: Int,
    system: Rect,
): SafePadding {
    val shortSide = minOf(width, height)
    val x = if (round) maxOf(baseHorizontal, percent(shortSide, dimensions.roundHorizontalPercent)) else 0
    val y = if (round) maxOf(baseVertical, percent(shortSide, dimensions.roundVerticalPercent)) else baseVertical
    return SafePadding(
        left = maxOf(system.left, x),
        top = maxOf(system.top, y),
        right = maxOf(system.right, x),
        bottom = maxOf(system.bottom, y),
    )
}

internal fun percent(value: Int, percentage: Int): Int = (value * (percentage / 100f)).roundToInt()
