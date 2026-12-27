package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.focus.SpatialCandidate
import com.mikepenz.uisdk.core.focus.SpatialRect
import com.mikepenz.uisdk.core.selection.LassoState
import com.mikepenz.uisdk.core.selection.SelectionState
import com.mikepenz.uisdk.core.selection.createLasso

/**
 * Drag-to-select state of a surface (`createLasso`): the rectangle being drawn and the announcement of the last result.
 * Create it with [rememberLasso], attach [lassoSelect] to the surface and [lassoItem] to each selectable item.
 */
public class LassoHandle<K : Any> internal constructor(
    private val selection: SelectionState<K>,
    selectable: (K) -> Boolean,
    message: (Int) -> String,
) {
    internal val bounds = HashMap<K, Rect>()
    internal var origin: Offset = Offset.Zero
    private var draftState by mutableStateOf<Rect?>(null)
    private var touchedState by mutableStateOf<List<K>>(emptyList())
    private var announcementState by mutableStateOf<String?>(null)

    internal val core: LassoState<K> = createLasso(
        selected = { selection.selected },
        set = { keys, d -> selection.select(keys, d.reason, d.source) },
        selectable = selectable,
        message = message,
    )

    /** The rectangle being drawn, in the surface's own coordinates (pixels), or `null` while no drag is active. */
    public val rect: Rect? get() = draftState

    /** Whether [key] is inside the rectangle now (draw a preview highlight from it); recomposes while dragging. */
    public fun touches(key: K): Boolean = key in touchedState

    /** Screen reader text of the last committed lasso (`"3 items selected"`), or `null`. */
    public val announcement: String? get() = announcementState

    /** `true` while a lasso rectangle is being drawn. */
    public val isDragging: Boolean get() = draftState != null

    internal fun begin(position: Offset, additive: Boolean) {
        val candidates = bounds.map { (key, r) ->
            SpatialCandidate(key, r.translate(-origin).toSpatial())
        }
        core.begin(position.x.toDouble(), position.y.toDouble(), candidates, additive)
        sync()
    }

    internal fun move(position: Offset) {
        core.move(position.x.toDouble(), position.y.toDouble())
        sync()
    }

    internal fun end() {
        core.end()
        announcementState = core.announcement
        sync()
    }

    /** Escape: removes the rectangle and keeps the previous selection. */
    public fun cancel() {
        core.cancel()
        sync()
    }

    private fun sync() {
        val d = core.draft
        draftState = d?.rect?.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
        touchedState = d?.keys ?: emptyList()
    }
}

private fun Rect.toSpatial(): SpatialRect = SpatialRect(left.toDouble(), top.toDouble(), right.toDouble(), bottom.toDouble())

/**
 * Creates the [LassoHandle] that writes the lassoed keys to [selection] (reason `Lasso`) on release. [message]
 * replaces the English announcement. Lasso needs a `multiple` selection to select more than one item.
 */
@Composable
public fun <K : Any> rememberLasso(
    selection: SelectionState<K>,
    selectable: (K) -> Boolean = { true },
    message: ((Int) -> String)? = null,
): LassoHandle<K> {
    val selectableNow by rememberUpdatedState(selectable)
    val messageNow by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.lassoMessage)
    return remember(selection) {
        LassoHandle(selection, { selectableNow(it) }, { messageNow(it) })
    }
}

/**
 * Reports an item's bounds to [lasso] so a drag over the surface can hit it; the bounds are forgotten when the item
 * leaves the composition (a virtualized list only lassoes what is composed).
 */
@Composable
public fun <K : Any> Modifier.lassoItem(lasso: LassoHandle<K>, key: K): Modifier {
    DisposableEffect(lasso, key) { onDispose { lasso.bounds.remove(key) } }
    return onGloballyPositioned { lasso.bounds[key] = it.boundsInRoot() }
}

/**
 * Drag a rectangle over the surface to select the items it touches (`createLasso`). Only a primary mouse button or a
 * pen starts it; touch keeps scrolling. Shift at the start adds to the selection, otherwise the rectangle replaces it.
 * The rectangle appears after a 3 px move; before that the press stays a click. While dragging the pointer changes
 * are consumed so the items underneath never see a click, and Escape (while the surface or an item has focus) cancels. The selection is written once, on
 * release. Read [LassoHandle.rect] to draw the rectangle yourself.
 */
@Composable
public fun <K : Any> Modifier.lassoSelect(lasso: LassoHandle<K>, disabled: Boolean = false): Modifier {
    if (disabled) return this
    return this
        .onGloballyPositioned { lasso.origin = it.positionInRoot() }
        .onPreviewKeyEvent { e ->
            if (e.key == Key.Escape && e.type == KeyEventType.KeyDown && lasso.core.isPressed) {
                lasso.cancel()
                true
            } else {
                false
            }
        }
        .pointerInput(lasso) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.type == PointerType.Touch) return@awaitEachGesture
                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                lasso.begin(down.position, currentEvent.keyboardModifiers.isShiftPressed)
                while (lasso.core.isPressed) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.pressed) {
                        lasso.move(change.position)
                        if (lasso.isDragging) change.consume()
                    } else {
                        val dragging = lasso.isDragging
                        lasso.end()
                        if (dragging) change.consume()
                    }
                }
                if (lasso.core.isPressed) lasso.cancel()
            }
        }
}
