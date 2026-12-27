package com.mikepenz.uisdk.core.viewport

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewportTest {
    private val said = mutableListOf<String>()
    private val reasons = mutableListOf<ViewportReason>()

    private fun vp(
        initial: Viewport = Viewport(),
        min: Double = 0.1,
        max: Double = 4.0,
        set: (Viewport, ChangeDetails<ViewportReason>) -> Viewport? = { v, _ -> v },
    ) = ViewportState(
        initial,
        ViewportOptions(set = { v, d -> reasons += d.reason; set(v, d) }, minZoom = { min }, maxZoom = { max }, announce = { said += it }),
    ).also { it.setFrame(Rect(100.0, 50.0, 500.0, 350.0)) } // 400 x 300 at (100, 50)

    @Test
    fun pointsConvertBetweenScreenAndSurface() {
        val v = vp(Viewport(20.0, 10.0, 2.0))
        assertEquals(Point(40.0, 40.0), v.toCanvas(200.0, 140.0))
        assertEquals(Point(200.0, 140.0), v.toScreen(Point(40.0, 40.0)))
        val p = v.toCanvas(321.0, 222.0)
        val back = v.toScreen(p)
        assertEquals(321.0, back.x, 1e-9)
        assertEquals(222.0, back.y, 1e-9)
    }

    @Test
    fun visibleIsTheSurfaceRectangleInView() {
        assertEquals(Rect(0.0, 0.0, 400.0, 300.0), vp().visible())
        assertEquals(Rect(-10.0, -5.0, 190.0, 145.0), vp(Viewport(20.0, 10.0, 2.0)).visible())
    }

    @Test
    fun panByMovesInScreenPixelsAndSetViewportJumps() {
        val v = vp()
        assertTrue(v.panBy(80.0, -20.0))
        assertEquals(Viewport(80.0, -20.0, 1.0), v.viewport)
        assertEquals(ViewportReason.Imperative, reasons.last())
        assertTrue(v.setViewport(Viewport(0.0, 0.0, 1.0)))
        assertFalse(v.setViewport(Viewport(0.0, 0.0, 1.0)))
    }

    @Test
    fun zoomKeepsTheFramesCenterStillByDefault() {
        val v = vp()
        val center = v.toCanvas(300.0, 200.0)
        v.zoomBy(2.0)
        assertEquals(2.0, v.viewport.zoom)
        val after = v.toCanvas(300.0, 200.0)
        assertEquals(center.x, after.x, 1e-9)
        assertEquals(center.y, after.y, 1e-9)
    }

    @Test
    fun zoomTowardAPointKeepsThatPointStill() {
        val v = vp(Viewport(30.0, -10.0, 1.5))
        val at = Point(420.0, 280.0)
        val before = v.toCanvas(at.x, at.y)
        v.zoomTo(3.0, at)
        val after = v.toCanvas(at.x, at.y)
        assertEquals(before.x, after.x, 1e-9)
        assertEquals(before.y, after.y, 1e-9)
        assertEquals(3.0, v.viewport.zoom)
    }

    @Test
    fun zoomIsLimitedByMinAndMax() {
        val v = vp(min = 0.25, max = 2.0)
        v.zoomTo(10.0)
        assertEquals(2.0, v.viewport.zoom)
        v.zoomTo(0.01)
        assertEquals(0.25, v.viewport.zoom)
        assertFalse(v.zoomTo(0.01))
        assertEquals(0.1, vp().let { it.zoomTo(0.0001); it.viewport.zoom })
        assertEquals(4.0, vp().let { it.zoomTo(100.0); it.viewport.zoom })
    }

    @Test
    fun wheelPansAndWheelWithControlOrCommandZoomsTowardThePointer() {
        val v = vp()
        assertTrue(v.wheel(WheelInput(10.0, 30.0, 300.0, 200.0)))
        assertEquals(Viewport(-10.0, -30.0, 1.0), v.viewport)
        assertEquals(ViewportReason.Wheel, reasons.last())
        val at = Point(300.0, 200.0)
        val anchored = v.toCanvas(at.x, at.y)
        assertTrue(v.wheel(WheelInput(0.0, -100.0, at.x, at.y, ctrl = true)))
        assertTrue(v.viewport.zoom > 1.0)
        val after = v.toCanvas(at.x, at.y)
        assertEquals(anchored.x, after.x, 1e-9)
        val out = vp()
        out.wheel(WheelInput(0.0, 100.0, 300.0, 200.0, meta = true))
        assertTrue(out.viewport.zoom < 1.0)
    }

    @Test
    fun fitShowsTheAreaWholeAndCentered() {
        val v = vp()
        v.fit(Rect(0.0, 0.0, 800.0, 600.0), FitOptions(Insets.all(16.0)))
        // frame 400x300, available 368x268: zoom = min(368/800, 268/600) = 0.446...
        val zoom = minOf(368.0 / 800.0, 268.0 / 600.0)
        assertEquals(zoom, v.viewport.zoom, 1e-9)
        val visible = v.visible()
        assertTrue(visible.left <= 0.0 && visible.right >= 800.0)
        assertEquals(16.0 + (368.0 - 800.0 * zoom) / 2, v.viewport.x, 1e-9)
        assertEquals(16.0 + (268.0 - 600.0 * zoom) / 2, v.viewport.y, 1e-9)
    }

    @Test
    fun fitStopsZoomingInAtOneHundredPercentUnlessAskedTo() {
        val v = vp()
        v.fit(Rect(0.0, 0.0, 100.0, 50.0))
        assertEquals(1.0, v.viewport.zoom)
        assertEquals(32.0 + (336.0 - 100.0) / 2, v.viewport.x)
        v.fit(Rect(0.0, 0.0, 100.0, 50.0), FitOptions(maxZoom = 3.0))
        assertEquals(3.0, v.viewport.zoom)
    }

    @Test
    fun fitCentersInTheRoomLeftByAnUnevenPadding() {
        val v = vp()
        v.fit(Rect(0.0, 0.0, 100.0, 100.0), FitOptions(Insets(16.0, 16.0, 16.0, 64.0)))
        val screenCenterY = v.viewport.y + 50.0 * v.viewport.zoom
        assertEquals(16.0 + (300.0 - 80.0) / 2, screenCenterY, 1e-9)
    }

    @Test
    fun revealPansTheLeastDistanceAndKeepsPadding() {
        val v = vp()
        assertFalse(v.reveal(Rect(10.0, 10.0, 50.0, 50.0)))
        assertTrue(v.reveal(Rect(500.0, 100.0, 540.0, 140.0), Insets.all(16.0)))
        assertEquals(-156.0, v.viewport.x) // right edge 540 -> 384 on screen
        assertEquals(0.0, v.viewport.y)
        assertEquals(ViewportReason.FocusIn, reasons.last())
        v.reveal(Rect(-50.0, 0.0, -10.0, 20.0), Insets(left = 8.0))
        assertEquals(58.0, v.viewport.x) // brings the left edge back, keeping 8px from the frame
    }

    @Test
    fun revealAnItemBiggerThanTheFrameAlignsItsStart() {
        val v = vp()
        v.reveal(Rect(100.0, 0.0, 1000.0, 20.0))
        assertEquals(-100.0, v.viewport.x)
    }

    @Test
    fun dragPansWithMovementAndTheSessionSwallowsTheClick() {
        val v = vp()
        val d = assertNotNull(v.pointerDown(ptr(200.0, 200.0)))
        assertFalse(v.isPanning)
        d.move(ptr(210.0, 195.0))
        assertTrue(v.isPanning)
        d.move(ptr(230.0, 195.0))
        assertEquals(Viewport(30.0, -5.0, 1.0), v.viewport)
        assertEquals(ViewportReason.Drag, reasons.last())
        d.up(ptr(230.0, 195.0))
        assertFalse(v.isPanning)
        assertTrue(d.consumeClick())
    }

    @Test
    fun aPressOnAnItemOnlyPansFromTheMiddleButtonOrWithSpaceHeld() {
        val v = vp()
        assertNull(v.pointerDown(ptr(0.0, 0.0), onEmpty = false))
        assertNotNull(v.pointerDown(ptr(0.0, 0.0, button = 1), onEmpty = false))
        v.setSpaceHeld(true)
        assertTrue(v.isPanning)
        assertNotNull(v.pointerDown(ptr(0.0, 0.0), onEmpty = false))
        v.setSpaceHeld(false)
        assertFalse(v.isPanning)
        assertNull(v.pointerDown(ptr(0.0, 0.0, button = 2)))
    }

    @Test
    fun pinchZoomsByTheChangeInDistanceTowardTheMidpoint() {
        val v = vp()
        v.pinchStart(Point(250.0, 200.0), Point(350.0, 200.0))
        assertTrue(v.pinchMove(Point(200.0, 200.0), Point(400.0, 200.0)))
        assertEquals(2.0, v.viewport.zoom, 1e-9)
        assertEquals(ViewportReason.Pinch, reasons.last())
        val mid = v.toCanvas(300.0, 200.0)
        assertEquals(200.0, mid.x, 1e-9) // the surface point under the fingers' midpoint stays put
        v.pinchEnd()
        assertFalse(v.pinchMove(Point(0.0, 0.0), Point(1.0, 1.0)))
    }

    @Test
    fun pinchMovingTheMidpointPansToo() {
        val v = vp()
        v.pinchStart(Point(250.0, 200.0), Point(350.0, 200.0))
        v.pinchMove(Point(260.0, 220.0), Point(360.0, 220.0))
        assertEquals(Viewport(10.0, 20.0, 1.0), v.viewport)
    }

    @Test
    fun zoomKeysZoomAroundTheCenterAndAreReadOut() {
        val v = vp()
        assertTrue(v.keydown(key("+")))
        assertEquals(1.25, v.viewport.zoom)
        assertEquals("Zoom 125%", said.last())
        assertEquals(ViewportReason.ZoomKey, reasons.last())
        v.keydown(key("="))
        assertEquals(1.5625, v.viewport.zoom, 1e-9)
        v.keydown(key("-"))
        assertEquals(1.25, v.viewport.zoom, 1e-9)
        v.keydown(key("0"))
        assertEquals(1.0, v.viewport.zoom, 1e-9)
        assertEquals("Zoom 100%", said.last())
    }

    @Test
    fun zoomKeysAtTheLimitStillCountAsHandledAndModifiedKeysPassThrough() {
        val v = vp(max = 1.0)
        assertTrue(v.keydown(key("+")))
        assertTrue(said.isEmpty())
        assertFalse(v.keydown(key("+", ctrl = true)))
        assertFalse(v.keydown(key("=", meta = true)))
        assertFalse(v.keydown(key("a")))
    }

    @Test
    fun setCanAdjustOrRefuseAChange() {
        val v = vp(set = { next, _ -> next.copy(x = next.x.coerceAtMost(0.0)) })
        v.panBy(50.0, 0.0)
        assertEquals(0.0, v.viewport.x)
        val refuse = vp(set = { _, d -> if (d.reason == ViewportReason.Wheel) null else d.let { _ -> Viewport(7.0, 7.0, 1.0) } })
        assertFalse(refuse.wheel(WheelInput(5.0, 5.0, 0.0, 0.0)))
        assertEquals(Viewport(), refuse.viewport)
        assertTrue(refuse.panBy(1.0, 1.0))
        assertEquals(Viewport(7.0, 7.0, 1.0), refuse.viewport)
    }

    @Test
    fun findInPageScrollsBecomePans() {
        val v = vp()
        assertTrue(v.scrolledBy(40.0, 10.0))
        assertEquals(Viewport(-40.0, -10.0, 1.0), v.viewport)
        assertEquals(ViewportReason.FindInPage, reasons.last())
    }

    @Test
    fun factoryAndDispose() {
        val v = createViewport()
        v.pointerDown(PointerInput(0.0, 0.0))
        v.dispose()
        assertEquals(Viewport(), v.viewport)
        assertEquals("Zoom 150%", ViewportOptions().message(1.5))
    }

    private fun centered(
        initial: Viewport = Viewport(),
        origin: ViewportOrigin = ViewportOrigin.Center,
        cover: Boolean = false,
        wheelPans: Boolean = true,
        dragAtRest: Boolean = true,
        min: Double = 1.0,
    ) = ViewportState(
        initial,
        ViewportOptions(
            set = { v, d -> v.also { reasons += d.reason } },
            minZoom = { min },
            origin = { origin },
            coverFrame = { cover },
            wheelPans = { wheelPans },
            dragAtRest = { dragAtRest },
        ),
    ).also { it.setFrame(Rect(100.0, 50.0, 500.0, 350.0)) } // 400 x 300 at (100, 50), center (300, 200)

    @Test
    fun aCenteredOriginMeasuresPointsFromTheFramesCenter() {
        val v = centered(Viewport(20.0, 10.0, 2.0))
        assertEquals(Point(320.0, 210.0), v.toScreen(Point(0.0, 0.0)))
        assertEquals(Point(10.0, 5.0), v.toCanvas(340.0, 220.0))
        assertEquals(Rect(-110.0, -80.0, 90.0, 70.0), v.visible())
    }

    @Test
    fun aCenteredOriginKeepsTheSameMiddleWhenTheFrameIsResized() {
        val v = centered(Viewport(zoom = 2.0))
        assertEquals(Point(0.0, 0.0), v.toCanvas(300.0, 200.0))
        v.setFrame(Rect(100.0, 50.0, 700.0, 350.0))
        assertEquals(Point(0.0, 0.0), v.toCanvas(400.0, 200.0))
        assertEquals(Viewport(zoom = 2.0), v.viewport)
    }

    @Test
    fun aCenteredOriginZoomsAroundTheCenterOrAPoint() {
        val v = centered()
        assertTrue(v.zoomTo(2.0))
        assertEquals(Viewport(zoom = 2.0), v.viewport)
        v.keydown(key("+"))
        assertEquals(Viewport(zoom = 2.5), v.viewport)
        val at = Point(420.0, 120.0)
        val before = v.toCanvas(at.x, at.y)
        v.zoomTo(4.0, at)
        assertEquals(before.x, v.toCanvas(at.x, at.y).x, 1e-9)
        assertEquals(before.y, v.toCanvas(at.x, at.y).y, 1e-9)
    }

    @Test
    fun aCenteredOriginPinchesAroundTheFingers() {
        val v = centered()
        v.pinchStart(Point(350.0, 200.0), Point(450.0, 200.0))
        v.pinchMove(Point(300.0, 200.0), Point(500.0, 200.0))
        assertEquals(Viewport(-100.0, 0.0, 2.0), v.viewport)
        assertEquals(100.0, v.toCanvas(400.0, 200.0).x, 1e-9) // the point that was under the midpoint
    }

    @Test
    fun aCenteredOriginFitsAndReveals() {
        val v = centered(min = 0.1)
        v.fit(Rect(0.0, 0.0, 800.0, 600.0), FitOptions(Insets.all(16.0)))
        val middle = v.toScreen(Point(400.0, 300.0))
        assertEquals(300.0, middle.x, 1e-9)
        assertEquals(200.0, middle.y, 1e-9)

        v.setViewport(Viewport(zoom = 2.0))
        assertTrue(v.reveal(Rect(150.0, 0.0, 160.0, 10.0)))
        assertEquals(500.0, v.toScreen(Point(160.0, 0.0)).x, 1e-9) // at the frame's right edge
        assertEquals(0.0, v.viewport.y)
    }

    @Test
    fun aCoveredFrameLimitsThePanOnEveryChange() {
        val v = centered(cover = true)
        assertFalse(v.panBy(30.0, 30.0))
        assertEquals(Viewport(), v.viewport)
        v.zoomTo(2.0)
        v.panBy(1000.0, -1000.0)
        assertEquals(Viewport(200.0, -150.0, 2.0), v.viewport)
        assertEquals(Rect(-200.0, 0.0, 0.0, 150.0), v.visible())
        v.zoomTo(1.5, Point(100.0, 50.0))
        assertEquals(Viewport(100.0, -75.0, 1.5), v.viewport)
        v.keydown(key("0"))
        assertEquals(Viewport(), v.viewport)
    }

    @Test
    fun aCoveredFrameWithATopLeftOriginNeverShowsPastItsEdges() {
        val v = centered(Viewport(zoom = 2.0), origin = ViewportOrigin.TopLeft, cover = true)
        v.panBy(50.0, -1000.0)
        assertEquals(Viewport(0.0, -300.0, 2.0), v.viewport)
        v.panBy(-1000.0, 1000.0)
        assertEquals(Viewport(-400.0, 0.0, 2.0), v.viewport)
    }

    @Test
    fun aSurfaceSmallerThanACoveredFrameIsHeldCentered() {
        val centered = centered(cover = true, min = 0.1)
        centered.zoomTo(0.5, Point(100.0, 50.0))
        assertEquals(Viewport(zoom = 0.5), centered.viewport)
        val topLeft = centered(origin = ViewportOrigin.TopLeft, cover = true, min = 0.1)
        topLeft.zoomTo(0.5, Point(100.0, 50.0))
        assertEquals(Viewport(100.0, 75.0, 0.5), topLeft.viewport)
    }

    @Test
    fun resizingACoveredFrameMovesThePanBackInRangeAtOnce() {
        val v = centered(Viewport(200.0, 150.0, 2.0), cover = true)
        assertEquals(Viewport(200.0, 150.0, 2.0), v.viewport)
        assertTrue(reasons.isEmpty())
        v.setFrame(Rect(100.0, 0.0, 500.0, 300.0)) // moved, same size
        v.setFrame(Rect.Zero) // not laid out: nothing to hold the pan against
        assertTrue(reasons.isEmpty())
        v.setFrame(Rect(0.0, 0.0, 200.0, 100.0))
        assertEquals(Viewport(100.0, 50.0, 2.0), v.viewport)
        assertEquals(listOf(ViewportReason.Resize), reasons)
        v.setFrame(Rect(0.0, 0.0, 600.0, 300.0))
        assertEquals(Viewport(100.0, 50.0, 2.0), v.viewport) // a bigger frame leaves the pan
    }

    @Test
    fun withoutWheelPansOnlyTheZoomingWheelIsTaken() {
        val v = centered(wheelPans = false)
        assertFalse(v.wheel(WheelInput(10.0, 30.0, 300.0, 200.0)))
        assertTrue(v.wheel(WheelInput(0.0, 100.0, 300.0, 200.0, ctrl = true)), "taken at the end of the range")
        assertEquals(Viewport(), v.viewport)
        assertTrue(v.wheel(WheelInput(0.0, -100.0, 300.0, 200.0, meta = true)))
        assertTrue(v.viewport.zoom > 1.0)
        val zoomed = v.viewport
        assertFalse(v.wheel(WheelInput(10.0, 30.0, 300.0, 200.0)))
        assertEquals(zoomed, v.viewport)
    }

    @Test
    fun withoutDragAtRestNoPressPansAtTheSmallestZoom() {
        val v = centered(dragAtRest = false, min = 0.5, initial = Viewport(zoom = 0.5))
        assertTrue(v.atRest)
        PointerKind.entries.forEach { assertNull(v.pointerDown(PointerInput(300.0, 200.0, kind = it))) }
        v.setSpaceHeld(true)
        assertNull(v.pointerDown(ptr(300.0, 200.0, button = 1)))
        v.setSpaceHeld(false)
        v.zoomTo(1.0)
        assertFalse(v.atRest)
        PointerKind.entries.forEach { assertNotNull(v.pointerDown(PointerInput(300.0, 200.0, kind = it))) }
    }

    @Test
    fun aDragPansOnlyPastItsThreshold() {
        val v = centered()
        val d = assertNotNull(v.pointerDown(ptr(300.0, 200.0), threshold = 10.0))
        d.move(ptr(309.0, 200.0))
        assertEquals(Viewport(), v.viewport)
        assertFalse(v.isPanning)
        d.move(ptr(312.0, 200.0))
        assertEquals(Viewport(12.0, 0.0, 1.0), v.viewport)
    }
}
