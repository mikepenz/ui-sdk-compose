package com.mikepenz.uisdk.core.history

import com.mikepenz.uisdk.core.platform.monotonicMillis
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Default number of undo steps kept by [UndoStack]. */
public const val DEFAULT_UNDO_LIMIT: Int = 100

/** Default pause (ms) after which a grouped edit starts a new [UndoStack] entry. */
public val DEFAULT_UNDO_GROUP_DELAY: Duration = 500.milliseconds

/**
 * Snapshot-based undo/redo for one component (ui-sdk `createUndoStack`). It stores whole states; `undo()`/`redo()`
 * return the state to display (or `null`) and never touch your state themselves.
 *
 * Grouping ("undo for typing"): consecutive [record] calls with the same non-null `group`, each less than
 * [groupDelay] ms after the previous one, merge into a single entry until [seal] (e.g. the caret moved) or an
 * undo/redo/reset ends the group. [limit] caps the number of undo steps. The clock is injected for tests.
 *
 * The defaults are [DEFAULT_UNDO_LIMIT] and [DEFAULT_UNDO_GROUP_DELAY_MS]. Recording a state equal to the current one is
 * ignored.
 */
public class UndoStack<T>(
    initial: T,
    private val limit: Int = DEFAULT_UNDO_LIMIT,
    private val groupDelay: Duration = DEFAULT_UNDO_GROUP_DELAY,
    private val clock: () -> Long = ::monotonicMillis,
) {
    private val entries = ArrayList<T>().apply { add(initial) }
    private var index = 0
    private var openGroup: String? = null
    private var lastTime = 0L

    init {
        require(limit >= 0) { "limit must be >= 0" }
    }

    /** The current state (what the last [record], [undo], [redo] or [reset] left active). */
    public val current: T get() = entries[index]

    /** Number of undo steps available. */
    public val undoDepth: Int get() = index

    /** Number of redo steps available. */
    public val redoDepth: Int get() = entries.size - 1 - index

    /**
     * Records [state] as the result of an edit. Edits in the same [group] merge while gaps stay under the group delay;
     * [time] defaults to the clock. Recording after an undo discards the redo branch.
     */
    public fun record(state: T, group: String? = null, time: Long = clock()) {
        if (state == entries[index]) {
            lastTime = time
            return
        }
        val merge = group != null && openGroup == group && index > 0 && time - lastTime < groupDelay.inWholeMilliseconds
        while (entries.size > index + 1) entries.removeAt(entries.lastIndex)
        if (merge) {
            entries[index] = state
        } else {
            entries.add(state)
            index++
            while (index > limit && entries.size > 1) {
                entries.removeAt(0)
                index--
            }
        }
        openGroup = group
        lastTime = time
    }

    /** Ends the open group so the next [record] starts a new entry. */
    public fun seal() {
        openGroup = null
    }

    /** Whether [undo] has a state to return. */
    public fun canUndo(): Boolean = index > 0

    /** Whether [redo] has a state to return. */
    public fun canRedo(): Boolean = index < entries.size - 1

    /** Steps back and returns the state to show, or `null` when there is nothing to undo. */
    public fun undo(): T? {
        openGroup = null
        if (!canUndo()) return null
        index--
        return entries[index]
    }

    /** Steps forward and returns the state to show, or `null` when there is nothing to redo. */
    public fun redo(): T? {
        openGroup = null
        if (!canRedo()) return null
        index++
        return entries[index]
    }

    /** Rewrites every stored state (e.g. to remap ids after a refactor). */
    public fun map(transform: (T) -> T) {
        for (i in entries.indices) entries[i] = transform(entries[i])
    }

    /** Restarts from [state], dropping all history. */
    public fun reset(state: T) {
        entries.clear()
        entries.add(state)
        index = 0
        openGroup = null
    }
}

/** Creates an [UndoStack] starting at [initial] (ui-sdk `createUndoStack`). */
public fun <T> createUndoStack(
    initial: T,
    limit: Int = DEFAULT_UNDO_LIMIT,
    groupDelay: Duration = DEFAULT_UNDO_GROUP_DELAY,
    clock: () -> Long = ::monotonicMillis,
): UndoStack<T> = UndoStack(initial, limit, groupDelay, clock)
