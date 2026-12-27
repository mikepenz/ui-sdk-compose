package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.ch
import com.mikepenz.uisdk.core.focus.createGridFocus
import com.mikepenz.uisdk.core.focus.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CellRangeTest {
    private val rows = 5
    private val cols = 4
    private fun c(r: Int, cc: Int) = GridCell(r, cc)

    private class Env(rtl: Boolean = false, disabled: (GridCell) -> Boolean = { false }) {
        val grid = createGridFocus({ 5 }, { 4 }, disabled = disabled, rtl = { rtl })
        val changes = mutableListOf<Pair<CellRange?, CellRangeReason>>()
        val revealed = mutableListOf<GridCell>()
        val range = createCellRange(grid, { 5 }, { 4 }, reveal = { revealed.add(it) }, rtl = { rtl }, onRangeChange = { r, d: ChangeDetails<CellRangeReason> -> changes.add(r to d.reason) })
    }

    private fun env(start: GridCell = GridCell(1, 1), rtl: Boolean = false): Env = Env(rtl).also { it.grid.focus(start) }

    @Test fun boundsNormalizeAndContain() {
        val b = CellRange(c(3, 2), c(1, 0)).bounds()
        assertEquals(CellBounds(1, 0, 3, 2), b)
        assertEquals(3, b.rows)
        assertEquals(3, b.cols)
        assertTrue(c(2, 1) in b)
        assertFalse(c(0, 0) in b)
    }

    @Test fun messages() {
        assertEquals("1 cell selected", cellRangeMessage(CellBounds(0, 0, 0, 0)))
        assertEquals("2 rows by 3 columns selected", cellRangeMessage(CellBounds(0, 0, 1, 2)))
        assertEquals("1 row by 3 columns selected", cellRangeMessage(CellBounds(0, 0, 0, 2)))
        assertEquals("3 rows by 1 column selected", cellRangeMessage(CellBounds(0, 0, 2, 0)))
    }

    @Test fun shiftArrowGrowsAndShrinks() {
        val e = env()
        assertTrue(e.range.keydown(key(NavKey.ArrowRight, shift = true)))
        assertEquals(CellRange(c(1, 1), c(1, 2)), e.range.range)
        assertTrue(e.range.keydown(key(NavKey.ArrowDown, shift = true)))
        assertEquals(CellRange(c(1, 1), c(2, 2)), e.range.range)
        assertEquals("2 rows by 2 columns selected", e.range.announcement)
        e.range.keydown(key(NavKey.ArrowLeft, shift = true))
        e.range.keydown(key(NavKey.ArrowUp, shift = true))
        assertNull(e.range.range) // back to the single cell
        assertEquals(c(1, 1), e.grid.active())
    }

    @Test fun shiftCtrlArrowExtendsToEdgeAndClamps() {
        val e = env()
        e.range.keydown(key(NavKey.ArrowRight, shift = true, ctrl = true))
        assertEquals(CellRange(c(1, 1), c(1, 3)), e.range.range)
        e.range.keydown(key(NavKey.ArrowDown, shift = true, meta = true))
        assertEquals(CellRange(c(1, 1), c(4, 3)), e.range.range)
        e.range.keydown(key(NavKey.ArrowUp, shift = true, ctrl = true))
        assertEquals(CellRange(c(1, 1), c(0, 3)), e.range.range)
        e.range.keydown(key(NavKey.ArrowLeft, shift = true, ctrl = true))
        assertEquals(CellRange(c(1, 1), c(0, 0)), e.range.range)
        assertTrue(c(0, 0) in e.revealed)
        // clamped at the edge: pressing again changes nothing
        e.range.keydown(key(NavKey.ArrowLeft, shift = true))
        assertEquals(CellRange(c(1, 1), c(0, 0)), e.range.range)
    }

    @Test fun shiftHomeEndAndCtrlVariants() {
        val e = env()
        e.range.keydown(key(NavKey.End, shift = true))
        assertEquals(CellRange(c(1, 1), c(1, 3)), e.range.range)
        e.range.keydown(key(NavKey.Home, shift = true))
        assertEquals(CellRange(c(1, 1), c(1, 0)), e.range.range)
        e.range.keydown(key(NavKey.End, shift = true, ctrl = true))
        assertEquals(CellRange(c(1, 1), c(4, 3)), e.range.range)
        e.range.keydown(key(NavKey.Home, shift = true, meta = true))
        assertEquals(CellRange(c(1, 1), c(0, 0)), e.range.range)
    }

    @Test fun rtlSwapsLeftRight() {
        val e = env(rtl = true)
        e.range.keydown(key(NavKey.ArrowRight, shift = true))
        assertEquals(CellRange(c(1, 1), c(1, 0)), e.range.range)
        e.range.keydown(key(NavKey.ArrowLeft, shift = true, ctrl = true))
        assertEquals(CellRange(c(1, 1), c(1, 3)), e.range.range)
    }

    @Test fun rowColumnAndAllShortcuts() {
        val e = env(c(2, 1))
        assertTrue(e.range.keydown(key(NavKey.Space, shift = true)))
        assertEquals(CellRange(c(2, 0), c(2, 3)), e.range.range)
        assertEquals("1 row by 4 columns selected", e.range.announcement)
        e.range.select(null)
        assertTrue(e.range.keydown(key(NavKey.Space, ctrl = true)))
        assertEquals(CellRange(c(0, 1), c(4, 1)), e.range.range)
        assertTrue(e.range.keydown(ch('a', ctrl = true)))
        assertEquals(CellRange(c(0, 0), c(4, 3)), e.range.range)
        assertTrue(e.range.keydown(ch('A', meta = true)))
    }

    @Test fun escapeClearsOnlyWhenRangeExists() {
        val e = env()
        assertFalse(e.range.keydown(key(NavKey.Escape)))
        e.range.keydown(key(NavKey.ArrowRight, shift = true))
        assertTrue(e.range.keydown(key(NavKey.Escape)))
        assertNull(e.range.range)
        assertEquals("1 cell selected", e.range.announcement)
        assertEquals(c(1, 1), e.grid.active())
    }

    @Test fun plainMovesClearRangeAndOthersPassThrough() {
        val e = env()
        e.range.keydown(key(NavKey.ArrowRight, shift = true))
        assertTrue(e.range.keydown(key(NavKey.ArrowDown)))
        assertNull(e.range.range)
        assertEquals(c(2, 1), e.grid.active())
        assertFalse(e.range.keydown(ch('x')))
        assertFalse(e.range.keydown(key(NavKey.Enter)))
        assertFalse(e.range.keydown(key(NavKey.Space)))
        assertFalse(e.range.keydown(key(NavKey.ArrowRight, alt = true, shift = true)))
    }

    @Test fun pointerPressDragAndShiftClick() {
        val e = env()
        e.range.pointerdown(c(2, 1))
        assertEquals(c(2, 1), e.grid.active())
        e.range.dragTo(c(3, 3))
        assertEquals(CellRange(c(2, 1), c(3, 3)), e.range.range)
        e.range.dragTo(c(2, 1))
        assertNull(e.range.range)
        e.range.dragTo(c(4, 2))
        e.range.endDrag()
        e.range.dragTo(c(0, 0)) // ignored after the drag ended
        assertEquals(CellRange(c(2, 1), c(4, 2)), e.range.range)
        e.range.pointerdown(c(0, 3), shift = true)
        assertEquals(CellRange(c(2, 1), c(0, 3)), e.range.range)
        e.range.pointerdown(c(1, 1))
        assertNull(e.range.range)
        assertEquals(CellRangeReason.ItemPress, e.changes.last().second)
    }

    @Test fun pressOnDisabledCellIsIgnored() {
        val e = Env(disabled = { it == GridCell(0, 0) })
        e.grid.focus(c(1, 1))
        e.range.pointerdown(c(0, 0))
        assertEquals(c(1, 1), e.grid.active())
    }

    @Test fun programmaticSelectionClampsAndReports() {
        val e = env()
        assertTrue(e.range.selectAll())
        assertEquals(CellRange(c(0, 0), c(4, 3)), e.range.range)
        assertFalse(e.range.selectAll())
        assertTrue(e.range.selectColumns(2, 9))
        assertEquals(CellRange(c(0, 2), c(4, 3)), e.range.range)
        assertTrue(e.range.selectRows(1, 2))
        assertEquals(CellRange(c(1, 0), c(2, 3)), e.range.range)
        assertTrue(e.range.select(CellRange(c(-5, -5), c(99, 99))))
        assertEquals(CellRange(c(0, 0), c(4, 3)), e.range.range)
        assertEquals(CellRangeReason.Imperative, e.changes.last().second)
        assertEquals(c(1, 1), e.grid.active()) // focus is not moved
    }

    @Test fun controlledAndCancelable() {
        var value: CellRange? = null
        val grid = createGridFocus({ rows }, { cols })
        grid.focus(c(0, 0))
        val range = createCellRange(grid, { rows }, { cols }, value = { value }, onRangeChange = { r, d ->
            if (r?.end == c(2, 2)) d.cancel()
        })
        assertTrue(range.select(CellRange(c(0, 0), c(1, 1))))
        assertNull(range.range) // parent has not written yet
        value = CellRange(c(0, 0), c(1, 1))
        assertEquals(CellRange(c(0, 0), c(1, 1)), range.range)
        assertFalse(range.select(CellRange(c(0, 0), c(2, 2))))
    }

    @Test fun boundsContainsAndCellAttrs() {
        val e = env(c(2, 2))
        assertEquals(CellBounds(2, 2, 2, 2), e.range.bounds())
        assertTrue(e.range.contains(c(2, 2)))
        assertEquals(CellRangeCellState(false, emptySet()), e.range.cellAttrs(c(2, 2)))
        e.range.select(CellRange(c(1, 1), c(3, 2)))
        assertEquals(CellRangeCellState(true, setOf(CellEdge.Top, CellEdge.Left)), e.range.cellAttrs(c(1, 1)))
        assertEquals(CellRangeCellState(true, emptySet()).selected, e.range.cellAttrs(c(2, 1)).selected)
        assertEquals(setOf(CellEdge.Left), e.range.cellAttrs(c(2, 1)).edges)
        assertEquals(setOf(CellEdge.Bottom, CellEdge.Right), e.range.cellAttrs(c(3, 2)).edges)
        assertEquals(CellRangeCellState(false, emptySet()), e.range.cellAttrs(c(0, 0)))
        assertNull(Env().range.bounds())
    }

    @Test fun byCellRangeReturnsOnlyChangedCells() {
        assertEquals(emptyList(), byCellRange(null, null))
        val a = CellRange(c(0, 0), c(2, 2))
        val full = byCellRange(null, a)
        assertEquals(9, full.size)
        // growing by one column: new column joins, previous right edge column loses its right edge
        val b = CellRange(c(0, 0), c(2, 3))
        val changed = byCellRange(a, b).toSet()
        assertEquals(setOf(c(0, 2), c(1, 2), c(2, 2), c(0, 3), c(1, 3), c(2, 3)), changed)
        // interior cells are untouched when the range moves along
        assertFalse(c(1, 1) in changed)
        assertEquals(emptyList(), byCellRange(a, a))
    }

    @Test fun textRoundTripAndQuoting() {
        val sheet = listOf(listOf("a", "b\tc"), listOf("x\ny", "q\"r"))
        val text = cellsToText(sheet)
        assertEquals("a\t\"b\tc\"\n\"x\ny\"\t\"q\"\"r\"", text)
        assertEquals(sheet, textToCells(text))
        assertEquals(listOf(listOf("1", "2"), listOf("3", "4")), textToCells("1\t2\r\n3\t4\n"))
        assertEquals(listOf(listOf("a", "")), textToCells("a\t"))
        assertEquals(listOf(listOf("")), textToCells(""))
        assertEquals(listOf(listOf("a"), listOf("")), textToCells(cellsToText(listOf(listOf("a"), listOf("")))))
        assertEquals(listOf(listOf("a"), listOf(""), listOf("b")), textToCells("a\n\nb"))
    }

    @Test fun copyAndPasteClipToGrid() {
        val e = env(c(3, 2))
        e.range.select(CellRange(c(3, 2), c(4, 3)))
        assertEquals("3:2\t3:3\n4:2\t4:3", e.range.text { "${it.row}:${it.col}" })
        val written = mutableMapOf<GridCell, String>()
        // paste a 3x3 block at (3,2): clipped at the grid edges (rows 3..4, cols 2..3)
        val n = e.range.paste("1\t2\t3\n4\t5\t6\n7\t8\t9") { cell, v -> written[cell] = v }
        assertEquals(4, n)
        assertEquals(mapOf(c(3, 2) to "1", c(3, 3) to "2", c(4, 2) to "4", c(4, 3) to "5"), written)
        assertEquals("", Env().range.text { "x" })
    }
}
