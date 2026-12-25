package mini.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

internal fun TextView.miniText(sizeSp: Int, color: Int, bold: Boolean = false) {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat())
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    letterSpacing = 0f
}

internal fun rounded(fill: Int, radius: Float, strokeWidth: Int = 0, strokeColor: Int = 0) =
    GradientDrawable().apply {
        cornerRadius = radius
        setColor(fill)
        if (strokeWidth > 0) setStroke(strokeWidth, strokeColor)
    }

internal fun stateColor(normal: Int, disabled: Int): ColorStateList = ColorStateList(
    arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(disabled, normal),
)

internal fun interactionBackground(
    context: Context,
    tokens: MiniTokens,
    fill: Int = tokens.colors.surface,
    radiusDp: Int = tokens.dimensions.radius,
    primary: Boolean = false,
    gradient: MiniGradient? = null,
    outlineColor: Int? = null,
): RippleDrawable {
    val colors = tokens.colors
    val radius = context.dp(radiusDp).toFloat()
    val focusStroke = context.dp(2).coerceAtLeast(1)
    val normalStroke = context.dp(1).coerceAtLeast(1)
    val focusColor = if (primary) colors.onAccent else colors.focus
    val disabledFill = if (primary) colors.surface else fill
    val content = if (gradient == null && outlineColor == null) {
        // 将纯色填充与焦点描边状态交给绘制它们的 Drawable，
        // 避免嵌套选择器还需从初始空状态切换。
        GradientDrawable().apply {
            cornerRadius = radius
            setColor(stateColor(fill, disabledFill))
            setStroke(focusStroke, ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_focused), intArrayOf()),
                intArrayOf(Color.TRANSPARENT, focusColor, Color.TRANSPARENT),
            ))
        }
    } else if (gradient == null) {
        val border = checkNotNull(outlineColor)
        StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), rounded(disabledFill, radius, normalStroke, border))
            addState(intArrayOf(android.R.attr.state_focused), rounded(fill, radius, focusStroke, focusColor))
            addState(intArrayOf(), rounded(fill, radius, normalStroke, border))
        }
    } else {
        StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), rounded(disabledFill, radius))
            addState(intArrayOf(android.R.attr.state_focused), MiniGradientDrawable(gradient, radius, focusStroke, focusColor))
            addState(intArrayOf(), MiniGradientDrawable(gradient, radius, 0, 0))
        }
    }
    val ripple = if (primary) colors.pressOverlay else colors.neutralRipple
    // 在 View 同步 Drawable 状态和应用主题着色之前，先将各图层与其共享状态分离。
    return RippleDrawable(stateColor(ripple, Color.TRANSPARENT), content, rounded(Color.WHITE, radius)).apply { mutate() }
}

internal fun withAlpha(argb: Int, alpha: Int): Int =
    (argb and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

internal data class GradientLine(val x0: Float, val y0: Float, val x1: Float, val y1: Float)

/** 将 CSS 渐变的两个对角投影到经过中心的直线上，作为渐变端点。 */
internal fun gradientLine(width: Float, height: Float, angleDegrees: Float): GradientLine {
    require(angleDegrees.isFinite()) { "angleDegrees must be finite" }
    val radians = Math.toRadians(angleDegrees.toDouble())
    val dx = sin(radians).toFloat()
    val dy = -cos(radians).toFloat()
    val cx = width / 2f
    val cy = height / 2f
    val reach = abs(cx * dx) + abs(cy * dy)
    return GradientLine(cx - dx * reach, cy - dy * reach, cx + dx * reach, cy + dy * reach)
}

internal class MiniGradientDrawable(
    private val gradient: MiniGradient,
    private val radius: Float,
    private val strokeWidth: Int,
    strokeColor: Int,
) : Drawable() {
    private val box = RectF()
    private val strokeBox = RectF()
    private val strokeBaseAlpha = Color.alpha(strokeColor)
    private var drawableAlpha = 255
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gradient.startColor }
    private val stroke = if (strokeWidth == 0) null else Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        this.strokeWidth = this@MiniGradientDrawable.strokeWidth.toFloat()
    }
    private var shaderWidth = 0
    private var shaderHeight = 0

    override fun onBoundsChange(bounds: Rect) {
        box.set(bounds)
        strokeBox.set(box)
        val halfStroke = strokeWidth / 2f
        strokeBox.inset(halfStroke, halfStroke)
        val width = bounds.width()
        val height = bounds.height()
        if (width <= 0 || height <= 0) return
        if (width == shaderWidth && height == shaderHeight) return
        shaderWidth = width
        shaderHeight = height
        val line = gradientLine(width.toFloat(), height.toFloat(), gradient.angleDegrees)
        fill.shader = LinearGradient(
            line.x0, line.y0, line.x1, line.y1, gradient.startColor, gradient.endColor, Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(box.left, box.top)
        canvas.drawRoundRect(0f, 0f, box.width(), box.height(), radius, radius, fill)
        canvas.restore()
        stroke?.let {
            val strokeRadius = (radius - strokeWidth / 2f).coerceAtLeast(0f)
            canvas.drawRoundRect(strokeBox, strokeRadius, strokeRadius, it)
        }
    }

    override fun setAlpha(alpha: Int) {
        drawableAlpha = alpha.coerceIn(0, 255)
        fill.alpha = drawableAlpha
        stroke?.alpha = (strokeBaseAlpha * drawableAlpha + 127) / 255
        invalidateSelf()
    }

    override fun getAlpha(): Int = drawableAlpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        stroke?.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Android")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
