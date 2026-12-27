package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.VelocityTracker
import com.mikepenz.uisdk.core.gesture.rubberBand
import kotlin.math.abs

/** The side of a row its actions sit on. [Start] actions show when the row swipes toward the end (left to right in English). */
public enum class SwipeSide { Start, End }

/** The row whose actions show, and the side they sit on (ui-sdk `SwipeOpen`). */
public data class SwipeOpen(val key: String, val side: SwipeSide)

/**
 * The swipe in progress (ui-sdk `SwipeDraft`): the row's [key], how far its content moved in pixels ([offset], positive
 * to the right), the [side] whose actions it reveals, and whether letting go would run the long swipe action ([full]).
 */
public data class SwipeDraft(val key: String, val offset: Double, val side: SwipeSide?, val full: Boolean)

/** What the moving content of a row needs for styling (ui-sdk `contentAttrs`). */
public data class SwipeContentState(
    /** `--swipe-x`: how far the content moved, in pixels, positive to the right. */
    val offset: Double,
    /** `data-swipe`: the side whose actions show while the content is moved. */
    val side: SwipeSide?,
    /** `data-swiping`: whether a pointer moves the row. */
    val swiping: Boolean,
    /** `data-full`: whether letting go would run the `onFullSwipe` action. */
    val full: Boolean,
)

/** Where focus should go after a call. */
public sealed interface SwipeFocusRequest {
    /** Focus the row itself. */
    public data class Row(val key: String) : SwipeFocusRequest

    /** Focus the first action of a row's side. */
    public data class FirstAction(val key: String, val side: SwipeSide) : SwipeFocusRequest
}

/** What a key on an action does. */
public sealed interface SwipeActionNav {
    /** Move focus to the action at [index]. */
    public data class Focus(val index: Int) : SwipeActionNav

    /** The actions closed; focus the row. */
    public data object FocusRow : SwipeActionNav

    /** The key isn't the swipe's; the app handles it. */
    public data object Pass : SwipeActionNav
}

/**
 * The options of [SwipeActionsState] (ui-sdk `createSwipeActions` options).
 *
 * @param onFullSwipe runs a side's first action when a swipe goes past [fullSwipe] of the row's width, returning whether it did.
 * Without it a long swipe only opens the row.
 * @param fullSwipe how far across the row a swipe runs the first action, as a fraction of its width. 0.6 by default.
 * @param disabled whether a row can't be swiped.
 * @param rtl whether the row's direction is right to left, which swaps the sides and the arrow keys.
 * @param onOpenChange hears the open row change.
 */
public class SwipeActionsOptions(
    public val onFullSwipe: ((key: String, side: SwipeSide, event: PointerInput?) -> Boolean)? = null,
    public val fullSwipe: () -> Double = { 0.6 },
    public val disabled: (String) -> Boolean = { false },
    public val rtl: () -> Boolean = { false },
    public val onOpenChange: (SwipeOpen?) -> Unit = {},
)

/**
 * Puts buttons behind the rows of a list (ui-sdk `createSwipeActions`): swipe a row aside to show them, keep going to
 * run one, or open them with the arrow keys. Only one row is open at a time.
 *
 * Hosts report measurements with [bindRow] and [bindActions]; the swipe reads them to know how far a row opens.
 */
public class SwipeActionsState internal constructor(private val options: SwipeActionsOptions = SwipeActionsOptions()) {
    /** The row whose actions show, or null (ui-sdk `swipe.open()`). */
    public var openRow: SwipeOpen? = null
        private set

    /** The swipe in progress, or null. */
    public var draft: SwipeDraft? = null
        private set

    private val rowWidths = HashMap<String, Double>()
    private val actionWidths = HashMap<Pair<String, SwipeSide>, Double>()
    private var focusRequest: SwipeFocusRequest? = null
    private var session: DragSession? = null

    /** Reports a row's width in pixels. */
    public fun bindRow(key: String, width: Double) {
        rowWidths[key] = width
    }

    /** Forgets a row and its actions. */
    public fun unbindRow(key: String) {
        rowWidths.remove(key)
        actionWidths.remove(key to SwipeSide.Start)
        actionWidths.remove(key to SwipeSide.End)
        if (openRow?.key == key) close()
    }

    /** Reports the width in pixels of the actions on one side of a row. */
    public fun bindActions(key: String, side: SwipeSide, width: Double) {
        actionWidths[key to side] = width
    }

    private fun actionsWidth(key: String, side: SwipeSide): Double = actionWidths[key to side] ?: 0.0

    private fun hasActions(key: String, side: SwipeSide): Boolean = (key to side) in actionWidths

    private fun sign(): Double = if (options.rtl()) -1.0 else 1.0

    /** Takes the pending request to move focus (after `show` or `close` with focus, or Escape). */
    public fun takeFocusRequest(): SwipeFocusRequest? = focusRequest.also { focusRequest = null }

    private fun setOpen(next: SwipeOpen?) {
        if (openRow == next) return
        openRow = next
        options.onOpenChange(next)
    }

    /** Logical offset of the row: positive reveals [SwipeSide.Start] actions. */
    private fun restingLogical(key: String): Double = when (openRow?.takeIf { it.key == key }?.side) {
        SwipeSide.Start -> actionsWidth(key, SwipeSide.Start)
        SwipeSide.End -> -actionsWidth(key, SwipeSide.End)
        null -> 0.0
    }

    /** How far the row's content has moved, in pixels, positive to the right (ui-sdk `swipe.offset`). */
    public fun offset(key: String): Double {
        val d = draft
        if (d != null && d.key == key) return d.offset
        return restingLogical(key) * sign()
    }

    /** The content's styling state (ui-sdk `contentAttrs`). */
    public fun contentState(key: String): SwipeContentState {
        val d = draft?.takeIf { it.key == key }
        val resting = openRow?.takeIf { it.key == key }
        return SwipeContentState(offset(key), d?.side ?: resting?.side, d != null, d?.full == true)
    }

    /** Whether the actions on [side] of [key] are inert: until that side is open, Tab and screen readers skip them (ui-sdk `actionsAttrs`). */
    public fun actionsInert(key: String, side: SwipeSide): Boolean = openRow != SwipeOpen(key, side)

    /** Opens a row's actions on a side, closing any other row. Returns false when the row is disabled or has no actions there. */
    public fun show(key: String, side: SwipeSide, focus: Boolean = false): Boolean {
        if (options.disabled(key) || !hasActions(key, side)) return false
        setOpen(SwipeOpen(key, side))
        if (focus) focusRequest = SwipeFocusRequest.FirstAction(key, side)
        return true
    }

    /** Closes the open row. Returns false when no row was open. With [focus], focus goes back to the row. */
    public fun close(focus: Boolean = false): Boolean {
        val current = openRow ?: return false
        setOpen(null)
        if (focus) focusRequest = SwipeFocusRequest.Row(current.key)
        return true
    }

    /** A press landed somewhere: closes the open row unless the press was on that row ([key]). */
    public fun pressElsewhere(key: String?) {
        val current = openRow ?: return
        if (current.key != key) close()
    }

    private fun resist(over: Double, key: String): Double = rubberBand(over, ((rowWidths[key] ?: 0.0) * 0.2).coerceAtLeast(1.0))

    private fun constrain(key: String, logical: Double): Pair<Double, Boolean> {
        val rowWidth = rowWidths[key] ?: 0.0
        val side = if (logical > 0) SwipeSide.Start else SwipeSide.End
        val magnitude = abs(logical)
        val w = actionsWidth(key, side)
        val canFull = options.onFullSwipe != null && hasActions(key, side) && rowWidth > 0.0
        val limit = if (canFull) rowWidth else w
        val shown = if (magnitude <= w) {
            magnitude
        } else if (canFull) {
            minOf(magnitude, limit)
        } else {
            w + resist(magnitude - w, key)
        }
        val full = canFull && magnitude >= options.fullSwipe() * rowWidth
        return (if (logical > 0) shown else -shown) to full
    }

    /**
     * A press on the row [key]. It becomes a swipe once it moves 8 pixels, more across than up or down; a press that
     * moves up or down first stays a scroll and the session ends. Returns the [DragSession] to feed the pointer's later
     * events to, or null when the row can't be swiped. A press on another row first closes the open one.
     */
    public fun pointerDown(down: PointerInput, key: String): DragSession? {
        pressElsewhere(key)
        if (down.button != 0 || down.defaultPrevented || options.disabled(key)) return null
        session?.stop()
        val tracker = VelocityTracker()
        val startLogical = restingLogical(key)
        tracker.add(down.timeStamp, down.x)
        val s = bindDrag(
            down,
            DragOptions(
                threshold = SWIPE_THRESHOLD,
                onStart = { e -> abs(e.x - down.x) > abs(e.y - down.y) },
                onMove = { sample ->
                    tracker.add(sample.event.timeStamp, sample.x)
                    val logical = startLogical + (sample.x - down.x) * sign()
                    val (shown, full) = constrain(key, logical)
                    val side = if (shown > 0) SwipeSide.Start else if (shown < 0) SwipeSide.End else null
                    draft = SwipeDraft(key, shown * sign(), side, full)
                },
                onEnd = { event, canceled ->
                    val d = draft
                    draft = null
                    session = null
                    if (d != null && !canceled) settle(key, d, tracker.velocity(event.timeStamp) * sign(), event)
                },
            ),
        )
        session = s
        return s
    }

    private fun settle(key: String, d: SwipeDraft, logicalVelocity: Double, event: PointerInput) {
        val side = d.side
        if (side == null) {
            close()
            return
        }
        if (d.full && options.onFullSwipe?.invoke(key, side, event) == true) {
            close()
            return
        }
        val w = actionsWidth(key, side)
        if (w <= 0.0) {
            close()
            return
        }
        val toward = if (side == SwipeSide.Start) 1.0 else -1.0
        val shown = minOf(abs(d.offset), w)
        val open = when {
            abs(logicalVelocity) > FLICK_SPEED -> logicalVelocity * toward > 0
            else -> shown > w / 2
        }
        if (open) setOpen(SwipeOpen(key, side)) else close()
    }

    /** Ends a swipe in progress and settles back (the system took the pointer, or the window lost focus). */
    public fun cancel() {
        session?.cancel()
    }

    private fun sideOfKey(key: String): SwipeSide? = when (key) {
        "ArrowLeft" -> if (options.rtl()) SwipeSide.Start else SwipeSide.End
        "ArrowRight" -> if (options.rtl()) SwipeSide.End else SwipeSide.Start
        else -> null
    }

    /**
     * A key on the row [key]. Left opens the `end` actions and Right the `start` ones (swapped in right to left) and
     * focuses the first action; the arrow back toward the content closes an open row; Escape closes and focuses the row.
     * Keys with Shift, Alt, Control or Meta, arrows toward a side with no actions and every other key pass through (false).
     */
    public fun keydown(input: KeyInput, key: String): Boolean {
        if (options.disabled(key)) return false
        if (input.shift || input.hasShortcutModifier) return false
        if (input.key == "Escape") return openRow?.key == key && close(focus = true)
        val side = sideOfKey(input.key) ?: return false
        val open = openRow?.takeIf { it.key == key }
        if (open != null && open.side != side) return close(focus = false).also { focusRequest = SwipeFocusRequest.Row(key) }
        return show(key, side, focus = true)
    }

    /**
     * A key on one of a row's actions, at [index] counted from the one next to the content out of [count]: the arrow away
     * from the content moves to the next action, the one toward it moves back and, from the first, closes the actions.
     */
    public fun actionKeydown(input: KeyInput, key: String, side: SwipeSide, index: Int, count: Int): SwipeActionNav {
        if (input.shift || input.hasShortcutModifier) return SwipeActionNav.Pass
        if (input.key == "Escape") {
            close(focus = true)
            return SwipeActionNav.FocusRow
        }
        if (input.key != "ArrowLeft" && input.key != "ArrowRight") return SwipeActionNav.Pass
        val physicalLeft = (side == SwipeSide.Start) != options.rtl()
        val towardContent = if (physicalLeft) "ArrowRight" else "ArrowLeft"
        return if (input.key == towardContent) {
            if (index <= 0) {
                close(focus = true)
                SwipeActionNav.FocusRow
            } else {
                SwipeActionNav.Focus(index - 1)
            }
        } else {
            SwipeActionNav.Focus((index + 1).coerceAtMost(count - 1))
        }
    }

    /** Stops any swipe, for when the owner is destroyed. */
    public fun dispose() {
        session?.stop()
        session = null
        draft = null
    }

    private companion object {
        const val SWIPE_THRESHOLD = 8.0
        const val FLICK_SPEED = 0.3
    }
}

/** Creates a [SwipeActionsState] (ui-sdk `createSwipeActions`). */
public fun createSwipeActions(options: SwipeActionsOptions = SwipeActionsOptions()): SwipeActionsState = SwipeActionsState(options)
