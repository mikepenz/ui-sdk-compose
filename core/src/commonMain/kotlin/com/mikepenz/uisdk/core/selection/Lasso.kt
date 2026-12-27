package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.SpatialCandidate
import com.mikepenz.uisdk.core.focus.SpatialRect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The rectangle being drawn (pixels from the surface's top-left corner) and the keys it would select now. */
public class LassoDraft<K>(public val rect: SpatialRect, public val keys: List<K>)

/** Default English announcement of the lasso result (`message(count)`). */
public fun lassoMessage(count: Int): String = if (count == 1) "1 item selected" else "$count items selected"

/** Normalized rectangle spanned by two corner points. */
public fun lassoRect(x0: Double, y0: Double, x1: Double, y1: Double): SpatialRect =
    SpatialRect(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1))

/**
 * Kotlin equivalent of `createLasso`: select items touched by a rectangle drawn with the pointer.
 *
 * Protocol (all coordinates in one space, usually relative to the surface): [begin] on press with the item boxes
 * (measured once), [move] on every pointer move, [end] on release, [cancel] on Escape.
 * - A press becomes a rectangle once the pointer traveled [threshold] (3) pixels; below it the press stays a click.
 * - An item is included as soon as the rectangle overlaps it and it is [selectable].
 * - With `additive` (Shift at drag start) the rectangle adds to the selection read at [begin]; otherwise it replaces
 *   it (a rectangle touching nothing clears the selection).
 * - [set] is called once, on release, with reason [SelectionReason.Lasso]; return `false` (or cancel the details) to
 *   refuse. After a drag [consumeClick] returns `true` once, to swallow the click that follows the release.
 */
public class LassoState<K : Any> internal constructor(
    private val selected: () -> List<K>,
    private val set: (List<K>, ChangeDetails<SelectionReason>) -> Boolean,
    private val selectable: (K) -> Boolean = { true },
    private val message: (Int) -> String = ::lassoMessage,
    private val threshold: Double = 3.0,
) {
    private var items: List<SpatialCandidate<K>> = emptyList()
    private var startX = 0.0
    private var startY = 0.0
    private var base: List<K> = emptyList()
    private var pressed = false
    private var swallowClick = false

    /** The current draft, or `null` while no rectangle is drawn. */
    public var draft: LassoDraft<K>? = null
        private set

    /** The screen reader text of the last committed lasso, or `null`. */
    public var announcement: String? = null
        private set

    /** `true` between [begin] and [end]/[cancel]. */
    public val isPressed: Boolean get() = pressed

    /** Starts tracking a press at ([x], [y]); [additive] reads the current selection to add to. */
    public fun begin(x: Double, y: Double, items: List<SpatialCandidate<K>>, additive: Boolean = false) {
        this.items = items
        startX = x
        startY = y
        base = if (additive) selected() else emptyList()
        pressed = true
        draft = null
        announcement = null
        swallowClick = false
    }

    /** Updates the rectangle to ([x], [y]); returns the draft or `null` while below the drag threshold. */
    public fun move(x: Double, y: Double): LassoDraft<K>? {
        if (!pressed) return null
        if (draft == null && abs(x - startX) < threshold && abs(y - startY) < threshold) return null
        val rect = lassoRect(startX, startY, x, y)
        val hit = items.filter { selectable(it.key) && rect.intersects(it.rect) }.map { it.key }
        draft = LassoDraft(rect, hit)
        return draft
    }

    /** Whether [key] is in the selection the rectangle would make now (`touches`). */
    public fun touches(key: K): Boolean = draft?.keys?.contains(key) == true

    /** The selection the draft would produce (base plus touched keys), or `null` without a draft. */
    public fun result(): List<K>? = draft?.let { d -> base + d.keys.filter { it !in base } }

    /** Finishes the drag: commits once through [set]. Returns whether a selection was committed. */
    public fun end(source: ChangeSource = ChangeSource.Mouse): Boolean {
        val next = result()
        val wasDrag = draft != null
        reset()
        swallowClick = wasDrag
        if (next == null) return false
        val details = ChangeDetails(SelectionReason.Lasso, source)
        val accepted = set(next, details) && !details.canceled
        if (accepted) announcement = message(next.size)
        return accepted
    }

    /** Escape: removes the rectangle and keeps the previous selection. */
    public fun cancel() {
        reset()
    }

    /** `true` once after a drag, to swallow the click that follows the release. */
    public fun consumeClick(): Boolean {
        val v = swallowClick
        swallowClick = false
        return v
    }

    private fun reset() {
        pressed = false
        draft = null
        items = emptyList()
    }
}

/** Kotlin equivalent of `createLasso(...)`; connect [set] to [SelectionState.select]. */
public fun <K : Any> createLasso(
    selected: () -> List<K>,
    set: (List<K>, ChangeDetails<SelectionReason>) -> Boolean,
    selectable: (K) -> Boolean = { true },
    message: (Int) -> String = ::lassoMessage,
    threshold: Double = 3.0,
): LassoState<K> = LassoState(selected, set, selectable, message, threshold)
