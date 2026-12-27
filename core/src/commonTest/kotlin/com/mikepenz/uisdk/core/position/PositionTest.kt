package com.mikepenz.uisdk.core.position

import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PositionTest {
    private val viewport = Rect(0.0, 0.0, 800.0, 600.0)
    private val el = Size(100.0, 50.0)

    @Test
    fun opensBelowTheAnchorAlignedToItsStartWithDefaultGap() {
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        val r = computePosition(anchor, el, viewport)
        assertEquals(200.0, r.x)
        assertEquals(134.0, r.y)
        assertEquals(Side.Bottom, r.side)
        assertEquals(Align.Start, r.align)
    }

    @Test
    fun centerAndEndAlignment() {
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        assertEquals(200.0, computePosition(anchor, Size(60.0, 50.0), viewport, PositionOptions(align = Align.Center)).x + -20.0)
        assertEquals(240.0, computePosition(anchor, Size(60.0, 50.0), viewport, PositionOptions(align = Align.End)).x)
    }

    @Test
    fun sideOffsetAndAlignOffset() {
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        val r = computePosition(anchor, el, viewport, PositionOptions(sideOffset = 10.0, alignOffset = 15.0))
        assertEquals(215.0, r.x)
        assertEquals(140.0, r.y)
    }

    @Test
    fun topLeftAndRightSides() {
        val anchor = Rect(300.0, 300.0, 400.0, 330.0)
        val top = computePosition(anchor, el, viewport, PositionOptions(side = Side.Top, align = Align.Center))
        assertEquals(246.0, top.y)
        assertEquals(Side.Top, top.side)
        val left = computePosition(anchor, el, viewport, PositionOptions(side = Side.Left))
        assertEquals(196.0, left.x)
        assertEquals(300.0, left.y)
        val right = computePosition(anchor, el, viewport, PositionOptions(side = Side.Right))
        assertEquals(404.0, right.x)
    }

    @Test
    fun flipsToTheOtherSideWhenItOverflowsLess() {
        val anchor = Rect(200.0, 560.0, 300.0, 590.0)
        val r = computePosition(anchor, el, viewport)
        assertEquals(Side.Top, r.side)
        assertEquals(560.0 - 4.0 - 50.0, r.y)
    }

    @Test
    fun staysOnItsSideWhenTheOtherOverflowsMore() {
        val anchor = Rect(200.0, 20.0, 300.0, 40.0)
        val tall = Size(100.0, 560.0) // fits nowhere well; below overflows less than above
        val r = computePosition(anchor, tall, viewport, PositionOptions(side = Side.Top))
        assertEquals(Side.Bottom, r.side)
    }

    @Test
    fun shiftsAlongTheAnchorToStayOnScreen() {
        val anchor = Rect(740.0, 100.0, 790.0, 130.0)
        val r = computePosition(anchor, el, viewport, PositionOptions(align = Align.Start))
        assertEquals(800.0 - 8.0 - 100.0, r.x)
        val left = computePosition(Rect(0.0, 100.0, 50.0, 130.0), el, viewport, PositionOptions(align = Align.End))
        assertEquals(8.0, left.x)
    }

    @Test
    fun shiftNeverLeavesTheAnchorsFarEdge() {
        // anchor scrolled far off the left: the element leaves with it instead of pinning to the screen edge.
        val anchor = Rect(-500.0, 100.0, -450.0, 130.0)
        val r = computePosition(anchor, el, viewport, PositionOptions(align = Align.Start))
        assertEquals(-450.0, r.x)
    }

    @Test
    fun collisionPaddingKeepsSpaceFromTheEdges() {
        val anchor = Rect(740.0, 100.0, 790.0, 130.0)
        val r = computePosition(anchor, el, viewport, PositionOptions(collisionPadding = 20.0))
        assertEquals(800.0 - 20.0 - 100.0, r.x)
    }

    @Test
    fun anchorAtLeastAsBigAsTheElementWithNoRoomGetsTheElementInside() {
        val vp = Rect(0.0, 0.0, 800.0, 100.0)
        val anchor = Rect(100.0, 0.0, 400.0, 100.0)
        val r = computePosition(anchor, Size(100.0, 60.0), vp, PositionOptions(collisionPadding = 0.0, sideOffset = 0.0))
        assertTrue(r.y >= 0.0 && r.y + 60.0 <= 100.0)
        assertTrue(r.y >= anchor.top && r.y + 60.0 <= anchor.bottom)
    }

    @Test
    fun availableSpaceAndAnchorSizeAreReported() {
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        val r = computePosition(anchor, el, viewport)
        assertEquals(600.0 - 8.0 - 134.0, r.availableHeight)
        assertEquals(800.0 - 16.0, r.availableWidth)
        assertEquals(100.0, r.anchorWidth)
        assertEquals(30.0, r.anchorHeight)
        val side = computePosition(anchor, el, viewport, PositionOptions(side = Side.Right))
        assertEquals(800.0 - 8.0 - 304.0, side.availableWidth)
        assertEquals(600.0 - 16.0, side.availableHeight)
    }

    @Test
    fun startAndEndSidesFollowReadingDirection() {
        val anchor = Rect(300.0, 300.0, 400.0, 330.0)
        assertEquals(Side.Left, computePosition(anchor, el, viewport, PositionOptions(side = Side.Start)).side)
        assertEquals(Side.Right, computePosition(anchor, el, viewport, PositionOptions(side = Side.End)).side)
        assertEquals(Side.Right, computePosition(anchor, el, viewport, PositionOptions(side = Side.Start), rtl = true).side)
        assertEquals(Side.Left, computePosition(anchor, el, viewport, PositionOptions(side = Side.End), rtl = true).side)
    }

    @Test
    fun alignStartFollowsReadingDirectionAlongTopAndBottom() {
        val anchor = Rect(300.0, 100.0, 400.0, 130.0)
        assertEquals(300.0, computePosition(anchor, el, viewport).x)
        assertEquals(300.0, computePosition(anchor, el, viewport, rtl = true).x) // 100 wide, right edges meet
    }

    @Test
    fun pointAnchorOpensWhereClicked() {
        val r = computePosition(Rect.ofPoint(Point(120.0, 80.0)), el, viewport, PositionOptions(sideOffset = 0.0))
        assertEquals(120.0, r.x)
        assertEquals(80.0, r.y)
        assertEquals(0.0, r.anchorWidth)
    }

    @Test
    fun transformOriginIsOnTheEdgeFacingTheAnchor() {
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        val below = computePosition(anchor, el, viewport, PositionOptions(align = Align.Center))
        assertEquals(Point(50.0, 0.0), below.transformOrigin)
        val above = computePosition(Rect(200.0, 300.0, 300.0, 330.0), el, viewport, PositionOptions(side = Side.Top, align = Align.Start))
        assertEquals(Point(0.0, 50.0), above.transformOrigin)
        val right = computePosition(Rect(200.0, 300.0, 300.0, 330.0), el, viewport, PositionOptions(side = Side.Right, align = Align.Start))
        assertEquals(0.0, right.transformOrigin.x)
        val left = computePosition(Rect(400.0, 300.0, 500.0, 330.0), el, viewport, PositionOptions(side = Side.Left, align = Align.Start))
        assertEquals(100.0, left.transformOrigin.x)
    }

    @Test
    fun arrowSitsAtTheAnchorsCenterAndStopsShortWhenClamped() {
        val arrow = Size(10.0, 5.0)
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        val centered = computePosition(anchor, el, viewport, PositionOptions(align = Align.Center, arrow = arrow))
        assertEquals(50.0, centered.arrowOffset)
        assertEquals(45.0, centered.arrowPosition)
        assertFalse(centered.arrowClamped)
        // an anchor at the screen edge shifts the element; the arrow keeps pointing at the anchor, clamped to the corner padding
        val edge = computePosition(Rect(790.0, 100.0, 800.0, 130.0), el, viewport, PositionOptions(align = Align.Center, arrow = arrow, arrowPadding = 6.0))
        assertEquals(100.0 - 10.0 - 6.0, edge.arrowPosition)
        assertTrue(edge.arrowClamped)
        assertNull(computePosition(anchor, el, viewport).arrowPosition)
    }

    @Test
    fun rectOfResultMatchesTheElementSize() {
        val r = computePosition(Rect(200.0, 100.0, 300.0, 130.0), el, viewport)
        assertEquals(Rect(200.0, 134.0, 300.0, 184.0), r.rect(el))
    }

    @Test
    fun positionerMarksFirstPlacementAndReportsHiddenAnchorOnce() {
        var hidden = 0
        val p = Positioner { hidden++ }
        val anchor = Rect(200.0, 100.0, 300.0, 130.0)
        assertNotNull(p.place(anchor, el, viewport))
        assertTrue(p.isFirstPlacement)
        p.place(anchor, el, viewport)
        assertFalse(p.isFirstPlacement)
        val before = p.result
        assertEquals(before, p.place(null, el, viewport))
        p.place(anchor, el, viewport, anchorRendered = false)
        assertEquals(1, hidden)
        p.place(anchor, el, viewport)
        p.place(null, el, viewport)
        assertEquals(2, hidden)
        p.reset()
        assertNull(p.result)
        assertTrue(p.isFirstPlacement)
    }
}
