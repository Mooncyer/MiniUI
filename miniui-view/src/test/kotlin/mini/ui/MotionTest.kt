package mini.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class MotionTest {
    @Test fun settleDurationScalesProportionallyAndClampsBounds() {
        assertEquals(200L, MiniTransitions.settleDuration(100f, 100f, 200L, 45L))
        assertEquals(100L, MiniTransitions.settleDuration(50f, 100f, 200L, 45L))
        assertEquals(45L, MiniTransitions.settleDuration(1f, 100f, 200L, 45L))
        assertEquals(100L, MiniTransitions.settleDuration(-50f, 100f, 200L, 45L))
        assertEquals(200L, MiniTransitions.settleDuration(300f, 100f, 200L, 45L))
        assertEquals(200L, MiniTransitions.settleDuration(50f, 0f, 200L, 45L))
        assertEquals(200L, MiniTransitions.settleDuration(Float.NaN, 100f, 200L, 45L))
        assertEquals(0L, MiniTransitions.settleDuration(50f, 100f, 0L, 45L))
        assertEquals(30L, MiniTransitions.settleDuration(1f, 100f, 30L, 45L))
    }

    @Test fun xmlDialogAnimationsStayInSyncWithMotionTokens() {
        val m = MiniTokens.Dark.motion
        val resDir = listOf(File("src/main/res"), File("miniui-view/src/main/res")).first { it.isDirectory }
        assertEquals(m.dialogEnterMs, readAttrInt(File(resDir, "anim/mini_dialog_card_enter.xml"), "android:duration"))
        assertEquals(m.dialogExitMs, readAttrInt(File(resDir, "anim/mini_dialog_card_exit.xml"), "android:duration"))
        assertEquals(m.pageEnterMs, readAttrInt(File(resDir, "anim/mini_dialog_fullscreen_enter.xml"), "android:duration"))
        assertEquals(m.pageExitMs, readAttrInt(File(resDir, "anim/mini_dialog_fullscreen_exit.xml"), "android:duration"))
        assertEquals(m.dialogEnterScale, readAttrFloat(File(resDir, "anim/mini_dialog_card_enter.xml"), "android:fromXScale"), 0.0001f)
        assertEquals(m.dialogEnterScale, readAttrFloat(File(resDir, "anim/mini_dialog_card_enter.xml"), "android:fromYScale"), 0.0001f)
        assertEquals(m.dialogEnterScale, readAttrFloat(File(resDir, "anim/mini_dialog_card_exit.xml"), "android:toXScale"), 0.0001f)
        assertEquals(m.dialogEnterScale, readAttrFloat(File(resDir, "anim/mini_dialog_card_exit.xml"), "android:toYScale"), 0.0001f)
        assertEasingMatches(File(resDir, "interpolator/mini_ease_standard.xml"), m.standardEasing)
        assertEasingMatches(File(resDir, "interpolator/mini_ease_enter.xml"), m.enterEasing)
        assertEasingMatches(File(resDir, "interpolator/mini_ease_exit.xml"), m.exitEasing)
        assertEquals(
            "@interpolator/mini_ease_standard",
            readAttr(File(resDir, "anim/mini_dialog_fullscreen_exit.xml"), "android:interpolator"),
        )
        assertEquals(
            "@interpolator/mini_ease_exit",
            readAttr(File(resDir, "anim/mini_dialog_card_exit.xml"), "android:interpolator"),
        )
    }

    private fun assertEasingMatches(file: File, expected: MiniEasing) {
        assertEquals(expected.x1, readAttrFloat(file, "android:controlX1"), 0.0001f)
        assertEquals(expected.y1, readAttrFloat(file, "android:controlY1"), 0.0001f)
        assertEquals(expected.x2, readAttrFloat(file, "android:controlX2"), 0.0001f)
        assertEquals(expected.y2, readAttrFloat(file, "android:controlY2"), 0.0001f)
    }

    private fun readAttr(file: File, name: String): String {
        val text = file.readText()
        val match = Regex("""${Regex.escape(name)}="([^"]+)"""").find(text)
            ?: throw AssertionError("Missing $name in ${file.path}")
        return match.groupValues[1]
    }

    private fun readAttrInt(file: File, name: String): Int = readAttr(file, name).toInt()
    private fun readAttrFloat(file: File, name: String): Float = readAttr(file, name).toFloat()
}
