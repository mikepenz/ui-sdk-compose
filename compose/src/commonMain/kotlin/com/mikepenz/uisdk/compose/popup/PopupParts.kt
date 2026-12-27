package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.layer.toGestureKind
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.gesture.toChangeSource

/**
 * Marks this element as the title of [handle]'s content (ui-sdk `popupTitle`): a heading whose [text] names a dialog or
 * alert dialog (`paneTitle`) unless [PopupContent] was given a `title`. Apply it inside the content.
 */
public fun Modifier.popupTitle(handle: PopupHandle, text: String): Modifier = composed {
    DisposableEffect(handle, text) {
        handle.titleText = text
        onDispose { if (handle.titleText == text) handle.titleText = null }
    }
    Modifier.semantics { heading() }
}

/**
 * Marks this element as the description of [handle]'s content (ui-sdk `popupDescription`): [text] is exposed on the
 * content as [PopupSemantics.Description]. Apply it inside the content.
 */
public fun Modifier.popupDescription(handle: PopupHandle, text: String): Modifier = composed {
    DisposableEffect(handle, text) {
        handle.descriptionText = text
        onDispose { if (handle.descriptionText == text) handle.descriptionText = null }
    }
    Modifier
}

/**
 * Makes this element a Close button of [handle] (ui-sdk `popupClose`): a click or Enter/Space closes it with
 * `close-press` and hands [returnValue] to the promise [PopupHandle.open] returned.
 */
public fun Modifier.popupClose(handle: PopupHandle, returnValue: Any? = null, disabled: Boolean = false): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val source = remember { arrayOf(ChangeSource.Programmatic) }
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) {
                    event.changes.firstOrNull()?.let { source[0] = it.type.toGestureKind().toChangeSource() }
                }
            }
        }
    }
        .onPreviewKeyEvent { event ->
            if (event.isKeyDown) source[0] = ChangeSource.Keyboard
            false
        }
        .focusableInTouchMode(!disabled)
        .clickable(interactionSource = interaction, indication = null, enabled = !disabled, role = Role.Button) {
            handle.closePress(returnValue, source[0])
        }
}
