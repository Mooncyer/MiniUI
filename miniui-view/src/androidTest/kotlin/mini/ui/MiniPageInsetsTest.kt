package mini.ui

import android.graphics.Insets
import android.graphics.Rect
import android.os.Build
import android.view.DisplayCutout
import android.view.WindowInsets
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniPageInsetsTest {
    @Test fun hiddenNavigationIgnoringInsetStaysOnNavigationType() {
        if (Build.VERSION.SDK_INT < 30) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val status = WindowInsets.Type.statusBars()
        val navigation = WindowInsets.Type.navigationBars()
        val ime = WindowInsets.Type.ime()
        val cutout = WindowInsets.Type.displayCutout()
        val statusTop = context.dp(24)
        val navigationLeft = 24
        val cutoutRight = 20
        val imeBottom = context.dp(180)
        val input = WindowInsets.Builder()
            .setInsets(status, Insets.of(0, statusTop, 0, 0))
            .setInsetsIgnoringVisibility(status, Insets.of(0, statusTop, 0, 0))
            .setVisible(status, true)
            .setInsets(navigation, Insets.NONE)
            .setInsetsIgnoringVisibility(navigation, Insets.of(navigationLeft, 0, 0, 0))
            .setVisible(navigation, false)
            .setInsets(ime, Insets.of(0, 0, 0, imeBottom))
            .setVisible(ime, true)
            .setDisplayCutout(DisplayCutout(Insets.of(0, 0, cutoutRight, 0),
                null, null, Rect(180, 60, 200, 80), null))
            .build()
        assertEquals(cutoutRight, input.getInsetsIgnoringVisibility(cutout).right)

        lateinit var remaining: WindowInsets
        instrumentation.runOnMainSync {
            remaining = MiniUi(context).page().dispatchApplyWindowInsets(input)
        }

        assertEquals(Insets.NONE, remaining.getInsets(status))
        assertEquals(Insets.NONE, remaining.getInsetsIgnoringVisibility(status))
        assertTrue(remaining.isVisible(status))
        assertEquals(Insets.NONE, remaining.getInsets(navigation))
        assertEquals(navigationLeft, remaining.getInsetsIgnoringVisibility(navigation).left)
        assertFalse(remaining.isVisible(navigation))
        assertEquals(imeBottom, remaining.getInsets(ime).bottom)
        assertTrue(remaining.isVisible(ime))
        assertNull(remaining.displayCutout)
        assertEquals(Insets.NONE, remaining.getInsets(cutout))
        assertEquals(Insets.NONE, remaining.getInsetsIgnoringVisibility(cutout))
    }
}
