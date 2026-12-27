package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why the lists changed (ui-sdk `TransferReason`). */
public enum class TransferReason(override val id: String) : ChangeReason {
    /** A pointer dropped the item. */
    Drag("drag"),

    /** Space, Enter or a `drop()` call dropped it. */
    MoveKey("move-key"),

    /** Your code called [TransferState.move]. */
    Imperative("imperative"),
}

/**
 * The move in progress (ui-sdk `TransferDraft`): the picked-up [key], the [keys] moving with it, the list it came
 * [from], every list as it shows right now ([lists]) and whether a [pointer] moves it.
 */
public data class TransferDraft(
    val key: String?,
    val keys: List<String>,
    val from: String,
    val lists: Map<String, List<String>>,
    val pointer: Boolean,
)

/** An item that moved and the list it came from. */
public data class TransferMoved(val key: String, val from: String)

/** What `set` learns about a transfer: the picked-up item's [key], its list [from] and [to], its new [index] there and every item [moved]. */
public class TransferChange(
    /** The reason and source, with `cancel()`. */
    public val details: ChangeDetails<TransferReason>,
    /** The picked-up item. */
    public val key: String,
    /** The list it came from. */
    public val from: String,
    /** The list it went to. */
    public val to: String,
    /** Its new index in [to]. */
    public val index: Int,
    /** Every item that moved, each with the list it came from. */
    public val moved: List<TransferMoved>,
)

/** A step an announcement is about. */
public enum class TransferMessageType { Grab, Move, Drop, Cancel }

/** What [TransferOptions.message] receives. */
public data class TransferMessage(
    /** The step. */
    val type: TransferMessageType,
    /** The item's key. */
    val key: String,
    /** What the item is called. */
    val label: String,
    /** How many items move together. */
    val count: Int,
    /** The list's name. */
    val list: String,
    /** The item's position in the list from 1. */
    val position: Int,
    /** How many items the list has. */
    val total: Int,
)

/** The default English sentences (ui-sdk `transferMessage`), like "Dropped Ben in Design, position 3 of 3.". */
public fun transferMessage(message: TransferMessage): String {
    val name = if (message.count > 1) "${message.count} items" else message.label
    val place = "position ${message.position} of ${message.total}"
    return when (message.type) {
        TransferMessageType.Grab -> "Picked up $name, ${message.list}, $place."
        TransferMessageType.Move -> "$name, ${message.list}, $place."
        TransferMessageType.Drop -> "Dropped $name in ${message.list}, $place."
        TransferMessageType.Cancel -> "Moved $name back to ${message.list}, $place."
    }
}

/**
 * The options of [TransferState] (ui-sdk `createTransfer` options).
 *
 * @param set asks for the new lists and returns whether they went through.
 * @param order the lists in the order Left and Right go through them. Defaults to the order of the value's keys.
 * @param accepts whether a list takes an item, like a column at its limit. An item can always return to its own list.
 * @param group the keys that move with the one picked up, possibly from several lists.
 * @param disabled whether an item can't be picked up.
 * @param label the name of an item. Defaults to its key.
 * @param listLabel the name of a list. Defaults to its key.
 * @param message the text screen readers hear.
 * @param announce receives each announcement.
 * @param listRects measures the lists' rectangles on every drag move.
 * @param itemRects measures the items' rectangles on every drag move.
 * @param rtl whether the layout runs right to left, swapping Left and Right.
 * @param step runs every change to what the lists show, so items can glide.
 */
public class TransferOptions(
    public val set: (Map<String, List<String>>, TransferChange) -> Boolean,
    public val order: () -> List<String>? = { null },
    public val accepts: (String, String) -> Boolean = { _, _ -> true },
    public val group: (String) -> List<String> = { listOf(it) },
    public val disabled: (String) -> Boolean = { false },
    public val label: (String) -> String? = { null },
    public val listLabel: (String) -> String? = { null },
    public val message: (TransferMessage) -> String = ::transferMessage,
    public val announce: (String) -> Unit = {},
    public val listRects: () -> Map<String, Rect> = { emptyMap() },
    public val itemRects: () -> Map<String, Rect> = { emptyMap() },
    public val rtl: () -> Boolean = { false },
    public val step: (() -> Unit) -> Unit = { it() },
    public val autoScroll: AutoScroll? = null,
)

/**
 * Moves items from one list to another, or to a new place in the same list (ui-sdk `createTransfer`). Keeps every
 * list in [lists], shows the move in [draft] and tells the owner once, on drop.
 */
public class TransferState internal constructor(initial: Map<String, List<String>>, private val options: TransferOptions) {
    /** The committed lists. */
    public var lists: Map<String, List<String>> = initial
        private set

    /** The move in progress, or null. */
    public var draft: TransferDraft? = null
        private set

    /** How far the pointer dragged the item; null at rest. */
    public var dragOffset: Point? = null
        private set

    private var startLists: Map<String, List<String>> = initial
    private var origins: Map<String, String> = emptyMap()
    private var pointerStart: Point? = null
    private var pointerNow: Point? = null
    private var pointerKind: PointerKind = PointerKind.Mouse
    private var session: DragSession? = null

    /** The lists to render: the draft's while an item moves, else the saved lists. */
    public fun lists(): Map<String, List<String>> = draft?.lists ?: lists

    /** Whether the item is picked up, by itself or with its group. */
    public fun moving(key: String): Boolean = draft?.keys?.contains(key) == true

    /** Whether a pointer is dragging the item, by itself or with its group. */
    public fun dragging(key: String): Boolean = draft?.let { it.pointer && key in it.keys } == true

    private fun listOrder(): List<String> = options.order() ?: lists.keys.toList()

    private fun labelOf(key: String): String = options.label(key) ?: key

    private fun listLabelOf(list: String): String = options.listLabel(list) ?: list

    private fun listContaining(key: String, map: Map<String, List<String>>): String? = map.entries.firstOrNull { key in it.value }?.key

    private fun say(type: TransferMessageType, key: String, keys: List<String>, map: Map<String, List<String>>) {
        val list = listContaining(key, map) ?: return
        val items = map.getValue(list)
        options.announce(
            options.message(
                TransferMessage(type, key, labelOf(key), keys.size, listLabelOf(list), items.indexOf(key) + 1, items.size),
            ),
        )
    }

    private fun arrange(base: Map<String, List<String>>, keys: List<String>, list: String, index: Int): Map<String, List<String>> {
        val stripped = base.mapValues { (_, items) -> items.filter { it !in keys } }
        val rest = stripped.getValue(list)
        val at = index.coerceIn(0, rest.size)
        return stripped.toMutableMap().also { it[list] = rest.take(at) + keys + rest.drop(at) }
    }

    private fun takes(keys: List<String>, list: String): Boolean =
        keys.all { origins[it] == list || options.accepts(it, list) }

    // ---- picking up and moving --------------------------------------------------------------------------------

    /** Picks an item up, as Space does. Returns whether it did. */
    public fun grab(key: String): Boolean = grab(key, pointer = false)

    private fun grab(key: String, pointer: Boolean): Boolean {
        if (draft != null || options.disabled(key)) return false
        val from = listContaining(key, lists) ?: return false
        val listOrder = listOrder()
        val rank = { k: String -> listOrder.indexOf(listContaining(k, lists)).let { if (it < 0) Int.MAX_VALUE else it } }
        val candidates = (options.group(key) + key).distinct().filter { member ->
            val own = listContaining(member, lists) ?: return@filter false
            member == key || (!options.disabled(member) && (own == from || options.accepts(member, from)))
        }
        val keys = candidates.sortedWith(compareBy({ rank(it) }, { lists.getValue(listContaining(it, lists)!!).indexOf(it) }))
        origins = keys.associateWith { listContaining(it, lists)!! }
        val before = lists.getValue(from).takeWhile { it != key }.count { it !in keys }
        startLists = lists
        val d = TransferDraft(key, keys, from, arrange(lists, keys, from, before), pointer)
        options.step { draft = d }
        say(TransferMessageType.Grab, key, keys, d.lists)
        return true
    }

    /** Moves the picked-up item to a place in [list]. Returns whether it moved. */
    public fun moveTo(list: String, index: Int): Boolean = moveTo(list, index, announce = true)

    private fun moveTo(list: String, index: Int, announce: Boolean): Boolean {
        val d = draft ?: return false
        val key = d.key ?: return false
        if (list !in d.lists || !takes(d.keys, list)) return false
        val next = arrange(d.lists, d.keys, list, index)
        if (next == d.lists) return false
        val nextDraft = d.copy(lists = next)
        options.step { draft = nextDraft }
        if (announce) say(TransferMessageType.Move, key, d.keys, next)
        return true
    }

    private fun currentList(d: TransferDraft): String = listContaining(d.key!!, d.lists)!!

    private fun restIndex(d: TransferDraft): Int = d.lists.getValue(currentList(d)).indexOfFirst { it in d.keys }

    /** Drops the picked-up item where it is, in one change. Returns whether new lists were committed. */
    public fun drop(): Boolean {
        val d = draft ?: return false
        val key = d.key ?: return false
        val reason = if (d.pointer) TransferReason.Drag else TransferReason.MoveKey
        val source = if (d.pointer) pointerKind.toChangeSource() else ChangeSource.Keyboard
        endPointer()
        if (d.lists == startLists) {
            options.step { draft = null }
            say(TransferMessageType.Drop, key, d.keys, d.lists)
            return false
        }
        val to = currentList(d)
        val details = ChangeDetails(reason, source)
        val change = TransferChange(
            details, key, origins[key] ?: d.from, to, d.lists.getValue(to).indexOf(key),
            d.keys.map { TransferMoved(it, origins[it] ?: d.from) },
        )
        val accepted = options.set(d.lists, change) && !details.canceled
        options.step { draft = null }
        if (!accepted) {
            say(TransferMessageType.Cancel, key, d.keys, startLists)
            return false
        }
        lists = d.lists
        say(TransferMessageType.Drop, key, d.keys, lists)
        return true
    }

    /** Puts the picked-up item back where it was. Returns whether something was put back. */
    public fun cancel(): Boolean {
        val d = draft ?: return false
        endPointer()
        options.step { draft = null }
        d.key?.let { say(TransferMessageType.Cancel, it, d.keys, startLists) }
        return true
    }

    /**
     * Moves an item to [index] of [list] at once, in one change (ui-sdk `move`). Respects `accepts`; `disabled` is a
     * rule for people, so code can move any item. Returns whether the move went through.
     */
    public fun move(key: String, list: String, index: Int): Boolean {
        if (draft != null || list !in lists) return false
        val from = listContaining(key, lists) ?: return false
        if (from != list && !options.accepts(key, list)) return false
        val next = arrange(lists, listOf(key), list, index)
        if (next == lists) return false
        val details = ChangeDetails(TransferReason.Imperative, ChangeSource.Programmatic)
        val change = TransferChange(details, key, from, list, next.getValue(list).indexOf(key), listOf(TransferMoved(key, from)))
        if (!options.set(next, change) || details.canceled) return false
        lists = next
        say(TransferMessageType.Drop, key, listOf(key), next)
        return true
    }

    /** The owner changed the lists from elsewhere: a move in progress carries on over them, or ends if its item went away. */
    public fun updateLists(next: Map<String, List<String>>) {
        lists = next
        val d = draft ?: return
        val key = d.key ?: return
        val list = currentList(d)
        val keys = d.keys.filter { listContaining(it, next) != null }
        if (listContaining(key, next) == null || list !in next || !takes(keys, list)) {
            cancel()
            return
        }
        startLists = next
        draft = d.copy(keys = keys, lists = arrange(next, keys, list, restIndex(d)))
    }

    // ---- keyboard ---------------------------------------------------------------------------------------------

    /**
     * Handles a key on an item. Space or Enter (without Alt, Control or Meta) picks it up or drops it. While it is up,
     * Up, Down, Home and End move it within its list, Left and Right carry it to the previous or next list that takes it,
     * Escape puts it back and Tab puts it back and returns false. While up every other key is consumed.
     */
    public fun keydown(input: KeyInput, key: String): Boolean {
        val d = draft
        if (d?.key == null) {
            if (input.isActivation && !input.hasShortcutModifier) return grab(key, pointer = false)
            return false
        }
        if (d.pointer) return false
        val list = currentList(d)
        val at = restIndex(d)
        val restSize = d.lists.getValue(list).count { it !in d.keys }
        when (input.key) {
            " ", "Enter" -> drop()
            "Escape" -> cancel()
            "Tab" -> {
                cancel()
                return false
            }
            "ArrowUp" -> moveTo(list, at - 1)
            "ArrowDown" -> moveTo(list, at + 1)
            "Home" -> moveTo(list, 0)
            "End" -> moveTo(list, restSize)
            "ArrowLeft", "ArrowRight" -> {
                val forward = (input.key == "ArrowRight") != options.rtl()
                val order = listOrder()
                var i = order.indexOf(list)
                while (true) {
                    i += if (forward) 1 else -1
                    val candidate = order.getOrNull(i) ?: break
                    if (candidate in d.lists && takes(d.keys, candidate)) {
                        moveTo(candidate, at)
                        break
                    }
                }
            }
            else -> Unit
        }
        return true
    }

    /** Focus moved elsewhere: puts a keyboard-picked item back. */
    public fun focusLost() {
        if (draft?.pointer == false) cancel()
    }

    // ---- pointer ----------------------------------------------------------------------------------------------

    /**
     * A press on the item [key]. Returns the [DragSession] to feed the pointer's later events to, or null when the press
     * doesn't start a drag. The list under the pointer is the one it's over, else the nearest, and a list that doesn't take
     * the item leaves it where it last could go.
     */
    public fun pointerDown(down: PointerInput, key: String): DragSession? {
        if (down.button != 0 || down.defaultPrevented || draft != null || options.disabled(key)) return null
        if (listContaining(key, lists) == null) return null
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
                onEnd = { _, canceled ->
                    options.autoScroll?.stop()
                    if (canceled) cancel() else drop()
                    dragOffset = null
                },
            ),
        )
        session = s
        return s
    }

    /** Finds the item's list and place under the last pointer position again (after a scroll moved things beneath it). */
    public fun retarget() {
        val d = draft ?: return
        val p = pointerNow ?: return
        if (!d.pointer || d.key == null) return
        val listRects = options.listRects()
        val over = listRects.entries.firstOrNull { it.value.contains(p) }?.key
            ?: listRects.entries.minByOrNull { it.value.distanceTo(p) }?.key
            ?: currentList(d)
        val itemRects = options.itemRects()
        val rest = d.lists[over].orEmpty().filter { it !in d.keys }
        val index = rest.count { k -> itemRects[k]?.let { it.centerY < p.y } == true }
        moveTo(over, index)
    }

    private fun endPointer() {
        session?.stop()
        session = null
        options.autoScroll?.stop()
        dragOffset = null
        pointerStart = null
        pointerNow = null
    }

    /** Stops any drag, for when the owner is destroyed. */
    public fun dispose() {
        endPointer()
    }
}

/** Creates a [TransferState] over [lists] (ui-sdk `createTransfer`). */
public fun createTransfer(lists: Map<String, List<String>>, options: TransferOptions): TransferState = TransferState(lists, options)
