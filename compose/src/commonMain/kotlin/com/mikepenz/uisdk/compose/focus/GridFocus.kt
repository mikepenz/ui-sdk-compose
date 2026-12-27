package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.GridFocusState
import com.mikepenz.uisdk.core.focus.GridMove
import com.mikepenz.uisdk.core.focus.GridMoveReason
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.createGridFocus

/**
 * Compose binding of `createGridFocus`: one tab stop in a grid, moved by row and column with real Compose focus.
 * Create it with [rememberGridFocus], apply [gridFocusGroup] to the grid and [gridFocusItem] to each cell.
 */
public class GridFocusHandle internal constructor(
    /** The core behavior. Mutate through the handle to keep Compose in sync. */
    public val state: GridFocusState,
    internal val targets: FocusTargets<GridCell>,
    private val disabled: (GridCell) -> Boolean,
) {
    private var version by mutableIntStateOf(0)
    private var lastSignature: Signature? = null

    private data class Signature(val tabStop: GridCell?, val disabledMounted: Set<GridCell>)

    /**
     * Called once per composition of the owner, after the latest `disabled` is in place. The predicate is a plain
     * lambda (callers allocate fresh ones every recomposition), so what it answers is compared instead: only when the
     * tab stop or the disabled flag of a composed cell really changed are readers (the cells) invalidated.
     */
    internal fun refresh() {
        val signature = Signature(
            tabStop = state.tabStop(),
            disabledMounted = targets.mountedKeys().filterTo(HashSet()) { disabled(it) },
        )
        val last = lastSignature
        lastSignature = signature
        if (last != null && last != signature) version++
    }

    /** The cell holding the single tab stop (snapshot state), or `null` for an empty grid. */
    public val tabStop: GridCell?
        get() {
            @Suppress("UNUSED_EXPRESSION")
            version
            return state.tabStop()
        }

    /** The active cell (last moved to), or `null` before the first move (snapshot state). */
    public val active: GridCell?
        get() {
            @Suppress("UNUSED_EXPRESSION")
            version
            return state.active()
        }

    /** Whether [cell] is flagged disabled (skipped by moves, exposed as disabled to accessibility). */
    public fun isDisabled(cell: GridCell): Boolean {
        @Suppress("UNUSED_EXPRESSION")
        version
        return disabled(cell)
    }

    /** The cell whose item holds focus now (snapshot state), or `null`. */
    public val focusedCell: GridCell? get() = targets.focusedKey

    /**
     * Activates [cell] and focuses it once it is composed (scrolling it in first via `reveal`). Returns `false` and
     * does nothing for disabled or out-of-range cells.
     */
    public fun focus(cell: GridCell, reason: GridMoveReason = GridMoveReason.Imperative, shift: Boolean = false): Boolean {
        val ok = state.focus(cell, reason, shift)
        version++
        if (ok) targets.request(cell)
        return ok
    }

    /** Handles [event] (arrows, Home/End with row/grid scope, PageUp/PageDown); returns `true` if handled (consume it). */
    public fun keydown(event: NavEvent): Boolean {
        val handled = state.keydown(event)
        version++
        if (handled) state.active()?.let { targets.request(it) }
        return handled
    }

    /** For behaviors that move the active cell through [state] themselves: recomposes and follows with focus. */
    internal fun follow() {
        version++
        state.active()?.let { if (focusedCell != it) targets.request(it) }
    }

    internal fun remember(cell: GridCell) {
        if (state.active() != cell) {
            state.focus(cell, GridMoveReason.ItemPress)
            version++
        }
    }
}

/**
 * Creates a [GridFocusHandle] over a `rows` x `cols` grid (counts include header cells that take focus; cells
 * need not be composed). [reveal] receives the target cell before focus is requested on a cell that is not composed,
 * to scroll it into view, also when Tab enters the grid while the tab stop is off screen (see [gridFocusItem]).
 * [onMove] runs after each active-cell change. [onEdge] runs when an arrow or Page key cannot move because nothing
 * enabled lies that way, with the active cell and the key: turn the month or load the next page there, then
 * [GridFocusHandle.focus] the cell to go to. The key is consumed either way.
 */
@Composable
public fun rememberGridFocus(
    rows: Int,
    cols: Int,
    pageSize: Int = 10,
    disabled: (GridCell) -> Boolean = { false },
    rtl: Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl,
    onMove: ((GridMove) -> Unit)? = null,
    initial: GridCell? = null,
    onEdge: ((from: GridCell, key: NavKey) -> Unit)? = null,
    reveal: (suspend (GridCell) -> Unit)? = null,
): GridFocusHandle {
    val rowsNow by rememberUpdatedState(rows)
    val colsNow by rememberUpdatedState(cols)
    val pageNow by rememberUpdatedState(pageSize)
    val rtlNow by rememberUpdatedState(rtl)
    // Lambdas are held outside snapshot state: callers allocate fresh ones every recomposition (see LatestRef).
    val disabledNow = rememberLatestRef(disabled)
    val onMoveNow = rememberLatestRef(onMove)
    val revealNow = rememberLatestRef(reveal)
    val onEdgeNow = rememberLatestRef(onEdge)
    val scope = rememberCoroutineScope()
    val controller = remember {
        val state = createGridFocus(
            rows = { rowsNow },
            cols = { colsNow },
            pageSize = { pageNow },
            disabled = { disabledNow.value(it) },
            rtl = { rtlNow },
            onMove = { onMoveNow.value?.invoke(it) },
            initial = initial,
            onEdge = { from, key -> onEdgeNow.value?.invoke(from, key) },
        )
        val targets = FocusTargets<GridCell>(scope) { revealNow.value }
        targets.singleStop = SingleStop(
            stop = state::tabStop,
            candidates = { placed ->
                placed.filter { state.contains(it) && !disabledNow.value(it) }.sortedWith(compareBy({ it.row }, { it.col }))
            },
        )
        GridFocusHandle(state = state, targets = targets, disabled = { disabledNow.value(it) })
    }
    controller.refresh()
    return controller
}

/** The container of a grid: a focus group that handles arrows, Home/End, Ctrl/Cmd+Home/End and PageUp/PageDown. */
@Composable
public fun Modifier.gridFocusGroup(handle: GridFocusHandle): Modifier =
    trackEntry(handle.targets).focusGroup().onPreviewNavKey { handle.keydown(it) }

/**
 * One cell of a grid: focusable only while it is the grid's tab stop, takes focus on press and makes itself the active
 * cell when focused. Cells keep their place when they leave composition. Tab still enters the grid while the stop is off
 * screen, like [rovingFocusItem]: a cell on screen takes focus, passing it on to the revealed stop if there is a
 * `reveal`, else becoming the active cell.
 */
@Composable
public fun Modifier.gridFocusItem(handle: GridFocusHandle, cell: GridCell): Modifier =
    focusTargetItem(
        targets = handle.targets,
        key = cell,
        tabStop = handle.tabStop == cell,
        disabled = handle.isDisabled(cell),
        onFocused = { handle.remember(cell) },
        onPress = { handle.focus(cell, GridMoveReason.ItemPress) },
    )
