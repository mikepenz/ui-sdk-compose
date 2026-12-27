package com.mikepenz.uisdk.components.drawer

import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.core.gesture.SheetPhysics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DrawerSnapTest {
    @Test
    fun snapPointsResolveToPixelsAndNeverExceedTheSheet() {
        assertEquals(300.0, resolveSnapPoint(UiSize.Content, 800.0, 300.0))
        assertEquals(400.0, resolveSnapPoint(UiSize.Fraction(0.5), 800.0, 600.0))
        assertEquals(300.0, resolveSnapPoint(UiSize.Fraction(1.0), 800.0, 300.0), "1 cannot fill the screen when the sheet is shorter")
        assertEquals(320.0, resolveSnapPoint(UiSize.Dp(320.dp), 800.0, 600.0))
        assertEquals(200.0, resolveSnapPoint(UiSize.Fraction(0.25), 800.0, 600.0))
        assertEquals(320.0, resolveSnapPoint(UiSize.Dp(320.dp), 800.0, 600.0))
        assertEquals(0.0, resolveSnapPoint(UiSize.Dp(-5.dp), 800.0, 600.0))
    }

    @Test
    fun numbersUpToOneAreFractionsAndLargerOnesPixels() {
        assertEquals(UiSize.Fraction(0.5), UiSize.Fraction(0.5))
        assertEquals(UiSize.Fraction(1.0), UiSize.Fraction(1.0))
        assertEquals(UiSize.Dp(320.dp), UiSize.Dp(320.dp))
    }

    @Test
    fun resolveKeepsTheOrderOfThePoints() {
        val sizes = resolveSnapPoints(listOf(UiSize.Fraction(0.9), UiSize.Fraction(0.3)), 1000.0, 1000.0)
        assertEquals(listOf(900.0, 300.0), sizes)
    }

    private val sizes = listOf(200.0, 400.0, 800.0)

    @Test
    fun aSlowDragSettlesOnTheNearestSnapPoint() {
        assertEquals(DrawerRelease.Snap(1), resolveRelease(sizes, visible = 450.0, openVelocity = 0.0))
        assertEquals(DrawerRelease.Snap(2), resolveRelease(sizes, visible = 700.0, openVelocity = 0.0))
        assertEquals(DrawerRelease.Snap(0), resolveRelease(sizes, visible = 250.0, openVelocity = 0.0))
    }

    @Test
    fun draggingWellPastTheSmallestPointDismisses() {
        assertEquals(DrawerRelease.Dismiss, resolveRelease(sizes, visible = 60.0, openVelocity = 0.0))
        assertEquals(DrawerRelease.Snap(0), resolveRelease(sizes, visible = 120.0, openVelocity = 0.0), "past halfway back to the point stays")
    }

    @Test
    fun aShortFastFlickTowardClosingDismissesEvenWhenItMovedLessThanHalf() {
        assertEquals(DrawerRelease.Dismiss, resolveRelease(sizes, visible = 170.0, openVelocity = -1.5))
        assertEquals(DrawerRelease.Snap(0), resolveRelease(sizes, visible = 170.0, openVelocity = -0.1))
    }

    @Test
    fun aFlingUpFromTheSmallestPointCanPassTheMiddlePoint() {
        assertEquals(DrawerRelease.Snap(2), resolveRelease(sizes, visible = 240.0, openVelocity = 6.0))
        assertEquals(DrawerRelease.Snap(1), resolveRelease(sizes, visible = 240.0, openVelocity = 2.0))
    }

    @Test
    fun aReleaseSlowerThanTheFlingVelocityCarriesNoMomentum() {
        // 0.45 per ms would be thrown 45 further, past the middle between the points.
        assertEquals(DrawerRelease.Snap(0), resolveRelease(sizes, visible = 290.0, openVelocity = 0.45))
        assertEquals(DrawerRelease.Snap(1), resolveRelease(sizes, visible = 290.0, openVelocity = 0.55))
        assertEquals(DrawerRelease.Snap(1), resolveRelease(sizes, visible = 290.0, openVelocity = 0.45, SheetPhysics(minFlingVelocity = 0.4)))
    }

    @Test
    fun withoutSkipSnapPointsAFlingStopsAtTheNextOne() {
        val physics = SheetPhysics(skipSnapPoints = false)
        assertEquals(DrawerRelease.Snap(1), resolveRelease(sizes, visible = 240.0, openVelocity = 6.0, physics))
        assertEquals(DrawerRelease.Snap(1), resolveRelease(sizes, visible = 700.0, openVelocity = -8.0, physics))
        assertEquals(DrawerRelease.Dismiss, resolveRelease(sizes, visible = 700.0, openVelocity = -8.0))
        assertEquals(DrawerRelease.Dismiss, resolveRelease(sizes, visible = 150.0, openVelocity = -6.0, physics))
    }

    @Test
    fun theProjectionRateSetsHowFarAThrowCarries() {
        assertEquals(DrawerRelease.Snap(0), resolveRelease(sizes, visible = 240.0, openVelocity = 1.0, SheetPhysics(projectionRate = 0.9)))
        assertEquals(DrawerRelease.Snap(2), resolveRelease(sizes, visible = 240.0, openVelocity = 1.0, SheetPhysics(projectionRate = 0.998)))
    }

    @Test
    fun unsortedSizesAreHandledByTheirValue() {
        val unsorted = listOf(800.0, 200.0, 400.0)
        assertEquals(DrawerRelease.Snap(2), resolveRelease(unsorted, visible = 450.0, openVelocity = 0.0))
        assertEquals(DrawerRelease.Dismiss, resolveRelease(unsorted, visible = 50.0, openVelocity = 0.0))
    }

    @Test
    fun noSizesDismisses() {
        assertEquals(DrawerRelease.Dismiss, resolveRelease(emptyList(), 100.0, 0.0))
    }

    @Test
    fun enterAndSpaceStepToTheNextLargerAndWrapToTheSmallest() {
        assertEquals(1, DrawerSnapSteps.next(sizes, 0))
        assertEquals(2, DrawerSnapSteps.next(sizes, 1))
        assertEquals(0, DrawerSnapSteps.next(sizes, 2))
        assertEquals(2, DrawerSnapSteps.next(listOf(800.0, 200.0, 400.0), 1), "next larger than 200 is index 2 (400)")
    }

    @Test
    fun arrowsStepWithoutWrapping() {
        assertEquals(2, DrawerSnapSteps.step(sizes, 1, +1))
        assertEquals(2, DrawerSnapSteps.step(sizes, 2, +1))
        assertEquals(0, DrawerSnapSteps.step(sizes, 1, -1))
        assertEquals(0, DrawerSnapSteps.step(sizes, 0, -1))
    }

    @Test
    fun homeAndEndGoToTheSmallestAndLargest() {
        assertEquals(0, DrawerSnapSteps.smallest(sizes))
        assertEquals(2, DrawerSnapSteps.largest(sizes))
        assertEquals(1, DrawerSnapSteps.smallest(listOf(800.0, 200.0, 400.0)))
        assertEquals(0, DrawerSnapSteps.largest(listOf(800.0, 200.0, 400.0)))
    }

    @Test
    fun nearestFindsTheClosestSizeAfterAResize() {
        assertEquals(1, DrawerSnapSteps.nearest(sizes, 380.0))
        assertEquals(2, DrawerSnapSteps.nearest(sizes, 5000.0))
        assertTrue(DrawerSnapSteps.nearest(emptyList(), 1.0) == 0)
    }

    @Test
    fun reasonsUseUiSdkIds() {
        assertEquals(
            listOf("handle-press", "handle-key", "swipe", "back", "imperative", "content-resize"),
            DrawerSnapReason.entries.map { it.id },
        )
    }
}
