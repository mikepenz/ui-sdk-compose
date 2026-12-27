package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.core.selection.SelectionState

/**
 * Makes an item selectable by pointer with the file manager rules of [SelectionState.press]: a plain click chooses,
 * Ctrl/Cmd+click toggles, Shift+click extends the range from the anchor, a touch tap toggles. With [toggleOnPress]
 * (default: the state's own `toggleOnPress`) a plain click toggles in multiple mode, as in a checkbox list.
 *
 * Exposes `selected` (and `disabled` when not selectable) plus an accessibility click action. The pointer rule does
 * not run for items the state rejects ([SelectionState] `selectable`) or when [enabled] is `false`. Modifier keys are
 * read from the pointer event. Clicks swallowed by a lasso drag (see
 * [lassoSelect]) or a scroll never reach it, because the pointer change is consumed.
 *
 * Focus is not handled here: combine with `rovingFocusItem` or use `optionListItem`.
 *
 * @param onPress called after the press was applied with the key (e.g. to move focus to the pressed item).
 */
@Composable
public fun <K : Any> Modifier.selectableItem(
    state: SelectionState<K>,
    key: K,
    disabled: Boolean = false,
    onPress: ((K) -> Unit)? = null,
    toggleOnPress: Boolean? = null,
): Modifier = selectableItem(state, key, state.isSelected(key), disabled, onPress, toggleOnPress)

/** As above for a caller that observes [selected] on its own, so that a choice recomposes fewer items. */
@Composable
internal fun <K : Any> Modifier.selectableItem(
    state: SelectionState<K>,
    key: K,
    selected: Boolean,
    disabled: Boolean,
    onPress: ((K) -> Unit)?,
    toggleOnPress: Boolean?,
): Modifier {
    val pressNow by rememberUpdatedState(onPress)
    val keyNow by rememberUpdatedState(key)
    val toggleNow by rememberUpdatedState(toggleOnPress)
    return this
        .semantics(mergeDescendants = false) {
            this.selected = selected
            if (disabled) disabled()
            onClick {
                if (!disabled) {
                    state.press(keyNow, toggleOnPress = toggleNow ?: state.isToggleOnPress)
                    pressNow?.invoke(keyNow)
                }
                !disabled
            }
        }
        .pointerInput(state, !disabled) {
            if (disabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val isMouse = down.type == PointerType.Mouse
                if (isMouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                val mods = currentEvent.modifiers()
                state.press(
                    keyNow,
                    shift = mods.shift,
                    primary = mods.ctrl || mods.meta,
                    touch = up.type == PointerType.Touch,
                    toggleOnPress = toggleNow ?: state.isToggleOnPress,
                )
                pressNow?.invoke(keyNow)
            }
        }
}

/**
 * Keyboard rules of [SelectionState.keydown] for a container: Space toggles the item [focused] returns, Ctrl/Cmd+A
 * selects all (toggles when everything is selected) and Escape clears. Handled keys are consumed.
 *
 * `rovingFocusGroup` and `optionList` apply this themselves when given a selection; use it directly for custom layouts.
 */
public fun <K : Any> Modifier.selectionKeys(state: SelectionState<K>, focused: () -> K?): Modifier =
    onPreviewNavKey { event -> state.keydown(event, focused()) }

internal class Mods(val shift: Boolean, val ctrl: Boolean, val meta: Boolean)

/** The pointer event's own modifiers. The window's keyboard state can hold a key that was released while focus was elsewhere. */
internal fun PointerEvent.modifiers(): Mods =
    Mods(keyboardModifiers.isShiftPressed, keyboardModifiers.isCtrlPressed, keyboardModifiers.isMetaPressed)
