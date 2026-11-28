package mini.ui.sample

import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mini.ui.MiniRadioGroup
import mini.ui.MiniSeekRow
import mini.ui.MiniTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SampleActivityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val preferences = instrumentation.targetContext.getSharedPreferences("sample_ui", Context.MODE_PRIVATE)

    @Test fun galleryOpensOriginalArtworkAndCrownScrollsCurrentViewport() = withFixtureSettings {
        withActivity {
            val scroll = scroll()
            assertNotNull(findViewById<View>(R.id.sample_gallery))
            assertTrue(scroll.canScrollVertically(1))
            val now = SystemClock.uptimeMillis()
            val pointer = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
            val coords = MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_VSCROLL, -33f) }
            val event = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(pointer), arrayOf(coords),
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
            try {
                assertTrue(dispatchGenericMotionEvent(event))
                assertTrue(scroll.scrollY > 0)
            } finally {
                event.recycle()
            }
            scroll.scrollTo(0, 0)
            val cover = scroll.descendants().first { it.contentDescription == getString(R.string.album_ridge) }
            assertTrue(cover.performClick())
            assertNotNull(findViewById<View>(R.id.sample_cover))
        }
    }

    @Test fun themeSwitchKeepsSettingsScrollAndCrownValue() = withFixtureSettings {
        withActivity(page = "settings", after = {
            val page = findViewById<View>(R.id.sample_settings)
            assertEquals(MiniTokens.Light.colors.background, (page.background as ColorDrawable).color)
            assertEquals(1, page.descendants().filterIsInstance<MiniRadioGroup>().single().selectedIndex)
            assertEquals(7, page.descendants().filterIsInstance<MiniSeekRow>().single().value)
            assertEquals(SCROLL_POSITION, scroll().scrollY)
        }) {
            val scroll = scroll()
            val page = findViewById<View>(R.id.sample_settings)
            assertEquals(MiniTokens.Dark.colors.background, (page.background as ColorDrawable).color)
            scroll.scrollTo(0, SCROLL_POSITION)
            assertEquals(SCROLL_POSITION, scroll.scrollY)
            val group = page.descendants().filterIsInstance<MiniRadioGroup>().single()
            // 即使没有设置 OnClickListener，RadioButton 也会更新选中状态。
            group.getChildAt(1).performClick()
        }
    }

    @Test fun baselineAndLibraryUseTheSameGalleryAndDirectoryGeometry() = withFixtureSettings {
        for (page in listOf("gallery", "directory")) {
            val dimensions = ArrayList<Pair<Int, Int>>(2)
            for (baseline in listOf(false, true)) {
                withActivity(page = page, baseline = baseline) {
                    val scroll = scroll()
                    val content = scroll.getChildAt(0)
                    dimensions += content.width to content.height
                }
            }
            assertEquals("$page native baseline size differs", dimensions[0], dimensions[1])
        }
    }

    private fun withFixtureSettings(test: () -> Unit) {
        val old = preferences.all
        assertTrue(preferences.edit().putBoolean("notes", true).putBoolean("crown", true).putInt("speed", 7).commit())
        try {
            test()
        } finally {
            val edit = preferences.edit()
            for (key in listOf("light", "gradient", "notes", "crown", "speed")) {
                when (val value = old[key]) {
                    is Boolean -> edit.putBoolean(key, value)
                    is Int -> edit.putInt(key, value)
                    else -> edit.remove(key)
                }
            }
            assertTrue(edit.commit())
        }
    }

    private fun withActivity(page: String = "gallery", baseline: Boolean = false, after: MainActivity.() -> Unit = {},
        block: MainActivity.() -> Unit) {
        val intent = Intent(Intent.ACTION_MAIN).setClass(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("page", page).putExtra("baseline", baseline).putExtra("light", false).putExtra("gradient", false)
        val activity = instrumentation.startActivitySync(intent) as MainActivity
        try {
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { activity.block() }
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { activity.after() }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            instrumentation.waitForIdleSync()
        }
    }

    private fun MainActivity.scroll() = findViewById<ScrollView>(R.id.sample_scroll)

    private fun View.descendants(): Sequence<View> = sequence {
        yield(this@descendants)
        if (this@descendants is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).descendants())
        }
    }

    private companion object { const val SCROLL_POSITION = 40 }
}
