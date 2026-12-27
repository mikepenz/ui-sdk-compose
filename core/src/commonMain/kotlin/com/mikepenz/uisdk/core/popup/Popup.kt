package com.mikepenz.uisdk.core.popup

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.ScheduledTask
import com.mikepenz.uisdk.core.gesture.Scheduler
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.LayerDismissReason
import com.mikepenz.uisdk.core.layer.LayerOptions
import com.mikepenz.uisdk.core.layer.LayerStack
import com.mikepenz.uisdk.core.layer.LayerState
import com.mikepenz.uisdk.core.layer.isDismissal
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.PositionOptions
import com.mikepenz.uisdk.core.position.PositionResult
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.core.position.computePosition
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** How long a hover popup without a close delay of its own waits for the pointer to get from the trigger to it. */
private const val HOVER_GAP_GRACE = 100L

/**
 * The options [PopupState] reads (ui-sdk `createPopup` options). Properties are mutable so an owner can change them
 * between events, like turning [dismissible] off while a form holds unsaved work.
 */
public class PopupOptions(
    /** Controls the open state when non-null; the owner passes changes back with [PopupState.sync]. */
    public var open: Boolean? = null,
    /** The initial state when [open] is null. */
    public var defaultOpen: Boolean = false,
    /** Hears every change, with its reason, before it applies. `details.cancel()` refuses it. */
    public var onOpenChange: (Boolean, ChangeDetails<PopupReason>) -> Unit = { _, _ -> },
    /** Runs once opening or closing has finished, after any animation. */
    public var onOpenChangeComplete: (Boolean) -> Unit = {},
    /**
     * Runs before a different payload replaces [PopupState.payload] (ui-sdk `onPayloadChange`): an opening, another
     * trigger taking the open popup over, or [PopupState.open] with a payload. `details.cancel()` keeps the previous one.
     * It is not asked about a payload equal to the current one.
     */
    public var onPayloadChange: (Any?, ChangeDetails<PopupReason>) -> Unit = { _, _ -> },
    /** Overrides the preset's modality. */
    public var modal: Boolean? = null,
    /** Adds hover opening to a popup a press opens (or turns it off). */
    public var openOnHover: Boolean? = null,
    /** The opening delay in milliseconds, overriding the preset's. */
    public var delay: Duration? = null,
    /** The closing delay in milliseconds, overriding the preset's. */
    public var closeDelay: Duration? = null,
    /** Overrides whether the window losing focus dismisses the popup ([PopupReason.WindowBlur]); no preset does. */
    public var closeOnWindowBlur: Boolean? = null,
    /** `false` refuses Escape, outside presses, focus-out, window-blur, back and swipe. Triggers, Close parts and code still close it. */
    public var dismissible: Boolean = true,
    /** Hears the reason when a dismissal was refused because [dismissible] is false. */
    public var onDismissAttempt: (ChangeDetails<PopupReason>) -> Unit = {},
    /** How the popup is presented. */
    public var presentation: Presentation = Presentation.Popover,
    /** Stops resting the pointer or keyboard focus from opening it. */
    public var disabled: Boolean = false,
    /** A different role for the content, like [PopupRole.AlertDialog]. */
    public var role: PopupRole? = null,
    /** Whether the content animates out, so [PopupState.mounted] outlives [PopupState.open] until [PopupState.completeTransition]. */
    public var animated: Boolean = false,
    /** Whether a press target counts as inside the popup (its content and triggers). */
    public var contains: (Any?) -> Boolean = { false },
    /**
     * Runs when the open state actually changed, whichever path got it there: a change accepted by [onOpenChange], a
     * controlled owner's [PopupState.sync], or an imperative call. Receives the new value and the reason that applies to it
     * ([PopupReason.Imperative] when a controlled owner flipped the value without asking first). Unlike [onOpenChange] it
     * fires exactly once per transition and cannot cancel; use it for side effects like restoring focus.
     */
    public var onOpenApplied: (Boolean, PopupReason) -> Unit = { _, _ -> },
)

/** What a promise from [PopupState.open] resolves with once the popup closes. */
public class PopupResult(
    /** Why it closed. [PopupReason.Unmount] when the component went away. */
    public val reason: PopupReason,
    /** How it happened. */
    public val source: ChangeSource,
    /** The value passed to [PopupState.close], if any. */
    public val returnValue: Any?,
)

/** A cancellation flag like the web's `AbortSignal`, for timed or external closes of [PopupState.open]. */
public class AbortSignal {
    private val listeners = mutableListOf<() -> Unit>()

    /** Whether [abort] was called. */
    public var aborted: Boolean = false
        private set

    /** Aborts, running every listener once. */
    public fun abort() {
        if (aborted) return
        aborted = true
        listeners.toList().forEach { it() }
        listeners.clear()
    }

    /** Runs [listener] when aborted (immediately when already aborted). */
    public fun onAbort(listener: () -> Unit) {
        if (aborted) listener() else listeners += listener
    }
}

/**
 * Lets popups that share a group (like the tooltips of a toolbar) open instantly when another one in the group closed
 * a moment ago, so moving along a row of triggers doesn't wait again (ui-sdk "grouped open").
 */
public class PopupGroup(private val scheduler: Scheduler, private val skipDelay: Duration = 300.milliseconds) {
    private var lastClosed: Long? = null

    /** Closes the member that is still waiting for the pointer to cross to its content: a sibling's trigger has it now. */
    internal var leaving: (() -> Unit)? = null

    /** Whether opening now should skip the delay. */
    public fun shouldSkipDelay(): Boolean = lastClosed?.let { scheduler.nowMillis() - it <= skipDelay.inWholeMilliseconds } == true

    internal fun recordClose() {
        lastClosed = scheduler.nowMillis()
    }

    internal fun recordOpen() {
        lastClosed = null
    }
}

/**
 * ui-sdk `createPopup` and `popupState` as a pure state machine. It keeps whether the popup is [open], whether it is
 * still [mounted] for an exit animation, the [trigger] that opened it last and its [payload]; the host feeds it the
 * events (presses, hovers, focus, keys) and it decides what opens and closes and why, with the semantics of the
 * [preset]. Timers (hover delays) run on the injected [scheduler]; Escape, outside presses and window blur go through
 * the shared [layers] stack so nested popups close in the order they opened.
 */
public class PopupState internal constructor(
    /** The behavior. */
    public val preset: PopupPreset,
    /** The options, readable and changeable while the popup lives. */
    public val options: PopupOptions = PopupOptions(),
    private val scheduler: Scheduler,
    /** The stack shared with every other layer on the page. */
    public val layers: LayerStack = LayerStack(),
    private val group: PopupGroup? = null,
) {
    private var uncontrolledOpen: Boolean = options.open ?: options.defaultOpen
    private var controlledOpen: Boolean? = options.open
    private var layer: LayerState? = null
    private var pendingOpen: ScheduledTask? = null
    private var pendingClose: ScheduledTask? = null
    private var pointerOnTrigger: String? = null
    private var pointerOnContent = false
    private var openedBy: PopupReason? = null
    private var completedOpen = false
    private var result: CompletableDeferred<PopupResult>? = null
    private var pendingReturn: Any? = null
    private val knownTriggers = mutableListOf<String>()

    /** Whether the popup is open. Turns false as soon as it starts closing. */
    public val open: Boolean get() = controlledOpen ?: uncontrolledOpen

    /** Whether the content is rendered: true while [open] and through an exit animation. */
    public var mounted: Boolean = open
        private set

    /** The trigger that opened it last. */
    public var trigger: String? = null
        private set

    /** The payload it opened with (ui-sdk `getPayload()`). */
    public var payload: Any? = null
        private set

    /** An anchor handed to [open], a rectangle in viewport coordinates, used instead of the trigger. */
    public var anchor: Rect? = null
        private set

    /** Whether the last open skipped its delay (a grouped tooltip or a switch between triggers), for `data-instant`. */
    public var instant: Boolean = false
        private set

    /** The reason of the last change. */
    public var lastReason: PopupReason? = null
        private set

    /** How the last requested or applied change happened; `null` before the first one. */
    public var lastSource: ChangeSource? = null
        private set

    /** Whether the current (or last) opening came from a trigger, as opposed to code or a controlled owner flipping the state. */
    public var openedViaTrigger: Boolean = false
        private set

    /** A change a controlled owner was asked to accept and has not passed back yet. */
    private var requestedOpen: Boolean? = null
    private var pendingReason: PopupReason = PopupReason.Imperative
    private var pendingViaTrigger: Boolean = false

    init {
        if (open) createLayer()
    }

    /** The role of the content: the option, else the preset's. */
    public val role: PopupRole? get() = options.role ?: preset.role

    /** Whether the page outside is inert while open: the option, else the preset's. */
    public val isModal: Boolean get() = options.modal ?: preset.modal

    private val hoverEnabled: Boolean get() = options.openOnHover ?: preset.opensOnHover
    private val openDelay: Long get() = (options.delay ?: preset.delay).inWholeMilliseconds
    private val closeDelay: Long get() = (options.closeDelay ?: preset.closeDelay).inWholeMilliseconds

    /** Whether the popup is open (ui-sdk `isOpen()`). */
    public fun isOpen(): Boolean = open

    /** The trigger to move focus to (ui-sdk `focus()`): the one that opened it last, else the first one registered. */
    public fun focusTarget(): String? = trigger ?: knownTriggers.firstOrNull()

    /** Registers a trigger so it can be found by [focusTarget]. */
    public fun registerTrigger(key: String) {
        if (key !in knownTriggers) knownTriggers += key
    }

    /** Whether the popup shows as a sheet: always for [Presentation.Sheet], on small touch screens for [Presentation.Auto]. */
    public fun isSheet(compactTouchScreen: Boolean): Boolean = when (options.presentation) {
        Presentation.Sheet -> true
        Presentation.Auto -> compactTouchScreen
        Presentation.Popover -> false
    }

    /**
     * Whether focus should return to the trigger after closing for [reason]. An outside press leaves focus where it went,
     * except on a modal popup, where nothing outside could take it.
     */
    public fun restoresFocusFor(reason: PopupReason): Boolean = preset.restoresFocus &&
        when (reason) {
        PopupReason.OutsidePress -> isModal
        PopupReason.FocusOut, PopupReason.WindowBlur, PopupReason.TriggerHover,
        PopupReason.TriggerFocus, PopupReason.AnchorHidden, PopupReason.Unmount, PopupReason.SubmenuSwitch,
        PopupReason.TriggerRelease -> false
        else -> true
    }

    // ---- state changes ---------------------------------------------------------------------------------------

    /**
     * Opens or closes it (ui-sdk `setOpen`). Returns false when the change was canceled, refused as a dismissal, or
     * nothing changed. For a controlled popup `true` means the request was accepted; the owner passes the value back with [sync].
     */
    public fun setOpen(
        open: Boolean,
        reason: PopupReason = PopupReason.Imperative,
        source: ChangeSource = ChangeSource.Programmatic,
        trigger: String? = null,
        payload: Any? = null,
        anchor: Rect? = null,
    ): Boolean {
        cancelTimers()
        if (open && options.disabled && (reason == PopupReason.TriggerHover || reason == PopupReason.TriggerFocus)) return false
        return change(open, reason, source, trigger, payload, anchor, returnValue = null)
    }

    /** Opens when closed and closes when open (ui-sdk `toggle`). */
    public fun toggle(
        reason: PopupReason = PopupReason.Imperative,
        source: ChangeSource = ChangeSource.Programmatic,
        trigger: String? = null,
        payload: Any? = null,
    ): Boolean = setOpen(!open, reason, source, trigger, payload)

    /**
     * Opens it with [reason] and an optional [trigger], [payload] and [anchor] and returns a promise of the result that resolves once
     * when it closes (ui-sdk `open`). When [signal] aborts the popup closes with [PopupReason.Imperative]. On a popup
     * that is open already, a [payload] or [anchor] replaces the current one (without them they stay) and another
     * [trigger] takes it over, with its payload.
     */
    public fun open(
        trigger: String? = null,
        payload: Any? = null,
        anchor: Rect? = null,
        signal: AbortSignal? = null,
        reason: PopupReason = PopupReason.Imperative,
    ): Deferred<PopupResult> {
        val existing = result
        if (signal?.aborted == true) {
            return CompletableDeferred(PopupResult(PopupReason.Imperative, ChangeSource.Programmatic, null))
        }
        val deferred = existing?.takeIf { it.isActive } ?: CompletableDeferred<PopupResult>().also { result = it }
        if (open) {
            cancelTimers()
            val takesOver = trigger != null && trigger != this.trigger
            switchTrigger(
                trigger, if (takesOver) payload else payload ?: this.payload, anchor,
                instantSwitch = false, reason, ChangeSource.Programmatic,
            )
        } else if (!setOpen(true, reason, ChangeSource.Programmatic, trigger, payload, anchor)) {
            if (!open) {
                result = null
                deferred.complete(PopupResult(PopupReason.Imperative, ChangeSource.Programmatic, null))
            }
        }
        signal?.onAbort { close(reason = PopupReason.Imperative) }
        return deferred
    }

    /**
     * Closes it, handing [returnValue] to `onOpenChange` ([ChangeDetails.returnValue]) and to the promise [open] returned
     * (ui-sdk `close`). Returns whether it closed.
     */
    public fun close(
        returnValue: Any? = null,
        reason: PopupReason = PopupReason.Imperative,
        source: ChangeSource = ChangeSource.Programmatic,
    ): Boolean {
        cancelTimers()
        return change(false, reason, source, trigger = null, payload = null, anchor = null, returnValue = returnValue)
    }

    /** A controlled owner passes the open value back after it accepted a change (the change and sync pattern). */
    public fun sync(open: Boolean) {
        val previous = this.open
        controlledOpen = open
        // The change this popup asked the owner for, or else the owner flipped the value on its own: an imperative change.
        val asked = requestedOpen == open
        val reason = if (asked) pendingReason else PopupReason.Imperative
        val viaTrigger = asked && pendingViaTrigger
        requestedOpen = null // answered, accepted or not
        if (previous == open) return
        apply(open, reason, ChangeSource.Programmatic, viaTrigger)
    }

    /** The host finished the enter or exit animation: unmounts after closing and reports `onOpenChangeComplete`. */
    public fun completeTransition() {
        if (open) {
            if (!completedOpen) {
                completedOpen = true
                options.onOpenChangeComplete(true)
            }
        } else if (mounted) {
            mounted = false
            options.onOpenChangeComplete(false)
        }
    }

    /** The popup's component went away: unbinds the layer, cancels timers and resolves a pending [open] with [PopupReason.Unmount]. */
    public fun dispose() {
        cancelTimers()
        layer?.unbind()
        layer = null
        resolveResult(PopupReason.Unmount, ChangeSource.Programmatic)
    }

    private fun change(
        open: Boolean,
        reason: PopupReason,
        source: ChangeSource,
        trigger: String?,
        payload: Any?,
        anchor: Rect?,
        returnValue: Any?,
    ): Boolean {
        if (open == this.open) return false
        val details = ChangeDetails(reason, source, returnValue)
        if (!open && isDismissal(reason) && !options.dismissible) {
            options.onDismissAttempt(details)
            return false
        }
        // Held before the callback: an owner may pass the value back from inside it.
        val previousReturn = pendingReturn
        if (!open) pendingReturn = returnValue
        options.onOpenChange(open, details)
        if (details.canceled) {
            pendingReturn = previousReturn
            return false
        }
        if (open) {
            if (trigger != null) registerTrigger(trigger)
            this.trigger = trigger ?: this.trigger
            this.anchor = anchor
            updatePayload(payload, reason, source)
        }
        lastReason = reason
        lastSource = source
        if (controlledOpen != null) {
            requestedOpen = open
            pendingReason = reason
            pendingViaTrigger = open && trigger != null
            return true
        }
        apply(open, reason, source, open && trigger != null)
        return true
    }

    private fun apply(open: Boolean, reason: PopupReason, source: ChangeSource, viaTrigger: Boolean = false) {
        lastReason = reason
        lastSource = source
        if (controlledOpen == null) uncontrolledOpen = open
        if (open) openedViaTrigger = viaTrigger
        options.onOpenApplied(open, reason)
        if (open) {
            mounted = true
            completedOpen = false
            openedBy = reason
            group?.recordOpen()
            createLayer()
            if (!options.animated) {
                completedOpen = true
                options.onOpenChangeComplete(true)
            }
        } else {
            layer?.unbind()
            layer = null
            pointerOnContent = false
            group?.recordClose()
            resolveResult(reason, source)
            if (!options.animated) {
                mounted = false
                options.onOpenChangeComplete(false)
            }
        }
    }

    private fun resolveResult(reason: PopupReason, source: ChangeSource) {
        val deferred = result ?: return
        result = null
        val value = pendingReturn
        pendingReturn = null
        deferred.complete(PopupResult(reason, source, value))
    }

    private fun updatePayload(next: Any?, reason: PopupReason, source: ChangeSource) {
        if (next == payload) return
        val details = ChangeDetails(reason, source)
        options.onPayloadChange(next, details)
        if (!details.canceled) payload = next
    }

    private fun switchTrigger(
        trigger: String?,
        payload: Any?,
        anchor: Rect?,
        instantSwitch: Boolean,
        reason: PopupReason,
        source: ChangeSource,
    ) {
        if (trigger != null) {
            registerTrigger(trigger)
            this.trigger = trigger
        }
        this.anchor = anchor ?: this.anchor
        updatePayload(payload, reason, source)
        if (instantSwitch) instant = true
    }

    private fun createLayer() {
        layer?.unbind()
        layer = layers.bind(
            LayerOptions(
                onDismiss = ::onLayerDismiss,
                // Read lazily: an owner assigns `options.contains` after construction, and a popup that starts open binds in `init`.
                contains = { target -> options.contains(target) },
                modal = isModal,
                topLayer = true,
                closeOnBlur = options.closeOnWindowBlur ?: preset.closesOnWindowBlur,
            ),
        ).also {
            it.modalNow = { isModal } // `options.modal` can change while open (a drawer crossing `modalAbove`).
            it.onBack = { if (preset.closesOnEscape) dismiss(PopupReason.Back) }
        }
    }

    private fun onLayerDismiss(reason: LayerDismissReason) {
        when (reason) {
            LayerDismissReason.EscapeKey -> if (preset.closesOnEscape) dismiss(PopupReason.EscapeKey)
            LayerDismissReason.OutsidePress -> if (preset.closesOnOutsidePress) dismiss(PopupReason.OutsidePress)
            LayerDismissReason.WindowBlur -> dismiss(PopupReason.WindowBlur)
        }
    }

    private fun dismiss(reason: PopupReason, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        setOpen(false, reason, source)

    private fun cancelTimers() {
        pendingOpen?.cancel()
        pendingClose?.cancel()
        pendingOpen = null
        pendingClose = null
    }

    // ---- events from the host --------------------------------------------------------------------------------

    /** Escape on the page: closes the topmost layer. Returns whether a layer used the key. */
    public fun escape(isComposing: Boolean = false): Boolean = layers.escape(isComposing)

    /** The window lost focus: popups of this stack that close on blur close. */
    public fun windowBlur(): Int = layers.windowBlur()

    /** A Close part was pressed: closes with [PopupReason.ClosePress], handing [returnValue] to the pending promise. */
    public fun closePress(returnValue: Any? = null, source: ChangeSource = ChangeSource.Mouse): Boolean =
        close(returnValue, PopupReason.ClosePress, source)

    /**
     * A press on [trigger]. A popup a press opens opens or toggles; pressing another trigger moves it there. A popup
     * that was opened by hover and is pressed stays open. A tooltip closes on press.
     */
    public fun triggerPress(trigger: String, payload: Any? = null, source: ChangeSource = ChangeSource.Mouse): Boolean {
        cancelTimers()
        registerTrigger(trigger)
        if (!(preset.opensOnPress)) {
            return if (open && preset.closesOnTriggerPress) {
                setOpen(false, PopupReason.TriggerPress, source)
            } else {
                false
            }
        }
        if (!open) return setOpen(true, PopupReason.TriggerPress, source, trigger, payload)
        if (trigger != this.trigger) {
            switchTrigger(trigger, payload, null, instantSwitch = true, PopupReason.TriggerPress, source)
            openedBy = PopupReason.TriggerPress
            return true
        }
        if (openedBy == PopupReason.TriggerHover) {
            openedBy = PopupReason.TriggerPress
            return true
        }
        return setOpen(false, PopupReason.TriggerPress, source)
    }

    /** The pointer entered [trigger]. Opens after the delay; moving to another trigger while open switches at once. Touch never hovers. */
    public fun triggerPointerEnter(trigger: String, payload: Any? = null, kind: PointerKind = PointerKind.Mouse): Boolean {
        if (kind == PointerKind.Touch || !hoverEnabled || options.disabled) return false
        registerTrigger(trigger)
        pointerOnTrigger = trigger
        pendingClose?.cancel()
        pendingClose = null
        if (open) {
            if (trigger != this.trigger) {
                switchTrigger(trigger, payload, null, instantSwitch = true, PopupReason.TriggerHover, kind.toChangeSource())
            }
            return true
        }
        pendingOpen?.cancel()
        group?.leaving?.invoke()
        group?.leaving = null
        val skip = group?.shouldSkipDelay() == true
        val wait = if (skip) 0L else openDelay
        if (wait <= 0L) {
            return setOpen(true, PopupReason.TriggerHover, kind.toChangeSource(), trigger, payload).also { if (it) instant = skip }
        }
        pendingOpen = scheduler.schedule(wait) {
            pendingOpen = null
            if (setOpen(true, PopupReason.TriggerHover, kind.toChangeSource(), trigger, payload)) instant = false
        }
        return true
    }

    /** The pointer left [trigger]: cancels a pending open, and closes after the close delay unless the pointer moved onto the content. */
    public fun triggerPointerLeave(trigger: String, kind: PointerKind = PointerKind.Mouse) {
        if (pointerOnTrigger == trigger) pointerOnTrigger = null
        pendingOpen?.cancel()
        pendingOpen = null
        // The pointer has to cross the gap between trigger and content.
        scheduleHoverClose(kind, atLeast = if (options.closeDelay == null) HOVER_GAP_GRACE else 0L)
    }

    /** The pointer entered the popup's content, which keeps a hover popup open. */
    public fun contentPointerEnter() {
        pointerOnContent = true
        pendingClose?.cancel()
        pendingClose = null
    }

    /** The pointer left the popup's content. */
    public fun contentPointerLeave(kind: PointerKind = PointerKind.Mouse) {
        pointerOnContent = false
        scheduleHoverClose(kind)
    }

    private fun scheduleHoverClose(kind: PointerKind, atLeast: Long = 0L) {
        if (!open || openedBy != PopupReason.TriggerHover || pointerOnContent || pointerOnTrigger != null) return
        pendingClose?.cancel()
        val wait = maxOf(closeDelay, atLeast)
        val source = kind.toChangeSource()
        if (wait <= 0L) {
            pendingClose = null
            setOpen(false, PopupReason.TriggerHover, source)
            return
        }
        if (atLeast > closeDelay) {
            group?.leaving = {
                val waiting = pendingClose
                if (waiting != null) {
                    waiting.cancel()
                    pendingClose = null
                    val _ = setOpen(false, PopupReason.TriggerHover, source)
                }
            }
        }
        pendingClose = scheduler.schedule(wait) {
            pendingClose = null
            if (!pointerOnContent && pointerOnTrigger == null) setOpen(false, PopupReason.TriggerHover, source)
        }
    }

    /**
     * Keyboard focus reached [trigger]. A tooltip opens at once and a hover card after the delay, without moving focus.
     * Ignored unless [focusVisible] (focus from a pointer press doesn't open them).
     */
    public fun triggerFocus(trigger: String, payload: Any? = null, focusVisible: Boolean = true): Boolean {
        if (!preset.opensOnFocus || !focusVisible || options.disabled) return false
        registerTrigger(trigger)
        if (open) {
            if (trigger != this.trigger) {
                switchTrigger(trigger, payload, null, instantSwitch = true, PopupReason.TriggerFocus, ChangeSource.Keyboard)
            }
            return true
        }
        pendingOpen?.cancel()
        if (preset.focusOpensImmediately || openDelay <= 0L) {
            return setOpen(true, PopupReason.TriggerFocus, ChangeSource.Keyboard, trigger, payload)
        }
        pendingOpen = scheduler.schedule(openDelay) {
            pendingOpen = null
            setOpen(true, PopupReason.TriggerFocus, ChangeSource.Keyboard, trigger, payload)
        }
        return true
    }

    /**
     * Focus left the trigger and the popup together ([movedInside] is false) or moved between them (true). A popup that
     * closes on focus-out closes; a pending focus open is canceled either way.
     */
    public fun focusOut(movedInside: Boolean, source: ChangeSource = ChangeSource.Keyboard): Boolean {
        if (movedInside) return false
        pendingOpen?.cancel()
        pendingOpen = null
        if (!open || !preset.closesOnFocusOut) return false
        return setOpen(false, PopupReason.FocusOut, source)
    }

    // ---- placement -------------------------------------------------------------------------------------------

    /** The placement options with the preset's defaults for side and alignment, overridable per call. */
    public fun placementOptions(
        side: Side? = null,
        align: Align? = null,
        sideOffset: Double = 4.0,
        alignOffset: Double = 0.0,
        collisionPadding: Double = 8.0,
        arrow: Size? = null,
        arrowPadding: Double = 6.0,
    ): PositionOptions = PositionOptions(
        side ?: preset.side, align ?: preset.align, sideOffset, alignOffset, collisionPadding, arrow, arrowPadding,
    )

    /**
     * Places the [content] for the current state. An anchored preset sits beside [anchor] (else the rectangle given to
     * [open]); a dialog is centered in [viewport] and a sheet ([asSheet]) sits at the bottom edge, centered.
     */
    public fun place(
        content: Size,
        viewport: Rect,
        anchorRect: Rect? = null,
        options: PositionOptions = placementOptions(),
        rtl: Boolean = false,
        asSheet: Boolean = false,
    ): PositionResult {
        val target = this.anchor ?: anchorRect
        if (asSheet || !preset.anchored || target == null) {
            val x = viewport.centerX - content.width / 2
            val y = if (asSheet) viewport.bottom - content.height else viewport.centerY - content.height / 2
            return PositionResult(
                x = x, y = y, side = Side.Bottom, align = Align.Center,
                availableWidth = viewport.width, availableHeight = viewport.height,
                anchorWidth = 0.0, anchorHeight = 0.0, transformOrigin = Point(content.width / 2, content.height / 2),
                arrowOffset = 0.0, arrowPosition = null, arrowClamped = false,
            )
        }
        return computePosition(target, content, viewport, options, rtl)
    }
}

/** Creates a [PopupState] (ui-sdk `createPopup(context, { preset })`). */
public fun createPopup(
    preset: PopupPreset,
    scheduler: Scheduler,
    options: PopupOptions = PopupOptions(),
    layers: LayerStack = LayerStack(),
    group: PopupGroup? = null,
): PopupState = PopupState(preset, options, scheduler, layers, group)
