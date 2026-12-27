package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SwipeActionsTest {
    private val opens = mutableListOf<SwipeOpen?>()
    private val fullSwipes = mutableListOf<Pair<String, SwipeSide>>()
    private var rtl = false
    private var fullAccepted = true

    private fun swipe(
        full: Boolean = false,
        disabled: (String) -> Boolean = { false },
        fullSwipe: Double = 0.6,
    ): SwipeActionsState {
        val s = SwipeActionsState(
            SwipeActionsOptions(
                onFullSwipe = if (full) { k, side, _ -> fullSwipes += k to side; fullAccepted } else null,
                fullSwipe = { fullSwipe },
                disabled = disabled,
                rtl = { rtl },
                onOpenChange = { opens += it },
            ),
        )
        for (row in listOf("a", "b")) {
            s.bindRow(row, 300.0)
            s.bindActions(row, SwipeSide.Start, 80.0)
            s.bindActions(row, SwipeSide.End, 120.0)
        }
        return s
    }

    private fun at(x: Double, y: Double = 0.0, t: Double = 0.0) = ptr(x, y, t = t)

    private fun swipeTo(s: SwipeActionsState, row: String, from: Double, to: Double, ms: Double = 400.0): Boolean {
        val d = assertNotNull(s.pointerDown(at(from, t = 0.0), row))
        val steps = 8
        for (i in 1..steps) d.move(at(from + (to - from) * i / steps, 0.0, ms * i / steps))
        d.up(at(to, 0.0, ms))
        return true
    }

    @Test
    fun aSwipeStartsAfterEightPixelsMostlyAcross() {
        val s = swipe()
        val d = assertNotNull(s.pointerDown(at(100.0, 100.0), "a"))
        d.move(at(95.0, 100.0))
        assertNull(s.draft)
        d.move(at(80.0, 100.0))
        assertEquals(-20.0, s.offset("a"))
        assertTrue(s.contentState("a").swiping)
        assertEquals(SwipeSide.End, s.contentState("a").side)
    }

    @Test
    fun aPressThatMovesUpOrDownFirstStaysAScroll() {
        val s = swipe()
        val d = assertNotNull(s.pointerDown(at(100.0, 100.0), "a"))
        d.move(at(104.0, 120.0))
        assertFalse(d.isActive)
        d.move(at(40.0, 120.0))
        assertNull(s.draft)
        assertEquals(0.0, s.offset("a"))
    }

    @Test
    fun releasingPastHalfTheActionsWidthOpensThem() {
        val s = swipe()
        swipeTo(s, "a", 200.0, 130.0, ms = 2000.0) // slow, 70px left: past half of 120
        assertEquals(SwipeOpen("a", SwipeSide.End), s.openRow)
        assertEquals(-120.0, s.offset("a"))
        assertFalse(s.actionsInert("a", SwipeSide.End))
        assertTrue(s.actionsInert("a", SwipeSide.Start))
        assertEquals(listOf<SwipeOpen?>(SwipeOpen("a", SwipeSide.End)), opens)
    }

    @Test
    fun releasingBeforeHalfWayClosesAgain() {
        val s = swipe()
        swipeTo(s, "a", 200.0, 160.0, ms = 2000.0) // 40px of 120
        assertNull(s.openRow)
        assertEquals(0.0, s.offset("a"))
        assertTrue(s.actionsInert("a", SwipeSide.End))
    }

    @Test
    fun aQuickFlickOpensOrClosesSooner() {
        val s = swipe()
        swipeTo(s, "a", 200.0, 180.0, ms = 20.0) // only 20px but fast
        assertEquals(SwipeOpen("a", SwipeSide.End), s.openRow)
        swipeTo(s, "a", 100.0, 140.0, ms = 20.0) // flick back toward closing, though still beyond half
        assertNull(s.openRow)
    }

    @Test
    fun startActionsShowWhenSwipingTowardTheEnd() {
        val s = swipe()
        swipeTo(s, "a", 100.0, 190.0, ms = 2000.0)
        assertEquals(SwipeOpen("a", SwipeSide.Start), s.openRow)
        assertEquals(80.0, s.offset("a"))
    }

    @Test
    fun rtlMirrorsSidesAndOffsets() {
        rtl = true
        val s = swipe()
        swipeTo(s, "a", 200.0, 110.0, ms = 2000.0) // moving left in rtl reveals start actions
        assertEquals(SwipeOpen("a", SwipeSide.Start), s.openRow)
        assertEquals(-80.0, s.offset("a")) // content moved left
    }

    @Test
    fun openingARowClosesTheOneBefore() {
        val s = swipe()
        swipeTo(s, "a", 200.0, 100.0, ms = 2000.0)
        assertEquals("a", s.openRow?.key)
        swipeTo(s, "b", 200.0, 100.0, ms = 2000.0)
        assertEquals("b", s.openRow?.key)
        assertEquals(listOf<SwipeOpen?>(SwipeOpen("a", SwipeSide.End), null, SwipeOpen("b", SwipeSide.End)), opens)
    }

    @Test
    fun aPressElsewhereClosesTheOpenRow() {
        val s = swipe()
        s.show("a", SwipeSide.End)
        s.pressElsewhere("a")
        assertNotNull(s.openRow)
        s.pressElsewhere(null)
        assertNull(s.openRow)
        s.show("a", SwipeSide.End)
        s.pointerDown(at(0.0), "b")
        assertNull(s.openRow)
    }

    @Test
    fun swipingAnOpenRowBackClosesIt() {
        val s = swipe()
        s.show("a", SwipeSide.End)
        swipeTo(s, "a", 100.0, 180.0, ms = 2000.0) // back toward the start: 80px of 120 -> offset -40, below half
        assertNull(s.openRow)
    }

    @Test
    fun aSideWithoutActionsResistsTheSwipe() {
        val s = SwipeActionsState()
        s.bindRow("a", 300.0)
        s.bindActions("a", SwipeSide.End, 100.0)
        val d = assertNotNull(s.pointerDown(at(100.0), "a"))
        d.move(at(190.0))
        val shown = s.offset("a")
        assertTrue(shown > 0.0 && shown < 60.0, "resisted: $shown")
        d.up(at(190.0, 0.0, 1000.0))
        assertNull(s.openRow)
        // past the actions without a full swipe the row resists too
        val d2 = assertNotNull(s.pointerDown(at(300.0), "a"))
        d2.move(at(-100.0))
        val offset = s.offset("a")
        assertTrue(offset < -100.0 && offset > -160.0, "resisted: $offset")
    }

    @Test
    fun aLongSwipeRunsTheActionAndMarksFull() {
        val s = swipe(full = true)
        val d = assertNotNull(s.pointerDown(at(250.0), "a"))
        d.move(at(100.0)) // 150px: 50% of the row, not yet 60%
        assertFalse(s.contentState("a").full)
        assertEquals(-150.0, s.offset("a"))
        d.move(at(60.0)) // 190px past 60%
        assertTrue(s.contentState("a").full)
        d.up(at(60.0, 0.0, 1000.0))
        assertEquals(listOf("a" to SwipeSide.End), fullSwipes)
        assertNull(s.openRow)
        assertNull(s.draft)
    }

    @Test
    fun fullSwipeFractionIsConfigurableAndRefusalSettlesOpen() {
        fullAccepted = false
        val s = swipe(full = true, fullSwipe = 0.5)
        val d = assertNotNull(s.pointerDown(at(250.0), "a"))
        d.move(at(80.0))
        assertTrue(s.contentState("a").full)
        d.up(at(80.0, 0.0, 2000.0))
        assertEquals(SwipeOpen("a", SwipeSide.End), s.openRow)
        fullAccepted = true
    }

    @Test
    fun disabledRowsDoNotSwipeOrOpen() {
        val s = swipe(disabled = { it == "a" })
        assertNull(s.pointerDown(at(100.0), "a"))
        assertFalse(s.show("a", SwipeSide.End))
        assertFalse(s.keydown(key("ArrowLeft"), "a"))
        assertNotNull(s.pointerDown(at(100.0), "b"))
    }

    @Test
    fun cancelSettlesBackToTheRestingState() {
        val s = swipe()
        val d = assertNotNull(s.pointerDown(at(200.0), "a"))
        d.move(at(100.0))
        s.cancel()
        assertNull(s.draft)
        assertNull(s.openRow)
        assertEquals(0.0, s.offset("a"))
    }

    // ---- code & keyboard ---------------------------------------------------------------------------------------

    @Test
    fun showAndCloseFromCodeWithFocus() {
        val s = swipe()
        assertTrue(s.show("a", SwipeSide.End, focus = true))
        assertEquals(SwipeFocusRequest.FirstAction("a", SwipeSide.End), s.takeFocusRequest())
        assertNull(s.takeFocusRequest())
        assertTrue(s.close(focus = true))
        assertEquals(SwipeFocusRequest.Row("a"), s.takeFocusRequest())
        assertFalse(s.close())
        assertFalse(SwipeActionsState().show("zz", SwipeSide.Start))
    }

    @Test
    fun leftOpensEndActionsAndRightOpensStart() {
        val s = swipe()
        assertTrue(s.keydown(key("ArrowLeft"), "a"))
        assertEquals(SwipeOpen("a", SwipeSide.End), s.openRow)
        assertEquals(SwipeFocusRequest.FirstAction("a", SwipeSide.End), s.takeFocusRequest())
        assertTrue(s.keydown(key("ArrowRight"), "a")) // toward the content: closes
        assertNull(s.openRow)
        assertEquals(SwipeFocusRequest.Row("a"), s.takeFocusRequest())
        assertTrue(s.keydown(key("ArrowRight"), "a"))
        assertEquals(SwipeOpen("a", SwipeSide.Start), s.openRow)
    }

    @Test
    fun rtlSwapsTheArrows() {
        rtl = true
        val s = swipe()
        s.keydown(key("ArrowLeft"), "a")
        assertEquals(SwipeSide.Start, s.openRow?.side)
    }

    @Test
    fun escapeClosesAndFocusesTheRow() {
        val s = swipe()
        assertFalse(s.keydown(key("Escape"), "a"))
        s.show("a", SwipeSide.End)
        assertTrue(s.keydown(key("Escape"), "a"))
        assertNull(s.openRow)
        assertEquals(SwipeFocusRequest.Row("a"), s.takeFocusRequest())
    }

    @Test
    fun modifiedKeysAndSidesWithoutActionsPassThrough() {
        val s = SwipeActionsState()
        s.bindRow("a", 300.0)
        s.bindActions("a", SwipeSide.End, 100.0)
        assertFalse(s.keydown(key("ArrowRight"), "a")) // no start actions
        assertFalse(s.keydown(key("ArrowLeft", shift = true), "a"))
        assertFalse(s.keydown(key("ArrowLeft", alt = true), "a"))
        assertFalse(s.keydown(key("ArrowUp"), "a"))
        assertTrue(s.keydown(key("ArrowLeft"), "a"))
    }

    @Test
    fun keysOnActionsMoveBetweenThemAndCloseFromTheFirst() {
        val s = swipe()
        s.show("a", SwipeSide.End)
        // End actions sit on the right in ltr: Right goes away from the content, Left toward it.
        assertEquals(SwipeActionNav.Focus(1), s.actionKeydown(key("ArrowRight"), "a", SwipeSide.End, 0, 3))
        assertEquals(SwipeActionNav.Focus(2), s.actionKeydown(key("ArrowRight"), "a", SwipeSide.End, 1, 3))
        assertEquals(SwipeActionNav.Focus(2), s.actionKeydown(key("ArrowRight"), "a", SwipeSide.End, 2, 3))
        assertEquals(SwipeActionNav.Focus(0), s.actionKeydown(key("ArrowLeft"), "a", SwipeSide.End, 1, 3))
        assertEquals(SwipeActionNav.FocusRow, s.actionKeydown(key("ArrowLeft"), "a", SwipeSide.End, 0, 3))
        assertNull(s.openRow)
        assertEquals(SwipeActionNav.Pass, s.actionKeydown(key("ArrowUp"), "a", SwipeSide.End, 0, 3))
        assertEquals(SwipeActionNav.Pass, s.actionKeydown(key("ArrowLeft", alt = true), "a", SwipeSide.End, 0, 3))
        // start actions sit on the left: Right goes toward the content
        s.show("a", SwipeSide.Start)
        assertEquals(SwipeActionNav.FocusRow, s.actionKeydown(key("ArrowRight"), "a", SwipeSide.Start, 0, 2))
        s.show("a", SwipeSide.Start)
        assertEquals(SwipeActionNav.FocusRow, s.actionKeydown(key("Escape"), "a", SwipeSide.Start, 1, 2))
        assertNull(s.openRow)
    }

    @Test
    fun unbindForgetsARowAndClosesItIfOpen() {
        val s = swipe()
        s.show("a", SwipeSide.End)
        s.unbindRow("a")
        assertNull(s.openRow)
        assertFalse(s.show("a", SwipeSide.End))
        s.dispose()
        assertNotNull(createSwipeActions())
        assertEquals(SwipeContentState(0.0, null, false, false), s.contentState("zz"))
        assertEquals(PointerInput(0.0, 0.0).point.x, 0.0)
    }
}
