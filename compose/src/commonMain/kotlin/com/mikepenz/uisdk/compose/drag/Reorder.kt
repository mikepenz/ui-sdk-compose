package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.gestures.Orientation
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.drag.AutoScrollOptions
import com.mikepenz.uisdk.core.drag.ReorderDraft
import com.mikepenz.uisdk.core.drag.ReorderMessage
import com.mikepenz.uisdk.core.drag.ReorderOptions
import com.mikepenz.uisdk.core.drag.ReorderOrientation
import com.mikepenz.uisdk.core.drag.ReorderReason
import com.mikepenz.uisdk.core.drag.ReorderState
import com.mikepenz.uisdk.core.drag.Scroller
import com.mikepenz.uisdk.core.drag.createReorder
import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.gesture.CoroutineScheduler
import com.mikepenz.uisdk.core.platform.Politeness
import kotlinx.coroutines.flow.collectLatest

/**
 * The Compose side of ui-sdk `createReorder`: wraps the core [ReorderState] with snapshot state so reading [order],
 * [draft], [dragOffset] or [moving] in composition recomposes. Pointer drag (after 3 px), keyboard (Space/Enter picks
 * up, arrows/Home/End move, Escape or Tab puts back, Space/Enter drops) and screen-reader announcements come from the core.
 *
 * Make one with [rememberReorder], mark every item with [reorderItem] and the scrolling list with [reorderContainer]
 * for auto-scroll. Items are identified by string keys.
 */
@Stable
public class ReorderHandle internal constructor() {
    internal lateinit var core: ReorderState
    private var version by mutableIntStateOf(0)
    internal val itemBounds = mutableStateMapOf<String, Rect>()
    internal var startBounds: Map<String, Rect> = emptyMap()
    internal var holder: AutoScrollHolder? = null
    internal val focused = HashSet<String>()

    /** Whether a drag shows a copy above the page instead of translating the item (ui-sdk `preview`). */
    internal var preview: Boolean by mutableStateOf(false)

    internal fun touch() {
        version++
    }

    private var lastSignature: Any? = Unit

    internal fun sync() {
        val next = listOf(core.draft, core.dragOffset, core.value)
        if (next != lastSignature) {
            lastSignature = next
            version++
        }
    }

    internal fun <T> track(block: () -> T): T = block().also { version++ }

    private fun observe(): Int = version

    internal fun shiftBounds(dx: Float, dy: Float) {
        for ((k, r) in itemBounds.toMap()) itemBounds[k] = r.translate(dx, dy)
    }

    /** The order to render: the draft's while an item moves, else the committed value. Observable. */
    public val order: List<String> get() = observe().let { core.order() }

    /** The committed order. Observable. */
    public val value: List<String> get() = observe().let { core.value }

    /** The move in progress (or the dropped draft waiting for a controlled value), or null. Observable. */
    public val draft: ReorderDraft? get() = observe().let { core.draft }

    /** How far the pointer dragged the item from where it was pressed, in root pixels (`--drag-x`/`--drag-y`), or null at rest. Observable. */
    public val dragOffset: Offset? get() = observe().let { core.dragOffset?.let { Offset(it.x.toFloat(), it.y.toFloat()) } }

    /** Whether an item is picked up (by pointer or keyboard). Observable. */
    public val isMoving: Boolean get() = observe().let { core.isMoving }

    /** Whether [key] is picked up, alone or with its group (`data-moving`). Observable. */
    public fun moving(key: String): Boolean = observe().let { core.moving(key) }

    /** Whether a pointer is dragging [key] (`data-dragging`). Observable. */
    public fun dragging(key: String): Boolean = observe().let { core.dragging(key) }

    /** Picks [key] up as Space does. */
    public fun grab(key: String): Boolean = track { core.grab(key) }

    /** Moves the picked-up item to [index] among the others. */
    public fun moveTo(index: Int): Boolean = track { core.moveTo(index) }

    /** Drops the picked-up item and commits the order. */
    public fun drop(): Boolean = track { core.drop() }

    /** Puts the picked-up item back. */
    public fun cancel(): Boolean = track { core.cancel() }

    /** Moves [key] to [index] at once with reason `imperative` (your own move buttons). */
    public fun move(key: String, index: Int): Boolean = track { core.move(key, index) }
}

/** Edge and speed of [rememberReorder]'s auto-scroll while an item is dragged near the edge of its [reorderContainer]. */
public class ReorderAutoScroll(
    /** How far in from an edge scrolling starts, in pixels. */
    public val edge: Double = 48.0,
    /** The fastest it scrolls, in pixels per frame. */
    public val speed: Double = 18.0,
    /** What covers an edge of the scroller, such as a sticky header; scrolling starts from inside it (ui-sdk `inset`). */
    public val inset: (Scroller) -> Insets = { Insets.Zero },
)

/**
 * Creates the reorder behavior (ui-sdk `createReorder`) for a list of string keys.
 *
 * Controlled when [value] is non-null: [onValueChange] receives the new order once, on drop (or for an imperative move)
 * with the reason; call `details.cancel()` to refuse. The dropped draft stays on screen until you pass the accepted order
 * back (or a second passes). Uncontrolled from [defaultValue] otherwise.
 *
 * [orientation] selects the arrow keys and how a pointer finds its place; [group] returns the keys that move with the
 * picked-up one; [disabled] items can't be picked up but still move aside; [label] names an item for screen readers,
 * announced through [announce] (default: the assertive region of the nearest `AnnouncerHost`) with [message].
 * [autoScroll] scrolls the [reorderContainer] near its edges (null turns it off).
 *
 * With [preview] and a `DragPreviewHost` above, a pointer drag carries a copy of the item above everything else while the
 * item itself shows where it would drop (ui-sdk `preview`). [step] runs every change to what the list shows with a
 * `commit` function it must call once, so you can animate the glide (ui-sdk `step`).
 */
@Composable
public fun rememberReorder(
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>, ChangeDetails<ReorderReason>) -> Unit)? = null,
    orientation: ReorderOrientation = ReorderOrientation.Vertical,
    group: (String) -> List<String> = { listOf(it) },
    disabled: (String) -> Boolean = { false },
    label: (String) -> String? = { null },
    message: ((ReorderMessage) -> String)? = null,
    announce: ((String) -> Unit)? = null,
    autoScroll: ReorderAutoScroll? = ReorderAutoScroll(),
    preview: Boolean = false,
    step: ((commit: () -> Unit) -> Unit)? = null,
): ReorderHandle {
    val scope = rememberCoroutineScope()
    val rtl = isRtl()
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestOrientation by rememberUpdatedState(orientation)
    val latestGroup by rememberUpdatedState(group)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.reorderMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val latestRtl by rememberUpdatedState(rtl)
    val latestStepper by rememberUpdatedState(step)
    val reporter = rememberChangeReporter()
    val controlled = value != null
    val handle = remember(controlled) {
        val created = ReorderHandle()
        val holder = autoScroll?.let { auto -> AutoScrollHolder(AutoScrollOptions(auto.edge, auto.speed, auto.inset)) { dx, dy ->
                // Items only re-measure on the next layout; move the known bounds by what scrolled so the drag finds its place now.
                created.shiftBounds(-dx.toFloat(), -dy.toFloat())
                created.core.retarget()
                created.touch()
            } }
        created.holder = holder
        created.core = createReorder(
            value ?: defaultValue,
            ReorderOptions(
                set = { order, details ->
                    latestChange?.invoke(order, details)
                    if (!details.canceled) {
                        reporter.reportValue(
                            next = order,
                            current = { created.core.value },
                            details = details,
                            ask = { restored, again -> latestChange?.invoke(restored, again) },
                            write = { restored -> if (!controlled) created.track { created.core.updateValue(restored) } },
                        )
                    }
                    !details.canceled
                },
                orientation = { latestOrientation },
                group = { latestGroup(it) },
                disabled = { latestDisabled(it) },
                label = { latestLabel(it) },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
                rects = { created.itemBounds.mapValues { it.value.toCore() } },
                rtl = { latestRtl },
                step = { commit ->
                    val before = created.core.draft
                    latestStepper?.invoke(commit) ?: commit()
                    if (created.core.draft == null) created.holder?.reset()
                    if (before == null && created.core.draft?.pointer == true) created.startBounds = created.itemBounds.toMap()
                    created.touch()
                },
                autoScroll = holder?.autoScroll,
                controlled = controlled,
                scheduler = CoroutineScheduler(scope),
            ),
        )
        created
    }
    SideEffect { handle.preview = preview }
    if (value != null) {
        SideEffect {
            if (handle.core.value != value) handle.track { handle.core.updateValue(value) }
        }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    if (autoScroll != null) {
        LaunchedEffect(handle) {
            // Every pointer move restarts a per-frame loop that runs only while something actually scrolls.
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

/**
 * Marks the scrolling container of a reorderable list: its bounds are the auto-scroll area and [scrollState] (a
 * `LazyListState`, `ScrollState`...) is what scrolls, along [orientation]. Items measured while off screen are not
 * known to the drag, so a lazy list only reorders among its composed items.
 */
public fun Modifier.reorderContainer(
    handle: ReorderHandle,
    scrollState: ScrollableState,
    orientation: Orientation = Orientation.Vertical,
): Modifier = scrollContainer({ handle.holder }, scrollState, orientation == Orientation.Vertical)

/**
 * Makes this element the reorder item [key] (ui-sdk `reorder.item`): reports its bounds, starts a pointer drag on a
 * primary press (consuming the gesture once it started), handles the keyboard (Space/Enter pick up and drop, arrows
 * move, Escape and Tab put back), and while a pointer drags it translates the element along with the pointer. Pass
 * `translate = false` to draw the dragged item yourself from [ReorderHandle.dragOffset].
 * Semantics carry [com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings.pickedUp] as `stateDescription` while it moves. The element is focusable.
 */
public fun Modifier.reorderItem(
    handle: ReorderHandle,
    key: String,
    disabled: Boolean = false,
    translate: Boolean = true,
): Modifier = sortableItem(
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
        preview = { handle.preview },
        previewCount = { handle.draft?.keys?.size ?: 1 },
    ),
    !disabled,
    translate,
)
