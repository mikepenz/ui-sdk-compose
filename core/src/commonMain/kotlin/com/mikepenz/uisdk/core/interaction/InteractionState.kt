package com.mikepenz.uisdk.core.interaction

/**
 * Immutable snapshot of the interaction flags a design system styles against. The library exposes it and never draws it.
 */
public data class InteractionState(
    /** A mouse/pen pointer is over the element (touch never hovers). */
    val hovered: Boolean = false,
    /** A pointer or press key is held down on the element. */
    val pressed: Boolean = false,
    /** The element has focus. */
    val focused: Boolean = false,
    /** Focus arrived from the keyboard (or a text input): draw a focus ring (`:focus-visible`). */
    val focusVisible: Boolean = false,
    /** The element is selected/checked/current. */
    val selected: Boolean = false,
    /** The element is disabled; it neither hovers, presses, drags nor focuses. */
    val disabled: Boolean = false,
    /** The element is being dragged. */
    val dragging: Boolean = false,
    /**
     * Where the current pointer press happened, relative to the element's top-left corner in px (the origin for a
     * ripple), or `null`. Set on pointer down (mouse, touch, pen), kept while [pressed], cleared on release, cancel,
     * exit and disabling. It is always `null` for keyboard presses (Enter/Space have no position; design systems
     * ripple from the centre then).
     */
    val pressOffset: PressPoint? = null,
) {
    /** `true` when any transient interaction (hover, press, focus, drag) is active. */
    val isActive: Boolean get() = hovered || pressed || focused || dragging
}

/**
 * A point in px relative to an element's top-left corner. Core is UI-toolkit free, so this stands in for Compose's
 * `Offset`; [x] grows to the right and [y] downwards.
 */
public data class PressPoint(public val x: Float, public val y: Float)
