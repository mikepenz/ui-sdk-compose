package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.ManualScheduler
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BindDragTest {
    private val moves = mutableListOf<PointerSample>()
    private val ends = mutableListOf<Pair<PointerInput, Boolean>>()
    private var starts = 0

    private fun session(
        threshold: Double = 0.0,
        cancelOnEscape: Boolean = false,
        perFrame: Boolean = false,
        lock: Boolean = false,
        onStart: (PointerInput) -> Boolean = { true },
        down: PointerInput = ptr(100.0, 100.0),
    ) = bindDrag(
        down,
        DragOptions(
            threshold = threshold, lock = lock, cancelOnEscape = cancelOnEscape, perFrame = perFrame,
            onStart = { starts++; onStart(it) },
            onMove = { moves += it },
            onEnd = { e, c -> ends += e to c },
        ),
    )

    @Test
    fun thresholdIsThreePixels() {
        assertEquals(3.0, dragThreshold)
    }

    @Test
    fun reportsEveryMoveFromTheFirstWithoutAThreshold() {
        val s = session()
        s.move(ptr(101.0, 100.0))
        s.move(ptr(105.0, 103.0))
        assertEquals(2, moves.size)
        assertEquals(1.0, moves[0].movementX)
        assertEquals(4.0, moves[1].movementX)
        assertEquals(3.0, moves[1].movementY)
        assertEquals(105.0, moves[1].x)
        assertEquals(1, starts)
    }

    @Test
    fun belowTheThresholdReportsNothingButStillEnds() {
        val s = session(threshold = dragThreshold)
        s.move(ptr(102.0, 101.0))
        assertTrue(moves.isEmpty())
        assertFalse(s.hasStarted)
        s.up(ptr(102.0, 101.0))
        assertEquals(1, ends.size)
        assertFalse(ends[0].second)
        assertFalse(s.consumeClick())
        assertEquals(0, starts)
    }

    @Test
    fun movementCountsFromTheFirstReportedMoveAfterThreshold() {
        val s = session(threshold = 3.0)
        s.move(ptr(102.0, 100.0))
        s.move(ptr(104.0, 100.0))
        assertEquals(1, moves.size)
        assertEquals(4.0, moves[0].movementX)
    }

    @Test
    fun aDragSwallowsTheClickFromItsRelease() {
        val s = session(threshold = 3.0)
        s.move(ptr(110.0, 100.0))
        s.up(ptr(110.0, 100.0))
        assertTrue(s.consumeClick())
        assertFalse(s.consumeClick())
    }

    @Test
    fun releaseAfterThreeUnreportedPixelsStillCountsAsADragForClicks() {
        val s = session(threshold = 10.0)
        s.move(ptr(103.0, 100.0))
        s.up(ptr(103.0, 100.0))
        assertTrue(s.consumeClick())
    }

    @Test
    fun onStartFalseStopsTrackingWithoutOnEnd() {
        val s = session(onStart = { false })
        s.move(ptr(120.0, 100.0))
        assertFalse(s.isActive)
        s.up(ptr(120.0, 100.0))
        assertTrue(moves.isEmpty())
        assertTrue(ends.isEmpty())
    }

    @Test
    fun followsOnlyThePointerThatPressed() {
        val s = session()
        s.move(ptr(130.0, 100.0, id = 5))
        s.up(ptr(130.0, 100.0, id = 5))
        assertTrue(moves.isEmpty())
        assertTrue(s.isActive)
        s.move(ptr(110.0, 100.0))
        assertEquals(1, moves.size)
    }

    @Test
    fun escapeCancelsOnlyOnceStartedAndWithTheOption() {
        val plain = session()
        plain.move(ptr(110.0, 100.0))
        assertFalse(plain.escape())
        val s = session(threshold = 3.0, cancelOnEscape = true)
        assertFalse(s.escape()) // not started: the key goes elsewhere
        s.move(ptr(101.0, 100.0))
        assertFalse(s.escape())
        s.move(ptr(110.0, 100.0))
        assertTrue(s.escape())
        assertEquals(1, ends.size)
        assertTrue(ends[0].second)
        assertFalse(s.isActive)
        assertFalse(s.escape())
    }

    @Test
    fun cancelEndsAsCanceledAtTheLastPosition() {
        val s = session()
        s.move(ptr(110.0, 105.0))
        s.cancel()
        assertEquals(1, ends.size)
        assertTrue(ends[0].second)
        assertEquals(110.0, ends[0].first.x)
        s.cancel()
        assertEquals(1, ends.size)
    }

    @Test
    fun stopEndsSilently() {
        val s = session()
        s.stop()
        s.move(ptr(110.0, 100.0))
        s.up(ptr(110.0, 100.0))
        assertTrue(moves.isEmpty() && ends.isEmpty())
    }

    @Test
    fun perFrameBatchesMovesAndFlushesBeforeEnd() {
        val s = session(perFrame = true)
        s.move(ptr(101.0, 100.0))
        s.move(ptr(103.0, 100.0))
        assertTrue(moves.isEmpty())
        s.frame()
        assertEquals(1, moves.size)
        assertEquals(103.0, moves[0].x)
        assertEquals(3.0, moves[0].movementX)
        s.move(ptr(110.0, 100.0))
        s.up(ptr(110.0, 100.0))
        assertEquals(2, moves.size)
        assertEquals(7.0, moves[1].movementX)
        assertEquals(1, ends.size)
        s.frame()
        assertEquals(2, moves.size)
    }

    @Test
    fun lockIsRequestedOnlyForAMouseAfterThreePixels() {
        val mouse = session(lock = true)
        assertFalse(mouse.lockRequested)
        mouse.move(ptr(102.0, 100.0))
        assertFalse(mouse.lockRequested)
        mouse.move(ptr(104.0, 100.0))
        assertTrue(mouse.lockRequested)
        mouse.setLocked(true)
        mouse.move(PointerInput(104.0, 100.0, movementX = 7.0, movementY = -2.0))
        assertTrue(moves.last().locked)
        assertEquals(7.0, moves.last().movementX)
        assertEquals(-2.0, moves.last().movementY)
        val finger = bindDrag(ptr(0.0, 0.0, kind = PointerKind.Touch), DragOptions(lock = true))
        finger.move(ptr(50.0, 0.0, kind = PointerKind.Touch))
        assertFalse(finger.lockRequested)
        assertNull(null)
    }

    @Test
    fun lastEventTracksTheLatestPointer() {
        val s = session()
        s.move(ptr(120.0, 90.0))
        assertEquals(Point(120.0, 90.0), s.lastEvent.point)
    }

    // ---- settleDraft ----------------------------------------------------------------------------------------

    @Test
    fun settleClearsAtOnceWhenTheValueAlreadyChanged() {
        val sched = ManualScheduler()
        var cleared = 0
        val h = settleDraft(sched, { "new" }, "old") { cleared++ }
        assertEquals(1, cleared)
        assertTrue(h.isDone)
        assertEquals(0, sched.pendingCount)
    }

    @Test
    fun settleClearsWhenTheValueArrivesOrAfterASecondOnlyOnce() {
        val sched = ManualScheduler()
        var value = "old"
        var cleared = 0
        val h = settleDraft(sched, { value }, "old") { cleared++ }
        assertEquals(0, cleared)
        h.check()
        assertEquals(0, cleared)
        value = "new"
        h.check()
        assertEquals(1, cleared)
        sched.advanceBy(5000)
        assertEquals(1, cleared)
        val late = settleDraft(sched, { "old" }, "old") { cleared++ }
        sched.advanceBy(999)
        assertEquals(1, cleared)
        sched.advanceBy(1)
        assertEquals(2, cleared)
        assertTrue(late.isDone)
    }

    @Test
    fun settleStopDoesNotClear() {
        val sched = ManualScheduler()
        var cleared = 0
        val h = settleDraft(sched, { "old" }, "old") { cleared++ }
        h.stop()
        sched.advanceBy(5000)
        assertEquals(0, cleared)
    }

    // ---- AutoScroll -----------------------------------------------------------------------------------------

    private class FakeScroller(
        override val id: Any,
        override val bounds: Rect,
        var x: Double = 500.0,
        var y: Double = 500.0,
        val maxY: Double = 1000.0,
        val maxX: Double = 0.0,
    ) : Scroller {
        override fun canScroll(vertical: Boolean, forward: Boolean): Boolean =
            if (vertical) (if (forward) y < maxY else y > 0.0) else (if (forward) x < maxX else x > 0.0)

        override fun scrollBy(dx: Double, dy: Double): Point {
            val ny = (y + dy).coerceIn(0.0, maxY)
            val nx = (x + dx).coerceIn(0.0, maxX)
            val moved = Point(nx - x, ny - y)
            x = nx
            y = ny
            return moved
        }
    }

    private val list = FakeScroller("list", Rect(100.0, 100.0, 300.0, 400.0))

    @Test
    fun scrollsFasterTheCloserToTheEdge() {
        val s = createAutoScroll { _, _ -> listOf(list) }
        s.update(200.0, 100.0 + 48.0 - 24.0) // half way into the band
        assertTrue(s.tick())
        assertEquals(500.0 - 9.0, list.y, 1e-9)
        s.update(200.0, 100.0) // at the edge: full speed
        s.tick()
        assertEquals(500.0 - 9.0 - 18.0, list.y, 1e-9)
        s.update(200.0, 400.0)
        s.tick()
        assertEquals(500.0 - 9.0 - 18.0 + 18.0, list.y, 1e-9)
    }

    @Test
    fun doesNotScrollInTheMiddleOrAtTheStartOfTheBand() {
        val s = AutoScroll(scrollersAt = { _, _ -> listOf(list) })
        s.update(200.0, 250.0)
        assertFalse(s.tick())
        s.update(200.0, 148.0)
        assertFalse(s.tick())
    }

    @Test
    fun theBandIsNeverWiderThanAThirdOfTheScroller() {
        val small = FakeScroller("s", Rect(0.0, 0.0, 100.0, 60.0))
        val s = AutoScroll(AutoScrollOptions(edge = 48.0), scrollersAt = { _, _ -> listOf(small) })
        assertEquals(0.0, s.speedFor(small, 50.0, 30.0, vertical = true))
        assertEquals(0.0, s.speedFor(small, 50.0, 20.0, vertical = true))
        assertTrue(s.speedFor(small, 50.0, 10.0, vertical = true) < 0.0)
    }

    @Test
    fun stopsWhenContentRunsOutAndWhenStopped() {
        val s = AutoScroll(scrollersAt = { _, _ -> listOf(list) })
        list.y = 1.0
        s.update(200.0, 100.0)
        assertTrue(s.tick())
        assertEquals(0.0, list.y)
        assertFalse(s.tick())
        s.stop()
        assertFalse(s.isRunning)
        list.y = 500.0
        assertFalse(s.tick())
    }

    @Test
    fun innermostScrollerWithRoomWinsThenTheOneOutside() {
        val inner = FakeScroller("inner", Rect(100.0, 100.0, 300.0, 400.0), y = 0.0)
        val page = FakeScroller("page", Rect(0.0, 0.0, 800.0, 600.0))
        val s = AutoScroll(scrollersAt = { _, _ -> listOf(inner, page) })
        s.update(200.0, 100.0)
        s.tick() // inner can't scroll up: the page near its own edge is not near (y=100 is 100 below top, band 48)
        assertEquals(500.0, page.y)
        s.update(200.0, 10.0)
        s.tick()
        assertTrue(page.y < 500.0)
    }

    @Test
    fun holdingPastTheEdgeKeepsScrollingAtFullSpeedOnceOverTheScroller() {
        var chain: List<Scroller> = listOf(list)
        val s = AutoScroll(scrollersAt = { _, _ -> chain })
        s.update(200.0, 250.0)
        s.tick()
        chain = emptyList() // the pointer is over the page outside the list, no scroller reported
        s.update(200.0, 50.0)
        assertTrue(s.tick())
        assertEquals(500.0 - 18.0, list.y, 1e-9)
        s.update(200.0, 550.0)
        s.tick()
        assertEquals(500.0, list.y, 1e-9)
        // a pointer not in line with the scroller stops it
        s.update(900.0, 550.0)
        assertFalse(s.tick())
    }

    @Test
    fun movingOntoAnotherScrollerHandsScrollingBack() {
        val other = FakeScroller("other", Rect(400.0, 100.0, 600.0, 400.0))
        var chain: List<Scroller> = listOf(list)
        val s = AutoScroll(scrollersAt = { _, _ -> chain })
        s.update(200.0, 250.0)
        s.tick()
        chain = listOf(other)
        s.update(500.0, 250.0)
        assertFalse(s.tick())
        s.update(200.0, 50.0)
        chain = emptyList()
        assertFalse(s.tick())
    }

    @Test
    fun insetMovesTheEdgePastAStickyHeader() {
        val s = AutoScroll(AutoScrollOptions(inset = { Insets(top = 40.0) }), scrollersAt = { _, _ -> listOf(list) })
        s.update(200.0, 140.0) // at the inset edge: full speed
        s.tick()
        assertEquals(482.0, list.y, 1e-9)
    }

    @Test
    fun onScrollReportsTotalsPerScroller() {
        val totals = mutableListOf<Double>()
        val s = AutoScroll(AutoScrollOptions(onScroll = { d -> totals += d.scrolled.single { it.scroller == "list" }.y }), scrollersAt = { _, _ -> listOf(list) })
        s.update(200.0, 100.0)
        s.tick()
        s.tick()
        assertEquals(listOf(-18.0, -36.0), totals)
    }

    @Test
    fun horizontalAndVerticalFindTheirOwnScrollers() {
        val board = FakeScroller("board", Rect(0.0, 0.0, 400.0, 300.0), x = 100.0, y = 0.0, maxX = 800.0, maxY = 0.0)
        val column = FakeScroller("column", Rect(300.0, 50.0, 400.0, 300.0), y = 100.0)
        val s = AutoScroll(scrollersAt = { _, _ -> listOf(column, board) })
        s.update(399.0, 299.0) // right edge of the board, bottom of the column
        s.tick()
        assertTrue(board.x > 100.0)
        assertTrue(column.y > 100.0)
    }
}
