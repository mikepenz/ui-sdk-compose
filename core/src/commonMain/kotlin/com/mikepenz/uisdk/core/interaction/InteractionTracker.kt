package com.mikepenz.uisdk.core.interaction

/** The tracker's full model: the style-facing [state] plus the last observed [lastInput]. */
public data class InteractionModel(
    val state: InteractionState = InteractionState(),
    val lastInput: LastInput? = null,
)

/**
 * Pure reducer turning pointer/focus/keyboard [InteractionEvent]s into [InteractionState].
 *
 * Rules:
 * - A pointer down records its position as `pressOffset`, cleared whenever `pressed` ends; keyboard presses leave it
 *   `null`.
 * - Touch pointers never set `hovered`. Exiting ends hover and press; up/cancel end press; cancel also ends drag.
 * - Focus shows a ring (`focusVisible`) when the last input was the keyboard, or when the element is a text input.
 *   Key presses while focused turn the ring on; pointer presses while focused turn it off.
 * - While `disabled`, every event except [InteractionEvent.SetDisabled]/[InteractionEvent.SetSelected]/
 *   [InteractionEvent.FocusLost] is ignored.
 */
public class InteractionTracker(initial: InteractionModel = InteractionModel()) {
    /** The current model. */
    public var model: InteractionModel = initial
        private set

    /** The current style-facing state. */
    public val state: InteractionState get() = model.state

    /** The last observed input. */
    public val lastInput: LastInput? get() = model.lastInput

    /** Applies [event] and returns the new [state]. */
    public fun send(event: InteractionEvent): InteractionState {
        model = reduce(model, event)
        return model.state
    }

    /** Restores [initial] (defaults to a blank model). */
    public fun reset(initial: InteractionModel = InteractionModel()) {
        model = initial
    }

    public companion object {
        /** Pure transition function. */
        public fun reduce(model: InteractionModel, event: InteractionEvent): InteractionModel {
            val s = model.state
            if (event is InteractionEvent.SetDisabled) {
                return model.copy(
                    state = if (event.disabled) {
                        s.copy(disabled = true, hovered = false, pressed = false, pressOffset = null, dragging = false, focused = false, focusVisible = false)
                    } else {
                        s.copy(disabled = false)
                    },
                )
            }
            if (event is InteractionEvent.SetSelected) return model.copy(state = s.copy(selected = event.selected))
            if (event is InteractionEvent.FocusLost) {
                return model.copy(state = s.copy(focused = false, focusVisible = false))
            }
            if (s.disabled) return model
            return when (event) {
                is InteractionEvent.PointerEnter -> model.copy(
                    state = if (event.kind == PointerKind.Touch) s else s.copy(hovered = true),
                    lastInput = LastInput.Pointer(event.kind),
                )
                is InteractionEvent.PointerExit -> model.copy(state = s.copy(hovered = false, pressed = false, pressOffset = null))
                is InteractionEvent.PointerDown -> model.copy(
                    state = s.copy(pressed = true, pressOffset = event.position, focusVisible = false),
                    lastInput = LastInput.Pointer(event.kind),
                )
                is InteractionEvent.PointerUp -> model.copy(
                    state = s.copy(pressed = false, pressOffset = null, hovered = s.hovered && event.kind != PointerKind.Touch),
                    lastInput = LastInput.Pointer(event.kind),
                )
                is InteractionEvent.PointerCancel -> model.copy(state = s.copy(pressed = false, pressOffset = null, dragging = false))
                is InteractionEvent.FocusGained -> model.copy(
                    state = s.copy(
                        focused = true,
                        focusVisible = event.isTextInput || model.lastInput == LastInput.Keyboard,
                    ),
                )
                is InteractionEvent.KeyDown -> if (event.isModifier) {
                    model
                } else {
                    model.copy(
                        state = s.copy(pressed = s.pressed || event.isPress, focusVisible = s.focused || s.focusVisible),
                        lastInput = LastInput.Keyboard,
                    )
                }
                is InteractionEvent.KeyUp -> if (event.isPress) model.copy(state = s.copy(pressed = false, pressOffset = null)) else model
                is InteractionEvent.DragStart -> model.copy(state = s.copy(dragging = true))
                is InteractionEvent.DragEnd -> model.copy(state = s.copy(dragging = false))
                is InteractionEvent.SetDisabled, is InteractionEvent.SetSelected, is InteractionEvent.FocusLost -> model
            }
        }
    }
}
