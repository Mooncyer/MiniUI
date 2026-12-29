package mini.ui

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MotionInstrumentedTest {
    @Test fun dragFrameCoalescesOffsetsAndHandlesCancelAndTargetSwitch() = onMain { context ->
        val view = View(context)
        val horizontal = MiniDragFrame(horizontal = true)
        horizontal.schedule(view, 12f)
        horizontal.schedule(view, 48f)
        horizontal.flush()
        assertEquals(48f, view.translationX, 0f)

        val vertical = MiniDragFrame(horizontal = false)
        vertical.schedule(view, -30f)
        vertical.cancel()
        vertical.flush()
        assertEquals(0f, view.translationY, 0f)

        val second = View(context)
        horizontal.schedule(view, 10f)
        horizontal.schedule(second, 25f)
        horizontal.flush()
        assertEquals(48f, view.translationX, 0f)
        assertEquals(25f, second.translationX, 0f)
    }

    @Test fun cancelAndResetRestoresCompositedProperties() = onMain { context ->
        val view = View(context).apply {
            alpha = 0.4f
            translationX = 24f
            translationY = -12f
            scaleX = 0.9f
            scaleY = 0.9f
        }
        MiniTransitions.cancelAndReset(view)
        assertEquals(1f, view.alpha, 0f)
        assertEquals(0f, view.translationX, 0f)
        assertEquals(0f, view.translationY, 0f)
        assertEquals(1f, view.scaleX, 0f)
        assertEquals(1f, view.scaleY, 0f)
    }

    @Test fun settleInvokesCallbackSynchronouslyWhenDistanceIsZeroOrDisabled() = onMain { context ->
        val view = View(context).apply { translationX = 10f }
        var called = 0
        MiniTransitions.settle(view, horizontal = true, target = 10.2f, durationMs = 150L) { called++ }
        assertEquals(1, called)
        assertEquals(10.2f, view.translationX, 0.001f)

        MiniTransitions.settle(view, horizontal = true, target = 50f, durationMs = 0L) { called++ }
        assertEquals(2, called)
        assertEquals(50f, view.translationX, 0.001f)
    }

    @Test fun pushPopAndSwapWorkWithZeroDurationTokens() = onMain { context ->
        val instantTokens = MiniTokens.Dark.copy(
            motion = MiniMotion(pageEnterMs = 0, pageExitMs = 0, stateFadeMs = 0, minSettleMs = 0),
        )
        val container = FrameLayout(context)
        val first = View(context)
        val second = View(context)
        container.addView(first)

        var pushed = false
        MiniTransitions.pushHorizontal(container, first, second, instantTokens) { pushed = true }
        assertTrue(pushed)
        assertEquals(1, container.childCount)
        assertSame(second, container.getChildAt(0))
        assertEquals(0f, second.translationX, 0f)

        var popped = false
        MiniTransitions.popHorizontal(container, second, first, dragOffsetX = 20f, tokens = instantTokens) {
            popped = true
        }
        assertTrue(popped)
        assertEquals(1, container.childCount)
        assertSame(first, container.getChildAt(0))
        assertEquals(0f, first.translationX, 0f)

        val third = View(context)
        var swapped = false
        MiniTransitions.swapContent(container, third, instantTokens) { swapped = true }
        assertTrue(swapped)
        assertEquals(1, container.childCount)
        assertSame(third, container.getChildAt(0))
        assertEquals(1f, third.alpha, 0f)
    }

    @Test fun pushAndPopCleanStaleChildrenAndMaintainZOrder() = onMain { context ->
        val instantTokens = MiniTokens.Dark.copy(
            motion = MiniMotion(pageEnterMs = 0, pageExitMs = 0, stateFadeMs = 0, minSettleMs = 0),
        )
        val container = FrameLayout(context)
        val stale = View(context).apply {
            alpha = 0.5f
            translationX = 42f
        }
        val first = View(context)
        val second = View(context)

        // pushHorizontal: newView 已挂载在下层，且存在残留第三视图。
        container.addView(stale)
        container.addView(second)
        container.addView(first)
        var pushed = false
        MiniTransitions.pushHorizontal(container, first, second, instantTokens) { pushed = true }
        assertTrue(pushed)
        assertEquals(1, container.childCount)
        assertSame(second, container.getChildAt(0))
        assertEquals(1f, stale.alpha, 0f)
        assertEquals(0f, stale.translationX, 0f)

        // popHorizontal: incoming 已挂载在上层，且存在残留第三视图。
        container.removeAllViews()
        stale.alpha = 0.3f
        stale.translationX = -24f
        container.addView(stale)
        container.addView(second)
        container.addView(first)
        var popped = false
        MiniTransitions.popHorizontal(container, second, first, tokens = instantTokens) { popped = true }
        assertTrue(popped)
        assertEquals(1, container.childCount)
        assertSame(first, container.getChildAt(0))
        assertEquals(1f, stale.alpha, 0f)
        assertEquals(0f, stale.translationX, 0f)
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
