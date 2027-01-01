package mini.ui

import android.content.Context
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * 表冠/旋钮输入语义模式。
 *
 * 调试与适配原则：先采集目标设备的 `source`/`action`/`axis` 事实，优先让标准滚动容器
 * （`ScrollView`、`RecyclerView` 等）按平台默认方式处理；仅在确有必要时使用 [CrownDispatcher] 自定义接管。
 * 垂直页面严禁将 `AXIS_HSCROLL` 作为垂直轴回退值。
 */
enum class CrownMode {
    /**
     * 通用推荐模式：优先读取非零有限的 `AXIS_VSCROLL`（涵盖 `EV_REL / REL_WHEEL` 与 `SOURCE_MOUSE` 类滚轮/表冠）；
     * 仅在确认事件来自 `SOURCE_ROTARY_ENCODER` 且 `AXIS_SCROLL` 非零有限时读取通用旋转轴。
     */
    STANDARD,
    /** 仅读取 `AXIS_VSCROLL`（适用于以 `EV_REL / REL_WHEEL` / `SOURCE_MOUSE` 上报的表冠，如 OWW211 实测样本）。 */
    VERTICAL_WHEEL,
    /** 仅在 `SOURCE_ROTARY_ENCODER` 下读取 `AXIS_SCROLL`（标准 Wear OS 旋转编码器）。 */
    ROTARY_ENCODER,
}

/**
 * 按需启用的垂直旋转滚动分发器。
 *
 * - 仅处理 `MotionEvent.ACTION_SCROLL`，其余事件一律返回 `false` 交由系统默认分发。
 * - 先确认 [target] 存在、已附着且可见，并校验 `canScrollVertically(direction)`；无目标或已达边界时
 *   清零余量并返回 `false`，不再无条件吞掉事件。
 * - [pixelsPerUnit] 仅作为实机校准起点；可使用 [fromPlatform] 参考 API 26+ 系统默认滚轮因子，
 *   或使用 [fromDp] 按屏幕密度换算。
 * - 内部以弱引用持有 [target]，但宿主在页面切换、弹窗显示或销毁时仍应主动将 [target] 设为 `null`。
 */
class CrownDispatcher(
    val mode: CrownMode = CrownMode.STANDARD,
    pixelsPerUnit: Float = 1f,
) {
    private val accumulator = CrownAccumulator(pixelsPerUnit)
    private var targetRef: WeakReference<View>? = null

    var pixelsPerUnit: Float
        get() = accumulator.pixelsPerUnit
        set(value) { accumulator.pixelsPerUnit = value }

    /** 指向当前活动的滚动视图；宿主不再使用时应置为 `null`。 */
    var target: View?
        get() = targetRef?.get()
        set(value) {
            if (targetRef?.get() !== value) accumulator.reset()
            targetRef = value?.let(::WeakReference)
        }

    /** 清空累积的小数像素余量（例如目标失焦、页面重建或弹窗开启时调用）。 */
    fun reset() {
        accumulator.reset()
    }

    fun dispatch(event: MotionEvent): Boolean {
        val view = target ?: return false
        if (!view.isAttachedToWindow || !view.isShown) {
            accumulator.reset()
            return false
        }
        if (event.actionMasked != MotionEvent.ACTION_SCROLL) return false

        val isRotary = event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
        val vertical = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
        val rotary = event.getAxisValue(MotionEvent.AXIS_SCROLL)
        val delta = CrownAxes.verticalDelta(mode, vertical, rotary, isRotary)
        if (delta == 0f) return false

        val step = accumulator.peekAndAccumulate(delta)
        val direction = step.scrollDirection
        if (direction == 0) return false
        if (!view.canScrollVertically(direction)) {
            accumulator.reset()
            return false
        }
        if (step.pixels == 0) {
            // 已确认目标可沿该方向滚动，保留小数余量避免慢转丢步。
            return true
        }
        accumulator.commit(step.pixels)
        view.scrollBy(0, step.pixels)
        return true
    }

    companion object {
        /**
         * 以 `dp` 为单位创建表冠分发器，按当前屏幕密度换算为物理像素灵敏度。
         * 注意：不同设备轴增量范围差异很大，最终手感须通过实体表冠校准。
         */
        fun fromDp(
            mode: CrownMode = CrownMode.STANDARD,
            context: Context,
            dpPerUnit: Float = 1f,
        ): CrownDispatcher = CrownDispatcher(mode, dpPerUnit * context.resources.displayMetrics.density)

        /**
         * 使用平台参考换算系数创建表冠分发器：API 26+ 读取 `ViewConfiguration.getScaledVerticalScrollFactor()`，
         * API 23–25 使用保守起点 `1f`。仍须在目标设备上用实体旋转校准手感。
         */
        fun fromPlatform(
            context: Context,
            mode: CrownMode = CrownMode.STANDARD,
        ): CrownDispatcher {
            val factor = if (Build.VERSION.SDK_INT >= 26) {
                ViewConfiguration.get(context).scaledVerticalScrollFactor.takeIf { it.isFinite() && it > 0f } ?: 1f
            } else {
                1f
            }
            return CrownDispatcher(mode, factor)
        }
    }
}

/**
 * 轻量调试诊断工具：默认不打印任何日志，仅在宿主显式调试开关下调用，避免正式构建逐条输出高频日志。
 */
object CrownDiagnostics {
    fun describe(event: MotionEvent): String {
        val device = event.device
        return buildString {
            append("action=").append(event.actionMasked)
            append(" source=0x").append(event.source.toString(16))
            append(" device=").append(device?.name ?: "<null>")
            append(" id=").append(device?.id ?: -1)
            append(" v=").append(event.getAxisValue(MotionEvent.AXIS_VSCROLL))
            append(" scroll=").append(event.getAxisValue(MotionEvent.AXIS_SCROLL))
            append(" h=").append(event.getAxisValue(MotionEvent.AXIS_HSCROLL))
            append(" x=").append(event.x)
            append(" y=").append(event.y)
        }
    }
}

internal object CrownAxes {
    /**
     * 按 [CrownMode] 解析垂直滚动轴增量；绝不把 `AXIS_HSCROLL` 当作垂直回退轴。
     */
    fun verticalDelta(
        mode: CrownMode,
        vertical: Float,
        rotary: Float,
        isRotaryEncoder: Boolean,
    ): Float = when (mode) {
        CrownMode.STANDARD -> when {
            vertical.isFinite() && vertical != 0f -> vertical
            isRotaryEncoder && rotary.isFinite() && rotary != 0f -> rotary
            else -> 0f
        }
        CrownMode.VERTICAL_WHEEL -> if (vertical.isFinite() && vertical != 0f) vertical else 0f
        CrownMode.ROTARY_ENCODER -> if (isRotaryEncoder && rotary.isFinite() && rotary != 0f) rotary else 0f
    }
}

internal data class CrownStep(val pixels: Int, val scrollDirection: Int)

internal class CrownAccumulator(pixelsPerUnit: Float) {
    private var remainder = 0.0
    private var pendingExact = 0.0

    var pixelsPerUnit = validate(pixelsPerUnit)
        set(value) {
            val validated = validate(value)
            if (field != validated) reset()
            field = validated
        }

    fun reset() {
        remainder = 0.0
        pendingExact = 0.0
    }

    /**
     * 计算本次应滚动的整数像素与方向符号（负 `VSCROLL` 映射为正 `scrollBy` 向下滚动）。
     * 需配合 [commit] 使用；若目标已达边界则调用 [reset]。
     */
    fun peekAndAccumulate(delta: Float): CrownStep {
        if (!delta.isFinite() || delta == 0f) return CrownStep(0, 0)
        val limit = Int.MAX_VALUE.toDouble()
        // 负的垂直滚动量通常使内容向下移动（正 scrollY 方向），最终方向仍须实机确认。
        val exact = (remainder - delta.toDouble() * pixelsPerUnit).coerceIn(-limit, limit)
        pendingExact = exact
        remainder = exact
        val pixels = exact.roundToInt()
        val directionProbe = if (pixels != 0) pixels.toDouble() else exact
        val direction = when {
            directionProbe > 0.0 -> 1
            directionProbe < 0.0 -> -1
            else -> 0
        }
        return CrownStep(pixels, direction)
    }

    fun commit(appliedPixels: Int) {
        remainder = pendingExact - appliedPixels
        pendingExact = remainder
    }

    /** 便捷方法：直接累积并扣减已应用像素（主要用于单元测试）。 */
    fun scrollPixels(delta: Float): Int {
        val step = peekAndAccumulate(delta)
        commit(step.pixels)
        return step.pixels
    }

    private fun validate(value: Float): Float {
        require(value.isFinite() && value > 0f) { "pixelsPerUnit must be positive and finite" }
        return value
    }
}
