package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.ManualScheduler
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReorderTest {
    private val said = mutableListOf<String>()
    private val commits = mutableListOf<Pair<List<String>, ChangeDetails<ReorderReason>>>()
    private var accept = true

    private fun state(
        initial: List<String> = listOf("a", "b", "c", "d"),
        orientation: ReorderOrientation = ReorderOrientation.Vertical,
        rects: () -> Map<String, Rect> = { emptyMap() },
        configure: (ReorderOptions) -> ReorderOptions = { it },
        group: (String) -> List<String> = { listOf(it) },
        disabled: (String) -> Boolean = { false },
        rtl: Boolean = false,
        controlled: Boolean = false,
        scheduler: ManualScheduler? = null,
    ): ReorderState = ReorderState(
        initial,
        ReorderOptions(
            set = { v, d -> commits += v to d; accept },
            orientation = { orientation },
            group = group,
            disabled = disabled,
            announce = { said += it },
            rects = rects,
            rtl = { rtl },
            controlled = controlled,
            scheduler = scheduler,
        ).let(configure),
    )

    private fun rects(order: List<String>, itemHeight: Double = 20.0) =
        order.mapIndexed { i, k -> k to Rect(0.0, i * itemHeight, 100.0, (i + 1) * itemHeight) }.toMap()

    @Test
    fun spaceOrEnterPicksUpAndDropsAnItem() {
        val s = state()
        assertTrue(s.keydown(key(" "), "b"))
        assertTrue(s.moving("b"))
        assertFalse(s.dragging("b"))
        assertEquals(listOf("Picked up b, position 2 of 4."), said)
        assertTrue(s.keydown(key("Enter"), "b"))
        assertFalse(s.moving("b"))
        assertTrue(commits.isEmpty()) // dropped where it started: nothing committed
        assertEquals("Dropped b, position 2 of 4.", said.last())
    }

    @Test
    fun modifiersKeepSpaceAndEnterForTheApp() {
        val s = state()
        assertFalse(s.keydown(key(" ", alt = true), "a"))
        assertFalse(s.keydown(key("Enter", ctrl = true), "a"))
        assertFalse(s.keydown(key("Enter", meta = true), "a"))
        assertFalse(s.keydown(key("ArrowDown"), "a"))
        assertFalse(s.isMoving)
    }

    @Test
    fun arrowsMoveTheItemAndDropCommitsOnceWithMoveKey() {
        val s = state()
        s.keydown(key(" "), "a")
        s.keydown(key("ArrowDown"), "a")
        s.keydown(key("ArrowDown"), "a")
        assertEquals(listOf("b", "c", "a", "d"), s.order())
        assertEquals(listOf("a", "b", "c", "d"), s.value)
        assertTrue(commits.isEmpty())
        s.keydown(key(" "), "a")
        assertEquals(1, commits.size)
        assertEquals(listOf("b", "c", "a", "d"), commits[0].first)
        assertEquals(ReorderReason.MoveKey, commits[0].second.reason)
        assertEquals(ChangeSource.Keyboard, commits[0].second.source)
        assertEquals(listOf("b", "c", "a", "d"), s.value)
        assertNull(s.draft)
        assertEquals(
            listOf("Picked up a, position 1 of 4.", "a, position 2 of 4.", "a, position 3 of 4.", "Dropped a, position 3 of 4."),
            said,
        )
    }

    @Test
    fun movingPastTheEndsStaysPut() {
        val s = state()
        s.keydown(key(" "), "a")
        s.keydown(key("ArrowUp"), "a")
        assertEquals(listOf("a", "b", "c", "d"), s.order())
        s.keydown(key("End"), "a")
        assertEquals(listOf("b", "c", "d", "a"), s.order())
        s.keydown(key("ArrowDown"), "a")
        assertEquals(listOf("b", "c", "d", "a"), s.order())
        s.keydown(key("Home"), "a")
        assertEquals(listOf("a", "b", "c", "d"), s.order())
    }

    @Test
    fun escapePutsTheItemBack() {
        val s = state()
        s.keydown(key(" "), "a")
        s.keydown(key("End"), "a")
        assertTrue(s.keydown(key("Escape"), "a"))
        assertEquals(listOf("a", "b", "c", "d"), s.order())
        assertNull(s.draft)
        assertTrue(commits.isEmpty())
        assertEquals("Moved a back to position 1 of 4.", said.last())
    }

    @Test
    fun tabPutsItBackAndLeavesFocusToMoveOn() {
        val s = state()
        s.keydown(key(" "), "a")
        s.keydown(key("ArrowDown"), "a")
        assertFalse(s.keydown(key("Tab"), "a"))
        assertNull(s.draft)
        assertEquals(listOf("a", "b", "c", "d"), s.value)
    }

    @Test
    fun whileUpEveryOtherKeyIsConsumedAndWrongAxisArrowsDoNothing() {
        val s = state()
        s.keydown(key(" "), "a")
        assertTrue(s.keydown(key("x"), "a"))
        assertTrue(s.keydown(key("ArrowRight"), "a"))
        assertEquals(listOf("a", "b", "c", "d"), s.order())
    }

    @Test
    fun focusLostPutsAnItemBack() {
        val s = state()
        s.keydown(key(" "), "a")
        s.keydown(key("End"), "a")
        s.focusLost()
        assertEquals(listOf("a", "b", "c", "d"), s.order())
    }

    @Test
    fun disabledItemsCannotBePickedUpButOthersMovePast() {
        val s = state(disabled = { it == "b" })
        assertFalse(s.keydown(key(" "), "b"))
        assertFalse(s.grab("b"))
        s.keydown(key(" "), "a")
        s.keydown(key("ArrowDown"), "a")
        assertEquals(listOf("b", "a", "c", "d"), s.order())
    }

    @Test
    fun horizontalUsesLeftAndRightAndSwapsInRtl() {
        val h = state(orientation = ReorderOrientation.Horizontal)
        h.keydown(key(" "), "a")
        h.keydown(key("ArrowRight"), "a")
        h.keydown(key("ArrowDown"), "a")
        assertEquals(listOf("b", "a", "c", "d"), h.order())
        val r = state(orientation = ReorderOrientation.Horizontal, rtl = true)
        r.keydown(key(" "), "b")
        r.keydown(key("ArrowLeft"), "b")
        assertEquals(listOf("a", "c", "b", "d"), r.order())
    }

    @Test
    fun gridMovesByRowsWithUpAndDown() {
        val items = (1..8).map { "i$it" }
        val grid = items.mapIndexed { i, k -> k to Rect((i % 4) * 50.0, (i / 4) * 50.0, (i % 4) * 50.0 + 50, (i / 4) * 50.0 + 50) }.toMap()
        val s = state(items, ReorderOrientation.Grid, rects = { grid })
        s.keydown(key(" "), "i2")
        s.keydown(key("ArrowDown"), "i2")
        assertEquals(listOf("i1", "i3", "i4", "i5", "i6", "i2", "i7", "i8"), s.order())
        s.keydown(key("ArrowDown"), "i2")
        assertEquals(listOf("i1", "i3", "i4", "i5", "i6", "i2", "i7", "i8"), s.order()) // last row: stays put
        s.keydown(key("ArrowUp"), "i2")
        assertEquals(items.take(1) + listOf("i2") + items.drop(2), s.order())
        s.keydown(key("ArrowUp"), "i2")
        assertEquals(items.take(1) + listOf("i2") + items.drop(2), s.order()) // first row: stays put
        s.keydown(key("ArrowRight"), "i2")
        assertEquals(listOf("i1", "i3", "i2") + items.drop(3), s.order())
    }

    @Test
    fun groupsMoveTogetherAndDisabledMembersStayBehind() {
        val s = state(
            listOf("a", "b", "c", "d", "e"),
            group = { listOf("b", "d", "e") },
            disabled = { it == "e" },
        )
        s.keydown(key(" "), "b")
        assertTrue(s.moving("b") && s.moving("d"))
        assertFalse(s.moving("e"))
        assertEquals("Picked up 2 items, position 1 of 5.".replace("position 1", "position 2"), said.last())
        s.keydown(key("End"), "b")
        assertEquals(listOf("a", "c", "e", "b", "d"), s.order())
        s.keydown(key("Home"), "b")
        assertEquals(listOf("b", "d", "a", "c", "e"), s.order())
        s.keydown(key(" "), "b")
        assertEquals(listOf("b", "d", "a", "c", "e"), commits.single().first)
    }

    @Test
    fun movingFromCodeCommitsImmediatelyWithImperative() {
        val s = state()
        assertTrue(s.move("d", 0))
        assertEquals(listOf("d", "a", "b", "c"), s.value)
        assertEquals(ReorderReason.Imperative, commits.single().second.reason)
        assertEquals("Dropped d, position 1 of 4.", said.last())
        assertFalse(s.move("d", 0))
        assertFalse(s.move("zzz", 0))
        assertTrue(s.move("d", 99))
        assertEquals(listOf("a", "b", "c", "d"), s.value)
    }

    @Test
    fun aRefusedMoveGoesBackAndAnnouncesIt() {
        accept = false
        val s = state()
        s.grab("a")
        s.moveTo(3)
        assertFalse(s.drop())
        assertEquals(listOf("a", "b", "c", "d"), s.value)
        assertNull(s.draft)
        assertTrue(said.last().startsWith("Moved a back"))
        accept = true
        assertFalse(s.move("a", 0))
    }

    @Test
    fun cancelingThroughDetailsRefusesToo() {
        val s = ReorderState(listOf("a", "b"), ReorderOptions(set = { _, d -> d.cancel(); true }))
        s.grab("a")
        s.moveTo(1)
        assertFalse(s.drop())
        assertEquals(listOf("a", "b"), s.value)
    }

    @Test
    fun customLabelsAndMessagesAreUsed() {
        val s = state(configure = {
            ReorderOptions(
                set = it.set,
                label = { k -> k.uppercase() },
                message = { m -> if (m.type == ReorderMessageType.Move) "${m.label} #${m.position}" else reorderMessage(m) },
                announce = { m -> said += m },
            )
        })
        s.grab("a")
        s.moveTo(2)
        assertEquals(listOf("Picked up A, position 1 of 4.", "A #3"), said)
    }

    @Test
    fun defaultMessagesReadLikeTheDocs() {
        fun msg(type: ReorderMessageType, count: Int = 1) = reorderMessage(ReorderMessage(type, "k", "Spring", count, 1, 4))
        assertEquals("Picked up Spring, position 1 of 4.", msg(ReorderMessageType.Grab))
        assertEquals("Spring, position 1 of 4.", msg(ReorderMessageType.Move))
        assertEquals("Dropped Spring, position 1 of 4.", msg(ReorderMessageType.Drop))
        assertEquals("Moved Spring back to position 1 of 4.", msg(ReorderMessageType.Cancel))
        assertEquals("Picked up 3 items, position 1 of 4.", msg(ReorderMessageType.Grab, 3))
    }

    @Test
    fun stepWrapsEveryChangeToWhatTheListShows() {
        var steps = 0
        val s = state(configure = {
            ReorderOptions(set = it.set, step = { commit -> steps++; commit() })
        })
        s.grab("a")
        s.moveTo(1)
        s.drop()
        assertEquals(3, steps)
    }

    // ---- pointer ---------------------------------------------------------------------------------------------

    @Test
    fun aPressBecomesADragAfterThreePixelsAndFollowsTheMiddlesOfOthers() {
        var current = listOf("a", "b", "c", "d")
        val s = state(rects = { rects(current) })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 10.0), "a"))
        drag.move(ptr(50.0, 12.0))
        assertNull(s.draft) // below the threshold: still a click
        drag.move(ptr(50.0, 30.0)) // past b's middle (y=30 is not < 30); only passes when strictly beyond
        assertTrue(s.dragging("a"))
        assertEquals(50.0 - 50.0, s.dragOffset!!.x)
        assertEquals(20.0, s.dragOffset!!.y)
        drag.move(ptr(50.0, 31.0))
        current = s.order()
        assertEquals(listOf("b", "a", "c", "d"), current)
        drag.move(ptr(50.0, 75.0))
        current = s.order()
        assertEquals(listOf("b", "c", "d", "a"), current)
        drag.up(ptr(50.0, 75.0))
        assertEquals(listOf("b", "c", "d", "a"), s.value)
        assertEquals(ReorderReason.Drag, commits.single().second.reason)
        assertEquals(ChangeSource.Mouse, commits.single().second.source)
        assertNull(s.dragOffset)
    }

    @Test
    fun aDragBackToTheStartCommitsNothing() {
        var current = listOf("a", "b", "c", "d")
        val s = state(rects = { rects(current) })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 10.0), "a"))
        drag.move(ptr(50.0, 50.0))
        current = s.order()
        drag.move(ptr(50.0, 5.0))
        current = s.order()
        drag.up(ptr(50.0, 5.0))
        assertTrue(commits.isEmpty())
        assertEquals(listOf("a", "b", "c", "d"), s.value)
    }

    @Test
    fun escapeDuringADragPutsEverythingBack() {
        var current = listOf("a", "b", "c", "d")
        val s = state(rects = { rects(current) })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 10.0), "a"))
        drag.move(ptr(50.0, 70.0))
        current = s.order()
        assertTrue(drag.escape())
        assertNull(s.draft)
        assertTrue(commits.isEmpty())
        assertEquals(listOf("a", "b", "c", "d"), s.order())
    }

    @Test
    fun pointerDownIgnoresSecondaryButtonPreventedAndDisabled() {
        val s = state(disabled = { it == "c" })
        assertNull(s.pointerDown(ptr(0.0, 0.0, button = 2), "a"))
        assertNull(s.pointerDown(ptr(0.0, 0.0).copy(defaultPrevented = true), "a"))
        assertNull(s.pointerDown(ptr(0.0, 0.0), "c"))
        assertNull(s.pointerDown(ptr(0.0, 0.0), "nope"))
    }

    @Test
    fun touchDragReportsTouchSource() {
        var current = listOf("a", "b", "c", "d")
        val s = state(rects = { rects(current) })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 10.0, kind = PointerKind.Touch), "a"))
        drag.move(ptr(50.0, 70.0, kind = PointerKind.Touch))
        current = s.order()
        drag.up(ptr(50.0, 70.0, kind = PointerKind.Touch))
        assertEquals(ChangeSource.Touch, commits.single().second.source)
    }

    @Test
    fun horizontalDragUsesTheXMiddlesAndRtlFlips() {
        val row = listOf("a", "b", "c")
        fun r(order: List<String>) = order.mapIndexed { i, k -> k to Rect(i * 40.0, 0.0, i * 40.0 + 40, 20.0) }.toMap()
        val s = state(row, ReorderOrientation.Horizontal, rects = { r(row) })
        val d = assertNotNull(s.pointerDown(ptr(10.0, 10.0), "a"))
        d.move(ptr(70.0, 10.0))
        assertEquals(listOf("b", "a", "c"), s.order())
        d.cancel()
        val rtl = state(row, ReorderOrientation.Horizontal, rects = { r(row) }, rtl = true)
        val d2 = assertNotNull(rtl.pointerDown(ptr(110.0, 10.0), "c"))
        d2.move(ptr(10.0, 10.0))
        assertEquals(listOf("a", "b", "c"), rtl.order()) // rtl: item centers to the right of the pointer count as passed
    }

    @Test
    fun gridDragCountsRowsAboveAndMiddlesOnItsRow() {
        val items = (1..6).map { "i$it" }
        val grid = items.mapIndexed { i, k -> k to Rect((i % 3) * 50.0, (i / 3) * 50.0, (i % 3) * 50.0 + 50, (i / 3) * 50.0 + 50) }.toMap()
        val s = state(items, ReorderOrientation.Grid, rects = { grid })
        val d = assertNotNull(s.pointerDown(ptr(25.0, 25.0), "i1"))
        d.move(ptr(60.0, 75.0)) // second row, past the middle of i4 (center 25) but not i5 (center 75)
        assertEquals(listOf("i2", "i3", "i4", "i1", "i5", "i6"), s.order())
    }

    @Test
    fun theAutoScrollIsFedAndStoppedByTheDrag() {
        val log = mutableListOf<String>()
        val auto = AutoScroll(scrollersAt = { _, _ -> emptyList() })
        val s = state(rects = { rects(listOf("a", "b", "c", "d")) }, configure = { ReorderOptions(set = it.set, rects = it.rects, autoScroll = auto) })
        val d = assertNotNull(s.pointerDown(ptr(50.0, 10.0), "a"))
        d.move(ptr(50.0, 30.0))
        assertTrue(auto.isRunning)
        d.up(ptr(50.0, 30.0))
        assertFalse(auto.isRunning)
        log.clear()
    }

    // ---- controlled value ------------------------------------------------------------------------------------

    @Test
    fun controlledDropKeepsTheDraftUntilTheValueArrives() {
        val sched = ManualScheduler()
        val s = state(controlled = true, scheduler = sched)
        s.grab("a")
        s.moveTo(3)
        assertTrue(s.drop())
        assertEquals(listOf("a", "b", "c", "d"), s.value)
        assertEquals(listOf("b", "c", "d", "a"), s.order()) // still shows the dropped order
        assertFalse(s.moving("a"))
        assertNull(s.draft?.key)
        s.updateValue(listOf("b", "c", "d", "a"))
        assertNull(s.draft)
        assertEquals(listOf("b", "c", "d", "a"), s.order())
    }

    @Test
    fun controlledDropFallsBackAfterASecondWhenTheOwnerKeepsTheOldValue() {
        val sched = ManualScheduler()
        val s = state(controlled = true, scheduler = sched)
        s.grab("a")
        s.moveTo(3)
        s.drop()
        sched.advanceBy(999)
        assertEquals(listOf("b", "c", "d", "a"), s.order())
        sched.advanceBy(1)
        assertEquals(listOf("a", "b", "c", "d"), s.order())
        assertNull(s.draft)
    }

    @Test
    fun aWaitingDraftCanBePickedUpAgainFromTheDroppedOrder() {
        val sched = ManualScheduler()
        val s = state(controlled = true, scheduler = sched)
        s.grab("a")
        s.moveTo(3)
        s.drop()
        assertTrue(s.grab("c"))
        assertEquals(listOf("b", "c", "d", "a"), s.order())
        s.cancel()
        assertEquals(listOf("b", "c", "d", "a"), s.order()) // back to the waiting draft
    }

    @Test
    fun valueChangesFromElsewhereCarryOnTheMoveOrEndIt() {
        val s = state()
        s.grab("b")
        s.moveTo(2)
        assertEquals(listOf("a", "c", "b", "d"), s.order())
        s.updateValue(listOf("a", "c", "x", "b", "d"))
        assertEquals("b", s.draft?.key)
        assertEquals(listOf("a", "c", "b", "x", "d"), s.order()) // keeps the item at the place the person chose
        s.updateValue(listOf("a", "c", "d"))
        assertNull(s.draft)
        assertEquals(listOf("a", "c", "d"), s.order())
    }

    @Test
    fun createReorderFactoryAndDispose() {
        val s = createReorder(listOf("a"), ReorderOptions(set = { _, _ -> true }))
        assertEquals(listOf("a"), s.order())
        s.dispose()
    }
}
