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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.drag.AutoScrollOptions
import com.mikepenz.uisdk.core.drag.TreeReorderChange
import com.mikepenz.uisdk.core.drag.TreeReorderDraft
import com.mikepenz.uisdk.core.drag.TreeReorderMessage
import com.mikepenz.uisdk.core.drag.TreeReorderOptions
import com.mikepenz.uisdk.core.drag.TreeReorderRow
import com.mikepenz.uisdk.core.drag.TreeReorderState
import com.mikepenz.uisdk.core.drag.createTreeReorder
import com.mikepenz.uisdk.core.platform.Politeness
import kotlinx.coroutines.flow.collectLatest

/**
 * The Compose side of ui-sdk `createTreeReorder`: reorders and re-nests the rows of a flattened tree, bringing children
 * along. [rows] and [draft] are observable; mark each visible row with [treeReorderItem].
 */
@Stable
public class TreeReorderHandle internal constructor() {
    internal lateinit var core: TreeReorderState
    private var version by mutableIntStateOf(0)
    internal val itemBounds = mutableStateMapOf<String, Rect>()
    internal var startBounds: Map<String, Rect> = emptyMap()
    internal var holder: AutoScrollHolder? = null
    internal val focused = HashSet<String>()

    /** Whether a drag shows a copy above the page instead of translating the row (ui-sdk `preview`). */
    internal var preview: Boolean by mutableStateOf(false)

    internal fun touch() {
        version++
    }

    private var lastSignature: Any? = Unit

    internal fun sync() {
        val next = listOf(core.draft, core.dragOffset, core.rows)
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

    /** The rows to render: the draft's while a row moves, else the committed rows. Observable. */
    public val rows: List<TreeReorderRow> get() = observe().let { core.rows() }

    /** The committed rows. Observable. */
    public val value: List<TreeReorderRow> get() = observe().let { core.rows }

    /** The move in progress, or null. Observable. */
    public val draft: TreeReorderDraft? get() = observe().let { core.draft }

    /** How far the pointer dragged the row from where it was pressed, or null at rest. Observable. */
    public val dragOffset: Offset? get() = observe().let { core.dragOffset?.let { Offset(it.x.toFloat(), it.y.toFloat()) } }

    /** Whether [key] is picked up, with its children. Observable. */
    public fun moving(key: String): Boolean = observe().let { core.moving(key) }

    /** Whether a pointer is dragging [key]. Observable. */
    public fun dragging(key: String): Boolean = observe().let { core.dragging(key) }

    /** Picks [key] up. */
    public fun grab(key: String): Boolean = track { core.grab(key) }

    /** Drops the picked-up row and commits the rows. */
    public fun drop(): Boolean = track { core.drop() }

    /** Puts the picked-up row back. */
    public fun cancel(): Boolean = track { core.cancel() }

    /** Moves [key] and its children before [before] (or to the end) at the nearest fitting [depth], reason `imperative`. */
    public fun move(key: String, before: String?, depth: Int): Boolean = track { core.move(key, before, depth) }
}

/**
 * Creates the tree-reorder behavior (ui-sdk `createTreeReorder`) over [rows] (a depth-annotated flattened tree).
 * Controlled when [value] is non-null: [onValueChange] hears the new rows on drop with the [TreeReorderChange]
 * (key, new parent, index; `change.details.cancel()` refuses). [indent] is how far a drag sideways changes depth,
 * [maxDepth] limits nesting, [visible] hides collapsed rows from placement. With [preview] and a `DragPreviewHost`
 * above, a pointer drag carries a copy of the row (ui-sdk `preview`).
 */
@Composable
public fun rememberTreeReorder(
    value: List<TreeReorderRow>? = null,
    defaultValue: List<TreeReorderRow> = emptyList(),
    onValueChange: ((List<TreeReorderRow>, TreeReorderChange) -> Unit)? = null,
    indent: Dp = 24.dp,
    maxDepth: Int? = null,
    disabled: (String) -> Boolean = { false },
    visible: (String) -> Boolean = { true },
    label: (String) -> String? = { null },
    message: ((TreeReorderMessage) -> String)? = null,
    announce: ((String) -> Unit)? = null,
    autoScroll: ReorderAutoScroll? = ReorderAutoScroll(),
    preview: Boolean = false,
): TreeReorderHandle {
    val rtl = isRtl()
    val density = LocalDensity.current
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestIndent by rememberUpdatedState(with(density) { indent.toPx().toDouble() })
    val latestMaxDepth by rememberUpdatedState(maxDepth)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestVisible by rememberUpdatedState(visible)
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.treeReorderMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val latestRtl by rememberUpdatedState(rtl)
    val reporter = rememberChangeReporter()
    val handle = remember {
        val created = TreeReorderHandle()
        val holder = autoScroll?.let { auto ->
            AutoScrollHolder(AutoScrollOptions(auto.edge, auto.speed, auto.inset)) { dx, dy ->
                created.shiftBounds(-dx.toFloat(), -dy.toFloat())
                created.core.retarget()
                created.touch()
            }
        }
        created.holder = holder
        created.core = createTreeReorder(
            value ?: defaultValue,
            TreeReorderOptions(
                set = { rows, change ->
                    latestChange?.invoke(rows, change)
                    reporter.report(rows, created.core.rows, change.details)
                    !change.details.canceled
                },
                indent = { latestIndent },
                maxDepth = { latestMaxDepth },
                disabled = { latestDisabled(it) },
                visible = { latestVisible(it) },
                label = { latestLabel(it) },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
                rects = { created.itemBounds.mapValues { it.value.toCore() } },
                rtl = { latestRtl },
                autoScroll = holder?.autoScroll,
            ),
        )
        created
    }
    SideEffect { handle.preview = preview }
    if (value != null) {
        SideEffect {
            if (handle.core.rows != value) handle.track { handle.core.updateRows(value) }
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

/** Marks the scrolling container of a tree-reorder list: auto-scrolls [scrollState] along [vertical] near its edges. */
public fun Modifier.treeReorderContainer(handle: TreeReorderHandle, scrollState: ScrollableState, vertical: Boolean = true): Modifier =
    scrollContainer({ handle.holder }, scrollState, vertical)

/**
 * Makes this element the tree row [key]: pointer drag (sideways movement changes the depth), keys (Space/Enter pick up
 * and drop, Up/Down move past the next row, Left/Right change the level, Home/End, Escape and Tab put back), focus and translation.
 */
public fun Modifier.treeReorderItem(handle: TreeReorderHandle, key: String, disabled: Boolean = false, translate: Boolean = true): Modifier =
    sortableItem(
        SortableBinding(
            key = key,
            bounds = handle.itemBounds,
            startBounds = { handle.startBounds[key] },
            begin = { down ->
                val session = handle.core.pointerDown(down, key)
                if (session != null && handle.startBounds.isEmpty()) handle.startBounds = handle.itemBounds.toMap()
                session
            },
            keydown = { input -> handle.track { handle.core.keydown(input, key) } },
            focusLost = { handle.track { handle.core.focusLost() } },
            touch = {
                if (handle.core.draft == null) handle.startBounds = emptyMap()
                handle.sync()
            },
            moving = { handle.moving(key) },
            dragging = { handle.dragging(key) },
            dragOffset = { handle.dragOffset },
            keyboardMoving = { handle.draft?.pointer == false },
            focused = handle.focused,
            preview = { handle.preview },
        ),
        !disabled,
        translate,
    )
