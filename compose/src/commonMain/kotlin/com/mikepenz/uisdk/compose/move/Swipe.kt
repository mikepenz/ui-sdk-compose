package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.rememberLayer
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.layer.LayerDismissReason
import com.mikepenz.uisdk.core.move.SwipeActionNav
import com.mikepenz.uisdk.core.move.SwipeActionsOptions
import com.mikepenz.uisdk.core.move.SwipeActionsState
import com.mikepenz.uisdk.core.move.SwipeContentState
import com.mikepenz.uisdk.core.move.SwipeDraft
import com.mikepenz.uisdk.core.move.SwipeFocusRequest
import com.mikepenz.uisdk.core.move.SwipeOpen
import com.mikepenz.uisdk.core.move.SwipeSide
import com.mikepenz.uisdk.core.move.createSwipeActions

/**
 * The Compose side of ui-sdk `createSwipeActions`: buttons behind the rows of a list. Swipe a row aside (or press an
 * arrow key) to show them, keep going past the full-swipe fraction to run the first one. Only one row is open.
 * [openRow], [draft] and [contentState] are observable; use [swipeRow], [swipeContent], [swipeActions] and
 * [swipeActionButton] on the parts.
 */
@Stable
public class SwipeHandle internal constructor() {
    internal lateinit var core: SwipeActionsState
    private val obs = Observable()
    internal val rowBounds = HashMap<String, androidx.compose.ui.geometry.Rect>()
    internal val rowRequesters = HashMap<String, FocusRequester>()
    internal val actionRequesters = HashMap<Pair<String, SwipeSide>, FocusRequester>()

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { listOf(core.draft, core.openRow) }

    internal fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The row whose actions show, or null. Observable. */
    public val openRow: SwipeOpen? get() = observe { core.openRow }

    /** The swipe in progress, or null. Observable. */
    public val draft: SwipeDraft? get() = observe { core.draft }

    /** How far the content of [key] has moved in pixels, positive to the right. Observable. */
    public fun offset(key: String): Double = observe { core.offset(key) }

    /** What the moving content of [key] needs for styling (`--swipe-x`, `data-swipe`, `data-swiping`, `data-full`). Observable. */
    public fun contentState(key: String): SwipeContentState = observe { core.contentState(key) }

    /** Whether the actions on [side] of [key] are inert (closed): skipped by Tab and hidden from screen readers. Observable. */
    public fun actionsInert(key: String, side: SwipeSide): Boolean = observe { core.actionsInert(key, side) }

    /** Opens the actions of [key] on [side], closing another row. Returns false when disabled or without actions there. */
    public fun show(key: String, side: SwipeSide, focus: Boolean = false): Boolean = track { core.show(key, side, focus) }

    /** Closes the open row. */
    public fun close(focus: Boolean = false): Boolean = track { core.close(focus) }
}

/**
 * Creates the swipe-actions behavior (ui-sdk `createSwipeActions`). [onFullSwipe] runs a side's first action when a swipe
 * passes [fullSwipe] of the row's width and returns whether it did; [disabled] rows can't be swiped; [onOpenChange] hears
 * the open row change. Left to right follows the layout direction.
 */
@Composable
public fun rememberSwipeActions(
    onFullSwipe: ((key: String, side: SwipeSide, event: PointerInput?) -> Boolean)? = null,
    fullSwipe: Double = 0.6,
    disabled: (String) -> Boolean = { false },
    onOpenChange: (SwipeOpen?) -> Unit = {},
): SwipeHandle {
    val rtl = isRtl()
    val latestFull by rememberUpdatedState(onFullSwipe)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestOpen by rememberUpdatedState(onOpenChange)
    val latestRtl by rememberUpdatedState(rtl)
    val handle = remember {
        val created = SwipeHandle()
        created.core = createSwipeActions(
            SwipeActionsOptions(
                onFullSwipe = if (onFullSwipe != null) { k, s, e -> latestFull?.invoke(k, s, e) == true } else null,
                fullSwipe = { fullSwipe },
                disabled = { latestDisabled(it) },
                rtl = { latestRtl },
                onOpenChange = {
                    latestOpen(it)
                    created.touch()
                },
            ),
        )
        created
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    // While a row is open a press anywhere but on it closes it (ui-sdk `pressElsewhere`), through the shared layer stack.
    rememberLayer(
        active = handle.openRow != null,
        contains = { point -> handle.openRow?.key?.let { handle.rowBounds[it] }?.contains(point) == true },
        onDismiss = { if (it == LayerDismissReason.OutsidePress) handle.close() },
    )
    // Focus requests the core raises after show/close/Escape are carried out once the elements exist.
    LaunchedEffect(handle) {
        androidx.compose.runtime.snapshotFlow { handle.openRow }.collect {
            when (val request = handle.core.takeFocusRequest()) {
                is SwipeFocusRequest.Row -> handle.rowRequesters[request.key].tryFocus()
                is SwipeFocusRequest.FirstAction -> {
                    androidx.compose.runtime.withFrameNanos { }
                    handle.actionRequesters[request.key to request.side].tryFocus()
                }
                null -> Unit
            }
        }
    }
    return handle
}

/**
 * Makes this element the row [key] (ui-sdk `swipe.row`): reports its width, starts a horizontal swipe after 8 px (more
 * across than up or down; vertical presses stay scrolls), handles Left/Right (opens the end/start actions and focuses the
 * first, closes when pressed back) and Escape (closes and focuses the row), and is focusable. A press on another row
 * closes the open one.
 */
public fun Modifier.swipeRow(handle: SwipeHandle, key: String, disabled: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    val requester = remember { FocusRequester() }
    DisposableEffect(handle, key) {
        handle.rowRequesters[key] = requester
        onDispose {
            handle.rowRequesters.remove(key)
            handle.rowBounds.remove(key)
            handle.core.unbindRow(key)
        }
    }
    Modifier
        .trackFrame(frame)
        .onSizeChanged { handle.core.bindRow(key, it.width.toDouble()) }
        .onGloballyPositioned { handle.rowBounds[key] = it.boundsInRoot() }
        .pointerInput(handle, key, host, !disabled) {
            sessionGestures(
                frame,
                host,
                begin = { down -> if (!disabled) handle.core.pointerDown(down, key) else null },
                afterEvent = handle::sync,
            )
        }
        .onPreviewKeyEvent { event ->
            if (disabled || event.type != KeyEventType.KeyDown) false else handle.track { handle.core.keydown(event.toKeyInput(), key) }
        }
        .focusRequester(requester)
        .focusable(!disabled)
}

/** Makes this element the moving content of row [key]: translated horizontally by the swipe offset. */
public fun Modifier.swipeContent(handle: SwipeHandle, key: String): Modifier =
    graphicsLayer { translationX = handle.offset(key).toFloat() }

/**
 * Makes this element the group of actions on [side] of row [key]: reports its width (how far the row opens) and,
 * while closed, makes it inert: Tab skips it and screen readers see nothing of it. Put it after modifiers that add
 * semantics (a test tag): while closed, Android, iOS and web drop the semantics of later modifiers and of the actions from
 * the merged tree, so a test there looks in the unmerged one (`useUnmergedTree = true`).
 */
public fun Modifier.swipeActions(handle: SwipeHandle, key: String, side: SwipeSide): Modifier = composed {
    val inert = handle.actionsInert(key, side)
    Modifier
        .onSizeChanged { handle.core.bindActions(key, side, it.width.toDouble()) }
        .then(if (inert) Modifier.focusProperties { canFocus = false }.hideSubtreeFromAccessibility() else Modifier)
}

/**
 * Makes this element action number [index] of [count] (counted from the one next to the content) on [side] of row [key]:
 * the arrow away from the content moves to the next action, toward it moves back and closes from the first, Escape closes
 * and focuses the row. [onNavigate] is called with the core's decision when the focus must move to another action
 * ([SwipeActionNav.Focus]); the first action receives focus when the row opens by key.
 */
public fun Modifier.swipeActionButton(
    handle: SwipeHandle,
    key: String,
    side: SwipeSide,
    index: Int,
    count: Int,
    onNavigate: (SwipeActionNav) -> Unit = {},
): Modifier = composed {
    val requester = remember { FocusRequester() }
    DisposableEffect(handle, key, side, index) {
        if (index == 0) handle.actionRequesters[key to side] = requester
        onDispose { if (index == 0) handle.actionRequesters.remove(key to side) }
    }
    Modifier
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) {
                false
            } else {
                val nav = handle.track { handle.core.actionKeydown(event.toKeyInput(), key, side, index, count) }
                onNavigate(nav)
                nav !is SwipeActionNav.Pass
            }
        }
        .focusRequester(requester)
        .focusable()
}

private fun FocusRequester?.tryFocus() {
    if (this == null) return
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        // The element left the composition before focus could move.
    }
}
