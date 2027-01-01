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

/** 在单个 [MiniUi] 实例内缓存不可变 [ColorStateList] 与粗体 [Typeface]，降低重复构建列表/页面时的分配开销。 */
internal class MiniUiPalette(tokens: MiniTokens) {
    private val c = tokens.colors
    private val boldTypefaces = HashMap<Typeface?, Typeface>(2)
    private var _onSurface: ColorStateList? = null
    private var _onAccent: ColorStateList? = null
    private var _danger: ColorStateList? = null
    private var _primaryFill: ColorStateList? = null
    private var _primaryRipple: ColorStateList? = null
    private var _neutralRipple: ColorStateList? = null
    private var _focusNormal: ColorStateList? = null
    private var _focusPrimary: ColorStateList? = null
    private var _switchThumb: ColorStateList? = null
    private var _switchTrack: ColorStateList? = null
    private var _radioButton: ColorStateList? = null
    private var _seekThumb: ColorStateList? = null
    private var _seekProgress: ColorStateList? = null
    private var _seekTrack: ColorStateList? = null
    private var _accent: ColorStateList? = null

    val onSurfaceState: ColorStateList get() = _onSurface ?: stateColor(c.onSurface, c.muted).also { _onSurface = it }
    val onAccentState: ColorStateList get() = _onAccent ?: stateColor(c.onAccent, c.muted).also { _onAccent = it }
    val dangerState: ColorStateList get() = _danger ?: stateColor(c.danger, c.muted).also { _danger = it }
    val primaryFillState: ColorStateList get() = _primaryFill ?: stateColor(c.accent, c.surface).also { _primaryFill = it }
    val primaryRippleState: ColorStateList get() = _primaryRipple ?: stateColor(c.pressOverlay, Color.TRANSPARENT).also { _primaryRipple = it }
    val neutralRippleState: ColorStateList get() = _neutralRipple ?: stateColor(c.neutralRipple, Color.TRANSPARENT).also { _neutralRipple = it }
    val focusNormalState: ColorStateList get() = _focusNormal ?: focusStrokeState(c.focus).also { _focusNormal = it }
    val focusPrimaryState: ColorStateList get() = _focusPrimary ?: focusStrokeState(c.onAccent).also { _focusPrimary = it }
    val switchThumbState: ColorStateList get() = _switchThumb ?: checkColors(c.accent, c.muted, c.muted).also { _switchThumb = it }
    val switchTrackState: ColorStateList get() = _switchTrack ?: checkColors(c.outline, c.outline, c.outline).also { _switchTrack = it }
    val radioButtonState: ColorStateList get() = _radioButton ?: checkColors(c.accent, c.outline, c.outline).also { _radioButton = it }
    val seekThumbState: ColorStateList get() = _seekThumb ?: stateColor(c.accent, c.muted).also { _seekThumb = it }
    val seekProgressState: ColorStateList get() = _seekProgress ?: stateColor(c.accent, c.outline).also { _seekProgress = it }
    val seekTrackState: ColorStateList get() = _seekTrack ?: stateColor(c.outline, withAlpha(c.outline, 0x61)).also { _seekTrack = it }
    val accentColorState: ColorStateList get() = _accent ?: ColorStateList.valueOf(c.accent).also { _accent = it }

    fun boldOf(base: Typeface?): Typeface =
        boldTypefaces[base] ?: Typeface.create(base, Typeface.BOLD).also { boldTypefaces[base] = it }

    private fun checkColors(checked: Int, unchecked: Int, disabled: Int): ColorStateList = ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(disabled, checked, unchecked),
    )

    private fun focusStrokeState(focusColor: Int): ColorStateList = ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_focused), intArrayOf()),
        intArrayOf(Color.TRANSPARENT, focusColor, Color.TRANSPARENT),
    )
}

internal fun TextView.miniText(sizeSp: Int, color: Int, bold: Boolean = false, palette: MiniUiPalette? = null) {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat())
    setTextColor(color)
    if (bold) {
        typeface = palette?.boldOf(typeface) ?: Typeface.create(typeface, Typeface.BOLD)
    }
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
    palette: MiniUiPalette? = null,
): RippleDrawable {
    val colors = tokens.colors
    val radius = context.dp(radiusDp).toFloat()
    val focusStroke = context.dp(2).coerceAtLeast(1)
    val focusColor = if (primary) colors.onAccent else colors.focus
    val disabledFill = if (primary) colors.surface else fill
    val focusState = when {
        palette != null && primary -> palette.focusPrimaryState
        palette != null -> palette.focusNormalState
        else -> ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, focusColor, Color.TRANSPARENT),
        )
    }
    val content = if (gradient == null) {
        // 将纯色填充与焦点描边状态交给绘制它们的 Drawable，
        // 避免嵌套选择器还需从初始空状态切换。
        GradientDrawable().apply {
            cornerRadius = radius
            when {
                fill == Color.TRANSPARENT && disabledFill == Color.TRANSPARENT -> setColor(Color.TRANSPARENT)
                palette != null && primary && fill == colors.accent -> setColor(palette.primaryFillState)
                fill == disabledFill -> setColor(fill)
                else -> setColor(stateColor(fill, disabledFill))
            }
            setStroke(focusStroke, focusState)
        }
    } else {
        StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), rounded(disabledFill, radius))
            addState(intArrayOf(android.R.attr.state_focused), MiniGradientDrawable(gradient, radius, focusStroke, focusColor))
            addState(intArrayOf(), MiniGradientDrawable(gradient, radius, 0, 0))
        }
    }
    val rippleState = when {
        palette != null && primary -> palette.primaryRippleState
        palette != null -> palette.neutralRippleState
        else -> stateColor(if (primary) colors.pressOverlay else colors.neutralRipple, Color.TRANSPARENT)
    }
    // 在 View 同步 Drawable 状态和应用主题着色之前，先将各图层与其共享状态分离。
    return RippleDrawable(rippleState, content, rounded(Color.WHITE, radius)).apply { mutate() }
}

internal fun withAlpha(argb: Int, alpha: Int): Int =
    (argb and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

/** 将半透明叠加色按 src-over 混合到不透明背景色上，输出不透明 ARGB。 */
internal fun compositeOver(overlay: Int, background: Int): Int {
    val alpha = Color.alpha(overlay) / 255f
    val inv = 1f - alpha
    val r = (Color.red(background) * inv + Color.red(overlay) * alpha).roundToInt().coerceIn(0, 255)
    val g = (Color.green(background) * inv + Color.green(overlay) * alpha).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(background) * inv + Color.blue(overlay) * alpha).roundToInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
}

/** 零绘制间距占位符，供 `LinearLayout.SHOW_DIVIDER_MIDDLE` 复用，避免每项分配边距对象或触发绘制。 */
internal class GapDrawable(private val size: Int) : Drawable() {
    override fun draw(canvas: Canvas) = Unit
    override fun getIntrinsicWidth(): Int = size
    override fun getIntrinsicHeight(): Int = size
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Android")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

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
        if (box.left == 0f && box.top == 0f) {
            canvas.drawRoundRect(0f, 0f, box.right, box.bottom, radius, radius, fill)
        } else {
            canvas.save()
            canvas.translate(box.left, box.top)
            canvas.drawRoundRect(0f, 0f, box.width(), box.height(), radius, radius, fill)
            canvas.restore()
        }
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
