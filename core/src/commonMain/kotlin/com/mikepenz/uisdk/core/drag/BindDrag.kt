package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.math.abs

/** How far a press moves, in CSS pixels, before it counts as a drag: 3 (ui-sdk `dragThreshold`). */
public const val dragThreshold: Double = 3.0

/** A pointer event reduced to what drag behaviors need. */
public data class PointerInput(
    /** The pointer's x position in the viewport. */
    val x: Double,
    /** The pointer's y position in the viewport. */
    val y: Double,
    /** Identifies the pointer so a drag follows only the one that pressed. */
    val pointerId: Int = 0,
    /** What pressed: a mouse, a finger or a pen. */
    val kind: PointerKind = PointerKind.Mouse,
    /** The event's time in milliseconds, for velocity tracking. */
    val timeStamp: Double = 0.0,
    /** The pressed button: 0 for the primary one. */
    val button: Int = 0,
    /** Whether Shift was held. */
    val shift: Boolean = false,
    /** Whether Alt was held. */
    val alt: Boolean = false,
    /** Whether Control was held. */
    val ctrl: Boolean = false,
    /** Whether Meta (Command) was held. */
    val meta: Boolean = false,
    /** Whether an earlier handler already handled (prevented) the event. */
    val defaultPrevented: Boolean = false,
    /** Under pointer lock the horizontal movement reported by the system. */
    val movementX: Double = 0.0,
    /** Under pointer lock the vertical movement reported by the system. */
    val movementY: Double = 0.0,
) {
    /** The position as a [Point]. */
    val point: Point get() = Point(x, y)
}

/** What `onMove` receives (ui-sdk `PointerSample`): the latest position and how far the pointer moved since the last report. */
public data class PointerSample(
    /** The pointer's x position in the viewport. */
    val x: Double,
    /** The pointer's y position in the viewport. */
    val y: Double,
    /** How far it moved horizontally since the last report. Under pointer lock only the movement changes. */
    val movementX: Double,
    /** How far it moved vertically since the last report. */
    val movementY: Double,
    /** Whether the pointer is locked, so the cursor is hidden and stays still. */
    val locked: Boolean,
    /** The latest pointer event. */
    val event: PointerInput,
)

/**
 * The options of [bindDrag].
 *
 * @param threshold how far, in pixels, the pointer moves along either axis before moves are reported, so a press that
 * barely moves stays a click. Defaults to 0.
 * @param lock lets a mouse keep dragging past the screen edge once it has moved past [dragThreshold]; the host honors
 * [DragSession.lockRequested] by locking the pointer and calling [DragSession.setLocked].
 * @param cancelOnEscape ends the drag as canceled when Escape is pressed once it has started.
 * @param perFrame reports at most one move per frame: moves are held until the host calls [DragSession.frame].
 * @param onStart runs once on the first move past [threshold], before its `onMove`. Return false to stop following the pointer.
 * @param onMove runs with the latest position and the movement since the last call.
 * @param onEnd runs when the pointer lifts, or the drag is canceled (Escape, a lost window, or the system taking the pointer).
 */
public class DragOptions(
    public val threshold: Double = 0.0,
    public val lock: Boolean = false,
    public val cancelOnEscape: Boolean = false,
    public val perFrame: Boolean = false,
    public val onStart: (PointerInput) -> Boolean = { true },
    public val onMove: (PointerSample) -> Unit = {},
    public val onEnd: (PointerInput, Boolean) -> Unit = { _, _ -> },
)

/**
 * A pointer sequence from press to release (ui-sdk `bindDrag`). Feed it the events of the pointer that pressed:
 * [move], [up], [cancel], [escape] and, with `perFrame`, [frame]. It follows only that pointer.
 */
public class DragSession internal constructor(private val down: PointerInput, private val options: DragOptions) {
    /** Whether the drag is still following the pointer. */
    public var isActive: Boolean = true
        private set

    /** Whether the pointer passed the threshold and `onStart` allowed the drag. */
    public var hasStarted: Boolean = false
        private set

    /** Whether the host should lock the pointer now (`lock` was set, a mouse traveled [dragThreshold]). */
    public val lockRequested: Boolean
        get() = options.lock && down.kind == PointerKind.Mouse && maxTravel >= dragThreshold && isActive

    private var maxTravel = 0.0
    private var lastReported = down.point
    private var latest: PointerInput = down
    private var pendingMovementX = 0.0
    private var pendingMovementY = 0.0
    private var hasPending = false
    private var locked = false
    private var swallowClick = false

    /** The latest pointer event this session saw. */
    public val lastEvent: PointerInput get() = latest

    /** Tells the session whether the host locked the pointer; samples then report [PointerSample.locked]. */
    public fun setLocked(value: Boolean) {
        locked = value
    }

    /**
     * Whether the click that follows the release should be swallowed because the pointer traveled [dragThreshold].
     * True at most once after the gesture ended.
     */
    public fun consumeClick(): Boolean {
        val result = swallowClick
        swallowClick = false
        return result
    }

    /** The pointer moved. Ignored for any other pointer. */
    public fun move(event: PointerInput) {
        if (!isActive || event.pointerId != down.pointerId) return
        latest = event
        val dx = event.x - down.x
        val dy = event.y - down.y
        maxTravel = maxOf(maxTravel, abs(dx), abs(dy))
        if (!hasStarted) {
            if (maxOf(abs(dx), abs(dy)) < options.threshold) return
            if (!options.onStart(event)) {
                isActive = false
                return
            }
            hasStarted = true
        }
        if (locked) {
            pendingMovementX += event.movementX
            pendingMovementY += event.movementY
        } else {
            pendingMovementX += event.x - lastReported.x
            pendingMovementY += event.y - lastReported.y
            lastReported = event.point
        }
        hasPending = true
        if (!options.perFrame) frame()
    }

    /** Delivers the held move, if any: at most one `onMove` per frame. */
    public fun frame() {
        if (!isActive || !hasPending) return
        hasPending = false
        val sample = PointerSample(latest.x, latest.y, pendingMovementX, pendingMovementY, locked, latest)
        pendingMovementX = 0.0
        pendingMovementY = 0.0
        options.onMove(sample)
    }

    /** The pointer lifted: runs a held move first, then `onEnd(event, false)`. */
    public fun up(event: PointerInput) {
        if (!isActive || event.pointerId != down.pointerId) return
        latest = event
        maxTravel = maxOf(maxTravel, abs(event.x - down.x), abs(event.y - down.y))
        frame()
        isActive = false
        swallowClick = maxTravel >= dragThreshold
        options.onEnd(event, false)
    }

    /** The system took the pointer (a scroll) or the window lost focus: ends as canceled with a `pointercancel` at the last position. */
    public fun cancel(): Unit = finishCanceled()

    /**
     * Escape was pressed. With `cancelOnEscape` and a started drag it ends the drag as canceled and returns true, so the
     * key goes no further. Before the threshold, or without the option, it returns false and the key goes where it normally would.
     */
    public fun escape(): Boolean {
        if (!isActive || !options.cancelOnEscape || !hasStarted) return false
        finishCanceled()
        return true
    }

    private fun finishCanceled() {
        if (!isActive) return
        frame()
        isActive = false
        options.onEnd(latest, true)
    }

    /** Stops following the pointer without calling `onEnd` (the cleanup `bindDrag` returns). */
    public fun stop() {
        isActive = false
        hasPending = false
    }
}

/** Follows the pointer that pressed with [down] until it lifts (ui-sdk `bindDrag`). */
public fun bindDrag(down: PointerInput, options: DragOptions): DragSession = DragSession(down, options)
