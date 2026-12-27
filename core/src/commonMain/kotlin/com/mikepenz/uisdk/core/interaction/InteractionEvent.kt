package com.mikepenz.uisdk.core.interaction

/** An input fed to [InteractionTracker]. */
public sealed interface InteractionEvent {
    /** A pointer entered the element. Touch pointers do not hover. */
    public data class PointerEnter(public val kind: PointerKind = PointerKind.Mouse) : InteractionEvent

    /** A pointer left the element; this ends hover and any press in progress. */
    public data class PointerExit(public val kind: PointerKind = PointerKind.Mouse) : InteractionEvent

    /**
     * A pointer was pressed on the element. [position] is the press point relative to the element's top-left corner
     * in px (ripple origin), or `null` when unknown; it becomes [InteractionState.pressOffset].
     */
    public data class PointerDown(
        public val kind: PointerKind = PointerKind.Mouse,
        public val position: PressPoint? = null,
    ) : InteractionEvent

    /** A pointer was released. */
    public data class PointerUp(public val kind: PointerKind = PointerKind.Mouse) : InteractionEvent

    /** The pointer sequence was canceled by the system; ends press and drag. */
    public data object PointerCancel : InteractionEvent

    /**
     * Focus moved to the element. [isTextInput] marks editable fields, which always show focus (browser heuristic).
     */
    public data class FocusGained(public val isTextInput: Boolean = false) : InteractionEvent

    /** Focus left the element. */
    public data object FocusLost : InteractionEvent

    /**
     * A key went down. [isModifier] keys (Shift/Ctrl/Alt/Meta alone) do not change the input modality; [isPress]
     * marks keys that activate the element (Enter/Space), which set `pressed`.
     */
    public data class KeyDown(public val isModifier: Boolean = false, public val isPress: Boolean = false) : InteractionEvent

    /** A key went up; a [isPress] key ends a keyboard press. */
    public data class KeyUp(public val isPress: Boolean = false) : InteractionEvent

    /** A drag started. */
    public data object DragStart : InteractionEvent

    /** A drag ended. */
    public data object DragEnd : InteractionEvent

    /** Sets the disabled flag; disabling clears every transient flag. */
    public data class SetDisabled(public val disabled: Boolean) : InteractionEvent

    /** Sets the selected flag. */
    public data class SetSelected(public val selected: Boolean) : InteractionEvent
}
