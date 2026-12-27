package com.mikepenz.uisdk.compose.interaction

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.popup.popupReturnTarget
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withChangeEvent

/** Which keys press an element (see [press]). */
public enum class PressKeys {
    /** Enter or D-pad center on key down and Space on release, as a native button. */
    EnterAndSpace,

    /** Space and D-pad center on release; Enter is left to what is around, as for a checkbox or switch in a form. */
    SpaceOnly,
}

/**
 * Makes this element pressable like a native button, drawing nothing: a tap or primary click, the keys [keys] names
 * (Enter or D-pad center on key down, Space on release) and the accessibility click call [onPress] with where the press
 * came from. A pointer that leaves the element or starts scrolling cancels the press.
 *
 * Use it for buttons of your own where `clickable` would bring an indication or lose the input kind. Pair it with
 * `interactionTracking(state, focusable = false)`, placed before it, for hover, pressed and focus-visible styling. A popup
 * opened by the press hands focus back here when it closes.
 *
 * @param enabled whether it can be pressed; a disabled element is announced as disabled.
 * @param focusable whether the element takes focus. Pass `true` for a disabled element that should stay reachable.
 * @param role what accessibility services announce, `null` to set none.
 * @param keys which keys press it; use [PressKeys.SpaceOnly] with `Role.Checkbox` or `Role.Switch`.
 */
public fun Modifier.press(
    disabled: Boolean = false,
    focusable: Boolean = !disabled,
    role: Role? = Role.Button,
    keys: PressKeys = PressKeys.EnterAndSpace,
    onPress: (ChangeSource) -> Unit,
): Modifier = composed {
    val latest by rememberUpdatedState(onPress)
    // Space presses on release, and only when it went down here; so does D-pad center when Enter is not ours.
    val held = remember { mutableStateOf<Key?>(null) }
    Modifier
        .popupReturnTarget()
        .onFocusChanged { if (!it.isFocused) held.value = null }
        .then(if (focusable) Modifier.focusable() else Modifier)
        .onKeyEvent { event ->
            if (disabled) return@onKeyEvent false
            val down = event.type == KeyEventType.KeyDown
            val enters = keys == PressKeys.EnterAndSpace
            val key = event.key
            when {
                enters && (key == Key.Enter || key == Key.NumPadEnter || key == Key.DirectionCenter) -> {
                    if (down) withChangeEvent(event) { latest(ChangeSource.Keyboard) }
                    true
                }
                key == Key.Spacebar || (!enters && key == Key.DirectionCenter) -> {
                    if (!down && held.value == key) withChangeEvent(event) { latest(ChangeSource.Keyboard) }
                    held.value = if (down) key else null
                    true
                }
                else -> false
            }
        }
        .pointerInput(!disabled) {
            if (disabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                down.consume()
                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                up.consume()
                withChangeEvent(currentEvent) { latest(down.type.toChangeSource()) }
            }
        }
        .semantics(mergeDescendants = true) {
            role?.let { this.role = it }
            if (!disabled) {
                onClick {
                    latest(ChangeSource.Virtual)
                    true
                }
            } else {
                disabled()
            }
        }
}
