package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.layer.toGestureKind
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.expandedStateText
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason

/**
 * Makes this element a trigger of [handle] (ui-sdk popup Trigger part). What it does follows the preset:
 *
 * - **press** opens, toggles or closes it (popover, dialog, menu): the element becomes clickable (Enter/Space while
 *   focused included) with `Role.Button`. A press on another trigger of the same popup moves it there.
 * - **hover** opens it after the preset's delay and closes after its close delay, unless the pointer moved onto the
 *   content; touch never hovers (tooltip, hover card).
 * - **keyboard focus** opens a tooltip at once and a hover card after the delay, without moving focus; focus that came
 *   from a pointer press does not (`focus-visible` only).
 * - The element's bounds are the popup's anchor, and it is where focus returns to on close.
 * - A popup that code opened (`defaultOpen`, `open()`, a controlled owner) and that no trigger has opened before belongs
 *   to the first trigger composed: it is the expanded one, and a press on it closes the popup. A press on another trigger
 *   takes the popup over without `onOpenChange`, as it stays open.
 * - **Semantics**: [PopupSemantics.Expanded] and [PopupSemantics.HasPopup] (`aria-expanded`/`aria-haspopup`),
 *   `expand`/`collapse` actions and, except on Android (which says it from the action), `stateDescription`
 *   "Expanded"/"Collapsed" (from [LocalScreenReaderStrings]).
 *
 * Set [focusable] to `false` when the element wraps something that is already focusable (a button): focus is then
 * observed on the child. Several elements may share one popup by using different [key]s; [payload] is handed to the
 * content when that trigger opens it.
 *
 * [openOnLongPress] is the touch way into a hover popup, which a finger otherwise cannot open (ui-sdk never does): a
 * finger or pen held on the element opens it with the reason `trigger-press`, and lifting it does not click what the
 * element wraps. The popup then stays until Escape, Back or a press outside it.
 *
 * With [openOnArrowKeys], ArrowDown and ArrowUp open a closed popup while the element or what it wraps is focused (the
 * reason is `trigger-press` and `details.event` the key event). The key is consumed only when it opened the popup, and
 * one with Shift, Control or Command is left alone.
 *
 * [observePress] is for an element that handles presses itself, such as a text field: a tap or primary button click
 * opens the popup without taking the gesture, on top of whatever the element does with it. A long press, a drag and a
 * finger that stops a fling open nothing, and a press while this trigger's popup is open leaves it open. The element gets
 * no click action, `Role` or focus target from the SDK, so [focusable] does nothing, and Enter and Space stay with it.
 * To keep focus in a text field while the popup is open, give `PopupContent` `initialFocus = PopupInitialFocus.None`.
 */
public fun Modifier.popupTrigger(
    handle: PopupHandle,
    key: String = "trigger",
    payload: Any? = null,
    disabled: Boolean = false,
    focusable: Boolean = true,
    openOnLongPress: Boolean = false,
    openOnArrowKeys: Boolean = false,
    observePress: Boolean = false,
): Modifier = composed {
    val currentPayload by rememberUpdatedState(payload)
    val requester = remember(handle, key) { FocusRequester() }
    // The SDK draws nothing: no indication at all (never `LocalIndication`, which a design system may make throw).
    val pressSource = remember { MutableInteractionSource() }
    // The press or key `clickable` answers, for `details.event`; only event handlers read it.
    val input = remember { arrayOfNulls<Any>(1) }
    DisposableEffect(handle, key) {
        handle.registerTrigger(key, requester)
        onDispose { handle.unregisterTrigger(key) }
    }
    val preset = handle.preset
    val open = handle.open
    val strings = LocalScreenReaderStrings.current
    val activeHere = open && handle.trigger == key
    val popupRoleName = (handle.role ?: preset.role)?.ariaName()
    Modifier
        .agentOpens(handle)
        .onGloballyPositioned { handle.triggerBounds[key] = it.boundsInRoot() }
        .pointerInput(handle, key, !disabled, observePress) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val kind = event.changes.firstOrNull()?.type?.toGestureKind() ?: PointerKind.Mouse
                    when (event.type) {
                        PointerEventType.Enter -> if (!disabled) handle.triggerPointerEnter(key, currentPayload, kind)
                        PointerEventType.Exit -> handle.triggerPointerLeave(key, kind)
                        PointerEventType.Press -> {
                            input[0] = event
                            handle.pointerDriven = true
                            handle.lastPointer = kind
                            // An observed press opens on release instead, see below.
                            if (!disabled && !preset.opensOnPress && !observePress) {
                                withChangeEvent(event) { handle.triggerPress(key, currentPayload, kind.toChangeSource()) }
                            }
                        }
                    }
                }
            }
        }
        .then(
            if (observePress && !disabled) {
                Modifier.pointerInput(handle, key) { observeTap { kind -> handle.openFromTap(key, currentPayload, kind) } }
            } else {
                Modifier
            },
        )
        .then(
            if (openOnLongPress && !disabled) {
                Modifier
                    .pointerInput(handle, key) { detectHold { kind -> handle.openFromHold(key, currentPayload, kind) } }
                    .semantics {
                        onLongClick {
                            handle.openFromHold(key, payload, PointerKind.Touch)
                            true
                        }
                    }
            } else {
                Modifier
            },
        )
        .onPreviewKeyEvent { event ->
            if (event.isKeyDown) {
                handle.pointerDriven = false
                input[0] = event
            }
            openOnArrowKeys && !disabled && event.opensByArrow() && handle.openFromKey(key, payload, event)
        }
        .focusRequester(requester)
        .onFocusChanged { focus ->
            handle.triggerFocusKeys = if (focus.hasFocus) handle.triggerFocusKeys + key else handle.triggerFocusKeys - key
            if (focus.hasFocus && !disabled) handle.triggerFocus(key, payload, focusVisible = !handle.pointerDriven)
        }
        .semantics {
            popupExpanded = activeHere
            popupRoleName?.let { popupHasPopup = it }
            expandedStateText(if (activeHere) strings.expanded else strings.collapsed)
            if (activeHere) {
                collapse { handle.setOpen(false, PopupReason.TriggerPress, ChangeSource.Programmatic) }
            } else {
                expand { handle.setOpen(true, PopupReason.TriggerPress, ChangeSource.Programmatic, key, payload) }
            }
        }
        .then(
            if (observePress) {
                Modifier
            } else if (preset.opensOnPress) {
                Modifier.focusableInTouchMode(!disabled).clickable(interactionSource = pressSource, indication = null, enabled = !disabled, role = Role.Button) {
                    val source = if (handle.pointerDriven) handle.lastPointer.toChangeSource() else ChangeSource.Keyboard
                    withChangeEvent(input[0]) { handle.triggerPress(key, payload, source) }
                }
            } else if (focusable) {
                Modifier.focusable(!disabled)
            } else {
                Modifier
            },
        )
}

/**
 * Marks this element as the anchor the content is placed against (ui-sdk `anchor`) when it is not the trigger: use it
 * with `PopupContent(anchor = PopupAnchor.Element)`.
 */
public fun Modifier.popupAnchor(handle: PopupHandle): Modifier =
    agentOpens(handle).onGloballyPositioned { handle.anchorElement = it.boundsInRoot() }

/**
 * Counts this element as part of the popup (ui-sdk `contains`): a press on it dismisses nothing. For a control beside
 * the trigger that works on the open popup, such as a clear button. A modal popup covers the page, the element included.
 */
public fun Modifier.popupInside(handle: PopupHandle): Modifier = composed {
    val key = remember { Any() }
    DisposableEffect(handle) { onDispose { val _ = handle.insideBounds.remove(key) } }
    onGloballyPositioned { handle.insideBounds[key] = it.boundsInRoot() }
}

private fun PopupHandle.openFromHold(key: String, payload: Any?, kind: PointerKind) {
    if (core.options.disabled) return
    val _ = setOpen(true, PopupReason.TriggerPress, kind.toChangeSource(), key, payload)
}

/** A tap opens a closed popup and moves an open one to this trigger; it never closes one. */
private fun PopupHandle.openFromTap(key: String, payload: Any?, kind: PointerKind) {
    if (core.options.disabled) return
    val _ = if (!open) {
        setOpen(true, PopupReason.TriggerPress, kind.toChangeSource(), key, payload)
    } else {
        trigger != key && preset.opensOnPress && triggerPress(key, payload, kind.toChangeSource())
    }
}

private fun KeyEvent.opensByArrow(): Boolean =
    isKeyDown && (this.key == Key.DirectionDown || this.key == Key.DirectionUp) && !isShiftPressed && !isCtrlPressed && !isMetaPressed

/** Returns whether [event] opened the popup, which was closed. */
private fun PopupHandle.openFromKey(key: String, payload: Any?, event: KeyEvent): Boolean {
    if (open || core.options.disabled) return false
    return withChangeEvent(event) { setOpen(true, PopupReason.TriggerPress, ChangeSource.Keyboard, key, payload) }
}

/**
 * Calls [onTap] for a tap or a primary button click without consuming anything, so what the element wraps reads the same
 * gesture. Initial pass: a child that consumes the gesture for itself has not done so yet, and a down that is consumed
 * already belongs to something around the element, such as a list stopping its fling.
 */
private suspend fun PointerInputScope.observeTap(onTap: (PointerKind) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
        if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        val tapped = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var released = false
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                if (!change.pressed) {
                    released = true
                    break
                }
            }
            released
        }
        if (tapped == true) onTap(down.type.toGestureKind())
    }
}

/**
 * Calls [onHold] when a finger or pen rests on the element for the long press time, then takes the rest of the gesture so
 * nothing below reads its release as a click. Initial pass: this element decides before what it wraps.
 */
private suspend fun PointerInputScope.detectHold(onHold: (PointerKind) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type != PointerType.Touch && down.type != PointerType.Stylus) return@awaitEachGesture
        val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || change.isConsumed) break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (endedEarly != null) return@awaitEachGesture
        onHold(down.type.toGestureKind())
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/**
 * `clickable` cannot take focus in touch input mode (a phone, or iOS and Android after any tap). The elements a popup hands
 * focus to programmatically must take it on every platform, like the `focusable` parts elsewhere and the buttons on the
 * web: without this, Escape on a hardware keyboard drops focus and takes the parent popup with it as focus-out.
 */
internal fun Modifier.focusableInTouchMode(enabled: Boolean): Modifier = if (enabled) focusProperties { canFocus = true } else this
