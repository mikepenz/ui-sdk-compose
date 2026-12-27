package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.drag.dragThreshold
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.clampTo
import com.mikepenz.uisdk.core.geometry.formatNumber
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.round

/** A line to draw while a drag is pulled onto something: from ([x1], [y1]) to ([x2], [y2]) in the units positions use. */
public data class SnapGuide(val x1: Double, val y1: Double, val x2: Double, val y2: Double)

/** Why positions changed (ui-sdk `MoveReason`). */
public enum class MoveReason(override val id: String) : ChangeReason {
    /** A pointer dropped the item. */
    Drag("drag"),

    /** An arrow key nudged it: with Alt, unless the element takes plain arrows ([MoveKeys]). */
    MoveKey("move-key"),

    /** Your code called [MoveState.moveTo] or [MoveState.moveBy]. */
    Imperative("imperative"),
}

/** Which arrow presses nudge a movable item. Shift takes the large step with either. */
public enum class MoveKeys {
    /** Alt with an arrow (the default): plain arrows are left to the app and to what is inside the item. */
    AltArrows,

    /**
     * Plain arrows, for an element whose only use for them is to move, such as a divider. An arrow along an axis the
     * item's bounds lock (equal minimum and maximum) is left alone.
     */
    Arrows,
}

/** The drag in progress (ui-sdk `MoveDraft`): the [keys] being moved, how far they went ([dx], [dy]) and the [guides] a snap shows. */
public data class MoveDraft(
    val keys: List<String>,
    val dx: Double,
    val dy: Double,
    val guides: List<SnapGuide> = emptyList(),
)

/** A box positions must stay inside, for the item's top left corner. */
public data class MoveBounds(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

/** The offset a snap returns, with the guides to show while it holds. */
public data class MoveSnapResult(val dx: Double, val dy: Double, val guides: List<SnapGuide> = emptyList())

/** What a snap callback knows about the drag: the [keys] moved and the pointer [event]. */
public class MoveSnapContext(public val keys: List<String>, public val event: PointerInput)

/** What [MoveOptions.message] receives: the [keys] that moved, the first item's [label] and its new position [at]. */
public data class MoveMessage(val keys: List<String>, val label: String, val at: Point)

/** The default English wording (ui-sdk `moveMessage`), like "Lemon moved to 108, 96.". */
public fun moveMessage(message: MoveMessage): String =
    if (message.keys.size > 1) {
        "${message.keys.size} items moved."
    } else {
        "${message.label} moved to ${formatNumber(message.at.x)}, ${formatNumber(message.at.y)}."
    }

/**
 * The options of [MoveState] (ui-sdk `createMove` options).
 *
 * @param set asks for new positions and returns whether they went through.
 * @param group the keys that move together with the one pressed. Defaults to that one key.
 * @param grid the grid a dropped position lands on; `0` or less leaves it where it was dropped. Defaults to whole units.
 * @param step how far an arrow key nudges. Defaults to one [grid] cell, or one unit without a grid.
 * @param largeStep how far an arrow key with Shift nudges. Defaults to ten steps.
 * @param scale how many screen pixels one unit takes, so a drag follows the pointer on a zoomed surface.
 * @param bounds keeps positions inside a box (the item's top left corner).
 * @param snap changes how far a drag moves its items on every step, to pull them onto something near.
 * @param onDraftChange follows a drag from outside: as it starts, on every step and with null when it ends, before a drop commits.
 * @param disabled whether an item can't be moved; it stays behind when its group moves.
 * @param label the item's name. Defaults to its key.
 * @param message the text screen readers hear after a move.
 * @param announce receives each announcement.
 */
public class MoveOptions(
    public val set: (Map<String, Point>, ChangeDetails<MoveReason>) -> Boolean,
    public val group: (String) -> List<String> = { listOf(it) },
    public val grid: () -> Double = { 1.0 },
    public val step: () -> Double = { grid().let { if (it > 0.0) it else 1.0 } },
    public val largeStep: (() -> Double)? = null,
    public val scale: () -> Double = { 1.0 },
    public val bounds: (String) -> MoveBounds? = { null },
    public val snap: ((dx: Double, dy: Double, MoveSnapContext) -> MoveSnapResult)? = null,
    public val onDraftChange: (MoveDraft?, PointerInput?) -> Unit = { _, _ -> },
    public val disabled: (String) -> Boolean = { false },
    public val label: (String) -> String? = { null },
    public val message: (MoveMessage) -> String = ::moveMessage,
    public val announce: (String) -> Unit = {},
)

internal fun snapToStep(value: Double, step: Double): Double = if (step <= 0.0) value else round(value / step) * step

/**
 * Drags items anywhere on a surface, or nudges them with the keyboard (ui-sdk `createMove`). Keeps each item's
 * position in [positions]; a drag shows in [draft] and the owner hears about the new positions once, on drop.
 */
public class MoveState internal constructor(initial: Map<String, Point>, private val options: MoveOptions) {
    /** Every item's committed position. */
    public var positions: Map<String, Point> = initial
        private set

    /** The drag in progress, or null. */
    public var draft: MoveDraft? = null
        private set

    private var session: DragSession? = null
    private var pointerKind = PointerKind.Mouse

    /** Replaces the committed positions, like when the owner resets a layout. */
    public fun updatePositions(next: Map<String, Point>) {
        positions = next
    }

    /** Whether a pointer is dragging the item (ui-sdk `move.dragging`). */
    public fun dragging(key: String): Boolean = draft?.keys?.contains(key) == true

    /** The drag offset of an item in position units while it is dragged, or null at rest (ui-sdk `move.style`). */
    public fun offsetOf(key: String): Point? = draft?.takeIf { key in it.keys }?.let { Point(it.dx, it.dy) }

    /** The item's position as it shows now: committed plus the drag offset. */
    public fun positionOf(key: String): Point? {
        val base = positions[key] ?: return null
        val offset = offsetOf(key) ?: return base
        return Point(base.x + offset.x, base.y + offset.y)
    }

    private fun groupOf(key: String): List<String> =
        (options.group(key) + key).distinct().filter { it in positions && (it == key || !options.disabled(it)) }

    private fun clampToBounds(key: String, p: Point): Point {
        val b = options.bounds(key) ?: return p
        return Point(clampTo(p.x, b.minX, b.maxX), clampTo(p.y, b.minY, b.maxY))
    }

    private fun locked(key: String, horizontal: Boolean): Boolean {
        val b = options.bounds(key) ?: return false
        return if (horizontal) b.minX >= b.maxX else b.minY >= b.maxY
    }

    private fun applyDelta(keys: List<String>, dx: Double, dy: Double, snap: Boolean): Map<String, Point> {
        val grid = options.grid()
        val next = positions.toMutableMap()
        for (key in keys) {
            val p = positions[key] ?: continue
            val moved = Point(p.x + dx, p.y + dy)
            next[key] = clampToBounds(key, if (snap) Point(snapToStep(moved.x, grid), snapToStep(moved.y, grid)) else moved)
        }
        return next
    }

    private fun commit(next: Map<String, Point>, keys: List<String>, reason: MoveReason, source: ChangeSource): Boolean {
        if (next == positions) return false
        val details = ChangeDetails(reason, source)
        if (!options.set(next, details) || details.canceled) return false
        positions = next
        val first = keys.firstOrNull() ?: return true
        val at = next[first] ?: return true
        options.announce(options.message(MoveMessage(keys, options.label(first) ?: first, at)))
        return true
    }

    /** Moves one item to [point] (clamped to its bounds) with reason `imperative`. Returns whether its position changed. */
    public fun moveTo(key: String, point: Point): Boolean {
        if (key !in positions) return false
        val next = positions.toMutableMap().also { it[key] = clampToBounds(key, point) }
        return commit(next, listOf(key), MoveReason.Imperative, ChangeSource.Programmatic)
    }

    /** Moves items by an offset in one change with reason `imperative`. Returns whether a position changed. */
    public fun moveBy(keys: List<String>, dx: Double, dy: Double): Boolean {
        val known = keys.filter { it in positions }
        return commit(applyDelta(known, dx, dy, snap = false), known, MoveReason.Imperative, ChangeSource.Programmatic)
    }

    /**
     * Nudges the item and its group on an arrow of [keys] (Alt with an arrow by default): one `step`, or one `largeStep`
     * with Shift. Returns whether it handled the key; other keys and modifiers are left to the app.
     */
    public fun keydown(input: KeyInput, key: String, keys: MoveKeys = MoveKeys.AltArrows): Boolean {
        if (input.alt != (keys == MoveKeys.AltArrows) || input.ctrl || input.meta) return false
        val (ux, uy) = when (input.key) {
            "ArrowLeft" -> -1.0 to 0.0
            "ArrowRight" -> 1.0 to 0.0
            "ArrowUp" -> 0.0 to -1.0
            "ArrowDown" -> 0.0 to 1.0
            else -> return false
        }
        if (key !in positions || options.disabled(key)) return false
        if (keys == MoveKeys.Arrows && locked(key, horizontal = ux != 0.0)) return false
        val distance = if (input.shift) options.largeStep?.invoke() ?: (options.step() * 10) else options.step()
        val group = groupOf(key)
        commit(applyDelta(group, ux * distance, uy * distance, snap = false), group, MoveReason.MoveKey, ChangeSource.Keyboard)
        return true
    }

    /**
     * A press on the item [key]. Returns the [DragSession] to feed the pointer's later events to, or null when the press
     * doesn't start a drag. It becomes a drag once the pointer travels [dragThreshold]; Escape puts everything back.
     */
    public fun pointerDown(down: PointerInput, key: String): DragSession? {
        if (down.button != 0 || down.defaultPrevented || key !in positions || options.disabled(key)) return null
        session?.stop()
        pointerKind = down.kind
        var keys: List<String> = emptyList()
        val s = bindDrag(
            down,
            DragOptions(
                threshold = dragThreshold,
                cancelOnEscape = true,
                onStart = {
                    keys = groupOf(key)
                    true
                },
                onMove = { sample ->
                    val scale = options.scale().takeIf { it > 0.0 } ?: 1.0
                    var dx = (sample.x - down.x) / scale
                    var dy = (sample.y - down.y) / scale
                    var guides = emptyList<SnapGuide>()
                    options.snap?.let { snap ->
                        val r = snap(dx, dy, MoveSnapContext(keys, sample.event))
                        dx = r.dx
                        dy = r.dy
                        guides = r.guides
                    }
                    val d = MoveDraft(keys, dx, dy, guides)
                    draft = d
                    options.onDraftChange(d, sample.event)
                },
                onEnd = { event, canceled ->
                    val d = draft
                    draft = null
                    session = null
                    if (d != null) options.onDraftChange(null, event)
                    if (!canceled && d != null) {
                        commit(applyDelta(d.keys, d.dx, d.dy, snap = true), d.keys, MoveReason.Drag, pointerKind.toChangeSource())
                    }
                },
            ),
        )
        session = s
        return s
    }

    /** Ends a drag in progress and puts every item back (for example when the window loses focus). */
    public fun cancel() {
        session?.cancel()
    }

    /** Stops any drag, for when the owner is destroyed. */
    public fun dispose() {
        session?.stop()
        session = null
        draft = null
    }
}

/** Creates a [MoveState] over [positions] (ui-sdk `createMove`). */
public fun createMove(positions: Map<String, Point>, options: MoveOptions): MoveState = MoveState(positions, options)
