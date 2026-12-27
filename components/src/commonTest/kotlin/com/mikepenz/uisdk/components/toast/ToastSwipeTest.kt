package com.mikepenz.uisdk.components.toast

import com.mikepenz.uisdk.core.position.Align
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ToastSwipeTest {
    private fun swipe(
        dx: Double,
        dy: Double,
        vx: Double = 0.0,
        vy: Double = 0.0,
        side: ToastSide = ToastSide.Bottom,
        align: Align = Align.End,
        rtl: Boolean = false,
    ) = resolveToastSwipe(dx, dy, vx, vy, width = 300.0, height = 80.0, side = side, align = align, rtl = rtl)

    @Test
    fun dismissingDirectionsAreTowardTheSideAndTheAlignedEdge() {
        assertEquals(setOf(ToastSwipeDirection.Down, ToastSwipeDirection.Right), dismissingDirections(ToastSide.Bottom, Align.End, false))
        assertEquals(setOf(ToastSwipeDirection.Up, ToastSwipeDirection.Left), dismissingDirections(ToastSide.Top, Align.Start, false))
        assertEquals(setOf(ToastSwipeDirection.Down), dismissingDirections(ToastSide.Bottom, Align.Center, false))
        assertEquals(setOf(ToastSwipeDirection.Down, ToastSwipeDirection.Left), dismissingDirections(ToastSide.Bottom, Align.End, true))
    }

    @Test
    fun aLongSwipeTowardTheSideDismisses() {
        assertEquals(ToastSwipeDirection.Down, swipe(0.0, 60.0))
        assertEquals(ToastSwipeDirection.Right, swipe(150.0, 0.0))
    }

    @Test
    fun aShortSlowSwipeSnapsBack() {
        assertNull(swipe(0.0, 20.0))
        assertNull(swipe(60.0, 0.0), "less than 35% of the width")
    }

    @Test
    fun swipingAwayFromTheSideNeverDismisses() {
        assertNull(swipe(0.0, -200.0))
        assertNull(swipe(-300.0, 0.0))
        assertNull(swipe(0.0, -20.0, vy = -3.0))
    }

    @Test
    fun aFastShortFlickDismisses() {
        assertEquals(ToastSwipeDirection.Down, swipe(0.0, 15.0, vy = 1.0))
        assertNull(swipe(0.0, 5.0, vy = 1.0), "needs a few pixels too")
    }

    @Test
    fun aCenteredRegionDismissesOnlyVertically() {
        assertNull(swipe(300.0, 0.0, align = Align.Center))
        assertEquals(ToastSwipeDirection.Down, swipe(0.0, 60.0, align = Align.Center))
    }

    @Test
    fun theStrongerDirectionWinsAndTopRegionsDismissUpward() {
        assertEquals(ToastSwipeDirection.Right, swipe(200.0, 50.0))
        assertEquals(ToastSwipeDirection.Up, swipe(0.0, -60.0, side = ToastSide.Top))
        assertEquals(ToastSwipeDirection.Left, swipe(-200.0, 0.0, side = ToastSide.Top, align = Align.Start))
    }
}
