package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.focus.GridFocusHandle
import com.mikepenz.uisdk.compose.focus.focusTargetItem
import com.mikepenz.uisdk.compose.focus.trackEntry
import com.mikepenz.uisdk.compose.move.Observable
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.platform.Politeness
import com.mikepenz.uisdk.core.selection.CellBounds
import com.mikepenz.uisdk.core.selection.CellRange
import com.mikepenz.uisdk.core.selection.CellRangeCellState
import com.mikepenz.uisdk.core.selection.CellRangeReason
import com.mikepenz.uisdk.core.selection.CellRangeState
import com.mikepenz.uisdk.core.selection.createCellRange

/**
 * The Compose side of ui-sdk `createCellRange`: a rectangular block of cells on top of a [GridFocusHandle], selected
 * with Shift+arrows, a drag, Shift-click or code. Use [cellRangeGroup] and [cellRangeItem] instead of the grid's own
 * `gridFocusGroup` and `gridFocusItem`.
 */
@Stable
public class CellRangeHandle internal constructor(private val grid: GridFocusHandle) {
    internal lateinit var core: CellRangeState
    private val obs = Observable()
    internal val cells = HashMap<GridCell, Rect>()

    private fun <T> track(block: () -> T): T = obs.track(block)

    /** The block, or `null` when only the active cell is selected. Observable. */
    public val range: CellRange? get() = obs.observe { core.range }

    /** The rows and columns selected (the active cell alone without a range), or `null` before the first move. Observable. */
    public val bounds: CellBounds? get() = grid.active.let { obs.observe { core.bounds() } }

    /** Whether [cell] is selected. Observable. */
    public fun contains(cell: GridCell): Boolean = bounds?.contains(cell) == true

    /** The selected flag and border sides of [cell], for styling a block (both empty without a range). Observable. */
    public fun cellState(cell: GridCell): CellRangeCellState = obs.observe { core.cellAttrs(cell) }

    /** Selects [range], or the active cell alone with `null`. Returns whether it changed. */
    public fun select(range: CellRange?): Boolean = track { core.select(range) }

    /** Selects every cell. */
    public fun selectAll(): Boolean = track { core.selectAll() }

    /** Selects the whole rows [from]..[to]. */
    public fun selectRows(from: Int, to: Int = from): Boolean = track { core.selectRows(from, to) }

    /** Selects the whole columns [from]..[to]. */
    public fun selectColumns(from: Int, to: Int = from): Boolean = track { core.selectColumns(from, to) }

    /** The selection as tab-separated text, read cell by cell, ready for the clipboard. */
    public fun text(read: (GridCell) -> String): String = core.text(read)

    /** Distributes pasted tab-separated [text] from the selection's top left cell; returns the number of cells written. */
    public fun paste(text: String, write: (GridCell, String) -> Unit): Int = core.paste(text, write)

    /** Handles [event]: the range keys, else the grid's. Returns whether it did (consume it). */
    public fun keydown(event: NavEvent): Boolean {
        val handled = track { core.keydown(event) }
        if (handled) grid.follow()
        return handled
    }

    internal fun press(cell: GridCell, shift: Boolean) {
        track { core.pointerdown(cell, shift) }
        grid.follow()
    }

    internal fun dragOver(position: Offset) {
        val cell = cells.entries.firstOrNull { it.value.contains(position) }?.key ?: return
        track { core.dragTo(cell) }
    }

    internal fun endDrag() = core.endDrag()

    internal val gridController: GridFocusHandle get() = grid
}

/**
 * Creates a [CellRangeHandle] over [grid]. Controlled by a non-null [value] (`Controlled(null)` is no range, see [Controlled]):
 * [onValueChange] hears the new range with the reason and may `details.cancel()` it. [reveal] shows a cell the range
 * grows to that may not be composed; keyboard changes are announced with [message] through [announce] (default: the
 * nearest `AnnouncerHost`).
 */
@Composable
public fun rememberCellRange(
    grid: GridFocusHandle,
    value: Controlled<CellRange?>? = null,
    defaultValue: CellRange? = null,
    onValueChange: ((CellRange?, ChangeDetails<CellRangeReason>) -> Unit)? = null,
    reveal: ((GridCell) -> Unit)? = null,
    message: ((CellBounds) -> String)? = null,
    announce: ((String) -> Unit)? = null,
): CellRangeHandle {
    val announcer = LocalAnnouncer.current
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    val latestReveal by rememberUpdatedState(reveal)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.cellRangeMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Polite); Unit } })
    val rtl by rememberUpdatedState(LocalLayoutDirection.current == LayoutDirection.Rtl)
    val reporter = rememberChangeReporter()
    var internal by remember(grid) { mutableStateOf(defaultValue) }
    val handle = remember(grid) {
        val created = CellRangeHandle(grid)
        fun current(): CellRange? = latestValue.let { if (it != null) it.value else internal }
        created.core = createCellRange(
            grid = grid.state,
            rows = { grid.state.rowCount },
            cols = { grid.state.colCount },
            reveal = { latestReveal?.invoke(it) },
            rtl = { rtl },
            value = { current() },
            onRangeChange = { next, details ->
                latestChange?.invoke(next, details)
                if (!details.canceled) {
                    reporter.reportValue(
                        next = next,
                        current = ::current,
                        details = details,
                        ask = { restored, again -> latestChange?.invoke(restored, again) },
                        write = { restored -> if (latestValue == null) internal = restored },
                    )
                    if (latestValue == null) internal = next
                }
            },
            message = { latestMessage(it).also { text -> latestAnnounce?.invoke(text) } },
        )
        created
    }
    return handle
}

/** The container of a cell range grid: a focus group handling the range keys and the grid's navigation keys. */
public fun Modifier.cellRangeGroup(handle: CellRangeHandle): Modifier =
    trackEntry(handle.gridController.targets).focusGroup().onPreviewNavKey { handle.keydown(it) }

/**
 * One cell of the grid: the grid's focus item that also selects blocks. A press activates it, a drag over other cells
 * stretches the block, Shift-press stretches it to this cell. Semantics report whether it is selected.
 */
public fun Modifier.cellRangeItem(handle: CellRangeHandle, cell: GridCell): Modifier = composed {
    val grid = handle.gridController
    val origin = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(handle, cell) { onDispose { handle.cells.remove(cell) } }
    val selected = handle.contains(cell)
    Modifier
        .onGloballyPositioned {
            origin.value = it.positionInRoot()
            handle.cells[cell] = Rect(origin.value, it.size.toSize())
        }
        .focusTargetItem(
            targets = grid.targets,
            key = cell,
            tabStop = grid.tabStop == cell,
            disabled = grid.isDisabled(cell),
            onFocused = { grid.remember(cell) },
            onPress = {},
        )
        .semantics { this.selected = selected }
        .pointerInput(handle, cell) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (grid.isDisabled(cell)) return@awaitEachGesture
                val shift = currentEvent.keyboardModifiers.isShiftPressed
                handle.press(cell, shift)
                // A finger scrolls; only a mouse or pen drags out a block.
                if (shift || down.type == PointerType.Touch) return@awaitEachGesture handle.endDrag()
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    handle.dragOver(origin.value + change.position)
                    if (change.changedToUp() || !change.pressed) break
                }
                handle.endDrag()
            }
        }
}
