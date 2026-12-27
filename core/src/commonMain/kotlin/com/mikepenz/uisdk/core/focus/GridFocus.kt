package com.mikepenz.uisdk.core.focus

import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.max

/** Why the active grid cell changed (ui-sdk `onMove` reasons). */
public enum class GridMoveReason : ChangeReason {
    ListNavigation,
    ItemPress,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Details of a grid move: the cell left (`null` on first entry), the reason and whether Shift was held. */
public class GridMove(
    public val cell: GridCell,
    public val from: GridCell?,
    public val reason: GridMoveReason,
    public val shift: Boolean,
)

/**
 * Pure key -> next cell rule of `createGridFocus`.
 *
 * Arrows move one cell (Left/Right swap in [rtl]) and jump over [disabled] cells; Home/End go to the row's first/last
 * enabled cell, Ctrl/Cmd+Home/End to the grid's first/last enabled cell, PageUp/PageDown by [pageSize] rows in the same
 * column. Returns `null` when the key is not handled (Alt, arrows with Ctrl/Cmd, other keys, `defaultPrevented`) and
 * [from] itself when the key is handled but no enabled target exists.
 */
public fun gridTarget(
    from: GridCell,
    event: NavEvent,
    rows: Int,
    cols: Int,
    rtl: Boolean = false,
    pageSize: Int = 10,
    disabled: (GridCell) -> Boolean = { false },
): GridCell? {
    if (rows <= 0 || cols <= 0 || event.alt || event.defaultPrevented) return null
    fun ok(r: Int, c: Int) = r in 0 until rows && c in 0 until cols && !disabled(GridCell(r, c))

    fun scan(dr: Int, dc: Int): GridCell {
        var r = from.row + dr
        var c = from.col + dc
        while (r in 0 until rows && c in 0 until cols) {
            if (ok(r, c)) return GridCell(r, c)
            r += dr
            c += dc
        }
        return from
    }
    if (event.primary) {
        return when (event.key) {
            NavKey.Home -> (0 until rows).firstNotNullOfOrNull { r -> (0 until cols).firstOrNull { ok(r, it) }?.let { GridCell(r, it) } } ?: from
            NavKey.End -> (rows - 1 downTo 0).firstNotNullOfOrNull { r -> (cols - 1 downTo 0).firstOrNull { ok(r, it) }?.let { GridCell(r, it) } } ?: from
            else -> null
        }
    }
    return when (event.key) {
        NavKey.ArrowUp -> scan(-1, 0)
        NavKey.ArrowDown -> scan(1, 0)
        NavKey.ArrowLeft -> scan(0, if (rtl) 1 else -1)
        NavKey.ArrowRight -> scan(0, if (rtl) -1 else 1)
        NavKey.Home -> (0 until cols).firstOrNull { ok(from.row, it) }?.let { GridCell(from.row, it) } ?: from
        NavKey.End -> (cols - 1 downTo 0).firstOrNull { ok(from.row, it) }?.let { GridCell(from.row, it) } ?: from
        NavKey.PageUp, NavKey.PageDown -> {
            val dir = if (event.key == NavKey.PageUp) -1 else 1
            val target = (from.row + dir * max(1, pageSize)).coerceIn(0, rows - 1)
            var r = target
            while (r != from.row && !ok(r, from.col)) r -= dir
            if (r == from.row) from else GridCell(r, from.col)
        }
        else -> null
    }
}

/**
 * Kotlin equivalent of `createGridFocus`: one tab stop in a grid, moved by row and column (also over cells that are
 * not rendered). Counts include header rows if their cells take focus. [reveal] is called with a target cell before
 * the active cell changes (for virtualized grids); [onMove] after. [onEdge] is called when an arrow or Page key cannot
 * move because nothing enabled lies that way, with the active cell and the key (to turn a month or load a page).
 */
public class GridFocusState internal constructor(
    private val rows: () -> Int,
    private val cols: () -> Int,
    private val pageSize: () -> Int = { 10 },
    private val disabled: (GridCell) -> Boolean = { false },
    private val rtl: () -> Boolean = { false },
    private val reveal: ((GridCell) -> Unit)? = null,
    private val onMove: ((GridMove) -> Unit)? = null,
    initial: GridCell? = null,
    private val onEdge: ((from: GridCell, key: NavKey) -> Unit)? = null,
) {
    private var activeCell: GridCell? = initial

    /** How many rows the grid has now. */
    public val rowCount: Int get() = rows()

    /** How many columns the grid has now. */
    public val colCount: Int get() = cols()

    /** The active cell, or `null` before the first move (`grid.active()`). */
    public fun active(): GridCell? = activeCell

    /** Whether [cell] is the active cell (`isActive`). */
    public fun isActive(cell: GridCell): Boolean = cell == activeCell

    /** The cell holding the single tab stop: the active cell, or the first enabled cell while none is active. */
    public fun tabStop(): GridCell? {
        val a = activeCell
        if (a != null && contains(a) && !disabled(a)) return a
        for (r in 0 until rows()) for (c in 0 until cols()) if (!disabled(GridCell(r, c))) return GridCell(r, c)
        return null
    }

    /** `tabindex` for [cell]: `0` for the tab stop, `-1` otherwise. */
    public fun tabIndex(cell: GridCell): Int = if (cell == tabStop()) 0 else -1

    /** Whether [cell] lies inside the grid. */
    public fun contains(cell: GridCell): Boolean = cell.row in 0 until rows() && cell.col in 0 until cols()

    /** Handles [event]; returns `true` if the key was handled (consume it). */
    public fun keydown(event: NavEvent): Boolean {
        val from = activeCell ?: tabStop() ?: return false
        val target = gridTarget(from, event, rows(), cols(), rtl(), pageSize(), disabled) ?: return false
        if (target != from || activeCell == null) activate(target, GridMoveReason.ListNavigation, event.shift)
        if (target == from && event.key in edgeKeys) onEdge?.invoke(from, event.key)
        return true
    }

    /**
     * Activates [cell]; returns `false` and changes nothing if the cell is disabled or outside the grid.
     * Reason defaults to [GridMoveReason.Imperative].
     */
    public fun focus(cell: GridCell, reason: GridMoveReason = GridMoveReason.Imperative, shift: Boolean = false): Boolean {
        if (!contains(cell) || disabled(cell)) return false
        activate(cell, reason, shift)
        return true
    }

    private val edgeKeys = setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight, NavKey.PageUp, NavKey.PageDown)

    private fun activate(cell: GridCell, reason: GridMoveReason, shift: Boolean) {
        val from = activeCell
        reveal?.invoke(cell)
        activeCell = cell
        onMove?.invoke(GridMove(cell, from, reason, shift))
    }
}

/** Kotlin equivalent of `createGridFocus(...)`. */
public fun createGridFocus(
    rows: () -> Int,
    cols: () -> Int,
    pageSize: () -> Int = { 10 },
    disabled: (GridCell) -> Boolean = { false },
    rtl: () -> Boolean = { false },
    reveal: ((GridCell) -> Unit)? = null,
    onMove: ((GridMove) -> Unit)? = null,
    initial: GridCell? = null,
    onEdge: ((from: GridCell, key: NavKey) -> Unit)? = null,
): GridFocusState = GridFocusState(rows, cols, pageSize, disabled, rtl, reveal, onMove, initial, onEdge)

/**
 * `byCell`: the cells whose rendering changes when the tab stop goes from [previous] to [next] (the cell left and the
 * cell entered). Pass the previous [GridFocusState.tabStop] (not only the previous active cell) so the first move
 * into the grid also refreshes the implicit first-cell tab stop.
 */
public fun byCell(previous: GridCell?, next: GridCell?): List<GridCell> =
    if (previous == next) emptyList() else listOfNotNull(previous, next)
