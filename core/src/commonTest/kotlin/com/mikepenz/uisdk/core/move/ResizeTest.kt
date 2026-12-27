package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResizeTest {
    private val said = mutableListOf<String>()
    private val commits = mutableListOf<Pair<Map<String, ResizeBox>, ChangeDetails<ResizeReason>>>()
    private val drafts = mutableListOf<ResizeDraft?>()
    private var accept = true
    private val mail = ResizeBox(100.0, 100.0, 200.0, 100.0)

    private fun state(
        min: Size = Size(1.0, 1.0),
        max: Size? = null,
        bounds: Rect? = null,
        aspect: Double? = null,
        step: Double = 1.0,
        grid: Double = 1.0,
        scale: Double = 1.0,
        disabled: Boolean = false,
        snap: ((ResizeBox, ResizeSnapContext) -> ResizeSnapResult)? = null,
    ) = ResizeState(
        mapOf("mail" to mail),
        ResizeOptions(
            set = { v, d -> commits += v to d; accept },
            min = { min }, max = { max }, bounds = { bounds }, aspect = { aspect }, grid = { grid }, step = { step }, scale = { scale },
            snap = snap, disabled = { disabled },
            onDraftChange = { d, _ -> drafts += d },
            announce = { said += it },
            label = { "Mail" },
        ),
    )

    private fun resize(s: ResizeState, handle: ResizeEdge, dx: Double, dy: Double, keepRatio: Boolean = false) = s.resolve("mail", mail, handle, dx, dy, keepRatio)

    @Test
    fun edgesAndCornersMoveTheirOwnEdges() {
        val s = state()
        assertEquals(ResizeBox(100.0, 100.0, 230.0, 100.0), resize(s, ResizeEdge.E, 30.0, 99.0))
        assertEquals(ResizeBox(70.0, 100.0, 230.0, 100.0), resize(s, ResizeEdge.W, -30.0, 99.0))
        assertEquals(ResizeBox(100.0, 80.0, 200.0, 120.0), resize(s, ResizeEdge.N, 99.0, -20.0))
        assertEquals(ResizeBox(100.0, 100.0, 200.0, 110.0), resize(s, ResizeEdge.S, 99.0, 10.0))
        assertEquals(ResizeBox(100.0, 100.0, 210.0, 110.0), resize(s, ResizeEdge.SE, 10.0, 10.0))
        assertEquals(ResizeBox(90.0, 90.0, 210.0, 110.0), resize(s, ResizeEdge.NW, -10.0, -10.0))
        assertEquals(ResizeBox(100.0, 90.0, 210.0, 110.0), resize(s, ResizeEdge.NE, 10.0, -10.0))
        assertEquals(ResizeBox(90.0, 100.0, 210.0, 110.0), resize(s, ResizeEdge.SW, -10.0, 10.0))
    }

    @Test
    fun theMoveHandleTranslatesTheBox() {
        val s = state(bounds = Rect(0.0, 0.0, 400.0, 300.0))
        assertEquals(ResizeBox(130.0, 90.0, 200.0, 100.0), resize(s, ResizeEdge.Move, 30.0, -10.0))
        assertEquals(ResizeBox(200.0, 200.0, 200.0, 100.0), resize(s, ResizeEdge.Move, 500.0, 500.0))
        assertEquals(ResizeBox(0.0, 0.0, 200.0, 100.0), resize(s, ResizeEdge.Move, -500.0, -500.0))
    }

    @Test
    fun minAndMaxHoldTheOppositeEdgeStill() {
        val s = state(min = Size(96.0, 54.0), max = Size(256.0, 144.0))
        assertEquals(ResizeBox(204.0, 100.0, 96.0, 100.0), resize(s, ResizeEdge.W, 500.0, 0.0))
        assertEquals(ResizeBox(100.0, 100.0, 256.0, 100.0), resize(s, ResizeEdge.E, 500.0, 0.0))
        assertEquals(ResizeBox(100.0, 56.0, 200.0, 144.0), resize(s, ResizeEdge.N, 0.0, -500.0))
        assertEquals(ResizeBox(100.0, 100.0, 200.0, 54.0), resize(s, ResizeEdge.S, 0.0, -500.0))
    }

    @Test
    fun boundsStopTheMovingEdges() {
        val s = state(bounds = Rect(50.0, 50.0, 320.0, 250.0))
        assertEquals(ResizeBox(100.0, 100.0, 220.0, 100.0), resize(s, ResizeEdge.E, 500.0, 0.0))
        assertEquals(ResizeBox(50.0, 100.0, 250.0, 100.0), resize(s, ResizeEdge.W, -500.0, 0.0))
        assertEquals(ResizeBox(50.0, 50.0, 250.0, 150.0), resize(s, ResizeEdge.NW, -500.0, -500.0))
    }

    @Test
    fun aspectKeepsTheRatioOnCornersAndEdges() {
        val s = state(aspect = 2.0)
        val corner = resize(s, ResizeEdge.SE, 40.0, 0.0)
        assertEquals(240.0, corner.width, 1e-9)
        assertEquals(120.0, corner.height, 1e-9)
        assertEquals(100.0, corner.x)
        val fromTop = resize(s, ResizeEdge.NW, 0.0, -40.0) // height +40 -> width 280
        assertEquals(280.0, fromTop.width, 1e-9)
        assertEquals(140.0, fromTop.height, 1e-9)
        assertEquals(100.0 + 200.0 - 280.0, fromTop.x, 1e-9)
        assertEquals(100.0 + 100.0 - 140.0, fromTop.y, 1e-9)
        val east = resize(s, ResizeEdge.E, 40.0, 0.0)
        assertEquals(120.0, east.height, 1e-9)
        assertEquals(90.0, east.y, 1e-9) // grows around its middle
        val south = resize(s, ResizeEdge.S, 0.0, 40.0)
        assertEquals(280.0, south.width, 1e-9)
        assertEquals(60.0, south.x, 1e-9)
    }

    @Test
    fun aspectRespectsLimits() {
        val s = state(aspect = 2.0, max = Size(300.0, 100.0), min = Size(50.0, 10.0))
        val big = resize(s, ResizeEdge.SE, 500.0, 500.0)
        assertEquals(200.0, big.width, 1e-9) // height max 100 => width 200
        assertEquals(100.0, big.height, 1e-9)
        val small = resize(s, ResizeEdge.SE, -500.0, -500.0)
        assertEquals(50.0, small.width, 1e-9)
        assertEquals(25.0, small.height, 1e-9)
    }

    @Test
    fun shiftOnACornerKeepsTheStartingRatio() {
        val s = state()
        val free = resize(s, ResizeEdge.SE, 40.0, 0.0)
        assertEquals(100.0, free.height)
        val locked = resize(s, ResizeEdge.SE, 40.0, 0.0, keepRatio = true)
        assertEquals(240.0, locked.width, 1e-9)
        assertEquals(120.0, locked.height, 1e-9)
        val edge = resize(s, ResizeEdge.E, 40.0, 0.0, keepRatio = true)
        assertEquals(100.0, edge.height) // shift only locks corners
    }

    @Test
    fun aPointerDragResizesWithoutRenderingAndCommitsOnDrop() {
        val s = state(scale = 2.0)
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "mail", ResizeEdge.SE))
        d.move(ptr(2.0, 0.0))
        assertNull(s.draft)
        d.move(ptr(40.0, 20.0))
        assertEquals(ResizeEdge.SE, s.dragging("mail"))
        assertEquals(ResizeBox(100.0, 100.0, 220.0, 110.0), s.box("mail"))
        assertEquals(mail, s.boxes.getValue("mail"))
        d.up(ptr(40.0, 20.0))
        assertEquals(ResizeBox(100.0, 100.0, 220.0, 110.0), s.boxes.getValue("mail"))
        assertEquals(ResizeReason.Drag, commits.single().second.reason)
        assertEquals("Mail resized to 220 by 110.", said.single())
        assertNull(drafts.last())
        assertNull(s.dragging("mail"))
    }

    @Test
    fun theDropLandsOnTheGrid() {
        val s = state(grid = 16.0)
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "mail", ResizeEdge.SE))
        d.move(ptr(21.0, 9.0))
        assertEquals(ResizeBox(100.0, 100.0, 221.0, 109.0), s.box("mail"))
        d.up(ptr(21.0, 9.0))
        val box = s.boxes.getValue("mail")
        assertEquals(ResizeBox(96.0, 96.0, 224.0, 112.0), box)
        assertEquals(0.0, box.x % 16.0)
        assertEquals(0.0, box.right % 16.0)
        assertEquals(0.0, box.bottom % 16.0)
    }

    @Test
    fun movingTheBoxByItsMoveHandleReportsMovedMessage() {
        val s = state()
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "mail", ResizeEdge.Move))
        d.move(ptr(10.0, 20.0))
        d.up(ptr(10.0, 20.0))
        assertEquals(ResizeBox(110.0, 120.0, 200.0, 100.0), s.boxes.getValue("mail"))
        assertEquals("Mail moved to 110, 120.", said.single())
    }

    @Test
    fun escapeRestoresTheBox() {
        val s = state()
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "mail", ResizeEdge.E))
        d.move(ptr(50.0, 0.0))
        assertTrue(d.escape())
        assertNull(s.draft)
        assertTrue(commits.isEmpty())
        assertEquals(mail, s.box("mail"))
    }

    @Test
    fun snapChangesTheBoxAfterTheLimitsAndShowsGuides() {
        val guide = SnapGuide(0.0, 0.0, 0.0, 10.0)
        val s = state(snap = { box, ctx ->
            if (ctx.event.alt) ResizeSnapResult(box) else ResizeSnapResult(box.copy(width = 300.0), listOf(guide))
        })
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "mail", ResizeEdge.E))
        d.move(ptr(10.0, 0.0))
        assertEquals(300.0, s.box("mail")?.width)
        assertEquals(listOf(guide), s.draft?.guides)
    }

    @Test
    fun disabledBoxesIgnoreEverything() {
        val s = state(disabled = true)
        assertNull(s.pointerDown(ptr(0.0, 0.0), "mail", ResizeEdge.E))
        assertFalse(s.keydown(key("ArrowRight"), "mail", ResizeEdge.E))
        assertFalse(s.resizeBy("mail", ResizeEdge.E, 10.0, 0.0))
        assertNull(s.pointerDown(ptr(0.0, 0.0, button = 2), "mail", ResizeEdge.E))
        assertNull(state().pointerDown(ptr(0.0, 0.0), "ghost", ResizeEdge.E))
    }

    // ---- keyboard --------------------------------------------------------------------------------------------

    @Test
    fun arrowsMoveTheEdgesOfTheFocusedHandle() {
        val s = state()
        assertTrue(s.keydown(key("ArrowRight"), "mail", ResizeEdge.E))
        assertEquals(201.0, s.boxes.getValue("mail").width)
        assertEquals(ResizeReason.ResizeKey, commits.last().second.reason)
        assertEquals(ChangeSource.Keyboard, commits.last().second.source)
        s.keydown(key("ArrowLeft"), "mail", ResizeEdge.W)
        assertEquals(ResizeBox(99.0, 100.0, 202.0, 100.0), s.boxes.getValue("mail"))
        s.keydown(key("ArrowUp"), "mail", ResizeEdge.N)
        assertEquals(ResizeBox(99.0, 99.0, 202.0, 101.0), s.boxes.getValue("mail"))
        s.keydown(key("ArrowDown"), "mail", ResizeEdge.S)
        assertEquals(102.0, s.boxes.getValue("mail").height)
    }

    @Test
    fun edgeHandlesIgnoreTheOtherAxisAndCornersUseBoth() {
        val s = state()
        assertFalse(s.keydown(key("ArrowUp"), "mail", ResizeEdge.E))
        assertFalse(s.keydown(key("ArrowLeft"), "mail", ResizeEdge.N))
        assertTrue(s.keydown(key("ArrowRight"), "mail", ResizeEdge.SE))
        assertTrue(s.keydown(key("ArrowDown"), "mail", ResizeEdge.SE))
        assertEquals(ResizeBox(100.0, 100.0, 201.0, 101.0), s.boxes.getValue("mail"))
        assertFalse(s.keydown(key("x"), "mail", ResizeEdge.SE))
        assertFalse(s.keydown(key("ArrowRight", alt = true), "mail", ResizeEdge.E))
    }

    @Test
    fun shiftUsesTheLargeStepAndTheMoveHandleMovesTheBox() {
        val s = state(step = 2.0)
        s.keydown(key("ArrowRight", shift = true), "mail", ResizeEdge.E)
        assertEquals(220.0, s.boxes.getValue("mail").width)
        s.keydown(key("ArrowRight"), "mail", ResizeEdge.Move)
        assertEquals(102.0, s.boxes.getValue("mail").x)
        assertEquals(220.0, s.boxes.getValue("mail").width)
    }

    @Test
    fun homeAndEndReachTheSmallestAndLargestSize() {
        val s = state(min = Size(96.0, 54.0), max = Size(256.0, 144.0))
        s.keydown(key("Home"), "mail", ResizeEdge.E)
        assertEquals(96.0, s.boxes.getValue("mail").width)
        s.keydown(key("End"), "mail", ResizeEdge.E)
        assertEquals(256.0, s.boxes.getValue("mail").width)
        s.keydown(key("Home"), "mail", ResizeEdge.N)
        assertEquals(54.0, s.boxes.getValue("mail").height)
        s.keydown(key("End"), "mail", ResizeEdge.S)
        assertEquals(144.0, s.boxes.getValue("mail").height)
        assertFalse(s.keydown(key("Home"), "mail", ResizeEdge.SE))
        assertFalse(s.keydown(key("End"), "mail", ResizeEdge.Move))
    }

    @Test
    fun endDoesNothingWithoutAMaxOrBoundsButUsesBoundsWhenThereAreSome() {
        val free = state()
        assertTrue(free.keydown(key("End"), "mail", ResizeEdge.E))
        assertEquals(200.0, free.boxes.getValue("mail").width)
        val bounded = state(bounds = Rect(0.0, 0.0, 500.0, 400.0))
        bounded.keydown(key("End"), "mail", ResizeEdge.E)
        assertEquals(400.0, bounded.boxes.getValue("mail").width)
        bounded.keydown(key("End"), "mail", ResizeEdge.W)
        assertEquals(500.0, bounded.boxes.getValue("mail").width)
    }

    @Test
    fun pageKeysMoveAnEdgeByTheLargeStep() {
        val s = state(step = 1.0)
        s.keydown(key("PageUp"), "mail", ResizeEdge.E)
        assertEquals(210.0, s.boxes.getValue("mail").width)
        s.keydown(key("PageDown"), "mail", ResizeEdge.E)
        assertEquals(200.0, s.boxes.getValue("mail").width)
        s.keydown(key("PageUp"), "mail", ResizeEdge.N) // edge moves up: grows
        assertEquals(110.0, s.boxes.getValue("mail").height)
        s.keydown(key("PageDown"), "mail", ResizeEdge.S) // edge moves down: grows
        assertEquals(120.0, s.boxes.getValue("mail").height)
        s.keydown(key("PageUp"), "mail", ResizeEdge.W) // grows the box
        assertEquals(210.0, s.boxes.getValue("mail").width)
        assertFalse(s.keydown(key("PageUp"), "mail", ResizeEdge.SE))
    }

    // ---- code, drawing, misc ----------------------------------------------------------------------------------

    @Test
    fun resizeToAndResizeByAreImperative() {
        val s = state(min = Size(10.0, 10.0))
        assertTrue(s.resizeTo("mail", ResizeBox(0.0, 0.0, 400.0, 240.0)))
        assertEquals(ResizeReason.Imperative, commits.last().second.reason)
        assertFalse(s.resizeTo("mail", ResizeBox(0.0, 0.0, 400.0, 240.0)))
        assertTrue(s.resizeBy("mail", ResizeEdge.SE, 40.0, -300.0))
        assertEquals(ResizeBox(0.0, 0.0, 440.0, 10.0), s.boxes.getValue("mail"))
        assertTrue(s.resizeTo("new", ResizeBox(1.0, 1.0, 2.0, 2.0)))
        assertFalse(s.resizeBy("ghost", ResizeEdge.E, 1.0, 1.0))
    }

    @Test
    fun aRefusedChangeIsNotApplied() {
        accept = false
        val s = state()
        assertTrue(s.keydown(key("ArrowRight"), "mail", ResizeEdge.E))
        assertEquals(mail, s.boxes.getValue("mail"))
        assertTrue(said.isEmpty())
    }

    @Test
    fun drawingANewBoxFromEmptySpace() {
        val s = state(min = Size(10.0, 10.0), bounds = Rect(0.0, 0.0, 500.0, 500.0))
        val d = assertNotNull(s.surfacePointerDown(ptr(300.0, 300.0), "new", Point(300.0, 300.0)))
        d.move(ptr(302.0, 302.0)) // under the threshold
        assertNull(s.draft)
        d.move(ptr(350.0, 330.0))
        assertEquals(ResizeBox(300.0, 300.0, 50.0, 30.0), s.box("new"))
        d.move(ptr(250.0, 280.0)) // dragging up and left flips the box
        assertEquals(ResizeBox(250.0, 280.0, 50.0, 20.0), s.box("new"))
        d.up(ptr(250.0, 280.0))
        assertEquals(ResizeBox(250.0, 280.0, 50.0, 20.0), s.boxes.getValue("new"))
        assertEquals(ResizeReason.Drag, commits.single().second.reason)
    }

    @Test
    fun shiftWhileDrawingKeepsTheNewBoxSquareAndAClickDrawsNothing() {
        val s = state()
        val d = assertNotNull(s.surfacePointerDown(ptr(0.0, 0.0), "sq", Point(0.0, 0.0)))
        d.move(ptr(40.0, 10.0, shift = true))
        assertEquals(ResizeBox(0.0, 0.0, 40.0, 40.0), s.box("sq"))
        d.escape()
        assertNull(s.boxes["sq"])
        val click = assertNotNull(s.surfacePointerDown(ptr(0.0, 0.0), "sq", Point(0.0, 0.0)))
        click.up(ptr(0.0, 0.0))
        assertNull(s.boxes["sq"])
        assertTrue(commits.isEmpty())
    }

    @Test
    fun messagesAndFactory() {
        assertEquals("Mail resized to 240 by 160.", resizeMessage(ResizeMessage("m", "Mail", ResizeEdge.SE, ResizeBox(0.0, 0.0, 240.0, 160.0))))
        assertEquals("Mail moved to 3, 4.", resizeMessage(ResizeMessage("m", "Mail", ResizeEdge.Move, ResizeBox(3.0, 4.0, 240.0, 160.0))))
        val s = createResize(mapOf("mail" to mail), ResizeOptions(set = { _, _ -> true }))
        s.updateBoxes(emptyMap())
        assertNull(s.box("mail"))
        s.cancel()
        s.dispose()
    }
}
