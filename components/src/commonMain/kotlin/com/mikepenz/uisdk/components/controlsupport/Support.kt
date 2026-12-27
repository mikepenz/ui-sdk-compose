package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.takesOfferedName
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withChangeEvent

/** Which keys activate a pressable element. */
internal enum class PressKeys {
    /** Enter or D-pad center on key down and Space on key up (native button). */
    EnterAndSpace,

    /** Space, and D-pad center, on key up; Enter is left to the form (checkbox, switch). */
    SpaceOnly,
}

/**
 * Pointer tap + keyboard activation + semantics `onClick` for an element that behaves like a native button/checkbox.
 * [onPress] receives the [ChangeSource] of the press. Makes the element focusable when [focusEnabled].
 */
@Composable
internal fun Modifier.uiPress(
    enabled: Boolean,
    keys: PressKeys = PressKeys.EnterAndSpace,
    focusEnabled: Boolean = enabled,
    onPress: (ChangeSource) -> Unit,
): Modifier {
    val latest by rememberUpdatedState(onPress)
    return this
        .takesOfferedName()
        .focusable(enabled = focusEnabled)
        .onPreviewKeyEvent { event ->
            if (!enabled) return@onPreviewKeyEvent false
            if (event.isActivation(keys)) {
                withChangeEvent(event) { latest(ChangeSource.Keyboard) }
                true
            } else {
                event.isConsumedPress(keys)
            }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val up = waitForUpOrCancellation()
                if (up != null) withChangeEvent(currentEvent) { latest(down.type.toChangeSource()) }
            }
        }
        .semantics {
            if (enabled) {
                onClick {
                    latest(ChangeSource.Virtual)
                    true
                }
            }
        }
}

private fun KeyEvent.isActivation(keys: PressKeys): Boolean = when (key) {
    Key.Enter, Key.NumPadEnter -> keys == PressKeys.EnterAndSpace && type == KeyEventType.KeyDown
    // A remote's only click: it activates a checkbox and a switch too, as foundation's `toggleable` does.
    Key.DirectionCenter -> type == if (keys == PressKeys.EnterAndSpace) KeyEventType.KeyDown else KeyEventType.KeyUp
    Key.Spacebar -> type == KeyEventType.KeyUp
    else -> false
}

/** The matching half of an activation key (Space key down, Enter key up) is swallowed too. */
private fun KeyEvent.isConsumedPress(keys: PressKeys): Boolean = when (key) {
    Key.Enter, Key.NumPadEnter -> keys == PressKeys.EnterAndSpace && type == KeyEventType.KeyUp
    Key.DirectionCenter -> type == if (keys == PressKeys.EnterAndSpace) KeyEventType.KeyUp else KeyEventType.KeyDown
    Key.Spacebar -> type == KeyEventType.KeyDown
    else -> false
}
