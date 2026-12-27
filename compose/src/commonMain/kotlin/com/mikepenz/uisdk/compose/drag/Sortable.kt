package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.focusable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.gesture.KeyInput
import kotlinx.coroutines.launch

/** What [sortableItem] needs from a reorder, transfer or tree-reorder handle. */
internal class SortableBinding(
    val key: String,
    val bounds: SnapshotStateMap<String, Rect>,
    val startBounds: () -> Rect?,
    val begin: (PointerInput) -> DragSession?,
    val keydown: (KeyInput) -> Boolean,
    val focusLost: () -> Unit,
    val touch: () -> Unit,
    val moving: () -> Boolean,
    val dragging: () -> Boolean,
    val dragOffset: () -> Offset?,
    /** Whether the keyboard (not a pointer) carries the item: its node regains focus when it is recreated in another parent. */
    val keyboardMoving: () -> Boolean = { false },
    /** Keys whose element has focus right now, shared by every element of the handle. */
    val focused: MutableSet<String> = HashSet(),
    /** Whether the item installs its own pointer gesture (a board-level gesture replaces it for transfers). */
    val pointer: Boolean = true,
    /** Whether a pointer drag shows a copy above the page. */
    val preview: () -> Boolean = { false },
    /** How many items the drag carries. */
    val previewCount: () -> Int = { 1 },
)

/**
 * The shared item binding of the sortable behaviors: bounds, pointer sessions (initial pass, consumed once started,
 * Escape through the host), keys (Space/Enter/arrows/Home/End/Escape/Tab through the core), focus loss, a "Picked up"
 * state description and the drag translation (or, with a preview, a copy above the page).
 */
internal fun Modifier.sortableItem(binding: SortableBinding, enabled: Boolean, translate: Boolean): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    val scope = rememberCoroutineScope()
    val requester = remember { FocusRequester() }
    // An item carried to another parent is a new element: give it the focus the old one lost.
    LaunchedEffect(binding.key) {
        if (binding.moving() && binding.keyboardMoving() && binding.key !in binding.focused) {
            withFrameNanos { }
            requester.requestFocus()
        }
    }
    DisposableEffect(binding.bounds, binding.key) { onDispose { binding.bounds.remove(binding.key) } }
    val moving = binding.moving()
    val strings = LocalScreenReaderStrings.current
    val preview = if (binding.preview()) LocalDragPreview.current else null
    if (preview != null) {
        val dragging = binding.dragging()
        SideEffect {
            if (dragging) {
                preview.carry(binding.key, binding.startBounds()?.topLeft, binding.previewCount()) { binding.dragOffset() }
            } else {
                preview.drop(binding.key)
            }
        }
    }
    Modifier
        .trackFrame(frame)
        .then(if (preview != null) Modifier.dragPreviewSource(preview, binding.key) else Modifier)
        .onGloballyPositioned { binding.bounds[binding.key] = it.boundsInRoot() }
        .pointerInput(binding.bounds, binding.key, host, enabled) {
            if (!enabled || !binding.pointer) return@pointerInput
            sessionGestures(frame, host, begin = binding.begin, afterEvent = binding.touch)
        }
        .onPreviewKeyEvent { event ->
            if (!enabled || event.type != KeyEventType.KeyDown) {
                false
            } else {
                withChangeEvent(event) { binding.keydown(event.toKeyInput()) }
            }
        }
        .onFocusChanged {
            if (it.hasFocus) {
                binding.focused += binding.key
            } else {
                binding.focused -= binding.key
                if (binding.moving()) {
                    // Moving between parents recreates the element; only a focus that stays gone cancels the move.
                    scope.launch {
                        withFrameNanos { }
                        withFrameNanos { }
                        if (binding.key !in binding.focused) binding.focusLost()
                    }
                } else {
                    binding.focusLost()
                }
            }
        }
        .focusRequester(requester)
        .focusable(enabled)
        .semantics { if (moving) stateDescription = strings.pickedUp }
        .graphicsLayer {
            val offset = binding.dragOffset()
            if (translate && preview == null && offset != null && binding.dragging()) {
                val start = binding.startBounds()
                val current = binding.bounds[binding.key]
                val shiftX = if (start != null && current != null) start.left - current.left else 0f
                val shiftY = if (start != null && current != null) start.top - current.top else 0f
                translationX = offset.x + shiftX
                translationY = offset.y + shiftY
            }
        }
}
