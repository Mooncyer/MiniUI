package mini.ui

import android.content.Context
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

enum class CrownMode {
    /** 仅在 API 26+ 接收 `SOURCE_ROTARY_ENCODER` 的 `AXIS_SCROLL`；API 23–25 下始终返回 `false`。 */
    STANDARD,
    /** 兼容 OPPO Watch 固件上报路径，按 `AXIS_VSCROLL → AXIS_SCROLL → AXIS_HSCROLL` 取首个非零有限值并转为纵向滚动。 */
    OPPO,
}

/**
 * 按需启用的滚动分发器。宿主应在默认的通用运动事件分发之前调用。
 *
 * - [pixelsPerUnit] 单位为物理像素（px）；如需跨 DPI 一致的滚动手感，可使用 [fromDp]。
 * - [target] 适用于 `ScrollView` / `RecyclerView` 等响应 `scrollBy(0, y)` 的视图，不适用于 `ListView`。
 * - 内部以弱引用持有 [target]，但宿主在页面离开或弹窗遮挡时仍应主动置空以避免误滚。
 */
class CrownDispatcher(
    val mode: CrownMode = CrownMode.STANDARD,
    pixelsPerUnit: Float = 4f,
) {
    private val accumulator = CrownAccumulator(pixelsPerUnit)
    private var targetRef: WeakReference<View>? = null

    var pixelsPerUnit: Float
        get() = accumulator.pixelsPerUnit
        set(value) { accumulator.pixelsPerUnit = value }

    /** 指向当前活动的滚动视图；宿主不再使用时应清空。 */
    var target: View?
        get() = targetRef?.get()
        set(value) {
            if (targetRef?.get() !== value) accumulator.reset()
            targetRef = value?.let(::WeakReference)
        }

    fun dispatch(event: MotionEvent): Boolean {
        val view = target ?: return false
        if (!view.isAttachedToWindow || !view.isShown || event.actionMasked != MotionEvent.ACTION_SCROLL) return false
        val delta = when (mode) {
            CrownMode.STANDARD -> {
                if (Build.VERSION.SDK_INT < 26 || !event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) return false
                CrownAxes.first(event.getAxisValue(MotionEvent.AXIS_SCROLL), 0f, 0f)
            }
            CrownMode.OPPO -> CrownAxes.first(
                event.getAxisValue(MotionEvent.AXIS_VSCROLL),
                event.getAxisValue(MotionEvent.AXIS_SCROLL),
                event.getAxisValue(MotionEvent.AXIS_HSCROLL),
            )
        }
        if (delta == 0f) return false
        val pixels = accumulator.scrollPixels(delta)
        if (pixels != 0) view.scrollBy(0, pixels)
        return true
    }

    companion object {
        /** 以 `dp` 为单位创建表冠分发器，按当前屏幕密度换算为物理像素灵敏度。 */
        fun fromDp(mode: CrownMode = CrownMode.STANDARD, context: Context, dpPerUnit: Float = 2f): CrownDispatcher =
            CrownDispatcher(mode, dpPerUnit * context.resources.displayMetrics.density)
    }
}

internal object CrownAxes {
    fun first(vertical: Float, scroll: Float, horizontal: Float): Float = when {
        vertical.isFinite() && vertical != 0f -> vertical
        scroll.isFinite() && scroll != 0f -> scroll
        horizontal.isFinite() && horizontal != 0f -> horizontal
        else -> 0f
    }
}

internal class CrownAccumulator(pixelsPerUnit: Float) {
    private var remainder = 0.0
    var pixelsPerUnit = validate(pixelsPerUnit)
        set(value) {
            val validated = validate(value)
            if (field != validated) reset()
            field = validated
        }

    fun reset() { remainder = 0.0 }

    fun scrollPixels(delta: Float): Int {
        if (!delta.isFinite() || delta == 0f) return 0
        val limit = Int.MAX_VALUE.toDouble()
        val exact = (remainder + delta.toDouble() * pixelsPerUnit).coerceIn(-limit, limit)
        val pixels = exact.roundToInt()
        remainder = exact - pixels
        return -pixels
    }

    private fun validate(value: Float): Float {
        require(value.isFinite() && value > 0f) { "pixelsPerUnit must be positive and finite" }
        return value
    }
}
