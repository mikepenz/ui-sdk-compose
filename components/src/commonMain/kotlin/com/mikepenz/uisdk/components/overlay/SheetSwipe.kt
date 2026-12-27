package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.mikepenz.uisdk.components.drawer.DrawerRelease
import com.mikepenz.uisdk.components.drawer.resolveRelease
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.core.gesture.VelocityTracker
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlinx.coroutines.launch

/** How far a sheet is swiped down; [sheetSwipe] writes it. */
internal interface SheetDragState {
    val handle: PopupHandle
    var sheetDrag: Double
    var sheetHeight: Double
    var sheetDragging: Boolean
}

private class PlainSheetDrag(override val handle: PopupHandle) : SheetDragState {
    override var sheetDrag by mutableDoubleStateOf(0.0)
    override var sheetHeight by mutableDoubleStateOf(0.0)
    override var sheetDragging by mutableStateOf(false)
}

/**
 * Swipe-to-dismiss for the content of a popup shown as a sheet: a downward drag moves it, and on release it closes with
 * reason `swipe` or springs back. A refused close springs back; scrollable content keeps its own drags. Put it on the
 * panel inside `PopupContent`, only while `handle.presentedAsSheet`.
 */
public fun Modifier.sheetSwipe(handle: PopupHandle): Modifier = composed {
    val state = remember(handle) { PlainSheetDrag(handle) }
    LaunchedEffect(state, handle.open) { if (handle.open) state.sheetDrag = 0.0 }
    sheetSwipe(state)
}

/**
 * Swipe-to-dismiss of a popup (popover, dialog, list popup or menu) shown as a sheet (ui-sdk `presentation="sheet"`): a downward drag moves the
 * panel with the pointer; on release it closes with reason `swipe` or springs back, by the same rule a drawer uses. A
 * refused close (not dismissible, pending, canceled) springs back too. Scrollable content keeps its own drags.
 */
internal fun Modifier.sheetSwipe(ctx: SheetDragState): Modifier = composed {
    val frame = remember(ctx) { arrayOfNulls<LayoutCoordinates>(1) }
    val scope = rememberCoroutineScope()
    graphicsLayer { translationY = ctx.sheetDrag.toFloat() }
        .onGloballyPositioned { frame[0] = it }
        .pointerInput(ctx) {
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!ctx.handle.open) return@awaitEachGesture
                fun y(change: PointerInputChange): Double =
                    (frame[0]?.takeIf { it.isAttached }?.localToRoot(change.position) ?: change.position).y.toDouble()
                val start = y(down)
                tracker.reset()
                tracker.add(down.uptimeMillis.toDouble(), 0.0)
                // Only a downward drag belongs to the sheet.
                val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, over -> if (over > 0) change.consume() }
                    ?: return@awaitEachGesture
                ctx.sheetHeight = size.height.toDouble()
                ctx.sheetDragging = true
                var last = slop
                val onDrag: (PointerInputChange) -> Unit = { change ->
                    val moved = (y(change) - start).coerceAtLeast(0.0)
                    tracker.add(change.uptimeMillis.toDouble(), -moved)
                    ctx.sheetDrag = moved
                    change.consume()
                    last = change
                }
                onDrag(slop)
                val completed = verticalDrag(slop.id, onDrag)
                ctx.sheetDragging = false
                val height = ctx.sheetHeight
                val velocity = if (completed) tracker.velocity(last.uptimeMillis.toDouble()) else 0.0
                // The drawer's physics are in dp.
                val visible = (height - ctx.sheetDrag) / density
                val dismiss = completed && resolveRelease(listOf(height / density), visible, velocity / density) == DrawerRelease.Dismiss
                if (!dismiss || !ctx.handle.setOpen(false, PopupReason.Swipe, down.type.toChangeSource())) {
                    ctx.sheetDrag = 0.0
                } else {
                    // A controlled owner answers a frame or two later; spring back when it kept the sheet open.
                    scope.launch {
                        repeat(2) { withFrameNanos { } }
                        if (ctx.handle.open) ctx.sheetDrag = 0.0
                    }
                }
            }
        }
}
