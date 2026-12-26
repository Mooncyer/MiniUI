package mini.ui

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeekAccessibilityTest {
    @Test fun setProgressUsesAdvertisedValuesForOffsetRangeAndClampsBoundaries() = onMain { context ->
        if (Build.VERSION.SDK_INT < 24) return@onMain
        val changes = mutableListOf<Int>()
        val row = MiniUi(context).seekRow("Level", -3..4, -3, { it.toString() }, changes::add)
        val seek = row.getChildAt(1) as android.widget.SeekBar

        assertRange(seek, -3f, 4f, -3f)
        assertSetProgress(seek, 0f)
        assertEquals(0, row.value)
        assertRange(seek, -3f, 4f, 0f)
        assertEquals(listOf(0), changes)

        assertSetProgress(seek, 4f)
        assertEquals(4, row.value)
        assertRange(seek, -3f, 4f, 4f)
        assertEquals(listOf(0, 4), changes)

        assertSetProgress(seek, -100f)
        assertEquals(-3, row.value)
        assertSetProgress(seek, 100f)
        assertEquals(4, row.value)
        assertEquals(listOf(0, 4, -3, 4), changes)
    }

    @Test fun setProgressKeepsZeroBasedRangeBehavior() = onMain { context ->
        if (Build.VERSION.SDK_INT < 24) return@onMain
        val changes = mutableListOf<Int>()
        val row = MiniUi(context).seekRow("Count", 0..5, 2, { it.toString() }, changes::add)
        val seek = row.getChildAt(1) as android.widget.SeekBar

        assertSetProgress(seek, 5f)
        assertEquals(5, row.value)
        assertRange(seek, 0f, 5f, 5f)
        assertEquals(listOf(5), changes)
    }

    private fun assertSetProgress(seek: android.widget.SeekBar, value: Float) {
        val arguments = Bundle().apply {
            putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value)
        }
        assertTrue(seek.performAccessibilityAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, arguments))
    }

    private fun assertRange(seek: android.widget.SeekBar, min: Float, max: Float, current: Float) {
        val info = AccessibilityNodeInfo.obtain()
        try {
            seek.onInitializeAccessibilityNodeInfo(info)
            val range = checkNotNull(info.rangeInfo)
            assertEquals(min, range.min, 0f)
            assertEquals(max, range.max, 0f)
            assertEquals(current, range.current, 0f)
        } finally {
            info.recycle()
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
