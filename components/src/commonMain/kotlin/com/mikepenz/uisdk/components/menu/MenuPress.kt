package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.core.change.ChangeSource

/** How long a press has to be held before its release counts (ui-sdk). */
private const val HOLD_MILLIS = 200L

/** How far the pointer has to travel for the release to count while still over the trigger. */
private val DRAG_DISTANCE = 4.dp

/**
 * ui-sdk's trigger press: a mouse or pen opens the menu as it goes down, like a native menu, and after a hold of
 * [HOLD_MILLIS] the release chooses the item under the pointer, or closes the menu with `trigger-release` outside it.
 * A finger, keys and semantics stay a click. It needs a `PopupHost`, whose popups share the trigger's coordinates.
 */
@Composable
internal fun Modifier.menuPressOpen(node: MenuNode, enabled: Boolean, payload: Any?): Modifier {
    if (LocalLayerHost.current == null || !enabled) return this
    val latestPayload by rememberUpdatedState(payload)
    val origin = remember { arrayOf(Offset.Zero) }
    return this
        .onGloballyPositioned { origin[0] = it.positionInRoot() }
        .pointerInput(node) {
            awaitEachGesture {
                // Main pass: a control inside the trigger keeps its own press, and the click around this modifier sees it
                // as taken.
                val down = awaitFirstDown()
                val source = when (down.type) {
                    PointerType.Mouse -> ChangeSource.Mouse
                    PointerType.Stylus -> ChangeSource.Pen
                    else -> return@awaitEachGesture
                }
                if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                down.consume()
                val opening = !node.popup.open
                val _ = node.popup.core.triggerPress(MenuNode.SUB_TRIGGER_KEY, latestPayload, source)
                node.popup.refresh()
                var dragged = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    // Taken before it got here: the system owns the pointer now.
                    val canceled = change.isConsumed
                    change.consume()
                    val point = origin[0] + change.position
                    val moved = (change.position - down.position).getDistance() > DRAG_DISTANCE.toPx()
                    if (change.pressed) {
                        dragged = dragged || moved
                        if (opening && dragged && node.popup.open) node.dragOver(point)
                        continue
                    }
                    node.endDrag()
                    if (canceled || !opening || !node.popup.open || change.uptimeMillis - down.uptimeMillis < HOLD_MILLIS) break
                    val onTrigger = change.position.x >= 0f &&
                        change.position.y >= 0f &&
                        change.position.x < size.width &&
                        change.position.y < size.height
                    if (moved || !onTrigger) node.release(point, onTrigger, source)
                    break
                }
            }
        }
}
