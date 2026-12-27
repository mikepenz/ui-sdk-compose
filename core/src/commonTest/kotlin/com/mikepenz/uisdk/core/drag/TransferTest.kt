package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransferTest {
    private val said = mutableListOf<String>()
    private val commits = mutableListOf<Pair<Map<String, List<String>>, TransferChange>>()
    private var accept = true

    private val lists = mapOf(
        "todo" to listOf("a", "b", "c"),
        "doing" to listOf("d"),
        "done" to listOf("e", "f"),
    )

    private fun state(
        initial: Map<String, List<String>> = lists,
        accepts: (String, String) -> Boolean = { _, _ -> true },
        group: (String) -> List<String> = { listOf(it) },
        disabled: (String) -> Boolean = { false },
        order: List<String>? = null,
        listRects: () -> Map<String, Rect> = { emptyMap() },
        itemRects: () -> Map<String, Rect> = { emptyMap() },
        rtl: Boolean = false,
    ) = TransferState(
        initial,
        TransferOptions(
            set = { v, c -> commits += v to c; accept },
            accepts = accepts, group = group, disabled = disabled,
            order = { order },
            announce = { said += it },
            listLabel = { it.replaceFirstChar { c -> c.uppercase() } },
            listRects = listRects, itemRects = itemRects, rtl = { rtl },
        ),
    )

    @Test
    fun grabAnnouncesWithTheListAndPosition() {
        val s = state()
        assertTrue(s.keydown(key(" "), "b"))
        assertEquals("Picked up b, Todo, position 2 of 3.", said.single())
        assertTrue(s.moving("b"))
        assertFalse(s.dragging("b"))
    }

    @Test
    fun upAndDownMoveWithinTheListAndDropCommitsOnce() {
        val s = state()
        s.keydown(key(" "), "a")
        s.keydown(key("ArrowDown"), "a")
        assertEquals(listOf("b", "a", "c"), s.lists().getValue("todo"))
        s.keydown(key("End"), "a")
        assertEquals(listOf("b", "c", "a"), s.lists().getValue("todo"))
        s.keydown(key("Home"), "a")
        s.keydown(key("ArrowUp"), "a")
        assertEquals(listOf("a", "b", "c"), s.lists().getValue("todo"))
        assertTrue(commits.isEmpty())
        s.keydown(key("ArrowDown"), "a")
        s.keydown(key("Enter"), "a")
        val (value, change) = commits.single()
        assertEquals(listOf("b", "a", "c"), value.getValue("todo"))
        assertEquals("a", change.key)
        assertEquals("todo", change.from)
        assertEquals("todo", change.to)
        assertEquals(1, change.index)
        assertEquals(TransferReason.MoveKey, change.details.reason)
        assertEquals(ChangeSource.Keyboard, change.details.source)
        assertEquals(listOf(TransferMoved("a", "todo")), change.moved)
        assertEquals("Dropped a in Todo, position 2 of 3.", said.last())
    }

    @Test
    fun leftAndRightCarryTheItemToTheNeighbouringListsAtTheSamePlace() {
        val s = state()
        s.keydown(key(" "), "b")
        s.keydown(key("ArrowRight"), "b")
        assertEquals(listOf("d", "b"), s.lists().getValue("doing"))
        assertEquals(listOf("a", "c"), s.lists().getValue("todo"))
        assertEquals("b, Doing, position 2 of 2.", said.last())
        s.keydown(key("ArrowRight"), "b")
        assertEquals(listOf("e", "b", "f"), s.lists().getValue("done"))
        s.keydown(key("ArrowRight"), "b")
        assertEquals(listOf("e", "b", "f"), s.lists().getValue("done")) // no further list
        s.keydown(key("ArrowLeft"), "b")
        assertEquals(listOf("d", "b"), s.lists().getValue("doing"))
        s.drop()
        val change = commits.single().second
        assertEquals("todo", change.from)
        assertEquals("doing", change.to)
        assertEquals(1, change.index)
        assertEquals(listOf("d", "b"), s.lists.getValue("doing"))
        assertEquals("Dropped b in Doing, position 2 of 2.", said.last())
    }

    @Test
    fun rtlSwapsLeftAndRightAndOrderOptionSetsTheSequence() {
        val s = state(rtl = true, order = listOf("done", "doing", "todo"))
        s.grab("a")
        s.keydown(key("ArrowRight"), "a") // rtl: Right goes to the previous list in `order`
        assertTrue("a" in s.lists().getValue("doing"))
        s.keydown(key("ArrowLeft"), "a") // rtl: Left goes to the next one
        assertTrue("a" in s.lists().getValue("todo"))
        val t = state(order = listOf("done", "doing", "todo"))
        t.grab("a")
        t.keydown(key("ArrowLeft"), "a") // ltr: Left goes to the previous list in `order`
        assertTrue("a" in t.lists().getValue("doing"))
    }

    @Test
    fun listsThatRefuseAnItemAreSkippedByLeftAndRight() {
        val s = state(accepts = { _, list -> list != "doing" })
        s.grab("a")
        s.keydown(key("ArrowRight"), "a")
        assertTrue("a" in s.lists().getValue("done"))
        assertFalse(s.moveTo("doing", 0))
        s.keydown(key("ArrowLeft"), "a")
        assertTrue("a" in s.lists().getValue("todo")) // jumped over doing
    }

    @Test
    fun anItemCanAlwaysMoveWithinItsOwnListEvenIfTheListRefusesEverything() {
        val s = state(accepts = { _, _ -> false })
        s.grab("a")
        assertTrue(s.moveTo("todo", 2))
        assertFalse(s.moveTo("done", 0))
    }

    @Test
    fun escapeAndTabPutTheItemBack() {
        val s = state()
        s.grab("a")
        s.keydown(key("ArrowRight"), "a")
        assertTrue(s.keydown(key("Escape"), "a"))
        assertEquals(lists, s.lists())
        assertTrue(said.last().startsWith("Moved a back to Todo, position 1 of 3"))
        s.grab("a")
        assertFalse(s.keydown(key("Tab"), "a"))
        assertNull(s.draft)
        assertTrue(commits.isEmpty())
    }

    @Test
    fun disabledItemsStayPutAndModifiersPassThrough() {
        val s = state(disabled = { it == "c" })
        assertFalse(s.keydown(key(" "), "c"))
        assertFalse(s.keydown(key(" ", alt = true), "a"))
        assertFalse(s.keydown(key("ArrowRight"), "a"))
    }

    @Test
    fun aGroupGathersFromSeveralListsAndMovesAsOne() {
        val s = state(group = { listOf("a", "c", "e", "d") }, disabled = { it == "d" })
        s.grab("a")
        assertTrue(s.moving("a") && s.moving("c") && s.moving("e"))
        assertFalse(s.moving("d"))
        assertEquals("Picked up 3 items, Todo, position 1 of 4.", said.last())
        assertEquals(listOf("a", "c", "e", "b"), s.lists().getValue("todo")) // gathered where the picked up item is
        assertEquals(listOf("f"), s.lists().getValue("done"))
        s.keydown(key("ArrowRight"), "a")
        assertEquals(listOf("a", "c", "e", "d"), s.lists().getValue("doing"))
        s.drop()
        val change = commits.single().second
        assertEquals(listOf(TransferMoved("a", "todo"), TransferMoved("c", "todo"), TransferMoved("e", "done")), change.moved)
    }

    @Test
    fun acceptsIsAskedForEveryMovedItemAndAListMustTakeTheWholeGroup() {
        val s = state(group = { listOf("a", "b") }, accepts = { k, list -> !(k == "b" && list == "done") })
        s.grab("a")
        assertTrue(s.moveTo("doing", 0))
        assertFalse(s.moveTo("done", 0))
        s.keydown(key("ArrowRight"), "a")
        assertTrue(s.lists().getValue("doing").containsAll(listOf("a", "b")))
    }

    @Test
    fun aGroupMemberItsOwnListDoesNotTakeStaysBehind() {
        val s = state(group = { listOf("a", "e") }, accepts = { k, list -> !(k == "e" && list == "todo") })
        s.grab("a")
        assertTrue(s.moving("a"))
        assertFalse(s.moving("e"))
    }

    @Test
    fun moveFromCodeRespectsAcceptsAndIgnoresDisabled() {
        val s = state(accepts = { _, list -> list != "done" }, disabled = { true })
        assertTrue(s.move("a", "doing", 0))
        assertEquals(listOf("a", "d"), s.lists.getValue("doing"))
        assertEquals(TransferReason.Imperative, commits.single().second.details.reason)
        assertEquals("Dropped a in Doing, position 1 of 2.", said.last())
        assertFalse(s.move("b", "done", 0))
        assertFalse(s.move("a", "doing", 0))
        assertFalse(s.move("zzz", "doing", 0))
        assertFalse(s.move("b", "nowhere", 0))
    }

    @Test
    fun aRefusedDropGoesBackAndIsAnnounced() {
        accept = false
        val s = state()
        s.grab("a")
        s.keydown(key("ArrowRight"), "a")
        assertFalse(s.drop())
        assertEquals(lists, s.lists())
        assertTrue(said.last().startsWith("Moved a back to Todo"))
    }

    @Test
    fun dropOnTheStartingPlaceCommitsNothing() {
        val s = state()
        s.grab("b")
        s.keydown(key("ArrowDown"), "b")
        s.keydown(key("ArrowUp"), "b")
        assertFalse(s.drop())
        assertTrue(commits.isEmpty())
    }

    @Test
    fun listsChangingWhileAnItemIsUpCarryOnOrEndTheMove() {
        val s = state()
        s.grab("b")
        s.keydown(key("ArrowRight"), "b")
        s.updateLists(lists + ("doing" to listOf("d", "z")))
        assertEquals("b", s.draft?.key)
        assertEquals(listOf("d", "b", "z"), s.lists().getValue("doing")) // keeps the place the person chose
        s.updateLists(mapOf("doing" to listOf("d"), "done" to listOf("e")))
        assertNull(s.draft)
    }

    // ---- pointer ---------------------------------------------------------------------------------------------

    private val columnRects = mapOf(
        "todo" to Rect(0.0, 0.0, 100.0, 300.0),
        "doing" to Rect(110.0, 0.0, 210.0, 300.0),
        "done" to Rect(220.0, 0.0, 320.0, 300.0),
    )

    @Test
    fun draggingOverAListInsertsAtThePointerAndDropCommitsAsDrag() {
        var items = lists
        fun itemRects() = items.entries.flatMap { (list, keys) ->
            val left = columnRects.getValue(list).left
            keys.mapIndexed { i, k -> k to Rect(left, i * 40.0, left + 100, i * 40.0 + 40) }
        }.toMap()
        val s = state(listRects = { columnRects }, itemRects = { itemRects() })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 20.0), "a"))
        drag.move(ptr(160.0, 60.0)) // over "doing", below d's middle (20)
        items = s.lists()
        assertTrue(s.dragging("a"))
        assertEquals(listOf("d", "a"), s.lists().getValue("doing"))
        drag.move(ptr(160.0, 5.0))
        assertEquals(listOf("a", "d"), s.lists().getValue("doing"))
        drag.up(ptr(160.0, 5.0))
        assertEquals(ChangeSource.Mouse, commits.single().second.details.source)
        assertEquals(TransferReason.Drag, commits.single().second.details.reason)
        assertEquals(listOf("a", "d"), s.lists.getValue("doing"))
        assertEquals(listOf("b", "c"), s.lists.getValue("todo"))
    }

    @Test
    fun aDragFarOutsideEveryListLandsInTheNearestOne() {
        val s = state(listRects = { columnRects }, itemRects = { emptyMap() })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 20.0), "a"))
        drag.move(ptr(900.0, 900.0))
        assertTrue("a" in s.lists().getValue("done"))
        drag.escape()
        assertEquals(lists, s.lists())
        assertTrue(commits.isEmpty())
    }

    @Test
    fun aListThatRefusesLeavesTheItemWhereItLastCouldGo() {
        val s = state(accepts = { _, list -> list != "doing" }, listRects = { columnRects })
        val drag = assertNotNull(s.pointerDown(ptr(50.0, 20.0), "a"))
        drag.move(ptr(160.0, 20.0))
        assertEquals(lists, s.lists())
        drag.move(ptr(260.0, 20.0))
        assertTrue("a" in s.lists().getValue("done"))
        drag.move(ptr(160.0, 20.0))
        assertTrue("a" in s.lists().getValue("done"))
    }

    @Test
    fun pointerDownIgnoresIneligiblePresses() {
        val s = state(disabled = { it == "b" })
        assertNull(s.pointerDown(ptr(0.0, 0.0), "b"))
        assertNull(s.pointerDown(ptr(0.0, 0.0, button = 1), "a"))
        assertNull(s.pointerDown(ptr(0.0, 0.0), "nope"))
        s.dispose()
    }

    @Test
    fun transferMessageDefaultsReadLikeTheDocs() {
        fun m(type: TransferMessageType) = transferMessage(TransferMessage(type, "ben", "Ben", 1, "Design", 3, 3))
        assertEquals("Picked up Ben, Design, position 3 of 3.", m(TransferMessageType.Grab))
        assertEquals("Ben, Design, position 3 of 3.", m(TransferMessageType.Move))
        assertEquals("Dropped Ben in Design, position 3 of 3.", m(TransferMessageType.Drop))
        assertEquals("Moved Ben back to Design, position 3 of 3.", m(TransferMessageType.Cancel))
        assertEquals("Picked up 3 items, Design, position 1 of 3.", transferMessage(TransferMessage(TransferMessageType.Grab, "b", "B", 3, "Design", 1, 3)))
        assertNotNull(createTransfer(lists, TransferOptions(set = { _, _ -> true })))
    }
}
