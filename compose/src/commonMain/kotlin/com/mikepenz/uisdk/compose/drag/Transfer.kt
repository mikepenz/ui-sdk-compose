package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.drag.AutoScrollOptions
import com.mikepenz.uisdk.core.drag.TransferChange
import com.mikepenz.uisdk.core.drag.TransferDraft
import com.mikepenz.uisdk.core.drag.TransferMessage
import com.mikepenz.uisdk.core.drag.TransferOptions
import com.mikepenz.uisdk.core.drag.TransferState
import com.mikepenz.uisdk.core.drag.createTransfer
import com.mikepenz.uisdk.core.platform.Politeness
import kotlinx.coroutines.flow.collectLatest

/**
 * The Compose side of ui-sdk `createTransfer`: moves items between named lists (kanban columns) or within one, by
 * pointer or keyboard, with the same keys as reorder plus Left/Right to jump between lists. [lists] and [draft] are
 * observable; mark each list with [transferList] and each item with [transferItem].
 */
@Stable
public class TransferHandle internal constructor() {
    internal lateinit var core: TransferState
    private var version by mutableIntStateOf(0)
    internal val itemBounds = mutableStateMapOf<String, Rect>()
    internal val listBounds = mutableStateMapOf<String, Rect>()
    internal var startBounds: Map<String, Rect> = emptyMap()
    internal var holder: AutoScrollHolder? = null
    internal val focused = HashSet<String>()

    /** Whether a drag shows a copy above the page instead of translating the item. */
    internal var preview: Boolean by mutableStateOf(false)

    internal fun touch() {
        version++
    }

    private var lastSignature: Any? = Unit

    internal fun sync() {
        val next = listOf(core.draft, core.dragOffset, core.lists)
        if (next != lastSignature) {
            lastSignature = next
            version++
        }
    }

    internal fun <T> track(block: () -> T): T = block().also { version++ }

    private fun observe(): Int = version

    internal fun shiftBounds(dx: Float, dy: Float) {
        for ((k, r) in itemBounds.toMap()) itemBounds[k] = r.translate(dx, dy)
        for ((k, r) in listBounds.toMap()) listBounds[k] = r.translate(dx, dy)
    }

    /** The lists to render: the draft's while an item moves, else the committed lists. Observable. */
    public val lists: Map<String, List<String>> get() = observe().let { core.lists() }

    /** The committed lists. Observable. */
    public val value: Map<String, List<String>> get() = observe().let { core.lists }

    /** The move in progress, or null. Observable. */
    public val draft: TransferDraft? get() = observe().let { core.draft }

    /** How far the pointer dragged the item from where it was pressed, or null at rest. Observable. */
    public val dragOffset: Offset? get() = observe().let { core.dragOffset?.let { Offset(it.x.toFloat(), it.y.toFloat()) } }

    /** Whether [key] is picked up, alone or with its group. Observable. */
    public fun moving(key: String): Boolean = observe().let { core.moving(key) }

    /** Whether a pointer is dragging [key]. Observable. */
    public fun dragging(key: String): Boolean = observe().let { core.dragging(key) }

    /** Picks [key] up as Space does. */
    public fun grab(key: String): Boolean = track { core.grab(key) }

    /** Moves the picked-up item to [index] of [list]. */
    public fun moveTo(list: String, index: Int): Boolean = track { core.moveTo(list, index) }

    /** Drops the picked-up item and commits the lists. */
    public fun drop(): Boolean = track { core.drop() }

    /** Puts the picked-up item back. */
    public fun cancel(): Boolean = track { core.cancel() }

    /** Moves [key] to [index] of [list] at once with reason `imperative`. */
    public fun move(key: String, list: String, index: Int): Boolean = track { core.move(key, list, index) }
}

/**
 * Creates the transfer behavior (ui-sdk `createTransfer`). Controlled when [value] is non-null: [onValueChange]
 * hears the new lists once on drop with the [TransferChange] (item, from, to, index, moved items; `change.details.cancel()`
 * refuses). Uncontrolled from [defaultValue] otherwise. [accepts] decides whether a list takes an item, [group] returns
 * the keys that move together, [order] lists the list keys left to right for the Left/Right keys. With [preview] and a
 * `DragPreviewHost` above, a pointer drag carries a copy of the item above everything else. [step] runs every change to what
 * the lists show with a `commit` function it must call once, so you can animate the glide (ui-sdk `step`).
 */
@Composable
public fun rememberTransfer(
    value: Map<String, List<String>>? = null,
    defaultValue: Map<String, List<String>> = emptyMap(),
    onValueChange: ((Map<String, List<String>>, TransferChange) -> Unit)? = null,
    order: List<String>? = null,
    accepts: (key: String, list: String) -> Boolean = { _, _ -> true },
    group: (String) -> List<String> = { listOf(it) },
    disabled: (String) -> Boolean = { false },
    label: (String) -> String? = { null },
    listLabel: (String) -> String? = { null },
    message: ((TransferMessage) -> String)? = null,
    announce: ((String) -> Unit)? = null,
    autoScroll: ReorderAutoScroll? = ReorderAutoScroll(),
    preview: Boolean = false,
    step: ((commit: () -> Unit) -> Unit)? = null,
): TransferHandle {
    val rtl = isRtl()
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestOrder by rememberUpdatedState(order)
    val latestAccepts by rememberUpdatedState(accepts)
    val latestGroup by rememberUpdatedState(group)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestLabel by rememberUpdatedState(label)
    val latestListLabel by rememberUpdatedState(listLabel)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.transferMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val latestRtl by rememberUpdatedState(rtl)
    val latestStepper by rememberUpdatedState(step)
    val reporter = rememberChangeReporter()
    val handle = remember {
        val created = TransferHandle()
        val holder = autoScroll?.let { auto ->
            AutoScrollHolder(AutoScrollOptions(auto.edge, auto.speed, auto.inset)) { dx, dy ->
                created.shiftBounds(-dx.toFloat(), -dy.toFloat())
                created.core.retarget()
                created.touch()
            }
        }
        created.holder = holder
        created.core = createTransfer(
            value ?: defaultValue,
            TransferOptions(
                set = { lists, change ->
                    latestChange?.invoke(lists, change)
                    reporter.report(lists, created.core.lists, change.details)
                    !change.details.canceled
                },
                order = { latestOrder },
                accepts = { k, l -> latestAccepts(k, l) },
                group = { latestGroup(it) },
                disabled = { latestDisabled(it) },
                label = { latestLabel(it) },
                listLabel = { latestListLabel(it) },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
                listRects = { created.listBounds.mapValues { it.value.toCore() } },
                itemRects = { created.itemBounds.mapValues { it.value.toCore() } },
                rtl = { latestRtl },
                step = { commit ->
                    val before = created.core.draft
                    latestStepper?.invoke(commit) ?: commit()
                    if (created.core.draft == null) created.holder?.reset()
                    if (before == null && created.core.draft?.pointer == true) created.startBounds = created.itemBounds.toMap()
                    created.touch()
                },
                autoScroll = holder?.autoScroll,
            ),
        )
        created
    }
    SideEffect { handle.preview = preview }
    if (value != null) {
        SideEffect {
            if (handle.core.lists != value) handle.track { handle.core.updateLists(value) }
        }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    if (autoScroll != null) {
        LaunchedEffect(handle) {
            snapshotFlow { if (handle.draft?.pointer == true) handle.dragOffset else null }.collectLatest { offset ->
                if (offset == null) return@collectLatest
                do {
                    withFrameNanos { }
                } while (handle.holder?.autoScroll?.tick() == true)
            }
        }
    }
    return handle
}

/** Marks the scrolling container holding the lists: its bounds are the auto-scroll area for [scrollState] along [vertical]. */
public fun Modifier.transferContainer(handle: TransferHandle, scrollState: ScrollableState, vertical: Boolean = true): Modifier =
    scrollContainer({ handle.holder }, scrollState, vertical)

/** Marks this element as the list [listKey] (a column): its bounds are where an item dropped lands in that list. */
public fun Modifier.transferList(handle: TransferHandle, listKey: String): Modifier = composed {
    DisposableEffect(handle, listKey) { onDispose { handle.listBounds.remove(listKey) } }
    Modifier.onGloballyPositioned { handle.listBounds[listKey] = it.boundsInRoot() }
}

/** Makes this element the item [key] of a transfer: same pointer, keyboard, focus and translation behavior as [reorderItem]. */
public fun Modifier.transferItem(handle: TransferHandle, key: String, disabled: Boolean = false, translate: Boolean = true): Modifier =
    sortableItem(
        SortableBinding(
            key = key,
            bounds = handle.itemBounds,
            startBounds = { handle.startBounds[key] },
            begin = { handle.core.pointerDown(it, key) },
            keydown = { input -> handle.track { handle.core.keydown(input, key) } },
            focusLost = { handle.track { handle.core.focusLost() } },
            touch = handle::sync,
            moving = { handle.moving(key) },
            dragging = { handle.dragging(key) },
            dragOffset = { handle.dragOffset },
            keyboardMoving = { handle.draft?.pointer == false },
            focused = handle.focused,
            pointer = false,
            preview = { handle.preview },
            previewCount = { handle.draft?.keys?.size ?: 1 },
        ),
        !disabled,
        translate,
    )

/**
 * Makes this element the board holding every list and item of [handle]: it owns the pointer gesture, so a drag survives
 * the item being recreated in another list. A primary press on an item (found by its bounds) starts the drag; once it
 * started the events are consumed. Put it on the common parent of the [transferList]s.
 */
public fun Modifier.transferBoard(handle: TransferHandle, disabled: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    Modifier
        .trackFrame(frame)
        .pointerInput(handle, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(
                frame,
                host,
                begin = { down ->
                    val key = handle.itemBounds.entries.lastOrNull { it.value.contains(Offset(down.x.toFloat(), down.y.toFloat())) }?.key
                    key?.let { handle.core.pointerDown(down, it) }
                },
                afterEvent = handle::sync,
            )
        }
}
