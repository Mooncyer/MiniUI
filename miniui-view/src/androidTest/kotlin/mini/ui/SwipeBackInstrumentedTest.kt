package mini.ui

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SwipeBackInstrumentedTest {
    @Test fun motionSwitchRowGuardsReentrancyAndExposesSwitchSemantics() = onMain { context ->
        val ui = MiniUi(context)
        val calls = mutableListOf<Boolean>()
        lateinit var row: MiniMotionSwitchRow
        row = ui.motionSwitchRow("Preview", false) { next ->
            calls.add(next)
            row.isChecked = false
        }
        row.isChecked = true
        assertTrue(calls.isEmpty())
        row.isChecked = false
        row.performClick()
        assertEquals(listOf(true), calls)
        assertFalse(row.isChecked)

        val info = AccessibilityNodeInfo.obtain()
        try {
            row.onInitializeAccessibilityNodeInfo(info)
            assertEquals(Switch::class.java.name, info.className.toString())
            assertTrue(info.isCheckable)
            assertFalse(info.isChecked)
        } finally {
            info.recycle()
        }
    }

    @Test fun swipeBackProtectsSeekBarAndCommitsHomeSwipeOnRootPage() = onMain { context ->
        val container = MiniSwipeBackLayout(context, MiniTokens.Dark).apply {
            fullScreenSwipeEnabled = true
        }
        var homeCommitted = 0
        var inAppCommitted = 0
        container.callbacks = object : MiniSwipeBackCallbacks {
            override fun canSwipeBack(): Boolean = false
            override fun canSwipeToHome(): Boolean = true
            override fun onSwipeToHomeCommitted(dragOffsetX: Float) { homeCommitted++ }
            override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) { inAppCommitted++ }
        }
        val page = FrameLayout(context)
        val seekBar = SeekBar(context)
        page.addView(seekBar, FrameLayout.LayoutParams(200, 80))
        container.addView(page, FrameLayout.LayoutParams(200, 300))
        container.measure(
            View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
        )
        container.layout(0, 0, 200, 300)

        // 全屏滑过 SeekBar 起点不应触发返回桌面。
        val now = SystemClock.uptimeMillis()
        dispatchTouch(container, now, now, MotionEvent.ACTION_DOWN, 100f, 40f)
        dispatchTouch(container, now, now + 16, MotionEvent.ACTION_MOVE, 180f, 40f)
        dispatchTouch(container, now, now + 32, MotionEvent.ACTION_UP, 190f, 40f)
        assertEquals(0, homeCommitted)
        assertEquals(0, inAppCommitted)

        // 左缘右滑达阈值后，若禁用动画则同步触发 onSwipeToHomeCommitted。
        val instantTokens = MiniTokens.Dark.copy(motion = MiniMotion(pageExitMs = 0, minSettleMs = 0))
        container.tokens = instantTokens
        val t2 = now + 200
        dispatchTouch(container, t2, t2, MotionEvent.ACTION_DOWN, 8f, 200f)
        dispatchTouch(container, t2, t2 + 16, MotionEvent.ACTION_MOVE, 120f, 200f)
        dispatchTouch(container, t2, t2 + 32, MotionEvent.ACTION_UP, 160f, 200f)
        assertEquals(1, homeCommitted)
        assertEquals(0, inAppCommitted)
    }

    @Test fun scrollStateDisablesSaveEnabledAndSafeWithZeroTarget() = onMain { context ->
        val scroll = ScrollView(context).apply { isSaveEnabled = true }
        MiniScrollState.restore(scroll, 0)
        assertFalse(scroll.isSaveEnabled)
    }

    @Test fun swipeBackRespectsProtectEditTextFlagAndCallback() = onMain { context ->
        val instantTokens = MiniTokens.Dark.copy(motion = MiniMotion(pageExitMs = 0, minSettleMs = 0))
        val container = MiniSwipeBackLayout(context, instantTokens).apply {
            fullScreenSwipeEnabled = true
        }
        var backCommitted = 0
        var forwardCommitted = 0
        var protectSelection = false
        container.callbacks = object : MiniSwipeBackCallbacks {
            override fun canSwipeBack(): Boolean = true
            override fun canSwipeForward(): Boolean = true
            override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) { backCommitted++ }
            override fun onSwipeForwardCommitted(dragOffsetX: Float, previewView: View?, outgoingView: View?) {
                forwardCommitted++
            }
            override fun isControlProtected(view: View, rawX: Float, rawY: Float): Boolean =
                protectSelection && view is EditText
        }
        val edit = object : EditText(context) {
            override fun isShown(): Boolean = visibility == View.VISIBLE
        }
        container.addView(edit, FrameLayout.LayoutParams(240, 300))
        container.measure(
            View.MeasureSpec.makeMeasureSpec(240, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
        )
        container.layout(0, 0, 240, 300)

        // 默认 protectEditTextOnFullScreenSwipe = true，全屏从 EditText 滑动被保护。
        val t1 = SystemClock.uptimeMillis()
        dispatchTouch(container, t1, t1, MotionEvent.ACTION_DOWN, 120f, 150f)
        dispatchTouch(container, t1, t1 + 16, MotionEvent.ACTION_MOVE, 220f, 150f)
        dispatchTouch(container, t1, t1 + 32, MotionEvent.ACTION_UP, 230f, 150f)
        assertEquals(0, backCommitted)

        // 关闭默认 EditText 保护后，即便子视图请求 disallowIntercept，无选区仍允许全屏右滑与左滑。
        container.protectEditTextOnFullScreenSwipe = false
        val t2 = t1 + 200
        dispatchTouch(container, t2, t2, MotionEvent.ACTION_DOWN, 120f, 150f)
        container.requestDisallowInterceptTouchEvent(true)
        dispatchTouch(container, t2, t2 + 16, MotionEvent.ACTION_MOVE, 220f, 150f)
        dispatchTouch(container, t2, t2 + 32, MotionEvent.ACTION_UP, 230f, 150f)
        assertEquals(1, backCommitted)

        val t3 = t2 + 200
        dispatchTouch(container, t3, t3, MotionEvent.ACTION_DOWN, 120f, 150f)
        container.requestDisallowInterceptTouchEvent(true)
        dispatchTouch(container, t3, t3 + 16, MotionEvent.ACTION_MOVE, 20f, 150f)
        dispatchTouch(container, t3, t3 + 32, MotionEvent.ACTION_UP, 10f, 150f)
        assertEquals(1, forwardCommitted)

        // 宿主回调返回 true（模拟有选区）时再次保护。
        protectSelection = true
        val t4 = t3 + 200
        dispatchTouch(container, t4, t4, MotionEvent.ACTION_DOWN, 120f, 150f)
        dispatchTouch(container, t4, t4 + 16, MotionEvent.ACTION_MOVE, 220f, 150f)
        dispatchTouch(container, t4, t4 + 32, MotionEvent.ACTION_UP, 230f, 150f)
        assertEquals(1, backCommitted)
    }

    private fun dispatchTouch(view: View, downTime: Long, eventTime: Long, action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        try {
            view.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun onMain(block: (Context) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var failure: Throwable? = null
        instrumentation.runOnMainSync {
            try { block(instrumentation.targetContext) } catch (error: Throwable) { failure = error }
        }
        failure?.let { throw it }
    }
}
