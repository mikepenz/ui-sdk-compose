package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.drag.dragThreshold
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.geometry.clampTo
import com.mikepenz.uisdk.core.geometry.formatNumber
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A box in the units of the surface: its top left corner and its size (ui-sdk `ResizeBox`). */
public data class ResizeBox(val x: Double, val y: Double, val width: Double, val height: Double) {
    /** The right edge. */
    val right: Double get() = x + width

    /** The bottom edge. */
    val bottom: Double get() = y + height
}

/** The handles of a box: its edges and corners by compass point, and [Move] for the box itself. */
public enum class ResizeEdge { N, E, S, W, NE, NW, SE, SW, Move }

/** Why a box changed (ui-sdk `ResizeReason`). */
public enum class ResizeReason(override val id: String) : ChangeReason {
    /** A pointer let go of a handle or the box. */
    Drag("drag"),

    /** A key on a handle changed the box. */
    ResizeKey("resize-key"),

    /** Your code called [ResizeState.resizeTo] or [ResizeState.resizeBy]. */
    Imperative("imperative"),
}

/** The drag in progress: the box's [key], the [handle] pulled, the [box] as it looks now and the [guides] a snap shows. */
public data class ResizeDraft(
    val key: String,
    val handle: ResizeEdge,
    val box: ResizeBox,
    val guides: List<SnapGuide> = emptyList(),
)

/** The box a snap returns, with the guides to show while it holds. */
public data class ResizeSnapResult(val box: ResizeBox, val guides: List<SnapGuide> = emptyList())

/** What a snap callback knows: the box's [key], the [handle] pulled and the pointer [event]. */
public class ResizeSnapContext(public val key: String, public val handle: ResizeEdge, public val event: PointerInput)

/** What [ResizeOptions.message] receives: the box's [key] and [label], the [handle] used and the new [box]. */
public data class ResizeMessage(val key: String, val label: String, val handle: ResizeEdge, val box: ResizeBox)

/** The default English wording (ui-sdk `resizeMessage`), like "Mail resized to 240 by 160.". */
public fun resizeMessage(message: ResizeMessage): String =
    if (message.handle == ResizeEdge.Move) {
        "${message.label} moved to ${formatNumber(message.box.x)}, ${formatNumber(message.box.y)}."
    } else {
        "${message.label} resized to ${formatNumber(message.box.width)} by ${formatNumber(message.box.height)}."
    }

/**
 * The options of [ResizeState] (ui-sdk `createResize` options).
 *
 * @param set asks for new boxes and returns whether they went through.
 * @param min the smallest a box gets. Defaults to 1 by 1.
 * @param max the largest a box gets.
 * @param bounds keeps a box inside an area.
 * @param aspect keeps width over height at this ratio. Without one, Shift on a corner keeps the ratio the box had.
 * @param grid the grid a dropped box lands on; `0` or less leaves it as dropped. Defaults to whole units.
 * @param step how far an arrow moves an edge. Defaults to one [grid] cell, or one unit without a grid.
 * @param largeStep how far Shift with an arrow, or Page Up and Page Down, moves an edge. Defaults to ten steps.
 * @param scale how many screen pixels one unit takes.
 * @param snap changes the box a drag makes on every step, after the limits.
 * @param onDraftChange follows a drag from outside, ending with null before a drop commits.
 * @param disabled whether a box can't be changed.
 * @param label the name of a box. Defaults to its key.
 * @param message the text screen readers hear after a change.
 * @param announce receives each announcement.
 */
public class ResizeOptions(
    public val set: (Map<String, ResizeBox>, ChangeDetails<ResizeReason>) -> Boolean,
    public val min: (String) -> Size = { Size(1.0, 1.0) },
    public val max: (String) -> Size? = { null },
    public val bounds: (String) -> Rect? = { null },
    public val aspect: (String) -> Double? = { null },
    public val grid: () -> Double = { 1.0 },
    public val step: () -> Double = { grid().let { if (it > 0.0) it else 1.0 } },
    public val largeStep: (() -> Double)? = null,
    public val scale: () -> Double = { 1.0 },
    public val snap: ((ResizeBox, ResizeSnapContext) -> ResizeSnapResult)? = null,
    public val onDraftChange: (ResizeDraft?, PointerInput?) -> Unit = { _, _ -> },
    public val disabled: (String) -> Boolean = { false },
    public val label: (String) -> String? = { null },
    public val message: (ResizeMessage) -> String = ::resizeMessage,
    public val announce: (String) -> Unit = {},
)

private val ResizeEdge.hasW: Boolean get() = this == ResizeEdge.W || this == ResizeEdge.NW || this == ResizeEdge.SW
private val ResizeEdge.hasE: Boolean get() = this == ResizeEdge.E || this == ResizeEdge.NE || this == ResizeEdge.SE
private val ResizeEdge.hasN: Boolean get() = this == ResizeEdge.N || this == ResizeEdge.NE || this == ResizeEdge.NW
private val ResizeEdge.hasS: Boolean get() = this == ResizeEdge.S || this == ResizeEdge.SE || this == ResizeEdge.SW
private val ResizeEdge.isCorner: Boolean get() = (hasW || hasE) && (hasN || hasS)

/**
 * Resizes boxes from their edges and corners, and drags them to a new place (ui-sdk `createResize`). Keeps each box
 * in [boxes]; a drag shows in [draft] and the owner hears about the new boxes once, on drop.
 */
public class ResizeState internal constructor(initial: Map<String, ResizeBox>, private val options: ResizeOptions) {
    /** Every box, committed. */
    public var boxes: Map<String, ResizeBox> = initial
        private set

    /** The drag in progress, or null. */
    public var draft: ResizeDraft? = null
        private set

    private var session: DragSession? = null
    private var pointerKind = PointerKind.Mouse

    /** Replaces the committed boxes. */
    public fun updateBoxes(next: Map<String, ResizeBox>) {
        boxes = next
    }

    /** The box as it shows now, including during a drag (ui-sdk `resize.box`). */
    public fun box(key: String): ResizeBox? = draft?.takeIf { it.key == key }?.box ?: boxes[key]

    /** The handle being dragged on a box, or null (ui-sdk `resize.dragging`). */
    public fun dragging(key: String): ResizeEdge? = draft?.takeIf { it.key == key }?.handle

    private fun labelOf(key: String): String = options.label(key) ?: key

    /**
     * Resolves what the box [start] becomes when [handle] is pulled by ([dx], [dy]) in position units, within the
     * limits of `min`, `max`, `bounds` and `aspect`. [keepRatio] holds the starting ratio on a corner.
     */
    public fun resolve(key: String, start: ResizeBox, handle: ResizeEdge, dx: Double, dy: Double, keepRatio: Boolean = false): ResizeBox {
        val bounds = options.bounds(key)
        if (handle == ResizeEdge.Move) {
            val x = if (bounds != null) clampTo(start.x + dx, bounds.left, bounds.right - start.width) else start.x + dx
            val y = if (bounds != null) clampTo(start.y + dy, bounds.top, bounds.bottom - start.height) else start.y + dy
            return start.copy(x = x, y = y)
        }
        val min = options.min(key)
        val max = options.max(key)
        val inf = Double.POSITIVE_INFINITY
        val l0 = start.x
        val t0 = start.y
        val r0 = start.right
        val b0 = start.bottom
        val wFree = when {
            handle.hasW -> r0 - (l0 + dx)
            handle.hasE -> (r0 + dx) - l0
            else -> start.width
        }
        val hFree = when {
            handle.hasN -> b0 - (t0 + dy)
            handle.hasS -> (b0 + dy) - t0
            else -> start.height
        }
        val availW = when {
            bounds == null -> inf
            handle.hasW -> r0 - bounds.left
            handle.hasE -> bounds.right - l0
            else -> bounds.width
        }
        val availH = when {
            bounds == null -> inf
            handle.hasN -> b0 - bounds.top
            handle.hasS -> bounds.bottom - t0
            else -> bounds.height
        }
        val ratio = options.aspect(key) ?: if (keepRatio && handle.isCorner && start.height > 0.0) start.width / start.height else null
        var w = wFree
        var h = hFree
        if (ratio != null && ratio > 0.0) {
            w = when {
                handle.isCorner -> {
                    val sx = wFree / start.width
                    val sy = hFree / start.height
                    start.width * if (abs(sx - 1.0) >= abs(sy - 1.0)) sx else sy
                }
                handle.hasW || handle.hasE -> wFree
                else -> hFree * ratio
            }
            val lo = max(min.width, min.height * ratio)
            val hi = min(min(max?.width ?: inf, (max?.height ?: inf) * ratio), min(availW, availH * ratio))
            w = clampTo(w, lo, hi)
            h = w / ratio
        } else {
            w = clampTo(wFree, min.width, min(max?.width ?: inf, availW))
            h = clampTo(hFree, min.height, min(max?.height ?: inf, availH))
        }
        val left = if (handle.hasW) r0 - w else l0
        val top = if (handle.hasN) b0 - h else t0
        var x = left
        var y = top
        if (ratio != null && ratio > 0.0) {
            if (!handle.hasW && !handle.hasE) x = start.x + (start.width - w) / 2
            if (!handle.hasN && !handle.hasS) y = start.y + (start.height - h) / 2
            if (bounds != null) {
                x = clampTo(x, bounds.left, bounds.right - w)
                y = clampTo(y, bounds.top, bounds.bottom - h)
            }
        }
        return ResizeBox(x, y, w, h)
    }

    private fun snapBox(key: String, box: ResizeBox, handle: ResizeEdge): ResizeBox {
        val grid = options.grid()
        val bounds = options.bounds(key)
        if (handle == ResizeEdge.Move) {
            val x = snapToStep(box.x, grid)
            val y = snapToStep(box.y, grid)
            return if (bounds != null) box.copy(x = clampTo(x, bounds.left, bounds.right - box.width), y = clampTo(y, bounds.top, bounds.bottom - box.height)) else box.copy(x = x, y = y)
        }
        val min = options.min(key)
        val l = snapToStep(box.x, grid)
        val t = snapToStep(box.y, grid)
        var r = snapToStep(box.right, grid)
        var b = snapToStep(box.bottom, grid)
        if (r - l < min.width) r = l + min.width
        if (b - t < min.height) b = t + min.height
        var out = ResizeBox(l, t, r - l, b - t)
        options.max(key)?.let { out = out.copy(width = min(out.width, it.width), height = min(out.height, it.height)) }
        if (bounds != null) {
            out = out.copy(
                x = clampTo(out.x, bounds.left, bounds.right - out.width),
                y = clampTo(out.y, bounds.top, bounds.bottom - out.height),
            )
        }
        return out
    }

    private fun commit(key: String, next: ResizeBox, handle: ResizeEdge, reason: ResizeReason, source: ChangeSource): Boolean {
        val all = boxes.toMutableMap().also { it[key] = next }
        if (all == boxes) return false
        val details = ChangeDetails(reason, source)
        if (!options.set(all, details) || details.canceled) return false
        boxes = all
        options.announce(options.message(ResizeMessage(key, labelOf(key), handle, next)))
        return true
    }

    /** Sets a box as is, in one change with reason `imperative`. Returns whether it changed. */
    public fun resizeTo(key: String, box: ResizeBox): Boolean =
        commit(key, box, ResizeEdge.SE, ResizeReason.Imperative, ChangeSource.Programmatic)

    /** Pulls a handle by an offset, within the limits, with reason `imperative`. Skips a disabled box. Returns whether the box changed. */
    public fun resizeBy(key: String, handle: ResizeEdge, dx: Double, dy: Double): Boolean {
        val start = boxes[key] ?: return false
        if (options.disabled(key)) return false
        return commit(key, resolve(key, start, handle, dx, dy), handle, ResizeReason.Imperative, ChangeSource.Programmatic)
    }

    /**
     * Handles a key on a handle: arrows move the handle's edges one `step` (Shift: one `largeStep`), Home and End take
     * an edge handle's box to its smallest and largest size, Page Up and Page Down move an edge one `largeStep`.
     * Call with [ResizeEdge.Move] from the box's own `keydown` to move it. Returns whether it handled the key.
     */
    public fun keydown(input: KeyInput, key: String, handle: ResizeEdge): Boolean {
        val start = boxes[key] ?: return false
        if (options.disabled(key) || input.hasShortcutModifier) return false
        val small = options.step()
        val large = options.largeStep?.invoke() ?: (small * 10)
        val horizontal = handle.hasW || handle.hasE
        val vertical = handle.hasN || handle.hasS
        val any = handle == ResizeEdge.Move
        val step = if (input.shift) large else small
        var dx = 0.0
        var dy = 0.0
        when (input.key) {
            "ArrowLeft" -> if (horizontal || any) dx = -step else return false
            "ArrowRight" -> if (horizontal || any) dx = step else return false
            "ArrowUp" -> if (vertical || any) dy = -step else return false
            "ArrowDown" -> if (vertical || any) dy = step else return false
            "PageUp", "PageDown" -> {
                if (any || handle.isCorner) return false
                val up = input.key == "PageUp"
                when {
                    handle == ResizeEdge.N || handle == ResizeEdge.S -> dy = if (up) -large else large
                    handle == ResizeEdge.E -> dx = if (up) large else -large
                    handle == ResizeEdge.W -> dx = if (up) -large else large
                }
            }
            "Home", "End" -> {
                if (any || handle.isCorner) return false
                val smallest = input.key == "Home"
                val min = options.min(key)
                val growing = 1e9
                if (!smallest && options.max(key) == null && options.bounds(key) == null) return true
                when (handle) {
                    ResizeEdge.E -> dx = if (smallest) min.width - start.width else growing
                    ResizeEdge.W -> dx = if (smallest) start.width - min.width else -growing
                    ResizeEdge.S -> dy = if (smallest) min.height - start.height else growing
                    ResizeEdge.N -> dy = if (smallest) start.height - min.height else -growing
                    else -> return false
                }
            }
            else -> return false
        }
        commit(key, resolve(key, start, handle, dx, dy), handle, ResizeReason.ResizeKey, ChangeSource.Keyboard)
        return true
    }

    private fun draftAt(key: String, handle: ResizeEdge, box: ResizeBox, event: PointerInput): ResizeDraft {
        var result = box
        var guides = emptyList<SnapGuide>()
        options.snap?.let { snap ->
            val r = snap(box, ResizeSnapContext(key, handle, event))
            result = r.box
            guides = r.guides
        }
        return ResizeDraft(key, handle, result, guides)
    }

    /**
     * A press on [handle] of the box [key] ([ResizeEdge.Move] drags the box). Returns the [DragSession] to feed the
     * pointer's later events to, or null when the press doesn't start a drag. Shift on a corner keeps the ratio the box had.
     */
    public fun pointerDown(down: PointerInput, key: String, handle: ResizeEdge): DragSession? {
        val start = boxes[key] ?: return null
        if (down.button != 0 || down.defaultPrevented || options.disabled(key)) return null
        session?.stop()
        pointerKind = down.kind
        val s = bindDrag(
            down,
            DragOptions(
                threshold = dragThreshold,
                cancelOnEscape = true,
                onMove = { sample ->
                    val scale = options.scale().takeIf { it > 0.0 } ?: 1.0
                    val box = resolve(key, start, handle, (sample.x - down.x) / scale, (sample.y - down.y) / scale, keepRatio = sample.event.shift)
                    val d = draftAt(key, handle, box, sample.event)
                    draft = d
                    options.onDraftChange(d, sample.event)
                },
                onEnd = { event, canceled -> finish(key, handle, event, canceled) },
            ),
        )
        session = s
        return s
    }

    private fun finish(key: String, handle: ResizeEdge, event: PointerInput, canceled: Boolean) {
        val d = draft
        draft = null
        session = null
        if (d != null) options.onDraftChange(null, event)
        if (!canceled && d != null) commit(key, snapBox(key, d.box, handle), handle, ResizeReason.Drag, pointerKind.toChangeSource())
    }

    /**
     * Draws a new box under [key] from a press at [at] (in position units) on empty space (ui-sdk `surfacePointerdown`).
     * The pointer pulls out the opposite corner; Shift keeps it square. Nothing is drawn by a plain click.
     */
    public fun surfacePointerDown(down: PointerInput, key: String, at: Point): DragSession? {
        if (down.button != 0 || down.defaultPrevented || options.disabled(key)) return null
        session?.stop()
        pointerKind = down.kind
        val s = bindDrag(
            down,
            DragOptions(
                threshold = dragThreshold,
                cancelOnEscape = true,
                onMove = { sample ->
                    val scale = options.scale().takeIf { it > 0.0 } ?: 1.0
                    var w = (sample.x - down.x) / scale
                    var h = (sample.y - down.y) / scale
                    if (sample.event.shift) {
                        val side = max(abs(w), abs(h))
                        w = if (w < 0) -side else side
                        h = if (h < 0) -side else side
                    }
                    val min = options.min(key)
                    val x = if (w < 0) at.x + w else at.x
                    val y = if (h < 0) at.y + h else at.y
                    var box = ResizeBox(x, y, max(abs(w), min.width), max(abs(h), min.height))
                    options.bounds(key)?.let { b ->
                        box = box.copy(x = clampTo(box.x, b.left, b.right - box.width), y = clampTo(box.y, b.top, b.bottom - box.height))
                    }
                    val d = draftAt(key, ResizeEdge.SE, box, sample.event)
                    draft = d
                    options.onDraftChange(d, sample.event)
                },
                onEnd = { event, canceled -> finish(key, ResizeEdge.SE, event, canceled) },
            ),
        )
        session = s
        return s
    }

    /** Ends a drag in progress and puts the box back. */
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

/** Creates a [ResizeState] over [boxes] (ui-sdk `createResize`). */
public fun createResize(boxes: Map<String, ResizeBox>, options: ResizeOptions): ResizeState = ResizeState(boxes, options)
