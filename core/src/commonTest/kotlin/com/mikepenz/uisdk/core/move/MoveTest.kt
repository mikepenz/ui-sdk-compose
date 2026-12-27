package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MoveTest {
    private val said = mutableListOf<String>()
    private val commits = mutableListOf<Pair<Map<String, Point>, ChangeDetails<MoveReason>>>()
    private val drafts = mutableListOf<MoveDraft?>()
    private var accept = true
    private val start = mapOf("lemon" to Point(100.0, 90.0), "lime" to Point(10.0, 10.0), "pinned" to Point(50.0, 50.0))

    private fun state(configure: (MoveOptions) -> MoveOptions = { it }, base: MoveOptions = options()) = MoveState(start, configure(base))

    private fun options(
        step: Double = 1.0,
        grid: Double = 1.0,
        group: (String) -> List<String> = { listOf(it) },
        bounds: (String) -> MoveBounds? = { null },
        scale: Double = 1.0,
        snap: ((Double, Double, MoveSnapContext) -> MoveSnapResult)? = null,
        disabled: (String) -> Boolean = { false },
    ) = MoveOptions(
        set = { v, d -> commits += v to d; accept },
        group = group, grid = { grid }, step = { step }, bounds = bounds, scale = { scale }, snap = snap, disabled = disabled,
        onDraftChange = { d, _ -> drafts += d },
        announce = { said += it },
        label = { it.replaceFirstChar { c -> c.uppercase() } },
    )

    @Test
    fun aPressBecomesADragAfterThreePixelsAndCommitsOnDrop() {
        val s = state()
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(2.0, 0.0))
        assertNull(s.draft)
        d.move(ptr(8.0, 4.0))
        assertTrue(s.dragging("lemon"))
        assertEquals(Point(8.0, 4.0), s.offsetOf("lemon"))
        assertEquals(Point(108.0, 94.0), s.positionOf("lemon"))
        assertNull(s.offsetOf("lime"))
        assertTrue(commits.isEmpty())
        d.up(ptr(8.0, 4.0))
        assertEquals(Point(108.0, 94.0), s.positions.getValue("lemon"))
        assertEquals(MoveReason.Drag, commits.single().second.reason)
        assertEquals(ChangeSource.Mouse, commits.single().second.source)
        assertEquals("Lemon moved to 108, 94.", said.single())
        assertNull(s.draft)
    }

    @Test
    fun aClickMovesNothing() {
        val s = state()
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(1.0, 1.0))
        d.up(ptr(1.0, 1.0))
        assertTrue(commits.isEmpty())
    }

    @Test
    fun escapePutsEverythingBack() {
        val s = state()
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(30.0, 0.0))
        assertTrue(d.escape())
        assertNull(s.draft)
        assertTrue(commits.isEmpty())
        assertEquals(Point(100.0, 90.0), s.positionOf("lemon"))
    }

    @Test
    fun theDropLandsOnTheGrid() {
        val s = state(base = options(grid = 8.0))
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(5.0, 0.0)) // follows freely while dragging
        assertEquals(Point(5.0, 0.0), s.offsetOf("lemon"))
        d.up(ptr(5.0, 0.0))
        assertEquals(Point(104.0, 88.0), s.positions.getValue("lemon"))
    }

    @Test
    fun theArrowDistanceIsNotTheGridAndAGridOfNothingSnapsNothing() {
        val s = state(base = options(step = 16.0, grid = 0.0))
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(20.5, 0.0))
        d.up(ptr(20.5, 0.0))
        assertEquals(Point(120.5, 90.0), s.positions.getValue("lemon"))
        // Unless given, the arrows go by one cell of the grid, or by one unit without one.
        assertEquals(8.0, MoveOptions(set = { _, _ -> true }, grid = { 8.0 }).step())
        assertEquals(1.0, MoveOptions(set = { _, _ -> true }, grid = { 0.0 }).step())
    }

    @Test
    fun boundsClampTheDropButNotTheDrag() {
        val s = state(base = options(bounds = { MoveBounds(0.0, 0.0, 264.0, 144.0) }))
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(400.0, -300.0))
        assertEquals(Point(400.0, -300.0), s.offsetOf("lemon"))
        d.up(ptr(400.0, -300.0))
        assertEquals(Point(264.0, 0.0), s.positions.getValue("lemon"))
    }

    @Test
    fun scaleMakesTheItemKeepUpWithThePointerOnAZoomedSurface() {
        val s = state(base = options(scale = 2.0))
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(20.0, 10.0))
        assertEquals(Point(10.0, 5.0), s.offsetOf("lemon"))
        d.up(ptr(20.0, 10.0))
        assertEquals(Point(110.0, 95.0), s.positions.getValue("lemon"))
    }

    @Test
    fun snapPullsTheOffsetAndShowsGuides() {
        val guide = SnapGuide(110.0, 0.0, 110.0, 176.0)
        val s = state(base = options(snap = { dx, dy, ctx ->
            if (ctx.event.alt) MoveSnapResult(dx, dy) else MoveSnapResult(dx + 1.0, dy, listOf(guide))
        }))
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(9.0, 0.0))
        assertEquals(Point(10.0, 0.0), s.offsetOf("lemon"))
        assertEquals(listOf(guide), s.draft?.guides)
        d.move(PointerInput(9.0, 0.0, alt = true))
        assertEquals(emptyList(), s.draft?.guides)
        d.up(ptr(9.0, 0.0))
        assertEquals(Point(109.0, 90.0), s.positions.getValue("lemon"))
    }

    @Test
    fun groupsMoveTogetherAndDisabledItemsStayBehind() {
        val s = state(base = options(group = { listOf("lemon", "lime", "pinned") }, disabled = { it == "pinned" }))
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(10.0, 10.0))
        assertEquals(listOf("lemon", "lime"), s.draft?.keys)
        d.up(ptr(10.0, 10.0))
        val (value, _) = commits.single()
        assertEquals(Point(110.0, 100.0), value.getValue("lemon"))
        assertEquals(Point(20.0, 20.0), value.getValue("lime"))
        assertEquals(Point(50.0, 50.0), value.getValue("pinned"))
        assertEquals("2 items moved.", said.single())
    }

    @Test
    fun disabledItemsIgnorePointerAndKeyboardAndOtherPressesAreIgnored() {
        val s = state(base = options(disabled = { it == "lemon" }))
        assertNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        assertFalse(s.keydown(key("ArrowRight", alt = true), "lemon"))
        assertNull(s.pointerDown(ptr(0.0, 0.0, button = 2), "lime"))
        assertNull(s.pointerDown(ptr(0.0, 0.0), "ghost"))
    }

    @Test
    fun onDraftChangeFollowsTheDragAndEndsWithNullBeforeTheCommit() {
        val s = state()
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0), "lemon"))
        d.move(ptr(10.0, 0.0))
        d.move(ptr(20.0, 0.0))
        d.up(ptr(20.0, 0.0))
        assertEquals(3, drafts.size)
        assertEquals(20.0, drafts[1]?.dx)
        assertNull(drafts.last())
    }

    @Test
    fun altArrowsNudgeByStepAndShiftByLargeStep() {
        val s = state(base = options(step = 4.0))
        assertTrue(s.keydown(key("ArrowRight", alt = true), "lemon"))
        assertEquals(Point(104.0, 90.0), s.positions.getValue("lemon"))
        assertEquals(MoveReason.MoveKey, commits.last().second.reason)
        assertEquals(ChangeSource.Keyboard, commits.last().second.source)
        assertTrue(s.keydown(key("ArrowDown", alt = true, shift = true), "lemon"))
        assertEquals(Point(104.0, 130.0), s.positions.getValue("lemon"))
        s.keydown(key("ArrowLeft", alt = true), "lemon")
        s.keydown(key("ArrowUp", alt = true), "lemon")
        assertEquals(Point(100.0, 126.0), s.positions.getValue("lemon"))
        assertEquals(4, commits.size)
    }

    @Test
    fun customLargeStepIsUsed() {
        val s = MoveState(start, MoveOptions(set = { _, _ -> true }, step = { 2.0 }, largeStep = { 40.0 }))
        s.keydown(key("ArrowRight", alt = true, shift = true), "lemon")
        assertEquals(140.0, s.positions.getValue("lemon").x)
    }

    @Test
    fun plainArrowsNudgeWhenChosenAndLeaveALockedAxis() {
        val s = state(base = options(step = 4.0))
        assertFalse(s.keydown(key("ArrowRight", alt = true), "lemon", MoveKeys.Arrows))
        assertTrue(s.keydown(key("ArrowRight"), "lemon", MoveKeys.Arrows))
        assertTrue(s.keydown(key("ArrowDown", shift = true), "lemon", MoveKeys.Arrows))
        assertEquals(Point(104.0, 130.0), s.positions.getValue("lemon"))

        val divider = MoveState(
            start,
            MoveOptions(set = { _, _ -> true }, bounds = { MoveBounds(0.0, 90.0, 104.0, 90.0) }),
        )
        assertFalse(divider.keydown(key("ArrowUp"), "lemon", MoveKeys.Arrows))
        assertFalse(divider.keydown(key("ArrowDown"), "lemon", MoveKeys.Arrows))
        // At the end of its own axis the key is still its own.
        repeat(5) { assertTrue(divider.keydown(key("ArrowRight"), "lemon", MoveKeys.Arrows)) }
        assertEquals(Point(104.0, 90.0), divider.positions.getValue("lemon"))
        // Alt+arrows keep being taken on a locked axis, as before.
        assertTrue(divider.keydown(key("ArrowUp", alt = true), "lemon"))
    }

    @Test
    fun plainArrowsAndOtherModifiersAreLeftToTheApp() {
        val s = state()
        assertFalse(s.keydown(key("ArrowRight"), "lemon"))
        assertFalse(s.keydown(key("ArrowRight", alt = true, ctrl = true), "lemon"))
        assertFalse(s.keydown(key("a", alt = true), "lemon"))
        assertTrue(commits.isEmpty())
    }

    @Test
    fun nudgesStayInsideBoundsAndMoveTheGroup() {
        val s = state(base = options(group = { listOf("lemon", "lime") }, bounds = { MoveBounds(0.0, 0.0, 105.0, 200.0) }))
        s.keydown(key("ArrowRight", alt = true, shift = true), "lemon")
        assertEquals(Point(105.0, 90.0), s.positions.getValue("lemon"))
        assertEquals(Point(20.0, 10.0), s.positions.getValue("lime"))
    }

    @Test
    fun moveToAndMoveByAreImperativeAndIgnoreTheGridAndDisabled() {
        val s = state(base = options(step = 8.0, disabled = { true }, bounds = { MoveBounds(0.0, 0.0, 200.0, 200.0) }))
        assertTrue(s.moveTo("lemon", Point(13.0, 300.0)))
        assertEquals(Point(13.0, 200.0), s.positions.getValue("lemon"))
        assertEquals(MoveReason.Imperative, commits.last().second.reason)
        assertTrue(s.moveBy(listOf("lemon", "lime"), 1.0, 0.0))
        assertEquals(Point(14.0, 200.0), s.positions.getValue("lemon"))
        assertEquals(Point(11.0, 10.0), s.positions.getValue("lime"))
        assertFalse(s.moveTo("lemon", Point(14.0, 200.0)))
        assertFalse(s.moveTo("ghost", Point(0.0, 0.0)))
    }

    @Test
    fun aRefusedMoveKeepsThePositions() {
        accept = false
        val s = state()
        assertTrue(s.keydown(key("ArrowRight", alt = true), "lemon"))
        assertEquals(Point(100.0, 90.0), s.positions.getValue("lemon"))
        assertFalse(s.moveTo("lemon", Point(1.0, 1.0)))
        assertTrue(said.isEmpty())
    }

    @Test
    fun cancelEndsADragAndMessageCanBeCustomized() {
        val s = MoveState(
            start,
            MoveOptions(set = { _, _ -> true }, announce = { said += it }, message = { m -> "${m.label} at ${m.at.x},${m.at.y}" }, label = { "L:$it" }),
        )
        val d = assertNotNull(s.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch), "lemon"))
        d.move(ptr(10.0, 0.0, kind = PointerKind.Touch))
        s.cancel()
        assertNull(s.draft)
        s.moveTo("lemon", Point(5.0, 6.0))
        assertEquals("L:lemon at 5.0,6.0", said.single())
        s.updatePositions(emptyMap())
        assertNull(s.positionOf("lemon"))
        s.dispose()
    }

    @Test
    fun moveMessageDefaultsAndFactory() {
        assertEquals("Lemon moved to 108, 96.", moveMessage(MoveMessage(listOf("lemon"), "Lemon", Point(108.0, 96.0))))
        assertEquals("3 items moved.", moveMessage(MoveMessage(listOf("a", "b", "c"), "A", Point(0.0, 0.0))))
        assertNotNull(createMove(start, MoveOptions(set = { _, _ -> true })))
    }
}
