package com.mikepenz.uisdk.core.layer

import com.mikepenz.uisdk.core.gesture.PointerKind

/** A reason a change happened, identified by the kebab-case id ui-sdk uses (`"escape-key"`). */
public interface ChangeReason {
    /** The ui-sdk reason id, like `"outside-press"`. */
    public val id: String
}

/** Why a layer asks to be closed (ui-sdk `LayerDismissReason`). */
public enum class LayerDismissReason(override val id: String) : ChangeReason {
    /** Escape was pressed and this is the topmost layer. */
    EscapeKey("escape-key"),

    /** A press landed outside the layer and the layers opened from it. */
    OutsidePress("outside-press"),

    /** The window lost focus and the layer set [LayerOptions.closeOnBlur]. */
    WindowBlur("window-blur"),
}

private val dismissalIds = setOf("escape-key", "outside-press", "focus-out", "window-blur", "back", "swipe")

/** Whether a close reason [id] means the person dismissed a layer rather than chose something in it. */
public fun isDismissal(id: String): Boolean = id in dismissalIds

/**
 * Whether [reason] means the person dismissed a layer: `escape-key`, `outside-press`, `focus-out`, `window-blur`,
 * `back` and `swipe` do. Works with [LayerDismissReason] and every popup reason.
 */
public fun isDismissal(reason: ChangeReason): Boolean = isDismissal(reason.id)

/**
 * What a layer declares when it joins the stack (ui-sdk `bindLayer` options).
 *
 * @param onDismiss asks the owner to close the layer; the owner decides by changing its own state.
 * @param contains whether a press target counts as inside, like the trigger that opened the layer. Targets are opaque.
 * @param modal whether the press that dismisses the layer is swallowed instead of reaching the page beneath.
 * @param topLayer whether the element shows above everything else (a hint for the renderer).
 * @param closeOnBlur whether the window losing focus dismisses the layer with [LayerDismissReason.WindowBlur].
 */
public class LayerOptions(
    public val onDismiss: (LayerDismissReason) -> Unit,
    public val contains: (Any?) -> Boolean = { false },
    public val modal: Boolean = false,
    public val topLayer: Boolean = false,
    public val closeOnBlur: Boolean = false,
)

/** A handle for a layer on the stack. */
public class LayerState internal constructor(private val stack: LayerStack, internal val options: LayerOptions) {
    /** Whether the layer is modal right now; an owner whose modality can change while bound replaces it. */
    internal var modalNow: () -> Boolean = { options.modal }

    /** What Back does for this layer; null asks [LayerOptions.onDismiss] as Escape does. */
    internal var onBack: (() -> Unit)? = null

    /** Whether the layer is still on its stack. */
    public val isBound: Boolean get() = stack.contains(this)

    /** Takes the layer off the stack. Safe to call repeatedly. */
    public fun unbind() {
        stack.remove(this)
    }
}

/** What happened to a press the stack looked at. */
public class PressOutcome(
    /** The layer reasons delivered, if any. */
    public val dismissed: Boolean,
    /** Whether the press must not reach the page beneath (a modal layer dismissed). */
    public val consumed: Boolean,
)

/**
 * The stack every popup and every layer of your own joins, so they close in the order they opened
 * (ui-sdk `bindLayer`). Escape, outside presses and window blur only ever dismiss the topmost layer that is
 * interested; deeper layers wait their turn.
 */
public class LayerStack {
    private val layers = mutableListOf<LayerState>()
    private val persistent = mutableListOf<(Any?) -> Boolean>()
    private var pendingTouch: Any? = null
    private var pendingTouchSet = false

    /** The bound layers from the first opened to the topmost. */
    public val bindings: List<LayerState> get() = layers.toList()

    /** How many layers are open. */
    public val size: Int get() = layers.size

    /** Whether any layer is open. */
    public val isEmpty: Boolean get() = layers.isEmpty()

    /** Adds a layer on top of the stack and returns its handle; call [LayerState.unbind] to take it out. */
    public fun bind(options: LayerOptions): LayerState {
        val binding = LayerState(this, options)
        layers += binding
        return binding
    }

    /** Adds a layer from its pieces, as ui-sdk's `bindLayer(el, options)` does. */
    public fun createLayer(
        onDismiss: (LayerDismissReason) -> Unit,
        contains: (Any?) -> Boolean = { false },
        modal: Boolean = false,
        topLayer: Boolean = false,
        closeOnBlur: Boolean = false,
    ): LayerState = bind(LayerOptions(onDismiss, contains, modal, topLayer, closeOnBlur))

    internal fun contains(binding: LayerState): Boolean = binding in layers

    internal fun remove(binding: LayerState) {
        layers.remove(binding)
    }

    /** Whether [binding] is the topmost layer. */
    public fun isTopmost(binding: LayerState): Boolean = layers.lastOrNull() === binding

    /**
     * Keeps [contains] usable over every layer (ui-sdk `bindPersistentLayer`): presses inside never dismiss a layer and
     * modal layers don't make it inert. Returns the function that undoes it.
     */
    public fun bindPersistentLayer(contains: (Any?) -> Boolean): () -> Unit {
        persistent += contains
        return { persistent.remove(contains) }
    }

    /** Whether [target] is inside an element bound as persistent. */
    public fun isPersistent(target: Any?): Boolean = persistent.any { it(target) }

    /**
     * Whether a modal layer makes [target] inert: a modal layer is open and the target is inside neither a layer nor a
     * persistent element.
     */
    public fun isInert(target: Any?): Boolean =
        layers.any { it.modalNow() } && layers.none { it.options.contains(target) } && !isPersistent(target)

    /**
     * Escape: asks the topmost layer to close with [LayerDismissReason.EscapeKey] and returns whether the key was used.
     * An Escape that ends a text composition ([isComposing]) is left to the composition.
     */
    public fun escape(isComposing: Boolean = false): Boolean {
        if (isComposing) return false
        val top = layers.lastOrNull() ?: return false
        top.options.onDismiss(LayerDismissReason.EscapeKey)
        return true
    }

    /**
     * Back (Android's button or gesture): asks the topmost layer to close and returns whether a layer used it. A popup
     * closes with the reason `back` (when its preset closes on Escape; otherwise it just keeps Back from the app), a layer
     * of your own gets [LayerDismissReason.EscapeKey]. `PopupHost` calls this; call it yourself only for layers bound here
     * without one.
     */
    public fun back(): Boolean {
        val top = layers.lastOrNull() ?: return false
        val own = top.onBack
        if (own != null) own() else top.options.onDismiss(LayerDismissReason.EscapeKey)
        return true
    }

    /**
     * A press started at [target]. A mouse or pen press outside the topmost layer dismisses it at once; a finger waits
     * for [pointerUp] so scrolling with a finger leaves the layer open. Presses inside a layer, or inside a persistent
     * element, never dismiss.
     */
    public fun pointerDown(target: Any?, kind: PointerKind = PointerKind.Mouse): PressOutcome {
        if (kind == PointerKind.Touch) {
            pendingTouch = target
            pendingTouchSet = true
            return PressOutcome(dismissed = false, consumed = false)
        }
        return dismissIfOutside(target)
    }

    /** The finger of a touch press lifted. [moved] says it scrolled, which cancels the dismissal. */
    public fun pointerUp(moved: Boolean = false): PressOutcome {
        if (!pendingTouchSet) return PressOutcome(dismissed = false, consumed = false)
        val target = pendingTouch
        pendingTouch = null
        pendingTouchSet = false
        return if (moved) PressOutcome(dismissed = false, consumed = false) else dismissIfOutside(target)
    }

    /** The browser took the pointer over, like for a scroll: a pending touch press never dismisses. */
    public fun pointerCancel() {
        pendingTouch = null
        pendingTouchSet = false
    }

    private fun dismissIfOutside(target: Any?): PressOutcome {
        val top = layers.lastOrNull() ?: return PressOutcome(dismissed = false, consumed = false)
        if (top.options.contains(target) || isPersistent(target)) return PressOutcome(dismissed = false, consumed = false)
        // Read before dismissing: closing the layer may change what it reports.
        val modal = top.modalNow()
        top.options.onDismiss(LayerDismissReason.OutsidePress)
        return PressOutcome(dismissed = true, consumed = modal)
    }

    /** The window lost focus: every layer with `closeOnBlur` is asked to close, topmost first. Returns how many were. */
    public fun windowBlur(): Int {
        val asked = layers.filter { it.options.closeOnBlur }.reversed()
        asked.forEach { it.options.onDismiss(LayerDismissReason.WindowBlur) }
        return asked.size
    }
}

/** Adds a layer to [stack] (ui-sdk `bindLayer(el, options)`) and returns the handle that takes it out. */
public fun createLayer(stack: LayerStack, options: LayerOptions): LayerState = stack.bind(options)
