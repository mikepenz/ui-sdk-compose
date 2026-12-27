package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.roundToInt

/** A row of a tree in reading order: its [key] and how deep it sits, starting at 0. */
public data class TreeReorderRow(val key: String, val depth: Int)

/** Why the rows changed (ui-sdk `TreeReorderReason`). */
public enum class TreeReorderReason(override val id: String) : ChangeReason {
    /** A pointer dropped the item. */
    Drag("drag"),

    /** The keyboard, or `drop()`, dropped the item. */
    MoveKey("move-key"),

    /** Your code called [TreeReorderState.move]. */
    Imperative("imperative"),
}

/**
 * The move in progress (ui-sdk `TreeReorderDraft`): the picked-up [key], every key moving with it ([keys], the row
 * and everything under it), the [rows] as they show now, whether a [pointer] drags, and where the item sits among the
 * rows left on screen ([slot]) at which [depth].
 */
public data class TreeReorderDraft(
    val key: String?,
    val keys: List<String>,
    val rows: List<TreeReorderRow>,
    val pointer: Boolean,
    val slot: Int,
    val depth: Int,
)

/** What `set` learns about a tree move: the item, its new [parent] (null at the top level) and its [index] among that parent's children. */
public class TreeReorderChange(
    /** The reason and source, with `cancel()`. */
    public val details: ChangeDetails<TreeReorderReason>,
    /** The item that moved. */
    public val key: String,
    /** Its new parent's key, or null at the top level. */
    public val parent: String?,
    /** Its place among that parent's children, from 0. */
    public val index: Int,
)

/** A step an announcement is about. */
public enum class TreeReorderMessageType { Grab, Move, Drop, Cancel }

/** What [TreeReorderOptions.message] receives. */
public data class TreeReorderMessage(
    /** The step. */
    val type: TreeReorderMessageType,
    /** The item's key. */
    val key: String,
    /** What the item is called. */
    val label: String,
    /** Its parent's label, or null at the top level. */
    val parent: String?,
    /** Its level from 1. */
    val level: Int,
    /** Its place among its siblings from 1. */
    val position: Int,
    /** How many siblings it has. */
    val total: Int,
)

/** The default English sentence for a step (ui-sdk `treeReorderMessage`), like "Meetings, level 2 in How We Work, position 2 of 2.". */
public fun treeReorderMessage(message: TreeReorderMessage): String {
    val where = buildString {
        append("level ${message.level}")
        message.parent?.let { append(" in $it") }
        append(", position ${message.position} of ${message.total}")
    }
    return when (message.type) {
        TreeReorderMessageType.Grab -> "Picked up ${message.label}, $where."
        TreeReorderMessageType.Move -> "${message.label}, $where."
        TreeReorderMessageType.Drop -> "Dropped ${message.label}, $where."
        TreeReorderMessageType.Cancel -> "Moved ${message.label} back to $where."
    }
}

/** The index right after the last row under `rows[index]` (ui-sdk `subtreeEnd`). */
public fun subtreeEnd(rows: List<TreeReorderRow>, index: Int): Int {
    val depth = rows[index].depth
    var end = index + 1
    while (end < rows.size && rows[end].depth > depth) end++
    return end
}

/**
 * The options of [TreeReorderState] (ui-sdk `createTreeReorder` options).
 *
 * @param set asks for the new rows and returns whether they went through.
 * @param indent how far a drag goes sideways for one level, in pixels. Defaults to 24.
 * @param maxDepth the deepest an item and the rows under it can go, from 0. Defaults to no limit.
 * @param disabled whether an item can't be picked up; it still moves aside for others.
 * @param visible whether a row takes part (rows inside a closed item are left out but stay in the data).
 * @param label the name screen readers hear. Defaults to the key.
 * @param message the text screen readers hear.
 * @param announce receives each announcement.
 * @param rects measures the visible rows' rectangles in viewport coordinates on every drag move.
 * @param rtl whether the layout runs right to left, flipping sideways moves.
 */
public class TreeReorderOptions(
    public val set: (List<TreeReorderRow>, TreeReorderChange) -> Boolean,
    public val indent: () -> Double = { 24.0 },
    public val maxDepth: () -> Int? = { null },
    public val disabled: (String) -> Boolean = { false },
    public val visible: (String) -> Boolean = { true },
    public val label: (String) -> String? = { null },
    public val message: (TreeReorderMessage) -> String = ::treeReorderMessage,
    public val announce: (String) -> Unit = {},
    public val rects: () -> Map<String, Rect> = { emptyMap() },
    public val rtl: () -> Boolean = { false },
    public val autoScroll: AutoScroll? = null,
    public val preview: Boolean = false,
)

/**
 * Reorders and nests the rows of a tree, bringing their children along (ui-sdk `createTreeReorder`). A move never
 * changes another row's parent: a row can go one level deeper than the visible row above it and no shallower than the one below.
 */
public class TreeReorderState internal constructor(initial: List<TreeReorderRow>, private val options: TreeReorderOptions) {
    /** The committed rows. */
    public var rows: List<TreeReorderRow> = initial
        private set

    /** The move in progress, or null. */
    public var draft: TreeReorderDraft? = null
        private set

    /** How far the pointer dragged the row from where it pressed; null at rest. */
    public var dragOffset: Point? = null
        private set

    private var startRows: List<TreeReorderRow> = initial
    private var desiredDepth = 0
    private var pointerStart: Point? = null
    private var pointerNow: Point? = null
    private var startDepth = 0
    private var pointerKind: PointerKind = PointerKind.Mouse
    private var session: DragSession? = null

    /** The rows to render: the draft's while an item moves, else the committed rows (ui-sdk `tree.rows`). */
    public fun rows(): List<TreeReorderRow> = draft?.rows ?: rows

    /** Whether the row is picked up, by itself or under the item that is. */
    public fun moving(key: String): Boolean = draft?.keys?.contains(key) == true

    /** Whether a pointer is dragging the row, by itself or under the item it drags. */
    public fun dragging(key: String): Boolean = draft?.let { it.pointer && key in it.keys } == true

    private fun labelOf(key: String): String = options.label(key) ?: key

    private fun describe(type: TreeReorderMessageType, key: String, list: List<TreeReorderRow>) {
        val index = list.indexOfFirst { it.key == key }
        if (index < 0) return
        val depth = list[index].depth
        val (parent, position, total) = place(list, index)
        options.announce(
            options.message(
                TreeReorderMessage(type, key, labelOf(key), parent?.let { labelOf(it) }, depth + 1, position + 1, total),
            ),
        )
    }

    /** Returns the parent key, the item's index among its siblings and the sibling count. */
    private fun place(list: List<TreeReorderRow>, index: Int): Triple<String?, Int, Int> {
        val depth = list[index].depth
        var parentIndex = -1
        for (i in index - 1 downTo 0) {
            if (list[i].depth < depth) {
                parentIndex = i
                break
            }
        }
        val start = parentIndex + 1
        var end = list.size
        for (i in index + 1 until list.size) {
            if (list[i].depth < depth) {
                end = i
                break
            }
        }
        val siblings = (start until end).filter { list[it].depth == depth }
        return Triple(if (parentIndex >= 0) list[parentIndex].key else null, siblings.indexOf(index), siblings.size)
    }

    private fun subtree(list: List<TreeReorderRow>, key: String): List<TreeReorderRow> {
        val index = list.indexOfFirst { it.key == key }
        if (index < 0) return emptyList()
        return list.subList(index, subtreeEnd(list, index))
    }

    private fun allowedDepths(visibleRest: List<TreeReorderRow>, slot: Int, height: Int): IntRange {
        val above = visibleRest.getOrNull(slot - 1)
        val below = visibleRest.getOrNull(slot)
        val min = below?.depth ?: 0
        var max = if (above == null) 0 else above.depth + 1
        options.maxDepth()?.let { max = minOf(max, it - height) }
        return min..max
    }

    private fun build(d: TreeReorderDraft, slot: Int, depth: Int): TreeReorderDraft? {
        val key = d.key ?: return null
        val moving = subtree(d.rows, key)
        if (moving.isEmpty()) return null
        val rest = d.rows.filter { it.key !in d.keys }
        val visibleRest = rest.filter { options.visible(it.key) }
        val s = slot.coerceIn(0, visibleRest.size)
        val height = moving.maxOf { it.depth } - moving.first().depth
        val range = allowedDepths(visibleRest, s, height)
        if (range.isEmpty()) return null
        val nextDepth = depth.coerceIn(range.first, range.last)
        val shift = nextDepth - moving.first().depth
        val at = if (s < visibleRest.size) rest.indexOfFirst { it.key == visibleRest[s].key } else rest.size
        val shifted = moving.map { it.copy(depth = it.depth + shift) }
        return d.copy(rows = rest.take(at) + shifted + rest.drop(at), slot = s, depth = nextDepth)
    }

    private fun placeDraft(slot: Int, depth: Int, announce: Boolean = true): Boolean {
        val d = draft ?: return false
        val next = build(d, slot, depth) ?: return false
        if (next.rows == d.rows && next.slot == d.slot && next.depth == d.depth) return false
        draft = next
        if (announce) next.key?.let { describe(TreeReorderMessageType.Move, it, next.rows) }
        return true
    }

    /** Moves the picked-up item to a slot among the visible rows left on screen, as near [depth] as fits (ui-sdk `place`). */
    public fun place(slot: Int, depth: Int): Boolean {
        desiredDepth = depth
        return placeDraft(slot, depth)
    }

    /** Picks a row up with everything under it, as Space does. Returns whether it did. */
    public fun grab(key: String): Boolean = grab(key, pointer = false)

    private fun grab(key: String, pointer: Boolean): Boolean {
        if (draft != null || options.disabled(key)) return false
        val index = rows.indexOfFirst { it.key == key }
        if (index < 0) return false
        val keys = subtree(rows, key).map { it.key }
        val visibleBefore = rows.take(index).count { options.visible(it.key) }
        val d = TreeReorderDraft(key, keys, rows, pointer, visibleBefore, rows[index].depth)
        startRows = rows
        desiredDepth = rows[index].depth
        draft = d
        describe(TreeReorderMessageType.Grab, key, rows)
        return true
    }

    /** Drops the picked-up item where it is. Returns whether new rows were committed. */
    public fun drop(): Boolean {
        val d = draft ?: return false
        val key = d.key ?: return false
        val reason = if (d.pointer) TreeReorderReason.Drag else TreeReorderReason.MoveKey
        val source = if (d.pointer) pointerKind.toChangeSource() else ChangeSource.Keyboard
        return commitDrop(d, key, reason, source)
    }

    private fun commitDrop(d: TreeReorderDraft, key: String, reason: TreeReorderReason, source: ChangeSource): Boolean {
        endPointer()
        if (d.rows == startRows) {
            draft = null
            describe(TreeReorderMessageType.Drop, key, d.rows)
            return false
        }
        val index = d.rows.indexOfFirst { it.key == key }
        val (parent, position, _) = place(d.rows, index)
        val details = ChangeDetails(reason, source)
        val accepted = options.set(d.rows, TreeReorderChange(details, key, parent, position)) && !details.canceled
        draft = null
        if (!accepted) {
            describe(TreeReorderMessageType.Cancel, key, startRows)
            return false
        }
        rows = d.rows
        describe(TreeReorderMessageType.Drop, key, rows)
        return true
    }

    /** Puts the picked-up item back. Returns whether something was put back. */
    public fun cancel(): Boolean {
        val d = draft ?: return false
        endPointer()
        draft = null
        d.key?.let { describe(TreeReorderMessageType.Cancel, it, startRows) }
        return true
    }

    /**
     * Moves [key] and its children before the row [before], or to the end when null, at the nearest depth that fits
     * there (ui-sdk `move`). Keeps to `maxDepth` and reports `imperative`; `disabled` doesn't apply. Returns whether it went through.
     */
    public fun move(key: String, before: String?, depth: Int): Boolean {
        if (draft != null) return false
        val index = rows.indexOfFirst { it.key == key }
        if (index < 0) return false
        val moving = rows.subList(index, subtreeEnd(rows, index))
        val keys = moving.map { it.key }.toSet()
        if (before != null && (before in keys || rows.none { it.key == before })) return false
        val rest = rows.filter { it.key !in keys }
        val at = if (before == null) rest.size else rest.indexOfFirst { it.key == before }
        val height = moving.maxOf { it.depth } - moving.first().depth
        val range = allowedDepths(rest, at, height)
        if (range.isEmpty()) return false
        val target = depth.coerceIn(range.first, range.last)
        val shift = target - moving.first().depth
        val next = rest.take(at) + moving.map { it.copy(depth = it.depth + shift) } + rest.drop(at)
        if (next == rows) return false
        val (parent, position, _) = place(next, at)
        val details = ChangeDetails(TreeReorderReason.Imperative, ChangeSource.Programmatic)
        if (!options.set(next, TreeReorderChange(details, key, parent, position)) || details.canceled) return false
        rows = next
        describe(TreeReorderMessageType.Drop, key, next)
        return true
    }

    /** The owner changed the rows from elsewhere: a move in progress carries on over them, or ends if its item went away. */
    public fun updateRows(next: List<TreeReorderRow>) {
        rows = next
        val d = draft ?: return
        val key = d.key
        if (key == null || next.none { it.key == key }) {
            cancel()
            return
        }
        val keys = subtree(next, key).map { it.key }
        val rebuilt = build(d.copy(keys = keys, rows = next), d.slot, d.depth)
        draft = rebuilt ?: d.copy(keys = keys, rows = next)
    }

    /**
     * Handles a key on a row. Space or Enter (without Alt, Control or Meta) picks it up or drops it; while up, Up and
     * Down move it past the next row, Left and Right change its level (swapped in right to left), Home and End go to
     * the ends, Escape puts it back and Tab puts it back and returns false. While up every other key is consumed.
     */
    public fun keydown(input: KeyInput, key: String): Boolean {
        val d = draft
        if (d?.key == null) {
            if (input.isActivation && !input.hasShortcutModifier) return grab(key, pointer = false)
            return false
        }
        if (d.pointer) return false
        val rtl = options.rtl()
        val visibleRest = d.rows.filter { it.key !in d.keys && options.visible(it.key) }
        when (input.key) {
            " ", "Enter" -> drop()
            "Escape" -> cancel()
            "Tab" -> {
                cancel()
                return false
            }
            "ArrowUp" -> placeDraft(d.slot - 1, desiredDepth)
            "ArrowDown" -> placeDraft(d.slot + 1, desiredDepth)
            "Home" -> placeDraft(0, desiredDepth)
            "End" -> placeDraft(visibleRest.size, desiredDepth)
            "ArrowRight", "ArrowLeft" -> {
                val deeper = (input.key == "ArrowRight") != rtl
                val wanted = d.depth + if (deeper) 1 else -1
                placeDraft(d.slot, wanted)
                desiredDepth = wanted
            }
            else -> Unit
        }
        return true
    }

    /**
     * A press on the row [key]. Returns the [DragSession] to feed the pointer's later events to, or null when the press
     * doesn't start a drag. Up and down move the row between the others, sideways changes its level by [TreeReorderOptions.indent].
     */
    public fun pointerDown(down: PointerInput, key: String): DragSession? {
        if (down.button != 0 || down.defaultPrevented || draft != null || options.disabled(key)) return null
        val index = rows.indexOfFirst { it.key == key }
        if (index < 0) return null
        session?.stop()
        pointerStart = down.point
        pointerNow = down.point
        startDepth = rows[index].depth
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

    /** Finds the item's slot and level under the last pointer position again (after a scroll moved the rows beneath it). */
    public fun retarget() {
        val d = draft ?: return
        val p = pointerNow ?: return
        val start = pointerStart ?: return
        if (!d.pointer || d.key == null) return
        val rects = options.rects()
        val visibleRest = d.rows.filter { it.key !in d.keys && options.visible(it.key) }
        val slot = visibleRest.count { r -> rects[r.key]?.let { it.centerY < p.y } == true }
        val dx = if (options.rtl()) start.x - p.x else p.x - start.x
        val levels = (dx / options.indent()).roundToInt()
        desiredDepth = startDepth + levels
        placeDraft(slot, desiredDepth)
    }

    /** Focus moved elsewhere: puts a keyboard-picked item back. */
    public fun focusLost() {
        if (draft?.pointer == false) cancel()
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

/** Creates a [TreeReorderState] over [rows] (ui-sdk `createTreeReorder`). */
public fun createTreeReorder(rows: List<TreeReorderRow>, options: TreeReorderOptions): TreeReorderState = TreeReorderState(rows, options)
