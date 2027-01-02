package mini.ui

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.SeekBar
import kotlin.math.abs

/**
 * 边缘/全屏横滑判定的纯数学工具，便于 JVM 单元测试覆盖。
 */
object MiniSwipeMath {
    const val EDGE_WIDTH_DP = 24f
    const val MIN_THRESHOLD_DP = 40f
    const val MAX_THRESHOLD_DP = 56f
    const val FLING_VELOCITY_DP = 320f
    const val MIN_FLING_DISTANCE_DP = 12f
    const val CANCEL_VELOCITY_DP = 200f
    const val EDGE_AXIS_RATIO = 1.25f
    const val FULLSCREEN_AXIS_RATIO = 1.4f
    const val EDGE_MIN_MOVE_DP = 18f
    const val FULLSCREEN_MIN_MOVE_DP = 22f

    /** 按屏幕宽度计算滑动触发距离阈值（限制在 `minThreshold..maxThreshold` 之间）。 */
    fun distanceThreshold(widthPx: Float, minThresholdPx: Float, maxThresholdPx: Float): Float {
        if (!widthPx.isFinite() || widthPx <= 0f) return minThresholdPx.coerceAtLeast(0f)
        val safeMin = minThresholdPx.coerceAtLeast(0f)
        val safeMax = maxThresholdPx.coerceAtLeast(safeMin)
        return (widthPx * 0.25f).coerceIn(safeMin, safeMax)
    }

    /** 将位移限制在单方向有效区间 `[0, width]`（左缘）或 `[-width, 0]`（右缘）。 */
    fun clampOffset(dx: Float, widthPx: Float, fromLeft: Boolean): Float {
        if (!dx.isFinite() || !widthPx.isFinite() || widthPx <= 0f) return 0f
        return if (fromLeft) dx.coerceIn(0f, widthPx) else dx.coerceIn(-widthPx, 0f)
    }

    /**
     * 全屏横滑方向判定：`1`（左→右返回）、`-1`（右→左前进）、`0`（尚未达到阈值）、
     * `Int.MIN_VALUE`（垂直滚动优先或滑动方向未被允许，应取消本次手势）。
     */
    fun resolveFullScreenDirection(
        rawDx: Float,
        rawDy: Float,
        slop: Float,
        minMove: Float,
        axisRatio: Float,
        allowBack: Boolean,
        allowForward: Boolean,
    ): Int {
        if (!rawDx.isFinite() || !rawDy.isFinite()) return Int.MIN_VALUE
        val absDx = abs(rawDx)
        val absDy = abs(rawDy)
        if (absDy > slop && absDx <= absDy * 1.1f) return Int.MIN_VALUE
        if (absDx <= minMove || absDx <= absDy * axisRatio) return 0
        return when {
            rawDx > 0f && allowBack -> 1
            rawDx < 0f && allowForward -> -1
            else -> Int.MIN_VALUE
        }
    }

    /** 结合距离阈值、轻扫速度与反向取消速度判定是否触发滑动动作。 */
    fun shouldTrigger(
        dx: Float,
        velocityX: Float,
        fromLeft: Boolean,
        distanceThreshold: Float,
        flingVelocity: Float = Float.MAX_VALUE,
        minFlingDistance: Float = 0f,
        cancelVelocity: Float = Float.MAX_VALUE,
    ): Boolean {
        if (!dx.isFinite() || !velocityX.isFinite()) return false
        val signedDx = if (fromLeft) dx else -dx
        val signedVelocity = if (fromLeft) velocityX else -velocityX
        if (signedVelocity <= -cancelVelocity) return false
        if (signedDx > distanceThreshold) return true
        return signedDx >= minFlingDistance && signedVelocity >= flingVelocity
    }
}

/**
 * [MiniSwipeBackLayout] 的宿主回调接口；页面栈、缓存视图与桌面退出均由宿主决定。
 */
interface MiniSwipeBackCallbacks {
    /** 当前是否处于应用内可返回子页。 */
    fun canSwipeBack(): Boolean = false

    /** 返回时可预览的上一页视图（可为 `null`，为 `null` 时仅平移当前页）。 */
    fun resolveBackPreview(): View? = null

    /** 子页滑动返回达到阈值时回调；宿主应执行导航切换或滑出动画。 */
    fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) {}

    /** 当前是否位于根页面且允许右滑拖动实时预览桌面（需配合透明窗口主题）。 */
    fun canSwipeToHome(): Boolean = false

    /** 根页面滑出完成（已平移至 `width`）后回调；宿主通常调用 [MiniHomeExit.finishWithoutTransition]。 */
    fun onSwipeToHomeCommitted(dragOffsetX: Float) {}

    /** 是否允许向左滑动推进下一页。 */
    fun canSwipeForward(): Boolean = false

    /** 前进时可预览的下一页视图。 */
    fun resolveForwardPreview(): View? = null

    /** 向左滑动推进达到阈值时回调。 */
    fun onSwipeForwardCommitted(dragOffsetX: Float, previewView: View?) {}

    /**
     * 向左滑动推进达到阈值时回调，显式携带真正的退场视图 [outgoingView]，
     * 避免宿主在 [previewView] 已插入顶层后误取 `getChildAt(childCount - 1)`。
     */
    fun onSwipeForwardCommitted(dragOffsetX: Float, previewView: View?, outgoingView: View?) {
        onSwipeForwardCommitted(dragOffsetX, previewView)
    }

    /** 拖拽未达到阈值或被取消并回弹后回调，便于宿主及时回收预览状态。 */
    fun onSwipeCancelled() {}

    /** 每次 `ACTION_DOWN` 开始前的钩子（例如取消遗留收尾动画）。 */
    fun beforeTouchDown() {}

    /** 自定义受保护控件判定（如正在选择的文本、可缩放画布等）；返回 `true` 时不拦截横滑。 */
    fun isControlProtected(view: View, rawX: Float, rawY: Float): Boolean = false
}

/**
 * 手表端左滑返回与预见性返回桌面容器。
 *
 * - 支持左侧边缘（`24dp`）触发，也支持按需开启全屏空白区横滑（自动避开 [SeekBar]、[EditText]、
 *   [MiniSeekRow]、[HorizontalScrollView] 及宿主自定义受保护区域）。
 * - 根页面右滑且 [MiniSwipeBackCallbacks.canSwipeToHome] 为 `true` 时，容器保持透明并仅平移根视图，
 *   配合 `MiniUiWindowTranslucent` 即可在 API 23–33 实时露出底层系统桌面。
 * - 高频 `ACTION_MOVE` 位移通过双 [MiniDragFrame] 合并到 VSync 帧，零逐帧对象分配。
 * - `VelocityTracker` 在 `ACTION_UP`、`ACTION_CANCEL`、`onDetachedFromWindow` 中确保回收。
 */
class MiniSwipeBackLayout(
    context: Context,
    var tokens: MiniTokens = MiniTokens.Dark,
) : FrameLayout(context) {
    private enum class DragMode { NONE, IN_APP_BACK, HOME_PREVIEW, FORWARD }

    var callbacks: MiniSwipeBackCallbacks? = null
    var fullScreenSwipeEnabled: Boolean = false
    var hapticFeedbackEnabledOnCommit: Boolean = false
    var edgeWidthDp: Float = MiniSwipeMath.EDGE_WIDTH_DP

    /**
     * 全屏横滑时是否默认保护所有 [EditText]（防止在单行输入框内误触发返回）。
     * 若宿主为全屏多行编辑页并希望仅在有选区时保护，可设为 `false` 并在
     * [MiniSwipeBackCallbacks.isControlProtected] 中按需判定。
     */
    var protectEditTextOnFullScreenSwipe: Boolean = true

    /** 可选左缘轻遮罩色（默认 `0` 关闭，保持最少图层原则）。 */
    var homePreviewScrimColor: Int = 0

    /**
     * 应用内返回（`IN_APP_BACK`）与前进（`FORWARD`）拖拽时是否在底层垫入不透明 `tokens.colors.background`。
     * 默认开启，确保即使无预览缓存也绝不露出透明窗口下的系统桌面；弹窗卡片滑关请设为 `false`。
     */
    var showInAppBackdrop: Boolean = true

    private val topDragFrame = MiniDragFrame(horizontal = true)
    private val previewDragFrame = MiniDragFrame(horizontal = true)
    private val location = IntArray(2)
    private val viewConfig get() = ViewConfiguration.get(context)
    private val slop get() = viewConfig.scaledTouchSlop
    private val density get() = resources.displayMetrics.density

    private var downX = 0f
    private var downY = 0f
    private var edgeDir = 0 // 1: 左->右, -1: 右->左, 0: 未定
    private var fullScreenGesture = false
    private var allowFullScreenBack = false
    private var allowFullScreenForward = false
    private var dragging = false
    private var childDisallowedIntercept = false
    private var interceptedInDispatch = false
    private var dragMode = DragMode.NONE
    private var topView: View? = null
    private var previewView: View? = null
    private var previewAddedByUs = false
    private var velocityTracker: VelocityTracker? = null
    private var scrimView: View? = null
    private var inAppBackdropView: View? = null

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        childDisallowedIntercept = disallowIntercept
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (interceptedInDispatch) {
            if (event.actionMasked == MotionEvent.ACTION_MOVE) {
                velocityTracker?.addMovement(event)
            }
            return onTouchEvent(event)
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                callbacks?.beforeTouchDown()
                resetGestureState(keepViews = false)
                downX = event.x
                downY = event.y
                val cb = callbacks
                if (cb != null) {
                    val edgePx = edgeWidthDp * density
                    val allowBack = cb.canSwipeBack() || cb.canSwipeToHome()
                    val allowForward = cb.canSwipeForward()
                    val fromLeftEdge = event.x < edgePx && allowBack
                    val fromRightEdge = event.x > width - edgePx && allowForward
                    when {
                        fromLeftEdge -> {
                            edgeDir = 1
                            fullScreenGesture = false
                        }
                        fromRightEdge -> {
                            edgeDir = -1
                            fullScreenGesture = false
                        }
                        fullScreenSwipeEnabled && (allowBack || allowForward) &&
                            !hitsProtectedControl(this, event.rawX, event.rawY, cb) -> {
                            edgeDir = 0
                            fullScreenGesture = true
                            allowFullScreenBack = allowBack
                            allowFullScreenForward = allowForward
                        }
                    }
                    if (edgeDir != 0 || fullScreenGesture) {
                        velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (edgeDir != 0 || fullScreenGesture) {
                    velocityTracker?.addMovement(event)
                    if (!dragging && childDisallowedIntercept && tryStartDrag(event)) {
                        interceptedInDispatch = true
                        val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                        try {
                            super.dispatchTouchEvent(cancel)
                        } finally {
                            cancel.recycle()
                        }
                        return true
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) resetGestureState(keepViews = false)
            }
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP && !dragging) {
            resetGestureState(keepViews = false)
        }
        return handled
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> if (!dragging) {
                resetGestureState(keepViews = false)
            }
            MotionEvent.ACTION_MOVE -> if (edgeDir != 0 || fullScreenGesture) {
                return tryStartDrag(event)
            }
        }
        return false
    }

    private fun tryStartDrag(event: MotionEvent): Boolean {
        val rawDx = event.x - downX
        val rawDy = event.y - downY
        val axisRatio = if (fullScreenGesture) MiniSwipeMath.FULLSCREEN_AXIS_RATIO else MiniSwipeMath.EDGE_AXIS_RATIO
        val minMove = maxOf(
            slop.toFloat(),
            (if (fullScreenGesture) MiniSwipeMath.FULLSCREEN_MIN_MOVE_DP else MiniSwipeMath.EDGE_MIN_MOVE_DP) * density,
        )
        if (edgeDir == 0 && fullScreenGesture) {
            val resolved = MiniSwipeMath.resolveFullScreenDirection(
                rawDx = rawDx,
                rawDy = rawDy,
                slop = slop.toFloat(),
                minMove = minMove,
                axisRatio = axisRatio,
                allowBack = allowFullScreenBack,
                allowForward = allowFullScreenForward,
            )
            if (resolved == Int.MIN_VALUE) {
                resetGestureState(keepViews = false)
            } else if (resolved != 0) {
                edgeDir = resolved
                if (beginDrag(edgeDir > 0)) {
                    dragging = true
                    updateDragOffset(currentOffset(event))
                    return true
                }
                resetGestureState(keepViews = false)
            }
            return false
        }
        val signedDx = rawDx * edgeDir
        val absDx = abs(rawDx)
        val absDy = abs(rawDy)
        val verticalDominant = absDy > slop && absDx <= absDy * (if (fullScreenGesture) 1.1f else 1.0f)
        val wrongDirection = fullScreenGesture && signedDx < -slop
        if (verticalDominant || wrongDirection) {
            resetGestureState(keepViews = false)
        } else if (signedDx > minMove && absDx > absDy * axisRatio) {
            if (beginDrag(edgeDir > 0)) {
                dragging = true
                updateDragOffset(currentOffset(event))
                return true
            }
            resetGestureState(keepViews = false)
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && (edgeDir != 0 || fullScreenGesture)) onInterceptTouchEvent(event)
                if (dragging) updateDragOffset(currentOffset(event))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                val velocityX = if (dragging && event.actionMasked == MotionEvent.ACTION_UP) {
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000, viewConfig.scaledMaximumFlingVelocity.toFloat())
                    velocityTracker?.xVelocity ?: 0f
                } else 0f
                if (dragging) {
                    val cancelled = event.actionMasked != MotionEvent.ACTION_UP
                    val offset = currentOffset(event)
                    if (!cancelled) updateDragOffset(offset)
                    finishDrag(offset, velocityX, cancelled)
                } else {
                    resetGestureState(keepViews = false)
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    /** 取消正在进行的拖拽并清理预览/速度跟踪器（如 `onDestroy` 或外部页面切换时调用）。 */
    fun cancelActiveDrag() {
        topDragFrame.cancel()
        previewDragFrame.cancel()
        val top = topView
        val preview = previewView
        val added = previewAddedByUs
        resetGestureState(keepViews = false)
        top?.let { MiniTransitions.cancelAndReset(it) }
        preview?.let {
            MiniTransitions.cancelAndReset(it)
            if (added && it.parent === this) removeView(it)
        }
        removeScrim()
        removeInAppBackdrop()
    }

    override fun onDetachedFromWindow() {
        topDragFrame.cancel()
        previewDragFrame.cancel()
        recycleVelocity()
        removeScrim()
        removeInAppBackdrop()
        super.onDetachedFromWindow()
    }

    private fun beginDrag(fromLeft: Boolean): Boolean {
        val cb = callbacks ?: return false
        val currentTop = findTopContentView() ?: return false
        val mode = when {
            fromLeft && cb.canSwipeBack() -> DragMode.IN_APP_BACK
            fromLeft && cb.canSwipeToHome() -> DragMode.HOME_PREVIEW
            !fromLeft && cb.canSwipeForward() -> DragMode.FORWARD
            else -> DragMode.NONE
        }
        if (mode == DragMode.NONE) return false
        currentTop.animate().cancel()
        val candidatePreview = when (mode) {
            DragMode.IN_APP_BACK -> cb.resolveBackPreview()?.takeIf { it !== currentTop }
            DragMode.FORWARD -> cb.resolveForwardPreview()?.takeIf { it !== currentTop }
            else -> null
        }
        var added = false
        if (mode == DragMode.IN_APP_BACK || mode == DragMode.FORWARD) {
            if (showInAppBackdrop) ensureInAppBackdrop()
        }
        if (candidatePreview != null) {
            candidatePreview.animate().cancel()
            candidatePreview.alpha = 1f
            candidatePreview.translationY = 0f
            candidatePreview.scaleX = 1f
            candidatePreview.scaleY = 1f
            if (candidatePreview.parent !== this) {
                (candidatePreview.parent as? ViewGroup)?.removeView(candidatePreview)
                if (mode == DragMode.FORWARD) {
                    addView(candidatePreview, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                } else {
                    val insertIdx = if (inAppBackdropView?.parent === this) 1 else 0
                    addView(candidatePreview, insertIdx.coerceAtMost(childCount), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                }
                added = true
            } else if (mode == DragMode.IN_APP_BACK && indexOfChild(candidatePreview) > indexOfChild(currentTop)) {
                currentTop.bringToFront()
            } else if (mode == DragMode.FORWARD && indexOfChild(candidatePreview) < indexOfChild(currentTop)) {
                candidatePreview.bringToFront()
            }
        }
        if (mode == DragMode.HOME_PREVIEW && homePreviewScrimColor != 0) {
            ensureScrim(below = currentTop)
        }
        dragMode = mode
        topView = currentTop
        previewView = candidatePreview
        previewAddedByUs = added
        return true
    }

    private fun updateDragOffset(offsetX: Float) {
        val top = topView ?: return
        val w = width.coerceAtLeast(1).toFloat()
        val preview = previewView
        when (dragMode) {
            DragMode.IN_APP_BACK -> {
                topDragFrame.schedule(top, offsetX)
                preview?.let { previewDragFrame.schedule(it, -w + offsetX) }
            }
            DragMode.HOME_PREVIEW -> {
                topDragFrame.schedule(top, offsetX)
                scrimView?.let { scrim ->
                    val progress = (offsetX / w).coerceIn(0f, 1f)
                    scrim.alpha = 1f - progress
                }
            }
            DragMode.FORWARD -> {
                topDragFrame.schedule(top, offsetX)
                preview?.let { previewDragFrame.schedule(it, w + offsetX) }
            }
            DragMode.NONE -> Unit
        }
    }

    private fun finishDrag(offsetX: Float, velocityX: Float, cancelled: Boolean) {
        topDragFrame.flush()
        previewDragFrame.flush()
        val mode = dragMode
        val top = topView
        val preview = previewView
        val added = previewAddedByUs
        val fromLeft = edgeDir > 0
        resetGestureState(keepViews = false)
        if (top == null || mode == DragMode.NONE) {
            removeScrim()
            removeInAppBackdrop()
            return
        }
        val w = width.coerceAtLeast(1).toFloat()
        val threshold = MiniSwipeMath.distanceThreshold(
            w,
            MiniSwipeMath.MIN_THRESHOLD_DP * density,
            MiniSwipeMath.MAX_THRESHOLD_DP * density,
        )
        val triggered = !cancelled && MiniSwipeMath.shouldTrigger(
            dx = offsetX,
            velocityX = velocityX,
            fromLeft = fromLeft,
            distanceThreshold = threshold,
            flingVelocity = MiniSwipeMath.FLING_VELOCITY_DP * density,
            minFlingDistance = MiniSwipeMath.MIN_FLING_DISTANCE_DP * density,
            cancelVelocity = MiniSwipeMath.CANCEL_VELOCITY_DP * density,
        )
        if (!triggered) {
            settleBackToOrigin(top, preview, added, mode, w)
            return
        }
        if (hapticFeedbackEnabledOnCommit) MiniHaptics.tap(this)
        when (mode) {
            DragMode.IN_APP_BACK -> {
                callbacks?.onSwipeBackCommitted(offsetX, preview)
                removeInAppBackdrop()
            }
            DragMode.FORWARD -> {
                callbacks?.onSwipeForwardCommitted(offsetX, preview, top)
                removeInAppBackdrop()
            }
            DragMode.HOME_PREVIEW -> {
                val duration = MiniTransitions.settleDuration(
                    remaining = w - offsetX,
                    span = w,
                    fullMs = tokens.motion.pageExitMs.toLong(),
                    minMs = tokens.motion.minSettleMs.toLong(),
                )
                val easing = MiniTransitions.interpolator(tokens.motion.standardEasing)
                scrimView?.animate()?.alpha(0f)?.setDuration(duration)?.setInterpolator(easing)?.start()
                MiniTransitions.settle(top, horizontal = true, target = w, durationMs = duration, interpolator = easing) {
                    removeScrim()
                    callbacks?.onSwipeToHomeCommitted(w)
                }
            }
            DragMode.NONE -> Unit
        }
    }

    private fun settleBackToOrigin(
        top: View,
        preview: View?,
        added: Boolean,
        mode: DragMode,
        widthPx: Float,
    ) {
        val start = top.translationX
        val duration = MiniTransitions.settleDuration(
            remaining = start,
            span = widthPx,
            fullMs = tokens.motion.pageExitMs.toLong(),
            minMs = tokens.motion.minSettleMs.toLong(),
        )
        val easing = MiniTransitions.interpolator(tokens.motion.standardEasing)
        if (mode == DragMode.HOME_PREVIEW) {
            scrimView?.animate()?.alpha(1f)?.setDuration(duration)?.setInterpolator(easing)?.start()
        }
        if (preview != null) {
            val previewTarget = if (mode == DragMode.FORWARD) widthPx else -widthPx
            MiniTransitions.settle(preview, horizontal = true, target = previewTarget, durationMs = duration, interpolator = easing) {
                if (added && preview.parent === this) removeView(preview)
                preview.translationX = 0f
            }
        }
        MiniTransitions.settle(top, horizontal = true, target = 0f, durationMs = duration, interpolator = easing) {
            if (mode == DragMode.HOME_PREVIEW) removeScrim()
            if (mode == DragMode.IN_APP_BACK || mode == DragMode.FORWARD) removeInAppBackdrop()
            callbacks?.onSwipeCancelled()
        }
    }

    /** 返回顶层可见内容视图（跳过内置遮罩与不透明底板，及可选的 [excluding]）。 */
    fun findTopContentView(excluding: View? = null): View? {
        for (i in childCount - 1 downTo 0) {
            val child = getChildAt(i)
            if (child !== scrimView && child !== inAppBackdropView && child !== excluding && child.visibility == View.VISIBLE) {
                return child
            }
        }
        return null
    }

    private fun ensureInAppBackdrop() {
        val existing = inAppBackdropView
        if (existing != null) {
            existing.setBackgroundColor(tokens.colors.background)
            if (existing.parent === this && indexOfChild(existing) != 0) {
                removeView(existing)
                addView(existing, 0, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            return
        }
        val backdrop = View(context).apply {
            setBackgroundColor(tokens.colors.background)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(backdrop, 0, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        inAppBackdropView = backdrop
    }

    private fun removeInAppBackdrop() {
        inAppBackdropView?.let {
            if (it.parent === this) removeView(it)
        }
        inAppBackdropView = null
    }

    private fun ensureScrim(below: View) {
        val existing = scrimView
        if (existing != null) {
            existing.setBackgroundColor(homePreviewScrimColor)
            existing.alpha = 1f
            return
        }
        val scrim = View(context).apply {
            setBackgroundColor(homePreviewScrimColor)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val index = indexOfChild(below).coerceAtLeast(0)
        addView(scrim, index, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        scrimView = scrim
    }

    private fun removeScrim() {
        scrimView?.let {
            it.animate().cancel()
            if (it.parent === this) removeView(it)
        }
        scrimView = null
    }

    private fun currentOffset(event: MotionEvent): Float =
        MiniSwipeMath.clampOffset(event.x - downX, width.toFloat(), edgeDir > 0)

    private fun resetGestureState(keepViews: Boolean) {
        edgeDir = 0
        fullScreenGesture = false
        allowFullScreenBack = false
        allowFullScreenForward = false
        dragging = false
        childDisallowedIntercept = false
        interceptedInDispatch = false
        dragMode = DragMode.NONE
        if (!keepViews) {
            topView = null
            previewView = null
            previewAddedByUs = false
        }
        recycleVelocity()
    }

    private fun recycleVelocity() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun hitsProtectedControl(
        view: View,
        rawX: Float,
        rawY: Float,
        cb: MiniSwipeBackCallbacks,
    ): Boolean {
        if (view !== this && !view.isShown) return false
        val isBuiltInProtected = view is SeekBar ||
            (protectEditTextOnFullScreenSwipe && view is EditText) ||
            view is MiniSeekRow ||
            view is HorizontalScrollView
        if (isBuiltInProtected || cb.isControlProtected(view, rawX, rawY)) {
            view.getLocationOnScreen(location)
            if (rawX >= location[0] && rawX <= location[0] + view.width &&
                rawY >= location[1] && rawY <= location[1] + view.height
            ) {
                return true
            }
        }
        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0) {
                if (hitsProtectedControl(view.getChildAt(i), rawX, rawY, cb)) return true
            }
        }
        return false
    }
}

/**
 * 为 [MiniUi.dialog] / [MiniUi.confirm] 挂载统一的全屏/左缘右滑关闭能力。
 * 复用 [MiniSwipeBackLayout]（自动避开 [EditText]、[SeekBar]、[MiniSeekRow]、[HorizontalScrollView]）
 * 与 [MiniTransitions.settle]，关闭前清除弹窗窗口退出动画以避免闪烁。
 */
object MiniDialogSwipe {
    fun attach(
        dialog: Dialog,
        tokens: MiniTokens = MiniTokens.Dark,
        fullScreenSwipeEnabled: Boolean = true,
        hapticFeedback: Boolean = false,
    ) {
        val contentHost = dialog.findViewById<ViewGroup>(android.R.id.content) ?: return
        val card = contentHost.getChildAt(0) ?: return
        if (card is MiniSwipeBackLayout) return
        contentHost.clipChildren = false
        contentHost.clipToPadding = false
        val cardLp = card.layoutParams
        val gesture = MiniSwipeBackLayout(dialog.context, tokens).apply {
            clipChildren = false
            clipToPadding = false
            this.fullScreenSwipeEnabled = fullScreenSwipeEnabled
            this.showInAppBackdrop = false
            hapticFeedbackEnabledOnCommit = hapticFeedback
        }
        var dismissing = false
        gesture.callbacks = object : MiniSwipeBackCallbacks {
            override fun canSwipeBack(): Boolean = !dismissing

            override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) {
                dismissing = true
                val span = gesture.width.coerceAtLeast(1).toFloat()
                val duration = MiniTransitions.settleDuration(
                    remaining = span - card.translationX,
                    span = span,
                    fullMs = tokens.motion.pageExitMs.toLong(),
                    minMs = tokens.motion.minSettleMs.toLong(),
                )
                val cancelNow = {
                    if (dialog.isShowing) {
                        dialog.window?.setWindowAnimations(0)
                        dialog.cancel()
                    }
                }
                val easing = MiniTransitions.interpolator(tokens.motion.standardEasing)
                MiniTransitions.settle(card, horizontal = true, target = span, durationMs = duration, interpolator = easing, onEnd = cancelNow)
            }
        }
        gesture.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit

            override fun onViewDetachedFromWindow(v: View) {
                gesture.cancelActiveDrag()
                MiniTransitions.cancelAndReset(card)
            }
        })
        contentHost.removeView(card)
        gesture.addView(
            card,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                cardLp?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        contentHost.addView(gesture, cardLp)
    }
}
