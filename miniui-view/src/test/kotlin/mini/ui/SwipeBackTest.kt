package mini.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeBackTest {
    @Test fun distanceThresholdClampsWithinBounds() {
        assertEquals(40f, MiniSwipeMath.distanceThreshold(100f, 40f, 56f), 0.001f)
        assertEquals(47.25f, MiniSwipeMath.distanceThreshold(189f, 40f, 56f), 0.001f)
        assertEquals(56f, MiniSwipeMath.distanceThreshold(400f, 40f, 56f), 0.001f)
        assertEquals(40f, MiniSwipeMath.distanceThreshold(Float.NaN, 40f, 56f), 0.001f)
    }

    @Test fun clampOffsetRespectsDirection() {
        assertEquals(0f, MiniSwipeMath.clampOffset(-20f, 200f, fromLeft = true), 0f)
        assertEquals(80f, MiniSwipeMath.clampOffset(80f, 200f, fromLeft = true), 0f)
        assertEquals(200f, MiniSwipeMath.clampOffset(350f, 200f, fromLeft = true), 0f)
        assertEquals(0f, MiniSwipeMath.clampOffset(20f, 200f, fromLeft = false), 0f)
        assertEquals(-80f, MiniSwipeMath.clampOffset(-80f, 200f, fromLeft = false), 0f)
        assertEquals(-200f, MiniSwipeMath.clampOffset(-350f, 200f, fromLeft = false), 0f)
    }

    @Test fun shouldTriggerRespectsDistanceFlingAndCancelVelocity() {
        assertTrue(
            MiniSwipeMath.shouldTrigger(
                dx = 50f,
                velocityX = 0f,
                fromLeft = true,
                distanceThreshold = 45f,
                flingVelocity = 300f,
                minFlingDistance = 12f,
                cancelVelocity = 200f,
            ),
        )
        assertTrue(
            MiniSwipeMath.shouldTrigger(
                dx = 15f,
                velocityX = 400f,
                fromLeft = true,
                distanceThreshold = 45f,
                flingVelocity = 300f,
                minFlingDistance = 12f,
                cancelVelocity = 200f,
            ),
        )
        // 反向快甩必须取消即使已超过距离阈值。
        assertFalse(
            MiniSwipeMath.shouldTrigger(
                dx = 90f,
                velocityX = -250f,
                fromLeft = true,
                distanceThreshold = 45f,
                flingVelocity = 300f,
                minFlingDistance = 12f,
                cancelVelocity = 200f,
            ),
        )
        // 右侧向左滑对称检查。
        assertTrue(
            MiniSwipeMath.shouldTrigger(
                dx = -20f,
                velocityX = -400f,
                fromLeft = false,
                distanceThreshold = 45f,
                flingVelocity = 300f,
                minFlingDistance = 12f,
                cancelVelocity = 200f,
            ),
        )
        assertFalse(
            MiniSwipeMath.shouldTrigger(
                dx = Float.NaN,
                velocityX = 500f,
                fromLeft = true,
                distanceThreshold = 45f,
            ),
        )
    }

    @Test fun resolveFullScreenDirectionSupportsBothWaysAndVerticalCancel() {
        assertEquals(0, MiniSwipeMath.resolveFullScreenDirection(10f, 2f, 8f, 22f, 1.4f, true, true))
        assertEquals(1, MiniSwipeMath.resolveFullScreenDirection(30f, 4f, 8f, 22f, 1.4f, true, true))
        assertEquals(-1, MiniSwipeMath.resolveFullScreenDirection(-30f, 4f, 8f, 22f, 1.4f, true, true))
        assertEquals(Int.MIN_VALUE, MiniSwipeMath.resolveFullScreenDirection(-30f, 4f, 8f, 22f, 1.4f, true, false))
        assertEquals(Int.MIN_VALUE, MiniSwipeMath.resolveFullScreenDirection(30f, 4f, 8f, 22f, 1.4f, false, true))
        assertEquals(Int.MIN_VALUE, MiniSwipeMath.resolveFullScreenDirection(6f, 20f, 8f, 22f, 1.4f, true, true))
    }
}
