package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeReorderTest {
    private val said = mutableListOf<String>()
    private val commits = mutableListOf<Pair<List<TreeReorderRow>, TreeReorderChange>>()
    private var accept = true

    private val rows = listOf(
        TreeReorderRow("welcome", 0),
        TreeReorderRow("work", 0),
        TreeReorderRow("hours", 1),
        TreeReorderRow("meetings", 1),
        TreeReorderRow("leave", 0),
    )

    private fun state(
        initial: List<TreeReorderRow> = rows,
        maxDepth: Int? = null,
        visible: (String) -> Boolean = { true },
        disabled: (String) -> Boolean = { false },
        rects: () -> Map<String, Rect> = { emptyMap() },
        rtl: Boolean = false,
    ) = TreeReorderState(
        initial,
        TreeReorderOptions(
            set = { v, c -> commits += v to c; accept },
            maxDepth = { maxDepth },
            visible = visible,
            disabled = disabled,
            announce = { said += it },
            rects = rects,
            rtl = { rtl },
            label = { k -> k.replaceFirstChar { it.uppercase() } },
        ),
    )

    private fun keys(list: List<TreeReorderRow>) = list.map { "${it.key}:${it.depth}" }

    @Test
    fun subtreeEndFindsTheRowAfterTheLastDescendant() {
        assertEquals(1, subtreeEnd(rows, 0))
        assertEquals(4, subtreeEnd(rows, 1))
        assertEquals(3, subtreeEnd(rows, 2))
        assertEquals(5, subtreeEnd(rows, 4))
    }

    @Test
    fun aRowMovesWithItsChildren() {
        val s = state()
        assertTrue(s.keydown(key(" "), "work"))
        assertTrue(s.moving("work") && s.moving("hours") && s.moving("meetings"))
        assertFalse(s.moving("leave"))
        s.keydown(key("ArrowDown"), "work")
        assertEquals(listOf("welcome:0", "leave:0", "work:0", "hours:1", "meetings:1"), keys(s.rows()))
        s.keydown(key(" "), "work")
        assertEquals(listOf("welcome:0", "leave:0", "work:0", "hours:1", "meetings:1"), keys(commits.single().first))
        assertEquals("work", commits.single().second.key)
        assertNull(commits.single().second.parent)
        assertEquals(2, commits.single().second.index)
        assertEquals(TreeReorderReason.MoveKey, commits.single().second.details.reason)
        assertEquals(ChangeSource.Keyboard, commits.single().second.details.source)
    }

    @Test
    fun rightNestsAndLeftComesOutWithinWhatTheRowsAroundAllow() {
        val s = state()
        s.keydown(key(" "), "leave")
        s.keydown(key("ArrowUp"), "leave") // before meetings: above hours..meetings, depth 0 min? below = meetings(1)
        assertEquals(listOf("welcome:0", "work:0", "hours:1", "leave:1", "meetings:1"), keys(s.rows()))
        s.keydown(key("ArrowLeft"), "leave") // below row meetings is depth 1: can't be shallower
        assertEquals(1, s.draft?.depth)
        s.keydown(key("End"), "leave")
        assertEquals(0, s.draft?.depth)
        s.keydown(key("ArrowRight"), "leave")
        assertEquals(1, s.draft?.depth)
        assertEquals(listOf("welcome:0", "work:0", "hours:1", "meetings:1", "leave:1"), keys(s.rows()))
        s.keydown(key("ArrowRight"), "leave") // cannot go deeper than one below meetings? above is meetings(1) -> max 2
        assertEquals(2, s.draft?.depth)
        s.keydown(key("ArrowRight"), "leave")
        assertEquals(2, s.draft?.depth)
    }

    @Test
    fun rtlSwapsLeftAndRight() {
        val s = state(rtl = true)
        s.grab("leave")
        s.keydown(key("ArrowLeft"), "leave")
        assertEquals(1, s.draft?.depth)
    }

    @Test
    fun theRowBelowKeepsItsParent() {
        val s = state()
        s.grab("welcome")
        s.moveSlotAndCheck()
    }

    private fun TreeReorderState.moveSlotAndCheck() {
        // slot 2 puts welcome between hours and meetings: it may only take depth 1 (the depth of meetings)
        assertTrue(place(2, 0))
        assertEquals(1, draft?.depth)
        assertEquals(listOf("work:0", "hours:1", "welcome:1", "meetings:1", "leave:0"), keys(rows()))
    }

    @Test
    fun maxDepthCountsTheRowsUnderTheMovingItem() {
        val s = state(maxDepth = 1)
        s.grab("work") // subtree height 1 -> can only sit at depth 0
        s.place(1, 5)
        assertEquals(0, s.draft?.depth)
        val folders = listOf(TreeReorderRow("a", 0), TreeReorderRow("b", 0), TreeReorderRow("c", 1))
        val t = state(folders, maxDepth = 1)
        t.grab("b")
        assertTrue(t.place(0, 1)) // slot 0 only allows depth 0 anyway
        assertEquals(0, t.draft?.depth)
        assertEquals(listOf("b:0", "c:1", "a:0"), keys(t.rows()))
    }

    @Test
    fun upAndDownKeepTheLevelTheItemStartedAtOrLastChose() {
        val s = state()
        s.grab("welcome")
        s.keydown(key("ArrowDown"), "welcome") // between work and hours: min=1 (hours), max=1
        assertEquals(1, s.draft?.depth)
        s.keydown(key("ArrowDown"), "welcome")
        s.keydown(key("ArrowDown"), "welcome")
        assertEquals(0, s.draft?.depth) // came back to its remembered level where it fits
    }

    @Test
    fun escapeAndTabPutItBack() {
        val s = state()
        s.grab("work")
        s.keydown(key("ArrowDown"), "work")
        assertTrue(s.keydown(key("Escape"), "work"))
        assertEquals(rows, s.rows())
        s.grab("work")
        assertFalse(s.keydown(key("Tab"), "work"))
        assertNull(s.draft)
        assertTrue(commits.isEmpty())
    }

    @Test
    fun disabledRowsCannotBePickedUp() {
        val s = state(disabled = { it == "work" })
        assertFalse(s.keydown(key(" "), "work"))
        assertFalse(s.grab("work"))
        assertNotNull(state().also { it.grab("leave") }.draft)
    }

    @Test
    fun aRefusedMovePutsRowsBack() {
        accept = false
        val s = state()
        s.grab("work")
        s.keydown(key("End"), "work")
        assertFalse(s.drop())
        assertEquals(rows, s.rows())
        assertTrue(said.last().startsWith("Moved Work back"))
    }

    @Test
    fun closedItemsHideTheirChildrenAndDropsLandAfterThem() {
        val tree = listOf(
            TreeReorderRow("a", 0), TreeReorderRow("a1", 1), TreeReorderRow("a2", 1),
            TreeReorderRow("b", 0), TreeReorderRow("c", 0),
        )
        val s = state(tree, visible = { it != "a1" && it != "a2" })
        s.grab("c")
        s.keydown(key("Home"), "c")
        s.keydown(key("ArrowDown"), "c") // after a, before b: a closed
        assertEquals(listOf("a:0", "a1:1", "a2:1", "c:0", "b:0"), keys(s.rows()))
        s.keydown(key("ArrowRight"), "c") // nest into the closed a: after its children
        assertEquals(listOf("a:0", "a1:1", "a2:1", "c:1", "b:0"), keys(s.rows()))
        s.keydown(key(" "), "c")
        assertEquals("a", commits.single().second.parent)
        assertEquals(2, commits.single().second.index)
    }

    @Test
    fun parentAndIndexDescribeWhereTheItemLanded() {
        val s = state()
        s.grab("leave")
        s.place(3, 1) // after hours inside work
        s.drop()
        val change = commits.single().second
        assertEquals("work", change.parent)
        assertEquals(1, change.index)
        assertEquals(TreeReorderReason.MoveKey, change.details.reason)
    }

    @Test
    fun moveFromCodeUsesTheNearestDepthThatFits() {
        val s = state()
        assertTrue(s.move("leave", "hours", 3))
        assertEquals(listOf("welcome:0", "work:0", "leave:1", "hours:1", "meetings:1"), keys(s.rows))
        assertEquals(TreeReorderReason.Imperative, commits.last().second.details.reason)
        assertEquals("work", commits.last().second.parent)
        assertFalse(s.move("work", null, 0)) // already last: nothing changes
        assertTrue(s.move("welcome", null, 0))
        assertEquals(listOf("work:0", "leave:1", "hours:1", "meetings:1", "welcome:0"), keys(s.rows))
        assertFalse(s.move("work", "work", 0))
        assertFalse(s.move("work", "zzz", 0))
        assertFalse(s.move("nope", null, 0))
        assertEquals(TreeReorderReason.Imperative, commits.last().second.details.reason)
    }

    @Test
    fun moveRespectsMaxDepthAndIgnoresDisabled() {
        val s = state(maxDepth = 1, disabled = { true })
        assertTrue(s.move("leave", "meetings", 5)) // deepest allowed is 1 even though 5 asked
        assertEquals(1, s.rows.first { it.key == "leave" }.depth)
        assertFalse(s.move("leave", "leave", 0))
    }

    @Test
    fun indentButtonRecipeFromTheDocs() {
        val s = state()
        val index = s.rows.indexOfFirst { it.key == "leave" }
        val after = s.rows.getOrNull(subtreeEnd(s.rows, index))?.key
        assertTrue(s.move("leave", after, s.rows[index].depth + 1))
        assertEquals(1, s.rows.first { it.key == "leave" }.depth)
    }

    @Test
    fun messagesDescribeLevelParentAndPosition() {
        val s = state()
        s.grab("meetings")
        assertEquals("Picked up Meetings, level 2 in Work, position 2 of 2.", said.last())
        s.keydown(key("Home"), "meetings")
        assertEquals("Meetings, level 1, position 1 of 4.", said.last())
        s.cancel()
        assertTrue(said.last().startsWith("Moved Meetings back to level 2 in Work"))
        assertEquals(
            "Dropped X, level 1, position 1 of 2.",
            treeReorderMessage(TreeReorderMessage(TreeReorderMessageType.Drop, "x", "X", null, 1, 1, 2)),
        )
    }

    @Test
    fun pointerDragMovesBetweenRowsAndSidewaysChangesLevel() {
        fun rects(list: List<TreeReorderRow>) = list.mapIndexed { i, r -> r.key to Rect(0.0, i * 20.0, 200.0, i * 20.0 + 20) }.toMap()
        val measured = rects(rows)
        val s = state(rects = { measured })
        val drag = assertNotNull(s.pointerDown(ptr(10.0, 90.0), "leave"))
        drag.move(ptr(10.0, 93.0)) // below the threshold? 3px -> starts
        assertTrue(s.dragging("leave"))
        drag.move(ptr(10.0 + 24.0, 51.0)) // up past hours (center 50) but not meetings (center 70), one level in
        assertEquals(listOf("welcome:0", "work:0", "hours:1", "leave:1", "meetings:1"), keys(s.rows()))
        drag.up(ptr(34.0, 51.0))
        assertEquals(1, commits.size)
        assertEquals(TreeReorderReason.Drag, commits[0].second.details.reason)
        assertEquals("work", commits[0].second.parent)
    }

    @Test
    fun escapeDuringADragRestoresAndRowsChangedElsewhereCarryOn() {
        val s = state()
        s.grab("work")
        s.updateRows(rows + TreeReorderRow("extra", 0))
        assertEquals("work", s.draft?.key)
        assertEquals(6, s.rows().size)
        s.updateRows(rows.filter { it.key != "work" })
        assertNull(s.draft)
        assertFalse(s.cancel())
        s.dispose()
        assertNull(createTreeReorder(rows, TreeReorderOptions(set = { _, _ -> true })).draft)
    }
}
