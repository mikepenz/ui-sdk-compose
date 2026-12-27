package com.mikepenz.uisdk.components.overlay

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.core.change.Controller

/**
 * Makes an element outside a Popover, Dialog, AlertDialog, Drawer, HoverCard or Tooltip one of its triggers (ui-sdk's
 * `controller` prop on a trigger), connected by the root's [controller]. It opens the popup as the root's own trigger
 * part does, says whether it is expanded, is what the content is placed against and gets focus back on close.
 *
 * Give each of several outside triggers its own [id]; [payload] reaches the content when this one opens it. Without an
 * attached root the modifier does nothing. A disabled root or [disabled] trigger never opens.
 */
public fun Modifier.overlayTrigger(
    controller: Controller<OverlayApi>,
    id: String = "outside",
    payload: Any? = null,
    disabled: Boolean = false,
): Modifier = composed {
    var api by remember(controller) { mutableStateOf(controller.target) }
    DisposableEffect(controller) {
        val remove = controller.onTargetChange { api = controller.target }
        api = controller.target
        onDispose(remove)
    }
    val current = api ?: return@composed Modifier
    Modifier.popupTrigger(
        current.handle,
        id,
        payload,
        disabled = disabled || current.ctx.disabled,
        openOnLongPress = current.ctx.openOnLongPress,
    )
}
