package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.Scheduler
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs

/** How the items of a [ReorderState] run: top to bottom, along a line, or wrapped in rows. */
public enum class ReorderOrientation { Vertical, Horizontal, Grid }

/** Why an order changed (ui-sdk `ReorderReason`). */
public enum class ReorderReason(override val id: String) : ChangeReason {
    /** A pointer dropped the item. */
    Drag("drag"),

    /** The keyboard, or your own controls through [ReorderState.drop], dropped the item. */
    MoveKey("move-key"),

    /** Your code called [ReorderState.move]. */
    Imperative("imperative"),
}

/**
 * The move in progress (ui-sdk `ReorderDraft`).
 *
 * @property key the key of the item picked up, or null once dropped while the draft waits for the owner's value.
 * @property keys every key moving together in list order, empty once dropped.
 * @property order every key in the order the list shows now.
 * @property pointer whether a pointer is dragging, rather than the keyboard moving.
 */
public data class ReorderDraft(
    val key: String?,
    val keys: List<String>,
    val order: List<String>,
    val pointer: Boolean,
)

/** The step an announcement is about. */
public enum class ReorderMessageType { Grab, Move, Drop, Cancel }

/** What [ReorderOptions.message] receives for each step. */
public data class ReorderMessage(
    /** The step. */
    val type: ReorderMessageType,
    /** The item's key. */
    val key: String,
    /** What the item is called. */
    val label: String,
    /** How many items move together. */
    val count: Int,
    /** Its position now, from 1. */
    val position: Int,
    /** How many items the list has. */
    val total: Int,
)

private fun groupedLabel(label: String, count: Int): String = if (count > 1) "$count items" else label

/** The default English wording for a [ReorderMessage] (ui-sdk `reorderMessage`), such as "Picked up Spring, position 1 of 4.". */
public fun reorderMessage(message: ReorderMessage): String {
    val name = groupedLabel(message.label, message.count)
    val place = "position ${message.position} of ${message.total}"
    return when (message.type) {
        ReorderMessageType.Grab -> "Picked up $name, $place."
        ReorderMessageType.Move -> "$name, $place."
        ReorderMessageType.Drop -> "Dropped $name, $place."
        ReorderMessageType.Cancel -> "Moved $name back to $place."
    }
}

/**
 * The options of [ReorderState] (ui-sdk `createReorder` options).
 *
 * @param set asks for a new order and returns whether it went through. Calling `details.cancel()` also refuses it.
 * @param orientation how the items run, which picks the arrows and how a drag finds its place.
 * @param group the keys that move with the one picked up. Defaults to that one key.
 * @param disabled whether an item can't be picked up. It still moves aside for others.
 * @param label the name screen readers hear for an item. Defaults to its key.
 * @param message the text screen readers hear for each step.
 * @param announce receives each announcement (assertive).
 * @param rects measures the items' current rectangles in viewport coordinates, read on every drag move.
 * @param rtl whether the layout runs right to left, swapping Left and Right.
 * @param step runs every change to what the list shows with a `commit` function to call once, so items can glide.
 * @param autoScroll scrolls a scroller near the pointer during a drag; its `onScroll` should call [ReorderState.retarget].
 * @param preview whether the host drags a copy above the page (a flag the renderer reads).
 * @param controlled whether the owner supplies the value: an accepted drop keeps the dropped draft on screen until
 * [ReorderState.updateValue] delivers the new order, or a second passes ([scheduler] is required then).
 */
public class ReorderOptions(
    public val set: (List<String>, ChangeDetails<ReorderReason>) -> Boolean,
    public val orientation: () -> ReorderOrientation = { ReorderOrientation.Vertical },
    public val group: (String) -> List<String> = { listOf(it) },
    public val disabled: (String) -> Boolean = { false },
    public val label: (String) -> String? = { null },
    public val message: (ReorderMessage) -> String = ::reorderMessage,
    public val announce: (String) -> Unit = {},
    public val rects: () -> Map<String, Rect> = { emptyMap() },
    public val rtl: () -> Boolean = { false },
    public val step: (() -> Unit) -> Unit = { it() },
    public val autoScroll: AutoScroll? = null,
    public val preview: Boolean = false,
    public val controlled: Boolean = false,
    public val scheduler: Scheduler? = null,
)

/**
 * Reorders a list or a grid by dragging an item or by moving it with the keyboard (ui-sdk `createReorder`).
 * It keeps the committed [value], a draft order while an item moves, and tells the owner once, on drop, through
 * `set`. The host feeds it keys ([keydown]) and pointer presses ([pointerDown], then the returned [DragSession]).
 */
public class ReorderState internal constructor(initial: List<String>, private val options: ReorderOptions) {
    /** The committed order. */
    public var value: List<String> = initial
        private set

    /** The move in progress, or the dropped draft that waits for a controlled value, or null. */
    public var draft: ReorderDraft? = null
        private set

    /** How far the pointer dragged the item from where it pressed, for `--drag-x` and `--drag-y`; null at rest. */
    public var dragOffset: Point? = null
        private set

    private var waiting: ReorderDraft? = null
    private var settle: DraftSettle? = null
    private var pointerStart: Point? = null
    private var pointerNow: Point? = null
    private var pointerKind: PointerKind = PointerKind.Mouse
    private var startOrder: List<String> = initial
    private var session: DragSession? = null

    /** The order to render: the draft's while an item moves, else the value (ui-sdk `reorder.order`). */
    public fun order(): List<String> = draft?.order ?: value

    /** Whether the item is picked up, by itself or with its group. */
    public fun moving(key: String): Boolean = draft?.keys?.contains(key) == true

    /** Whether a pointer is dragging the item, by itself or with its group. */
    public fun dragging(key: String): Boolean = draft?.let { it.pointer && key in it.keys } == true

    /** Whether an item is picked up right now. */
    public val isMoving: Boolean get() = draft?.key != null

    private fun labelOf(key: String): String = options.label(key) ?: key

    private fun commit(change: () -> Unit) = options.step(change)

    private fun say(type: ReorderMessageType, d: ReorderDraft, order: List<String> = d.order) {
        val key = d.key ?: return
        options.announce(
            options.message(
                ReorderMessage(type, key, labelOf(key), d.keys.size, order.indexOf(key) + 1, order.size),
            ),
        )
    }

    /** The owner delivers a new committed order (controlled use, or a change from elsewhere). A move in progress carries on over it. */
    public fun updateValue(next: List<String>) {
        value = next
        settle?.check()
        val d = draft ?: return
        if (d.key == null) {
            if (waiting === d && next != startOrder) clearWaiting()
            return
        }
        val keys = d.keys.filter { it in next }
        if (d.key !in next || keys.isEmpty()) {
            endMove()
            return
        }
        val index = d.order.indexOfFirst { it in d.keys }.coerceAtLeast(0)
        val rest = next.filter { it !in keys }
        val at = index.coerceIn(0, rest.size)
        val order = rest.take(at) + next.filter { it in keys } + rest.drop(at)
        commit { draft = d.copy(keys = next.filter { it in keys }, order = order) }
    }

    private fun clearWaiting() {
        val w = waiting
        waiting = null
        settle?.stop()
        settle = null
        if (draft === w) commit { draft = null }
    }

    private fun endMove() {
        session?.stop()
        session = null
        options.autoScroll?.stop()
        dragOffset = null
        pointerStart = null
        pointerNow = null
        commit { draft = waiting }
    }

    // ---- picking up and moving --------------------------------------------------------------------------------

    /** Picks an item up, as Space does. Returns whether it did. */
    public fun grab(key: String): Boolean = grab(key, pointer = false)

    private fun grab(key: String, pointer: Boolean): Boolean {
        val current = draft
        if (current?.key != null) return false
        val order = current?.order ?: value
        if (key !in order || options.disabled(key)) return false
        val keys = (options.group(key) + key).distinct().filter { it in order && (it == key || !options.disabled(it)) }
        val ordered = order.filter { it in keys }
        val d = ReorderDraft(key, ordered, order, pointer)
        startOrder = order
        commit { draft = d }
        say(ReorderMessageType.Grab, d)
        return true
    }

    /** Moves the picked-up item to a place among the others, counting from 0 once the moving group is taken out. */
    public fun moveTo(index: Int): Boolean = moveTo(index, announce = true)

    private fun moveTo(index: Int, announce: Boolean): Boolean {
        val d = draft ?: return false
        if (d.key == null) return false
        val rest = d.order.filter { it !in d.keys }
        val at = index.coerceIn(0, rest.size)
        val order = rest.take(at) + d.keys + rest.drop(at)
        if (order == d.order) return false
        val next = d.copy(order = order)
        commit { draft = next }
        if (announce) say(ReorderMessageType.Move, next)
        return true
    }

    private fun currentIndex(d: ReorderDraft): Int = d.order.indexOfFirst { it in d.keys }

    private fun columns(): Int {
        val rects = options.rects()
        val first = value.firstNotNullOfOrNull { rects[it] } ?: return 1
        val count = value.count { k -> rects[k]?.let { abs(it.top - first.top) < 1.0 } == true }
        return count.coerceAtLeast(1)
    }

    /** Drops the picked-up item and commits the order through `set`. Returns whether a new order was committed. */
    public fun drop(event: PointerInput? = null): Boolean {
        val d = draft ?: return false
        val key = d.key ?: return false
        val reason = if (d.pointer) ReorderReason.Drag else ReorderReason.MoveKey
        val source = if (d.pointer) pointerKind.toChangeSource() else ChangeSource.Keyboard
        endPointer()
        if (d.order == startOrder) {
            commit { draft = waiting }
            say(ReorderMessageType.Drop, d)
            return false
        }
        val before = value
        val details = ChangeDetails(reason, source)
        val accepted = options.set(d.order, details) && !details.canceled
        if (!accepted) {
            commit { draft = waiting }
            say(ReorderMessageType.Cancel, d.copy(order = startOrder))
            return false
        }
        if (options.controlled) {
            val dropped = ReorderDraft(null, emptyList(), d.order, false)
            waiting = dropped
            startOrder = before
            commit { draft = dropped }
            settle?.stop()
            val scheduler = requireNotNull(options.scheduler) { "controlled reorder needs a scheduler" }
            settle = settleDraft(scheduler, { value }, before) { clearWaiting() }
        } else {
            value = d.order
            commit { draft = null }
        }
        say(ReorderMessageType.Drop, ReorderDraft(key, d.keys, d.order, false))
        return true
    }

    /** Puts the picked-up item back where it was. Returns whether something was put back. */
    public fun cancel(): Boolean {
        val d = draft ?: return false
        if (d.key == null) return false
        endPointer()
        commit { draft = waiting }
        say(ReorderMessageType.Cancel, d.copy(order = startOrder.takeIf { it.toSet() == d.order.toSet() } ?: d.order))
        return true
    }

    /** Moves an item to [index] at once and reports the reason `imperative`. Returns whether the change went through. */
    public fun move(key: String, index: Int): Boolean {
        val base = draft?.order ?: value
        if (key !in base || draft?.key != null) return false
        val rest = base.filter { it != key }
        val order = rest.take(index.coerceIn(0, rest.size)) + key + rest.drop(index.coerceIn(0, rest.size))
        if (order == base) return false
        val details = ChangeDetails(ReorderReason.Imperative, ChangeSource.Programmatic)
        if (!options.set(order, details) || details.canceled) return false
        if (options.controlled) {
            val before = value
            val dropped = ReorderDraft(null, emptyList(), order, false)
            waiting = dropped
            startOrder = before
            commit { draft = dropped }
            settle?.stop()
            val scheduler = requireNotNull(options.scheduler) { "controlled reorder needs a scheduler" }
            settle = settleDraft(scheduler, { value }, before) { clearWaiting() }
        } else {
            value = order
        }
        options.announce(options.message(ReorderMessage(ReorderMessageType.Drop, key, labelOf(key), 1, order.indexOf(key) + 1, order.size)))
        return true
    }

    // ---- keyboard ---------------------------------------------------------------------------------------------

    /**
     * Handles a key on an item. Space or Enter (without Alt, Control or Command) picks it up or drops it; while an item
     * is up the arrows, Home and End move it, Escape puts it back and Tab puts it back and returns false so focus moves on.
     * While an item is up every other key is consumed. Returns whether it handled the key.
     */
    public fun keydown(input: KeyInput, key: String): Boolean {
        val d = draft
        if (d?.key == null) {
            if (input.isActivation && !input.hasShortcutModifier) return grab(key, pointer = false)
            return false
        }
        if (d.pointer) return false
        val rtl = options.rtl()
        val orientation = options.orientation()
        val rest = d.order.count { it !in d.keys }
        val cur = currentIndex(d)
        when (input.key) {
            " ", "Enter" -> drop()
            "Escape" -> cancel()
            "Tab" -> {
                cancel()
                return false
            }
            "Home" -> moveTo(0)
            "End" -> moveTo(rest)
            "ArrowUp" -> when (orientation) {
                ReorderOrientation.Vertical -> moveTo(cur - 1)
                ReorderOrientation.Grid -> columns().let { if (cur - it >= 0) moveTo(cur - it) }
                ReorderOrientation.Horizontal -> Unit
            }
            "ArrowDown" -> when (orientation) {
                ReorderOrientation.Vertical -> moveTo(cur + 1)
                ReorderOrientation.Grid -> columns().let { if (cur + it <= rest) moveTo(cur + it) }
                ReorderOrientation.Horizontal -> Unit
            }
            "ArrowLeft" -> if (orientation != ReorderOrientation.Vertical) moveTo(if (rtl) cur + 1 else cur - 1)
            "ArrowRight" -> if (orientation != ReorderOrientation.Vertical) moveTo(if (rtl) cur - 1 else cur + 1)
            else -> Unit
        }
        return true
    }

    /** Focus moved anywhere else, like a click on another control: puts a picked-up item back. */
    public fun focusLost() {
        if (draft?.pointer == false) cancel()
    }

    // ---- pointer ----------------------------------------------------------------------------------------------

    /**
     * A press on the item [key]. Returns the [DragSession] to feed the pointer's later events to, or null when the press
     * doesn't start a drag (not the primary button, already handled, or the item can't be picked up). The press becomes a drag
     * once the pointer travels [dragThreshold].
     */
    public fun pointerDown(down: PointerInput, key: String): DragSession? {
        if (down.button != 0 || down.defaultPrevented || draft?.key != null) return null
        if (options.disabled(key) || key !in (draft?.order ?: value)) return null
        session?.stop()
        pointerStart = down.point
        pointerNow = down.point
        pointerKind = down.kind
        val s = bindDrag(
            down,
            DragOptions(
                threshold = dragThreshold,
                cancelOnEscape = true,
                onStart = { grab(key, pointer = true) },
                onMove = { sample ->
                    pointerNow = Point(sample.x, sample.y)
                    dragOffset = pointerStart?.let { Point(sample.x - it.x, sample.y - it.y) }
                    options.autoScroll?.update(sample.x, sample.y)
                    retarget()
                },
                onEnd = { event, canceled ->
                    options.autoScroll?.stop()
                    if (canceled) cancel() else drop(event)
                    dragOffset = null
                },
            ),
        )
        session = s
        return s
    }

    private fun endPointer() {
        session?.stop()
        options.autoScroll?.stop()
        dragOffset = null
        pointerStart = null
        pointerNow = null
        session = null
    }

    /** Finds the item's place under the last pointer position again, like after a scroll moved the items beneath it. */
    public fun retarget() {
        val d = draft ?: return
        val p = pointerNow ?: return
        if (d.key == null || !d.pointer) return
        val rects = options.rects()
        val rest = d.order.filter { it !in d.keys }
        val orientation = options.orientation()
        val rtl = options.rtl()
        val index = rest.count { k ->
            val r = rects[k] ?: return@count false
            when (orientation) {
                ReorderOrientation.Vertical -> r.centerY < p.y
                ReorderOrientation.Horizontal -> if (rtl) r.centerX > p.x else r.centerX < p.x
                ReorderOrientation.Grid -> r.bottom <= p.y || (r.top <= p.y && (if (rtl) r.centerX > p.x else r.centerX < p.x))
            }
        }
        moveTo(index)
    }

    /** Stops any wait and drag, for when the owner is destroyed. */
    public fun dispose() {
        session?.stop()
        settle?.stop()
        options.autoScroll?.stop()
    }
}

/** Creates a [ReorderState] over [value] (ui-sdk `createReorder`). */
public fun createReorder(value: List<String>, options: ReorderOptions): ReorderState = ReorderState(value, options)
