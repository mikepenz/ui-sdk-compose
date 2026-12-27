package com.mikepenz.uisdk.core.motion

/** How the next opening happens (ui-sdk `bindPanel` `opening`). */
public enum class PanelOpening {
    /** Open on first paint: no animation, `settled` does not fire. */
    Mount,

    /** No transition: find-in-page matches, "Open All". */
    Instant,

    /** With the transition: a user pressed a trigger. */
    Animate,
}

/** The `hidden` attribute a panel needs (`hiddenAttrs`). */
public enum class PanelHidden {
    /** Shown: no attribute. */
    None,

    /** `hidden="until-found"`: closed but searchable by find-in-page. */
    UntilFound,

    /** `hidden=""`. */
    Hidden,
}

/** `hiddenAttrs(shown, findable)`: none when [shown], `UntilFound` when closed and [findable], else `Hidden`. */
public fun hiddenAttrs(shown: Boolean, findable: Boolean): PanelHidden = when {
    shown -> PanelHidden.None
    findable -> PanelHidden.UntilFound
    else -> PanelHidden.Hidden
}

/** Size variable value written for a panel: `auto`, `0px` or a measured length. */
public sealed interface PanelSize {
    /** `auto`: open at rest, content may grow. */
    public data object Auto : PanelSize

    /** `0px`. */
    public data object Zero : PanelSize

    /** A measured length in pixels, used while animating. */
    public data class Px(val value: Double) : PanelSize
}

/**
 * Pure model of `bindPanel` for any number of keyed panels (accordion, collapsible, disclosure):
 *
 * - [open] lists keys of open panels, [exiting] lists closed panels still animating out; [opening] is the mode of
 *   the next open (`Mount`, `Instant`, `Animate`).
 * - Toggling an open key moves it to [exiting] (animated) or removes it (instant); toggling a closed key opens it
 *   and removes it from [exiting]. With [exclusive], opening a panel closes the others the same way.
 * - [startingStyle] is true for the first frame of an animated opening until [frame]; [endingStyle]/[inert] while
 *   exiting. [settled] fires after every open or close completes (not for panels open on mount).
 * - Closing while focus is inside asks for focus on the trigger ([focusTriggerOnClose]).
 * - Find in page reveals a closed findable panel instantly ([reveal]).
 *
 * @param onSettled called with `(key, open)` once an open or close finishes (instantly when there is no animation).
 */
public class PanelState<K : Any> internal constructor(
    initialOpen: Collection<K> = emptyList(),
    public val exclusive: Boolean = false,
    private val onSettled: (K, Boolean) -> Unit = { _, _ -> },
) {
    private var openKeys: List<K> = if (exclusive) initialOpen.take(1) else initialOpen.toList()
    private var exitingKeys: List<K> = emptyList()
    private var startingKeys: Set<K> = emptySet()
    private var animatingOpen: Set<K> = emptySet()

    /** The mode that applies to the next opening. */
    public var opening: PanelOpening = if (openKeys.isNotEmpty()) PanelOpening.Mount else PanelOpening.Animate
        private set

    /** Keys of open panels, in opening order. */
    public val open: List<K> get() = openKeys

    /** Keys of closed panels still animating out. */
    public val exiting: List<K> get() = exitingKeys

    /** Whether [key] is open. */
    public fun isOpen(key: K): Boolean = key in openKeys

    /** Whether [key] is closed but still animating out. */
    public fun isExiting(key: K): Boolean = key in exitingKeys

    /** The panel must stay mounted (`present`): open or exiting. */
    public fun isPresent(key: K): Boolean = isOpen(key) || isExiting(key)

    /** `data-starting-style`: first frame of an animated opening. */
    public fun startingStyle(key: K): Boolean = key in startingKeys

    /** `data-ending-style`: animating out. */
    public fun endingStyle(key: K): Boolean = key in exitingKeys

    /** A panel animating out is `inert` so nothing inside can take focus. */
    public fun inert(key: K): Boolean = key in exitingKeys

    /** The `hidden` attribute for [key]; a panel that is exiting counts as shown. */
    public fun hidden(key: K, findable: Boolean): PanelHidden = hiddenAttrs(isPresent(key), findable)

    /**
     * Size variable for [key]: `Zero` when closed, exiting or on the starting frame; the [measured] length while an
     * animated opening runs; `Auto` once settled open.
     */
    public fun size(key: K, measured: Double? = null): PanelSize = when {
        key in exitingKeys -> PanelSize.Zero
        key !in openKeys -> PanelSize.Zero
        key in startingKeys -> PanelSize.Zero
        key in animatingOpen -> measured?.let { PanelSize.Px(it) } ?: PanelSize.Auto
        else -> PanelSize.Auto
    }

    private fun closeInternal(key: K, mode: PanelOpening) {
        if (key !in openKeys) return
        openKeys = openKeys - key
        startingKeys = startingKeys - key
        animatingOpen = animatingOpen - key
        if (mode == PanelOpening.Animate) {
            exitingKeys = exitingKeys + key
        } else {
            onSettled(key, false)
        }
    }

    /** Opens [key] with [mode]; with [exclusive] the other panels close. Returns whether anything changed. */
    public fun open(key: K, mode: PanelOpening = PanelOpening.Animate): Boolean {
        if (key in openKeys) return false
        opening = mode
        exitingKeys = exitingKeys - key
        if (exclusive) openKeys.toList().forEach { closeInternal(it, mode) }
        openKeys = openKeys + key
        if (mode == PanelOpening.Animate) {
            startingKeys = startingKeys + key
            animatingOpen = animatingOpen + key
        } else {
            onSettled(key, true)
        }
        return true
    }

    /** Closes [key] (animated by default); returns whether it was open. */
    public fun close(key: K, mode: PanelOpening = PanelOpening.Animate): Boolean {
        if (key !in openKeys) return false
        opening = mode
        closeInternal(key, mode)
        return true
    }

    /** Trigger pressed: opens a closed panel, closes an open one (animated). */
    public fun toggle(key: K): Boolean = if (isOpen(key)) close(key) else open(key)

    /** "Open All": opens every key instantly. */
    public fun openAll(keys: Collection<K>) {
        if (exclusive) return
        opening = PanelOpening.Instant
        for (k in keys) {
            if (k !in openKeys) {
                exitingKeys = exitingKeys - k
                openKeys = openKeys + k
                onSettled(k, true)
            }
        }
    }

    /** Find in page matched text in the closed panel [key]: opens it instantly (`reveal`). */
    public fun reveal(key: K): Boolean = open(key, PanelOpening.Instant)

    /** One animation frame passed: the first frame of animated openings ends. */
    public fun frame() {
        startingKeys = emptySet()
    }

    /** The opening transition of [key] finished (or there was none): `settled(true)`. */
    public fun opened(key: K) {
        if (key in animatingOpen) {
            animatingOpen = animatingOpen - key
            startingKeys = startingKeys - key
            onSettled(key, true)
        }
    }

    /** The exit transition of [key] finished: it leaves [exiting] (the panel can unmount) and `settled(false)` fires. */
    public fun exited(key: K) {
        if (key in exitingKeys) {
            exitingKeys = exitingKeys - key
            onSettled(key, false)
        }
    }

    /** True when [key] just closed while focus was inside it: move focus to the trigger. */
    public fun focusTriggerOnClose(key: K, focusInside: Boolean): Boolean = focusInside && !isOpen(key)
}

/** A new [PanelState]; the parameters are those it documents. */
public fun <K : Any> createPanel(
    initialOpen: Collection<K> = emptyList(),
    exclusive: Boolean = false,
    onSettled: (K, Boolean) -> Unit = { _, _ -> },
): PanelState<K> = PanelState(initialOpen, exclusive, onSettled)
