package com.mikepenz.uisdk.core.focus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GridFocusTest {
    private fun target(from: GridCell, e: NavEvent, rows: Int = 5, cols: Int = 4, rtl: Boolean = false, page: Int = 2, dis: (GridCell) -> Boolean = { false }) =
        gridTarget(from, e, rows, cols, rtl, page, dis)

    @Test fun arrowsMoveOneCellAndStayAtEdges() {
        assertEquals(GridCell(2, 3), target(GridCell(1, 3), Down))
        assertEquals(GridCell(0, 1), target(GridCell(1, 1), Up))
        assertEquals(GridCell(1, 2), target(GridCell(1, 1), Right))
        assertEquals(GridCell(1, 0), target(GridCell(1, 1), Left))
        assertEquals(GridCell(0, 0), target(GridCell(0, 0), Up))
        assertEquals(GridCell(0, 0), target(GridCell(0, 0), Left))
        assertEquals(GridCell(4, 3), target(GridCell(4, 3), Down))
        assertEquals(GridCell(4, 3), target(GridCell(4, 3), Right))
    }

    @Test fun leftRightFollowTextDirection() {
        assertEquals(GridCell(1, 0), target(GridCell(1, 1), Right, rtl = true))
        assertEquals(GridCell(1, 2), target(GridCell(1, 1), Left, rtl = true))
    }

    @Test fun homeEndRowAndGrid() {
        assertEquals(GridCell(2, 0), target(GridCell(2, 2), Home))
        assertEquals(GridCell(2, 3), target(GridCell(2, 1), End))
        assertEquals(GridCell(0, 0), target(GridCell(2, 2), key(NavKey.Home, ctrl = true)))
        assertEquals(GridCell(4, 3), target(GridCell(2, 2), key(NavKey.End, meta = true)))
    }

    @Test fun pageKeysMoveByPageSizeAndClamp() {
        assertEquals(GridCell(3, 1), target(GridCell(1, 1), key(NavKey.PageDown)))
        assertEquals(GridCell(4, 1), target(GridCell(3, 1), key(NavKey.PageDown)))
        assertEquals(GridCell(0, 1), target(GridCell(1, 1), key(NavKey.PageUp)))
    }

    @Test fun disabledCellsAreSkipped() {
        val dis: (GridCell) -> Boolean = { it.col == 2 || it == GridCell(2, 1) }
        assertEquals(GridCell(0, 3), target(GridCell(0, 1), Right, dis = dis))
        assertEquals(GridCell(3, 1), target(GridCell(1, 1), Down, dis = dis))
        // nothing available: stay put
        assertEquals(GridCell(0, 3), target(GridCell(0, 3), Right, dis = dis))
        assertEquals(GridCell(0, 3), target(GridCell(0, 3), Left, dis = { it.col != 3 }))
        // Home/End skip disabled
        assertEquals(GridCell(1, 1), target(GridCell(1, 3), Home, dis = { it.col == 0 }))
        // page lands on a disabled row -> nearest enabled row toward the origin
        assertEquals(GridCell(3, 1), target(GridCell(1, 1), key(NavKey.PageDown), page = 3, dis = { it.row == 4 }))
    }

    @Test fun ignoredKeys() {
        assertNull(target(GridCell(1, 1), key(NavKey.ArrowDown, alt = true)))
        assertNull(target(GridCell(1, 1), key(NavKey.ArrowDown, ctrl = true)))
        assertNull(target(GridCell(1, 1), key(NavKey.Enter)))
        assertNull(target(GridCell(1, 1), ch('a')))
        assertNull(target(GridCell(1, 1), key(NavKey.ArrowDown, prevented = true)))
        assertNull(gridTarget(GridCell(0, 0), Down, 0, 0))
    }

    @Test fun stateHasOneTabStopFirstEnabledThenActive() {
        val g = createGridFocus({ 3 }, { 3 }, disabled = { it == GridCell(0, 0) })
        assertEquals(GridCell(0, 1), g.tabStop())
        assertEquals(0, g.tabIndex(GridCell(0, 1)))
        assertEquals(-1, g.tabIndex(GridCell(1, 1)))
        assertNull(g.active())
        assertTrue(g.keydown(Down))
        assertEquals(GridCell(1, 1), g.active())
        assertEquals(0, g.tabIndex(GridCell(1, 1)))
        assertTrue(g.isActive(GridCell(1, 1)))
    }

    @Test fun focusRefusesDisabledAndOutside() {
        val moves = mutableListOf<GridMove>()
        val revealed = mutableListOf<GridCell>()
        val g = createGridFocus({ 3 }, { 3 }, disabled = { it == GridCell(1, 1) }, reveal = { revealed.add(it) }, onMove = { moves.add(it) })
        assertFalse(g.focus(GridCell(1, 1)))
        assertFalse(g.focus(GridCell(5, 5)))
        assertTrue(moves.isEmpty())
        assertTrue(g.focus(GridCell(2, 2), GridMoveReason.ItemPress, shift = true))
        assertEquals(GridMoveReason.ItemPress, moves.single().reason)
        assertTrue(moves.single().shift)
        assertEquals(listOf(GridCell(2, 2)), revealed)
        assertTrue(g.keydown(Left))
        assertEquals(GridMoveReason.ListNavigation, moves.last().reason)
        assertEquals(GridCell(2, 2), moves.last().from)
        assertFalse(g.keydown(key(NavKey.Enter)))
    }

    @Test fun onEdgeHearsArrowAndPageKeysThatCannotMove() {
        val edges = mutableListOf<Pair<GridCell, NavKey>>()
        val g = createGridFocus({ 2 }, { 2 }, onEdge = { from, key -> edges += from to key })
        // The first key lands on the first cell and already finds nothing above it.
        assertTrue(g.keydown(Up))
        assertTrue(g.keydown(Down))
        assertTrue(g.keydown(Down))
        assertTrue(g.keydown(Home))
        assertTrue(g.keydown(Home))
        assertFalse(g.keydown(key(NavKey.ArrowDown, alt = true)))
        assertTrue(g.keydown(key(NavKey.PageDown)))
        assertEquals(
            listOf(GridCell(0, 0) to NavKey.ArrowUp, GridCell(1, 0) to NavKey.ArrowDown, GridCell(1, 0) to NavKey.PageDown),
            edges,
        )
    }

    @Test fun byCellReportsLeftAndEnteredCells() {
        assertEquals(listOf(GridCell(0, 0), GridCell(1, 1)), byCell(GridCell(0, 0), GridCell(1, 1)))
        assertEquals(emptyList(), byCell(GridCell(1, 1), GridCell(1, 1)))
        assertEquals(listOf(GridCell(1, 1)), byCell(null, GridCell(1, 1)))
    }
}
