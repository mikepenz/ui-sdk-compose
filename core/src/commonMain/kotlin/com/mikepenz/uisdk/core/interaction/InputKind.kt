package com.mikepenz.uisdk.core.interaction

/** The kind of pointing device behind a pointer event (ui-sdk `createPointerKind`). */
public enum class PointerKind { Mouse, Touch, Pen }

/** The most recent user input: either the keyboard or a pointer of a given [PointerKind]. */
public sealed interface LastInput {
    /** The last input came from the keyboard. */
    public data object Keyboard : LastInput

    /** The last input came from a pointer of the given [kind]. */
    public data class Pointer(public val kind: PointerKind) : LastInput
}

/**
 * Tracks the most recent input modality (keyboard vs. pointer kind), mirroring ui-sdk's `sourceOf()` without an event
 * and `isFocusFromKeyboard()`.
 *
 * Modifier-only key presses (Shift, Ctrl, Alt, Meta) do not switch the modality, matching the `:focus-visible`
 * heuristic.
 */
public class InputModalityTracker(initial: LastInput? = null) {
    /** The last observed input, or `null` when nothing was observed yet. */
    public var lastInput: LastInput? = initial
        private set

    /** Records a key press. Modifier-only presses ([isModifier]) are ignored. */
    public fun onKeyDown(isModifier: Boolean = false) {
        if (!isModifier) lastInput = LastInput.Keyboard
    }

    /** Records a pointer interaction of [kind]. */
    public fun onPointer(kind: PointerKind) {
        lastInput = LastInput.Pointer(kind)
    }

    /** `true` when focus arriving now should be treated as keyboard focus (`isFocusFromKeyboard`). */
    public fun isFocusFromKeyboard(): Boolean = lastInput == LastInput.Keyboard

    /** Forgets the observed input. */
    public fun reset() {
        lastInput = null
    }
}
