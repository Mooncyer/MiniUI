package mini.ui.sample

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import kotlin.math.roundToInt
import mini.ui.MiniRadioGroup
import mini.ui.MiniSeekRow
import mini.ui.MiniTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SampleActivityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val preferences = instrumentation.targetContext.getSharedPreferences("sample_ui", Context.MODE_PRIVATE)

    @Test fun coldStartAppliesSystemBarAppearanceForBothThemes() = withFixtureSettings {
        for (light in listOf(false, true)) {
            withActivity(light = light) {
                assertNotNull(findViewById<View>(R.id.sample_gallery))
                if (Build.VERSION.SDK_INT >= 30) {
                    val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    assertEquals(if (light) mask else 0,
                        checkNotNull(window.insetsController).systemBarsAppearance and mask)
                }
            }
        }
    }

    @Test fun headerIconButtonsUseTheirReducedVisibleAndClickableBounds() = withFixtureSettings {
        val expected = (MiniTokens.Dark.dimensions.touchMin * 0.75f *
            instrumentation.targetContext.resources.displayMetrics.density).roundToInt()
        for ((page, label) in listOf("gallery" to R.string.settings, "settings" to R.string.back)) {
            withActivity(page = page) {
                val button = descendants().single { it.contentDescription == getString(label) }
                assertEquals(expected, button.width)
                assertEquals(expected, button.height)
                assertTrue(button.isClickable)
            }
        }
    }

    @Test fun galleryOpensOriginalArtworkAndCrownScrollsCurrentViewport() = withFixtureSettings {
        withActivity {
            val scroll = scroll()
            assertNotNull(findViewById<View>(R.id.sample_gallery))
            assertTrue(scroll.canScrollVertically(1))
            val event = scrollEvent(-33f)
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
            val previous = descendants().first { it.contentDescription == getString(R.string.previous_album) }
            val next = descendants().first { it.contentDescription == getString(R.string.next_album) }
            assertFalse(previous.isEnabled)
            assertTrue(next.isEnabled)
            assertTrue(next.performClick())
            assertTrue(descendants().first { it.contentDescription == getString(R.string.previous_album) }.isEnabled)
        }
    }

    @Test fun directoryOpensNoteDetailWithStableId() = withFixtureSettings {
        withActivity(page = "directory") {
            assertNotNull(findViewById<View>(R.id.sample_directory))
            val noteRow = scroll().descendants().first { it.contentDescription?.toString()?.startsWith(getString(R.string.note_ridge)) == true }
            assertTrue(noteRow.performClick())
            assertNotNull(findViewById<View>(R.id.sample_note))
        }
    }

    @Test fun emptyNotesStateAndRestoreActionWork() = withFixtureSettings {
        assertTrue(preferences.edit().putBoolean("notes", false).commit())
        withActivity(page = "directory") {
            val texts = scroll().descendants().filterIsInstance<TextView>().map { it.text.toString() }.toList()
            assertTrue(texts.contains(getString(R.string.no_notes)))
            val restore = scroll().descendants().first { it is TextView && it.text.toString() == getString(R.string.restore_notes) }
            assertTrue(restore.performClick())
            assertTrue(preferences.getBoolean("notes", false))
        }
    }

    @Test fun nativeCrownPathDelegatesWithoutCrash() = withFixtureSettings {
        assertTrue(preferences.edit().putBoolean("crown", false).commit())
        withActivity {
            val scroll = scroll()
            val event = scrollEvent(-33f)
            try {
                // crown=false 时交还系统默认 ScrollView 分发路径，不发生异常。
                dispatchGenericMotionEvent(event)
                assertTrue(scroll.scrollY >= 0)
            } finally {
                event.recycle()
            }
        }
    }

    @Test fun themeSwitchKeepsSettingsScrollAndCrownValue() = withFixtureSettings {
        withActivity(page = "settings_appearance", after = {
            val page = findViewById<View>(R.id.sample_settings_appearance)
            assertEquals(MiniTokens.Light.colors.background, (page.background as ColorDrawable).color)
            assertEquals(1, page.descendants().filterIsInstance<MiniRadioGroup>().single().selectedIndex)
            assertEquals(SCROLL_POSITION, scroll().scrollY)
        }) {
            val scroll = scroll()
            val page = findViewById<View>(R.id.sample_settings_appearance)
            assertEquals(MiniTokens.Dark.colors.background, (page.background as ColorDrawable).color)
            scroll.scrollTo(0, SCROLL_POSITION)
            assertEquals(SCROLL_POSITION, scroll.scrollY)
            val group = page.descendants().filterIsInstance<MiniRadioGroup>().single()
            // 即使没有设置 OnClickListener，RadioButton 也会更新选中状态。
            group.getChildAt(1).performClick()
        }
        withActivity(page = "settings_crown") {
            val page = findViewById<View>(R.id.sample_settings_crown)
            assertEquals(7, page.descendants().filterIsInstance<MiniSeekRow>().single().value)
        }
    }

    @Test fun englishResourcesLoadCleanly() {
        val base = instrumentation.targetContext
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val english = base.createConfigurationContext(config)
        assertEquals("Albums", english.getString(R.string.gallery))
        assertEquals("Notes", english.getString(R.string.directory))
        assertEquals("Settings", english.getString(R.string.settings))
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

    private fun scrollEvent(vscroll: Float): MotionEvent {
        val now = SystemClock.uptimeMillis()
        val pointer = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
        val coords = MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_VSCROLL, vscroll) }
        return MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(pointer), arrayOf(coords),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
    }

    private fun withFixtureSettings(test: () -> Unit) {
        val old = preferences.all
        assertTrue(
            preferences.edit()
                .putString("theme_mode", "dark")
                .putString("language", "system")
                .putString("crown_mode", "STANDARD")
                .putBoolean("notes", true)
                .putBoolean("crown", true)
                .putInt("speed", 7)
                .putBoolean("home_swipe_preview", true)
                .commit(),
        )
        try {
            test()
        } finally {
            val edit = preferences.edit()
            for (key in listOf("theme_mode", "language", "crown_mode", "light", "gradient", "notes", "crown", "speed", "home_swipe_preview")) {
                when (val value = old[key]) {
                    is Boolean -> edit.putBoolean(key, value)
                    is Int -> edit.putInt(key, value)
                    is String -> edit.putString(key, value)
                    else -> edit.remove(key)
                }
            }
            assertTrue(edit.commit())
        }
    }

    private fun withActivity(page: String = "gallery", baseline: Boolean = false, light: Boolean = false, after: MainActivity.() -> Unit = {},
        block: MainActivity.() -> Unit) {
        val intent = Intent(Intent.ACTION_MAIN).setClass(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("page", page).putExtra("baseline", baseline).putExtra("light", light).putExtra("gradient", false)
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
    private fun MainActivity.descendants(): Sequence<View> = window.decorView.descendants()

    private fun View.descendants(): Sequence<View> = sequence {
        yield(this@descendants)
        if (this@descendants is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).descendants())
        }
    }

    private companion object { const val SCROLL_POSITION = 40 }
}
