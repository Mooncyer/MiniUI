package mini.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import kotlin.math.abs

/**
 * 面向手表短促交互的无状态动效原语。
 *
 * - 仅操作合成层属性（`alpha`、`translationX/Y`、`scaleX/Y`），不触发 `requestLayout()`。
 * - 自动尊重系统动画开关；关闭动效或位移小于 `0.5px` 时立即落位并同步执行 `onEnd`。
 * - 不接管宿主导航栈、页面缓存或业务状态。
 */
object MiniTransitions {
    private var _standard: Interpolator? = null
    private var _enter: Interpolator? = null
    private var _exit: Interpolator? = null
    private val standardInterpolator: Interpolator get() = _standard ?: pathInterpolator(MiniEasing.Standard).also { _standard = it }
    private val enterInterpolator: Interpolator get() = _enter ?: pathInterpolator(MiniEasing.Enter).also { _enter = it }
    private val exitInterpolator: Interpolator get() = _exit ?: pathInterpolator(MiniEasing.Exit).also { _exit = it }

    /**
     * 检查系统是否启用了动画。
     * API 26+ 使用 `ValueAnimator.areAnimatorsEnabled()`；API 23–25 读取 `ANIMATOR_DURATION_SCALE`。
     */
    fun isEnabled(context: Context): Boolean = if (Build.VERSION.SDK_INT >= 26) {
        ValueAnimator.areAnimatorsEnabled()
    } else {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) != 0f
    }

    /** 将语义缓动曲线映射为 Android 原生 [PathInterpolator]；内置预设共享只读实例。 */
    fun interpolator(easing: MiniEasing): Interpolator = when (easing) {
        MiniEasing.Standard -> standardInterpolator
        MiniEasing.Enter -> enterInterpolator
        MiniEasing.Exit -> exitInterpolator
        else -> pathInterpolator(easing)
    }

    /**
     * 按剩余距离占总跨度的比例缩放收尾时长，避免拖拽接近终点时仍播放完整时长。
     */
    fun settleDuration(remaining: Float, span: Float, fullMs: Long, minMs: Long = 45L): Long {
        if (fullMs <= 0L) return 0L
        val safeMin = minMs.coerceIn(0L, fullMs)
        if (!remaining.isFinite() || !span.isFinite() || span <= 0f) return fullMs
        val ratio = (abs(remaining) / span.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (ratio * fullMs).toLong().coerceIn(safeMin, fullMs)
    }

    /** 将视图的水平或垂直位移平滑收敛至 [target]。 */
    fun settle(
        view: View,
        horizontal: Boolean,
        target: Float,
        durationMs: Long,
        interpolator: Interpolator = standardInterpolator,
        onEnd: (() -> Unit)? = null,
    ) {
        view.animate().cancel()
        val start = if (horizontal) view.translationX else view.translationY
        if (!isEnabled(view.context) || durationMs <= 0L || abs(start - target) < 0.5f) {
            if (horizontal) view.translationX = target else view.translationY = target
            onEnd?.invoke()
            return
        }
        val animator = view.animate()
        if (horizontal) animator.translationX(target) else animator.translationY(target)
        animator
            .setInterpolator(interpolator)
            .setDuration(durationMs)
            .withEndAction(onEnd?.let { Runnable { it() } })
            .start()
    }

    /** 轻量淡入轻滑进场，适合单页替换挂载（如阅读器切页）。 */
    fun enterFadeSlide(
        view: View,
        tokens: MiniTokens = MiniTokens.Dark,
        fromRight: Boolean = true,
        onEnd: (() -> Unit)? = null,
    ) {
        view.animate().cancel()
        val motion = tokens.motion
        if (!isEnabled(view.context) || motion.pageEnterMs <= 0) {
            view.alpha = 1f
            view.translationX = 0f
            onEnd?.invoke()
            return
        }
        val offset = view.context.dp(motion.enterOffsetDp).toFloat() * if (fromRight) 1f else -1f
        view.alpha = motion.enterStartAlpha
        view.translationX = offset
        view.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(motion.pageEnterMs.toLong())
            .setInterpolator(interpolator(motion.enterEasing))
            .withEndAction(onEnd?.let { Runnable { it() } })
            .start()
    }

    /**
     * 无状态水平推入转场（纯 `translationX`，避免全屏离屏 alpha 图层开销）。
     * 完成后会移除 [oldView] 并复位其位移，便于宿主安全复用缓存视图。
     */
    fun pushHorizontal(
        container: ViewGroup,
        oldView: View?,
        newView: View,
        tokens: MiniTokens = MiniTokens.Dark,
        onEnd: (() -> Unit)? = null,
    ) {
        val motion = tokens.motion
        val width = transitionWidth(container)
        val outgoing = oldView?.takeIf { it !== newView }
        outgoing?.animate()?.cancel()
        newView.animate().cancel()
        newView.alpha = 1f
        newView.translationY = 0f
        cleanupExtraChildren(container, outgoing, newView)
        if (newView.parent !== container) {
            (newView.parent as? ViewGroup)?.removeView(newView)
            container.addView(newView, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        } else if (container.childCount > 0 && container.getChildAt(container.childCount - 1) !== newView) {
            newView.bringToFront()
        }
        if (!isEnabled(container.context) || motion.pageEnterMs <= 0) {
            outgoing?.let {
                if (it.parent === container) container.removeView(it)
                it.translationX = 0f
            }
            newView.translationX = 0f
            onEnd?.invoke()
            return
        }
        val oldOffset = outgoing?.translationX?.coerceIn(-width, 0f) ?: 0f
        newView.translationX = width + oldOffset
        val duration = settleDuration(
            remaining = newView.translationX,
            span = width,
            fullMs = motion.pageEnterMs.toLong(),
            minMs = motion.minSettleMs.toLong(),
        )
        val easing = interpolator(motion.enterEasing)
        outgoing?.let {
            settle(it, horizontal = true, target = -width, durationMs = duration, interpolator = easing)
        }
        settle(newView, horizontal = true, target = 0f, durationMs = duration, interpolator = easing) {
            outgoing?.let {
                it.animate().cancel()
                if (it.parent === container) container.removeView(it)
                it.translationX = 0f
            }
            onEnd?.invoke()
        }
    }

    /**
     * 无状态水平返回/滑出转场（纯 `translationX`）。
     * 若传入 [newView]，将按视差方式同步滑回 `0f`；若为 `null`，仅将 [oldView] 滑出右侧。
     */
    fun popHorizontal(
        container: ViewGroup,
        oldView: View,
        newView: View? = null,
        dragOffsetX: Float = 0f,
        tokens: MiniTokens = MiniTokens.Dark,
        onEnd: (() -> Unit)? = null,
    ) {
        val motion = tokens.motion
        val width = transitionWidth(container)
        val incoming = newView?.takeIf { it !== oldView }
        oldView.animate().cancel()
        incoming?.animate()?.cancel()
        val progress = maxOf(dragOffsetX, oldView.translationX).coerceIn(0f, width)
        cleanupExtraChildren(container, oldView, incoming)
        if (incoming != null) {
            incoming.alpha = 1f
            incoming.translationY = 0f
            if (incoming.parent !== container) {
                (incoming.parent as? ViewGroup)?.removeView(incoming)
                container.addView(incoming, 0, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            } else if (oldView.parent === container && container.indexOfChild(incoming) > container.indexOfChild(oldView)) {
                oldView.bringToFront()
            }
        }
        if (!isEnabled(container.context) || motion.pageExitMs <= 0) {
            if (oldView.parent === container) container.removeView(oldView)
            oldView.translationX = 0f
            incoming?.translationX = 0f
            onEnd?.invoke()
            return
        }
        val duration = settleDuration(
            remaining = width - progress,
            span = width,
            fullMs = motion.pageExitMs.toLong(),
            minMs = motion.minSettleMs.toLong(),
        )
        // 使用 standardEasing 而非加速型 exitEasing，避免返回时起步停滞与末端撞停。
        val easing = interpolator(motion.standardEasing)
        oldView.translationX = progress
        if (incoming != null) {
            incoming.translationX = -width + progress
            settle(incoming, horizontal = true, target = 0f, durationMs = duration, interpolator = easing)
        }
        settle(oldView, horizontal = true, target = width, durationMs = duration, interpolator = easing) {
            if (oldView.parent === container) container.removeView(oldView)
            oldView.translationX = 0f
            onEnd?.invoke()
        }
    }

    /** 局部内容（如 [MiniStatus] 状态切换）轻量交叉淡入替换。 */
    fun swapContent(
        container: ViewGroup,
        incoming: View,
        tokens: MiniTokens = MiniTokens.Dark,
        onEnd: (() -> Unit)? = null,
    ) {
        val motion = tokens.motion
        val outgoing = ArrayList<View>(container.childCount)
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            child.animate().cancel()
            if (child !== incoming) outgoing.add(child)
        }
        cancelAndReset(incoming)
        if (incoming.parent !== container) {
            (incoming.parent as? ViewGroup)?.removeView(incoming)
            container.addView(incoming, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        if (outgoing.isEmpty() || !isEnabled(container.context) || motion.stateFadeMs <= 0) {
            for (old in outgoing) {
                if (old.parent === container) container.removeView(old)
            }
            incoming.alpha = 1f
            onEnd?.invoke()
            return
        }
        val duration = motion.stateFadeMs.toLong()
        incoming.alpha = 0f
        outgoing.forEach { old ->
            old.animate()
                .alpha(0f)
                .setDuration(duration)
                .setInterpolator(interpolator(motion.standardEasing))
                .withEndAction {
                    if (old.parent === container) container.removeView(old)
                    old.alpha = 1f
                }
                .start()
        }
        incoming.animate()
            .alpha(1f)
            .setDuration(duration)
            .setInterpolator(interpolator(motion.standardEasing))
            .withEndAction(onEnd?.let { Runnable { it() } })
            .start()
    }

    /**
     * 为需要触感缩放反馈的控件挂载轻按压微缩放（默认不启用，不影响水波纹与点击事件分发）。
     */
    @SuppressLint("ClickableViewAccessibility")
    fun attachPressScale(view: View, tokens: MiniTokens = MiniTokens.Dark) {
        val motion = tokens.motion
        view.setOnTouchListener { target, event ->
            if (!target.isEnabled || !isEnabled(target.context)) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    target.animate().cancel()
                    target.animate()
                        .scaleX(motion.pressScale)
                        .scaleY(motion.pressScale)
                        .setDuration(motion.pressMs.toLong())
                        .setInterpolator(interpolator(motion.standardEasing))
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    target.animate().cancel()
                    target.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(motion.releaseMs.toLong())
                        .setInterpolator(interpolator(motion.standardEasing))
                        .start()
                }
            }
            false
        }
    }

    /** 取消挂起动画并重置合成层变换属性，适合 `RecyclerView` 回收或转场被打断时调用。 */
    fun cancelAndReset(view: View) {
        view.animate().cancel()
        view.alpha = 1f
        view.translationX = 0f
        view.translationY = 0f
        view.scaleX = 1f
        view.scaleY = 1f
    }

    private fun cleanupExtraChildren(container: ViewGroup, keepFirst: View?, keepSecond: View?) {
        for (i in container.childCount - 1 downTo 0) {
            val child = container.getChildAt(i)
            if (child !== keepFirst && child !== keepSecond) {
                cancelAndReset(child)
                container.removeViewAt(i)
            }
        }
    }

    private fun pathInterpolator(easing: MiniEasing): Interpolator =
        PathInterpolator(easing.x1, easing.y1, easing.x2, easing.y2)

    private fun transitionWidth(container: ViewGroup): Float {
        val measured = container.width
        return if (measured > 0) measured.toFloat()
        else container.resources.displayMetrics.widthPixels.coerceAtLeast(1).toFloat()
    }
}

/**
 * 基于 `postOnAnimation` 合并高频触摸偏移，避免单帧多次写入 `translationX/Y`。
 *
 * 复用单个 `Runnable`（拖动过程中零对象分配）；宿主在视图销毁或分离时应调用 [cancel]。
 */
class MiniDragFrame(private val horizontal: Boolean) {
    private var view: View? = null
    private var offset = 0f
    private val callback = Runnable { apply() }

    fun schedule(target: View, value: Float) {
        if (view !== target) {
            cancel()
            view = target
            target.postOnAnimation(callback)
        }
        offset = value
    }

    fun flush() {
        view?.removeCallbacks(callback)
        apply()
    }

    fun cancel() {
        view?.removeCallbacks(callback)
        view = null
    }

    private fun apply() {
        val target = view ?: return
        view = null
        if (horizontal) target.translationX = offset else target.translationY = offset
    }
}
