package mini.ui.sample

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import mini.ui.MiniTokens
import kotlin.math.roundToInt

// 原生 View 对照组，尺寸与内容均与样例的 MiniUI 版本一致。
internal fun nativeMediaCard(context: Context, tokens: MiniTokens, title: CharSequence, image: Drawable,
    click: () -> Unit): View = LinearLayout(context).apply {
    val d = tokens.dimensions
    val radius = context.dp(d.mediaRadius)
    nativeContainer(context, d.touchMin)
    background = rounded(tokens.colors.surface, radius)
    foreground = RippleDrawable(ColorStateList.valueOf(tokens.colors.neutralRipple), null, rounded(Color.WHITE, radius))
    clipToOutline = true
    addView(NativeCover(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setImageDrawable(image)
    }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    addView(nativeText(context, title, d.bodySp, tokens.colors.onSurface, true).apply {
        val padding = context.dp(d.spaceSm)
        setPaddingRelative(padding, padding, padding, padding)
    }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    contentDescription = title
    setOnClickListener { click() }
}

internal fun nativeRow(context: Context, tokens: MiniTokens, title: CharSequence, subtitle: CharSequence,
    click: () -> Unit): View = LinearLayout(context).apply {
    val d = tokens.dimensions
    val radius = context.dp(d.radius)
    nativeContainer(context, d.touchMin)
    gravity = Gravity.CENTER_VERTICAL
    background = RippleDrawable(ColorStateList.valueOf(tokens.colors.neutralRipple), rounded(tokens.colors.surface, radius), rounded(Color.WHITE, radius))
    val horizontal = context.dp(d.spaceMd)
    val vertical = context.dp(d.spaceSm)
    setPaddingRelative(horizontal, vertical, horizontal, vertical)
    addView(nativeText(context, title, d.bodySp, tokens.colors.onSurface, true), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    addView(nativeText(context, subtitle, d.captionSp, tokens.colors.muted), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
        topMargin = context.dp(d.spaceXs)
    })
    contentDescription = TextUtils.concat(title, "\n", subtitle)
    setOnClickListener { click() }
}

private class NativeCover(context: Context) : ImageView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(width, resolveSize((width * 0.75f).roundToInt(), heightMeasureSpec))
    }
}

private fun LinearLayout.nativeContainer(context: Context, touchMin: Int) {
    orientation = LinearLayout.VERTICAL
    minimumWidth = context.dp(touchMin)
    minimumHeight = context.dp(touchMin)
    isFocusable = true
    if (Build.VERSION.SDK_INT >= 29) isForceDarkAllowed = false
}

private fun nativeText(context: Context, value: CharSequence, sp: Int, color: Int, bold: Boolean = false) = TextView(context).apply {
    text = value
    textSize = sp.toFloat()
    setTextColor(color)
    letterSpacing = 0f
    if (bold) {
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

private fun rounded(fill: Int, radius: Int) = GradientDrawable().apply {
    cornerRadius = radius.toFloat()
    setColor(fill)
}

private fun Context.dp(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()
