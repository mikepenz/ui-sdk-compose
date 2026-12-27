package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.GridFocusState
import com.mikepenz.uisdk.core.focus.GridMoveReason
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.max
import kotlin.math.min

/** A rectangular block of cells: the fixed [anchor] and the moving [end] corner (both inclusive, zero based). */
public data class CellRange(public val anchor: GridCell, public val end: GridCell) {
    /** The normalized inclusive bounds. */
    public fun bounds(): CellBounds = CellBounds(
        top = min(anchor.row, end.row),
        left = min(anchor.col, end.col),
        bottom = max(anchor.row, end.row),
        right = max(anchor.col, end.col),
    )
}

/** Inclusive bounds of a block of cells. */
public data class CellBounds(public val top: Int, public val left: Int, public val bottom: Int, public val right: Int) {
    /** Number of rows. */
    public val rows: Int get() = bottom - top + 1

    /** Number of columns. */
    public val cols: Int get() = right - left + 1

    /** Whether [cell] lies inside. */
    public operator fun contains(cell: GridCell): Boolean = cell.row in top..bottom && cell.col in left..right
}

/** A side of a selected block, reported for border cells (`data-range-edge`). */
public enum class CellEdge { Top, Right, Bottom, Left }

/** Why a cell range changed. */
public enum class CellRangeReason : ChangeReason {
    ListNavigation,
    ItemPress,
    Drag,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Rendering state of a single cell: selected (inside a real range) and the block sides it touches. */
public data class CellRangeCellState(public val selected: Boolean, public val edges: Set<CellEdge>)

/** The sides of [bounds] the [cell] lies on (empty when outside). */
public fun cellRangeEdges(bounds: CellBounds, cell: GridCell): Set<CellEdge> {
    if (cell !in bounds) return emptySet()
    return buildSet {
        if (cell.row == bounds.top) add(CellEdge.Top)
        if (cell.col == bounds.right) add(CellEdge.Right)
        if (cell.row == bounds.bottom) add(CellEdge.Bottom)
        if (cell.col == bounds.left) add(CellEdge.Left)
    }
}

/** Default English announcement for a selected block, e.g. `2 rows by 3 columns selected`. */
public fun cellRangeMessage(bounds: CellBounds): String {
    if (bounds.rows == 1 && bounds.cols == 1) return "1 cell selected"
    val r = if (bounds.rows == 1) "1 row" else "${bounds.rows} rows"
    val c = if (bounds.cols == 1) "1 column" else "${bounds.cols} columns"
    return "$r by $c selected"
}

private fun stateOf(range: CellRange?, cell: GridCell): CellRangeCellState {
    if (range == null) return CellRangeCellState(false, emptySet())
    val b = range.bounds()
    return CellRangeCellState(cell in b, cellRangeEdges(b, cell))
}

/**
 * `byCellRange`: the cells whose rendering (selected flag or border sides) changes when the range goes from
 * [previous] to [next]; only cells that join, leave or move along the range's sides are returned.
 */
public fun byCellRange(previous: CellRange?, next: CellRange?): List<GridCell> {
    if (previous == next) return emptyList()
    val cells = LinkedHashSet<GridCell>()
    for (b in listOfNotNull(previous?.bounds(), next?.bounds())) {
        for (r in b.top..b.bottom) for (c in b.left..b.right) cells.add(GridCell(r, c))
    }
    return cells.filter { stateOf(previous, it) != stateOf(next, it) }
}

private fun needsQuotes(s: String) = s.any { it == '\t' || it == '\n' || it == '\r' || it == '"' }

/**
 * Converts rows of cells to tab-separated text (rows joined by `\n`). Cells containing tabs, newlines or quotes are
 * quoted (`"` doubled); a row that is a single empty cell is written as `""` so [textToCells] restores it.
 */
public fun cellsToText(rows: List<List<String>>): String = rows.joinToString("\n") { row ->
    if (row.size == 1 && row[0].isEmpty()) {
        "\"\""
    } else {
        row.joinToString("\t") { if (needsQuotes(it)) "\"" + it.replace("\"", "\"\"") + "\"" else it }
    }
}

/**
 * Parses clipboard text (tab-separated cells, `\n` or `\r\n` rows, quoted cells) into rows of cells. A trailing
 * newline does not produce an extra row.
 */
public fun textToCells(text: String): List<List<String>> {
    val rows = ArrayList<MutableList<String>>()
    var row = ArrayList<String>()
    val cell = StringBuilder()
    var inQuotes = false
    var cellQuoted = false
    var i = 0
    var pendingRow = false

    fun endCell() {
        row.add(cell.toString())
        cell.clear()
        cellQuoted = false
    }

    fun endRow() {
        endCell()
        rows.add(row)
        row = ArrayList()
        pendingRow = false
    }
    while (i < text.length) {
        val ch = text[i]
        when {
            inQuotes -> if (ch == '"') {
                if (i + 1 < text.length && text[i + 1] == '"') {
                    cell.append('"')
                    i++
                } else {
                    inQuotes = false
                }
            } else {
                cell.append(ch)
            }
            ch == '"' && cell.isEmpty() && !cellQuoted -> {
                inQuotes = true
                cellQuoted = true
                pendingRow = true
            }
            ch == '\t' -> {
                endCell()
                pendingRow = true
            }
            ch == '\r' && i + 1 < text.length && text[i + 1] == '\n' -> {}
            ch == '\n' || ch == '\r' -> endRow()
            else -> {
                cell.append(ch)
                pendingRow = true
            }
        }
        i++
    }
    if (pendingRow || rows.isEmpty()) endRow()
    return rows
}

/**
 * Kotlin equivalent of `createCellRange`: selects a rectangular block of cells with Shift+arrows, drag, or code,
 * layered on a [GridFocusState] (the active cell is the range anchor; with no range the active cell is the selection).
 *
 * Use [keydown] *instead of* the grid's `keydown`: it handles the range keys, otherwise forwards to the grid and a
 * plain move clears the range. Keys: Shift+Arrow grows/shrinks by one cell, Shift+Ctrl/Cmd+Arrow extends to the grid
 * edge, Shift+Home/End to the row start/end, Shift+Ctrl+Home/End to the first/last cell, Shift+Space selects the rows,
 * Ctrl/Cmd+Space the columns, Ctrl/Cmd+A everything, Escape clears the range. Letters, Enter and plain Space pass
 * through (return `false`).
 *
 * Control with [value] + [onRangeChange] (called first; cancel via [ChangeDetails]) or leave uncontrolled.
 * Keyboard changes set [announcement] (customize with [message]).
 */
public class CellRangeState internal constructor(
    private val grid: GridFocusState,
    private val rows: () -> Int,
    private val cols: () -> Int,
    private val reveal: ((GridCell) -> Unit)? = null,
    private val rtl: () -> Boolean = { false },
    private val value: (() -> CellRange?)? = null,
    private val onRangeChange: ((CellRange?, ChangeDetails<CellRangeReason>) -> Unit)? = null,
    private val message: (CellBounds) -> String = ::cellRangeMessage,
) {
    private var internal: CellRange? = null
    private var dragAnchor: GridCell? = null

    /** The current range, or `null` when only the active cell is selected. */
    public val range: CellRange? get() = value?.invoke() ?: internal

    /** Screen reader text of the last keyboard change, or `null`. */
    public var announcement: String? = null
        private set

    /** Inclusive bounds of the selection: the range, else the active cell, else `null`. */
    public fun bounds(): CellBounds? =
        range?.bounds() ?: grid.active()?.let { CellBounds(it.row, it.col, it.row, it.col) }

    /** Whether [cell] is part of the selection (the active cell counts when there is no range). */
    public fun contains(cell: GridCell): Boolean = bounds()?.contains(cell) == true

    /** Rendering state of [cell] (`cellAttrs`): selected flag and border sides; both empty without a range. */
    public fun cellAttrs(cell: GridCell): CellRangeCellState = stateOf(range, cell)

    /** Replaces the range (clamped to the grid; `null` clears it). Returns whether it changed. Does not move focus. */
    public fun select(next: CellRange?, reason: CellRangeReason = CellRangeReason.Imperative): Boolean =
        write(next?.let(::clamp), reason)

    /** Selects the whole grid. */
    public fun selectAll(reason: CellRangeReason = CellRangeReason.Imperative): Boolean {
        if (rows() <= 0 || cols() <= 0) return false
        return select(CellRange(GridCell(0, 0), GridCell(rows() - 1, cols() - 1)), reason)
    }

    /** Selects rows [from]..[to] completely. */
    public fun selectRows(from: Int, to: Int = from, reason: CellRangeReason = CellRangeReason.Imperative): Boolean =
        select(CellRange(GridCell(from, 0), GridCell(to, cols() - 1)), reason)

    /** Selects columns [from]..[to] completely. */
    public fun selectColumns(from: Int, to: Int = from, reason: CellRangeReason = CellRangeReason.Imperative): Boolean =
        select(CellRange(GridCell(0, from), GridCell(rows() - 1, to)), reason)

    /**
     * Pointer press on [cell]: with [shift] extends from the anchor to [cell]; otherwise activates [cell], clears the
     * range and starts a drag (continue with [dragTo], finish with [endDrag]). Disabled cells are ignored.
     */
    public fun pointerdown(cell: GridCell, shift: Boolean = false) {
        if (shift) {
            val from = range?.anchor ?: grid.active()
            if (from != null) {
                write(CellRange(from, cell).let(::clamp), CellRangeReason.ItemPress)
                reveal?.invoke(cell)
                return
            }
        }
        if (!grid.focus(cell, GridMoveReason.ItemPress, shift)) return
        write(null, CellRangeReason.ItemPress)
        dragAnchor = cell
    }

    /** Pointer moved over [cell] while dragging: the range spans the press cell to [cell]. */
    public fun dragTo(cell: GridCell) {
        val a = dragAnchor ?: return
        reveal?.invoke(cell)
        write(if (a == cell) null else clamp(CellRange(a, cell)), CellRangeReason.Drag)
    }

    /** Ends a drag. */
    public fun endDrag() {
        dragAnchor = null
    }

    /** Handles a key press (see class doc); returns `true` if it was handled. */
    public fun keydown(event: NavEvent): Boolean {
        if (event.defaultPrevented || event.alt) return false
        val active = grid.active() ?: grid.tabStop()
        if (active != null) {
            if (rangeKey(event, active)) return true
        }
        val handled = grid.keydown(event)
        if (handled && range != null) write(null, CellRangeReason.ListNavigation)
        return handled
    }

    private fun rangeKey(event: NavEvent, active: GridCell): Boolean {
        val r = rows()
        val c = cols()
        if (r <= 0 || c <= 0) return false
        val current = range
        val anchor = current?.anchor ?: active
        val end = current?.end ?: active
        when {
            event.key == NavKey.Escape -> {
                if (current == null) return false
                write(null, CellRangeReason.ListNavigation)
                announce(CellBounds(active.row, active.col, active.row, active.col))
                return true
            }
            event.primary && event.isChar('a') -> {
                selectKeyboard(CellRange(GridCell(0, 0), GridCell(r - 1, c - 1)))
                return true
            }
            event.key == NavKey.Space && event.shift && !event.primary -> {
                val b = bounds() ?: return false
                selectKeyboard(CellRange(GridCell(b.top, 0), GridCell(b.bottom, c - 1)))
                return true
            }
            event.key == NavKey.Space && event.primary -> {
                val b = bounds() ?: return false
                selectKeyboard(CellRange(GridCell(0, b.left), GridCell(r - 1, b.right)))
                return true
            }
        }
        if (!event.shift) return false
        val flip = if (rtl()) -1 else 1
        val target = when (event.key) {
            NavKey.ArrowUp -> GridCell(if (event.primary) 0 else end.row - 1, end.col)
            NavKey.ArrowDown -> GridCell(if (event.primary) r - 1 else end.row + 1, end.col)
            NavKey.ArrowLeft -> GridCell(end.row, if (event.primary) (if (flip > 0) 0 else c - 1) else end.col - flip)
            NavKey.ArrowRight -> GridCell(end.row, if (event.primary) (if (flip > 0) c - 1 else 0) else end.col + flip)
            NavKey.Home -> if (event.primary) GridCell(0, 0) else GridCell(end.row, 0)
            NavKey.End -> if (event.primary) GridCell(r - 1, c - 1) else GridCell(end.row, c - 1)
            else -> return false
        }
        val clamped = GridCell(target.row.coerceIn(0, r - 1), target.col.coerceIn(0, c - 1))
        selectKeyboard(CellRange(anchor, clamped), reveal = clamped)
        return true
    }

    private fun selectKeyboard(next: CellRange, reveal: GridCell? = null) {
        if (reveal != null) this.reveal?.invoke(reveal)
        val normalized = if (next.anchor == next.end) null else next
        write(normalized, CellRangeReason.ListNavigation)
        announce(next.bounds())
    }

    private fun announce(b: CellBounds) {
        announcement = message(b)
    }

    /** The selection as tab-separated text (`range.text`): [read] supplies the text of each cell. */
    public fun text(read: (GridCell) -> String): String {
        val b = bounds() ?: return ""
        return cellsToText((b.top..b.bottom).map { r -> (b.left..b.right).map { cc -> read(GridCell(r, cc)) } })
    }

    /**
     * Distributes pasted [text] over the grid starting at the selection's top-left cell, clipped at the grid edges;
     * [write] is called for every target cell. Returns the number of cells written.
     */
    public fun paste(text: String, write: (GridCell, String) -> Unit): Int {
        val b = bounds() ?: return 0
        var n = 0
        textToCells(text).forEachIndexed { dr, line ->
            line.forEachIndexed { dc, v ->
                val cell = GridCell(b.top + dr, b.left + dc)
                if (cell.row < rows() && cell.col < cols()) {
                    write(cell, v)
                    n++
                }
            }
        }
        return n
    }

    private fun clamp(r: CellRange): CellRange {
        fun cell(g: GridCell) = GridCell(g.row.coerceIn(0, max(rows() - 1, 0)), g.col.coerceIn(0, max(cols() - 1, 0)))
        return CellRange(cell(r.anchor), cell(r.end))
    }

    private fun write(next: CellRange?, reason: CellRangeReason): Boolean {
        if (next == range) return false
        val details = ChangeDetails(reason, sourceOf(reason))
        onRangeChange?.invoke(next, details)
        if (details.canceled) return false
        if (value == null) internal = next
        return true
    }

    private fun sourceOf(reason: CellRangeReason) = when (reason) {
        CellRangeReason.ListNavigation -> ChangeSource.Keyboard
        CellRangeReason.ItemPress, CellRangeReason.Drag -> ChangeSource.Mouse
        CellRangeReason.Imperative -> ChangeSource.Programmatic
    }
}

/** Kotlin equivalent of `createCellRange(...)`. */
public fun createCellRange(
    grid: GridFocusState,
    rows: () -> Int,
    cols: () -> Int,
    reveal: ((GridCell) -> Unit)? = null,
    rtl: () -> Boolean = { false },
    value: (() -> CellRange?)? = null,
    onRangeChange: ((CellRange?, ChangeDetails<CellRangeReason>) -> Unit)? = null,
    message: (CellBounds) -> String = ::cellRangeMessage,
): CellRangeState = CellRangeState(grid, rows, cols, reveal, rtl, value, onRangeChange, message)
