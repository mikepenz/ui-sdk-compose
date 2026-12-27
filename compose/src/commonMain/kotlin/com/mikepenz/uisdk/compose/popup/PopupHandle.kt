package com.mikepenz.uisdk.compose.popup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.core.InternalUiSdkApi
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.gesture.CoroutineScheduler
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.ScheduledTask
import com.mikepenz.uisdk.core.gesture.Scheduler
import com.mikepenz.uisdk.core.layer.LayerStack
import com.mikepenz.uisdk.core.popup.PopupGroup
import com.mikepenz.uisdk.core.popup.PopupOptions
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.popup.PopupRole
import com.mikepenz.uisdk.core.popup.PopupState
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.createPopup
import com.mikepenz.uisdk.core.position.PositionResult
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal const val RESTORE_ATTEMPTS: Int = 4

/**
 * The popup whose content is being composed, so a popup created inside it (a submenu, a popover in a popover) counts as
 * part of it: focus moving into the child does not dismiss the parent as focus-out.
 */
internal val LocalPopupParent: ProvidableCompositionLocal<PopupHandle?> = staticCompositionLocalOf { null }

/** What gets focus when a popup opens (ui-sdk `initialFocus`). */
public sealed interface PopupInitialFocus {
    /**
     * The first focusable element of the content (the default), unless the content already focused something of its own
     * when the popup opened. Without any focusable element, focus stays where it was.
     */
    public data object Auto : PopupInitialFocus

    /** The content container itself (it becomes focusable). */
    public data object Content : PopupInitialFocus

    /** Focus does not move. */
    public data object None : PopupInitialFocus

    /** A specific element. */
    public data class Element(val requester: FocusRequester) : PopupInitialFocus
}

/**
 * Where focus goes when a popup closes with focus inside it (ui-sdk `finalFocus`), however it closed: a controlled owner
 * flipping `open`, [PopupHandle.close], Escape or a Close part. Focus is left alone after an outside press, focus-out and
 * the other dismissals that mean focus went elsewhere on purpose.
 */
public sealed interface PopupFinalFocus {
    /**
     * The default: back to the trigger that opened the popup; when something else opened it (a global shortcut, code, the
     * owner flipping `open`), to the element that had focus right before it opened ([PreviouslyFocused]). Falls back to the
     * popup's trigger when no element had focus, so keyboard users never end up with nothing focused. The same happens
     * when the popup's owner leaves the composition while focus is inside (needs a
     * [com.mikepenz.uisdk.compose.layer.PopupHost]).
     */
    public data object Trigger : PopupFinalFocus

    /**
     * The element that had focus immediately before the popup opened, even when a trigger opened it. Needs a
     * [com.mikepenz.uisdk.compose.layer.PopupHost] to see which element that was.
     */
    public data object PreviouslyFocused : PopupFinalFocus

    /** Focus is left alone. */
    public data object None : PopupFinalFocus

    /** A specific element. */
    public data class Element(val requester: FocusRequester) : PopupFinalFocus
}

/** A scheduler decorator that tells the [PopupHandle] when a timer fired, so state read in composition updates. */
private class ObservedScheduler(private val delegate: Scheduler, private val onFired: () -> Unit) : Scheduler {
    override fun nowMillis(): Long = delegate.nowMillis()

    override fun schedule(delayMillis: Long, task: () -> Unit): ScheduledTask =
        delegate.schedule(delayMillis) {
            task()
            onFired()
        }
}

/**
 * The Compose side of a popup: wraps the pure [PopupState] with snapshot state so reading [open], [mounted],
 * [placement] and friends in composition recomposes, owns the timers (a coroutine-backed core `Scheduler`), the
 * trigger/anchor/content geometry and the focus bookkeeping.
 *
 * Create it with [rememberPopup]; bind triggers with [popupTrigger], render with [PopupContent] below a [PopupHost].
 * Every event method of the core state machine is reachable through [core]; call the wrappers here (or one of the
 * modifiers) so composition observes the result.
 */
@Stable
public class PopupHandle internal constructor(
    /** The preset this popup follows. */
    public val preset: PopupPreset,
    /** The pure state machine. Prefer the wrappers on this class; changes made on [core] directly aren't observed until the next event. */
    @InternalUiSdkApi
    public val core: PopupState,
    /** The options the core reads; callbacks are kept current across recompositions. */
    @InternalUiSdkApi
    public val options: PopupOptions,
) {
    private var version by mutableIntStateOf(0)
    internal val triggerBounds = mutableStateMapOf<String, Rect>()

    /** The elements [popupInside] counts as part of the popup. */
    internal val insideBounds = mutableStateMapOf<Any, Rect>()

    /** The requesters of the triggers on screen, in the order they were composed. */
    internal val triggerRequesters = LinkedHashMap<String, FocusRequester>()

    /** The popup's trigger that left the screen while it was closed: the next opening without one goes to another. */
    private var released: String? = null

    /** The active trigger that left the screen while the popup was open, until a frame shows whether it is back. */
    internal var orphaned by mutableStateOf<String?>(null)
    internal var anchorElement by mutableStateOf<Rect?>(null)
    internal var contentBoundsState by mutableStateOf<Rect?>(null)
    internal var contentHasFocus by mutableStateOf(false)
        private set
    internal var childFocusCount by mutableIntStateOf(0)
    internal var parent: PopupHandle? = null
    internal var triggerFocusKeys by mutableStateOf<Set<String>>(emptySet())
    internal var startingFlag by mutableStateOf(false)
    internal var placementState by mutableStateOf<PositionResult?>(null)
    internal var pointerDriven: Boolean = false
    internal var lastPointer: PointerKind = PointerKind.Mouse
    internal var restorePending: Boolean = false
    internal var finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger
    internal var host: LayerHost? = null
    internal var previousFocusSaved: Boolean = false
    private var previousTarget: PopupReturnTargetNode? = null
    internal var restoring: Boolean = false
    internal var previousFocusCaptured: Boolean = false

    /** Whether it was composed open and has not closed since. */
    internal var startedOpen: Boolean = false
    internal val contentRequester = FocusRequester()
    internal var sheetState by mutableStateOf<Boolean?>(null)
    internal var compactTouch: () -> Boolean = { false }
    internal var modalOption: Boolean? = null
    internal var sheetModal: Boolean = false
    internal var transformOriginState by mutableStateOf(TransformOrigin.Center)
    internal var titleText by mutableStateOf<String?>(null)
    internal var descriptionText by mutableStateOf<String?>(null)

    internal fun decideSheet() {
        sheetState = core.isSheet(compactTouch())
        applyModality()
    }

    /** What a placement shows: a sheet that decides modality ([sheetModal]) keeps the choice made when it opened. */
    internal fun sheetFor(compact: Boolean): Boolean = sheetState?.takeIf { sheetModal } ?: core.isSheet(compact)

    /** An explicit `modal` wins; else a sheet is modal when [sheetModal] asks for it. */
    internal fun applyModality() {
        options.modal = modalOption ?: if (sheetModal && sheetState == true) true else null
    }

    internal fun setContentFocus(has: Boolean) {
        if (has == contentHasFocus) return
        contentHasFocus = has
        parent?.let { it.childFocusCount += if (has) 1 else -1 }
    }

    /** Marks that something changed in [core] so observers re-read. */
    internal fun touch() {
        version++
    }

    internal fun <T> track(block: () -> T): T {
        val result = block()
        version++
        return result
    }

    private fun observed(): Int = version

    /** Whether the popup is open. Turns false as soon as closing starts. Observable. */
    public val open: Boolean get() = observed().let { core.open }

    /** Whether the content is rendered: true while [open] and through an exit transition (`data-ending-style`). Observable. */
    public val mounted: Boolean get() = observed().let { core.mounted }

    /**
     * The key of the popup's trigger: the one that opened it last or, for a popup no trigger has opened (`defaultOpen`,
     * [open], a controlled owner) and that is open, the first one composed. Observable.
     */
    public val trigger: String? get() = observed().let { core.trigger }

    /** The payload it opened with. Observable. */
    public val payload: Any? get() = observed().let { core.payload }

    /** Whether the last open skipped its delay (`data-instant`). Observable. */
    public val instant: Boolean get() = observed().let { core.instant }

    /** The reason of the last change, or null. Observable. */
    public val lastReason: PopupReason? get() = observed().let { core.lastReason }

    /** Whether the page outside is inert while open (the option, else the preset's). */
    public val modal: Boolean get() = core.isModal

    /** The role of the content (the option, else the preset's). */
    public val role: PopupRole? get() = core.role

    /** `data-starting-style`: true for the first frame after the content mounted for an opening. Observable. */
    public val startingStyle: Boolean get() = startingFlag

    /** `data-ending-style`: the popup closed but its content is still mounted for an exit transition. Observable. */
    public val endingStyle: Boolean get() = mounted && !open

    /** Where the content was placed (side after flipping, available size, anchor size, arrow offsets), root coordinates; null before the first placement. Observable. */
    public val placement: PositionResult? get() = placementState

    /**
     * Whether the content shows as a sheet (ui-sdk `data-presentation="sheet"`): always for [Presentation.Sheet], and for
     * [Presentation.Auto] on a narrow touch screen. Decided when the popup opens; popups other than list popups and menus
     * also follow the window while they stay open. Observable.
     */
    public val presentedAsSheet: Boolean get() = observed().let { sheetState ?: core.isSheet(false) }

    /**
     * Where an enter/exit scale should grow from (ui-sdk `--transform-origin`): the point of the content facing its anchor,
     * as fractions of the content's size; the center for centered content and before the first placement. Observable.
     */
    public val transformOrigin: TransformOrigin get() = transformOriginState

    /** Makes composition read [core] again after its options changed outside an event, like a `modal` that became false. */
    public fun refresh() {
        touch()
    }

    /**
     * Whether another popup of the same [com.mikepenz.uisdk.compose.layer.PopupHost] is open above this one, like a
     * select or a second dialog opened from inside it. A focus trap of your own must let focus requests (not Tab) leave
     * while this is true, or the popup above cannot take focus. Always false without a host.
     */
    public val hasPopupAbove: Boolean
        get() {
            val entries = host?.entries ?: return false
            val index = entries.indexOfFirst { it.popup === this }
            return index >= 0 && (index + 1 until entries.size).any { entries[it].popup?.open == true }
        }

    /** The content's bounds in root coordinates, or null while it isn't on screen. Observable. */
    public val contentBounds: Rect? get() = contentBoundsState

    /** Whether focus is inside the content right now. Observable. */
    public val hasFocusInside: Boolean get() = contentHasFocus

    /** The bounds of the active trigger (the one that opened it, else the first registered) in root coordinates. Observable. */
    public fun triggerBoundsOf(key: String? = null): Rect? {
        val k = key ?: core.trigger ?: core.focusTarget() ?: triggerBounds.keys.firstOrNull()
        return k?.let { triggerBounds[it] }
    }

    // ---- state changes ----------------------------------------------------------------------------------------

    /** Opens or closes it (core `setOpen`). Returns false when canceled, refused or unchanged. */
    public fun setOpen(
        open: Boolean,
        reason: PopupReason = PopupReason.Imperative,
        source: ChangeSource = ChangeSource.Programmatic,
        trigger: String? = null,
        payload: Any? = null,
        anchor: com.mikepenz.uisdk.core.geometry.Rect? = null,
    ): Boolean {
        if (trigger != null) released = null
        return track { core.setOpen(open, reason, source, trigger, payload, anchor) }
    }

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        track { core.toggle(reason, source) }

    /** Opens it and returns a promise of the result that resolves when it closes (core `open`). */
    public fun open(
        trigger: String? = null,
        payload: Any? = null,
        anchor: com.mikepenz.uisdk.core.geometry.Rect? = null,
        signal: com.mikepenz.uisdk.core.popup.AbortSignal? = null,
        reason: PopupReason = PopupReason.Imperative,
    ): Deferred<PopupResult> {
        if (trigger != null) released = null
        return track { core.open(trigger, payload, anchor, signal, reason) }
    }

    /** Closes it handing [returnValue] to the promise [open] returned. */
    public fun close(returnValue: Any? = null, reason: PopupReason = PopupReason.Imperative): Boolean =
        track { core.close(returnValue, reason) }

    /** A Close part was pressed. */
    public fun closePress(returnValue: Any? = null, source: ChangeSource = ChangeSource.Mouse): Boolean =
        track { core.closePress(returnValue, source) }

    /** The host (your enter/exit animation) finished transitioning: unmounts after a close. See [PopupOptions.animated]. */
    public fun completeTransition() {
        track { core.completeTransition() }
    }

    /** Moves keyboard focus to the trigger that opened it (ui-sdk `focus()`). Returns whether focus moved. */
    public fun focusTrigger(): Boolean {
        val key = core.focusTarget() ?: triggerRequesters.keys.firstOrNull() ?: return false
        return requestSafely(triggerRequesters[key])
    }

    // ---- events from bindings ---------------------------------------------------------------------------------

    internal fun triggerPress(key: String, payload: Any?, source: ChangeSource): Boolean =
        track { core.triggerPress(key, payload, source) }

    internal fun triggerPointerEnter(key: String, payload: Any?, kind: PointerKind): Boolean =
        track { core.triggerPointerEnter(key, payload, kind) }

    internal fun triggerPointerLeave(key: String, kind: PointerKind) {
        track { core.triggerPointerLeave(key, kind) }
    }

    internal fun contentPointerEnter() {
        track { core.contentPointerEnter() }
    }

    internal fun contentPointerLeave(kind: PointerKind) {
        track { core.contentPointerLeave(kind) }
    }

    internal fun triggerFocus(key: String, payload: Any?, focusVisible: Boolean): Boolean =
        track { core.triggerFocus(key, payload, focusVisible) }

    internal fun registerTrigger(key: String, requester: FocusRequester) {
        triggerRequesters[key] = requester
        core.registerTrigger(key)
        if (released == key) released = null
        claimTrigger()
    }

    internal fun unregisterTrigger(key: String) {
        triggerRequesters.remove(key)
        triggerBounds.remove(key)
        triggerFocusKeys = triggerFocusKeys - key
        if (key == core.trigger) {
            if (!core.open) released = key else if (preset.anchored) orphaned = key
        }
    }

    /**
     * Gives an open popup that has no trigger the first one composed (ui-sdk `bindTrigger`), so that this one says it is
     * expanded and a press on it closes the popup instead of taking it over unannounced.
     */
    internal fun claimTrigger() {
        val current = core.trigger
        if (!core.open || (current != null && current != released)) return
        val first = triggerRequesters.keys.firstOrNull() ?: return
        released = null
        // On an open popup `open` only hands it to the trigger: no change is asked for, the payload and anchor stay.
        track {
            val _ = core.open(first, core.payload)
        }
    }

    /** Whether a root-coordinates point is inside the content or any trigger (a press there never dismisses). */
    internal fun containsPoint(point: Offset): Boolean =
        contentBoundsState?.contains(point) == true ||
            triggerBounds.values.any { it.contains(point) } ||
            insideBounds.values.any { it.contains(point) }

    internal fun requestSafely(requester: FocusRequester?): Boolean =
        requester != null && runCatching { requester.requestFocus() }.getOrDefault(false)

    /** The trigger that has focus, like the input of a combobox. */
    internal val focusedTrigger: String? get() = triggerFocusKeys.firstOrNull()

    /**
     * A press landed inside the content. A press on something that does not take focus (or that closed the focused child
     * popup) would leave nothing focused and the popup would read that as focus leaving; like a focusable container in a
     * browser, the content takes focus back when nothing inside it has it a couple of frames later. A popup that leaves
     * focus on its trigger gives it back to [trigger], which had it at the press: Android clears focus on a mouse press.
     */
    internal suspend fun keepFocusAfterPress(trigger: String?) {
        repeat(2) { withFrameNanos { } }
        if (preset.movesFocusIn) {
            if (focusIsGone()) requestSafely(contentRequester)
        } else if (trigger != null && host?.nothingFocused == true) {
            requestSafely(triggerRequesters[trigger])
        }
    }

    /**
     * A press landed anywhere while focus was inside the content. Android clears focus on a mouse press outside the focused
     * element, so a popup that press did not close takes it back; focus that went to another element stays there.
     */
    internal suspend fun keepFocusAfterOutsidePress() {
        repeat(2) { withFrameNanos { } }
        if (focusIsGone() && host?.nothingFocused == true) requestSafely(contentRequester)
    }

    private fun focusIsGone(): Boolean =
        open && host?.suppressed != true && !contentHasFocus && childFocusCount == 0 && triggerFocusKeys.isEmpty()

    /** Remembers the element that has focus on the page, to hand focus back to it when the popup closes. Once per opening. */
    internal fun capturePreviousFocus() {
        previousFocusCaptured = true
        if (host?.suppressed == true) {
            // Whatever has focus now belongs to what hides us; the element from before is the one to return to.
            openedSuppressed = true
            previousTarget = host?.suppressedFocus?.target
            previousFocusSaved = host?.suppressedFocus?.page == true
        } else {
            previousTarget = host?.focusedTarget
            previousFocusSaved = host?.savePageFocus() == true
        }
    }

    /** Opened while the host was suppressed, so it still has to take its initial focus. */
    internal var openedSuppressed: Boolean = false

    /** While the host is suppressed only code changes a popup: a user, a timer or a lost anchor does not. */
    internal fun refusedWhileSuppressed(reason: PopupReason): Boolean = host?.suppressed == true && reason in INPUT_REASONS

    /** Remembers which element of the content has focus, one focus group deep. */
    internal fun saveContentFocus() {
        val _ = runCatching { contentRequester.saveFocusedChild() }
    }

    /** Focuses what [saveContentFocus] remembered, else the content itself; false when neither takes focus. */
    internal fun restoreContentFocus(): Boolean =
        runCatching { contentRequester.restoreFocusedChild() }.getOrDefault(false) || requestSafely(contentRequester)

    private val hasPrevious: Boolean get() = previousFocusSaved || previousTarget != null

    /** The marked element exactly, else the page's element as far as one focus group remembers it. */
    private fun focusPrevious(): Boolean =
        previousTarget?.focus() == true || (previousFocusSaved && host?.restorePageFocus() == true)

    /**
     * The popup is leaving the composition. When it still has focus inside, or had not yet handed it back, focus returns
     * through the host, which outlives it.
     */
    internal fun returnFocusOnLeave() {
        val scope = host?.scope ?: return
        val inside = contentHasFocus || childFocusCount > 0
        if (!preset.restoresFocus || !(restorePending || restoring || (core.open && inside))) return
        restorePending = false
        scope.launch { restoreFocus() }
    }

    /** Moves focus to the final-focus target; retries for a few frames because a modal popup's inertness lifts on recomposition. */
    internal suspend fun restoreFocus() {
        val viaTrigger = core.openedViaTrigger
        for (attempt in 0 until RESTORE_ATTEMPTS) {
            // A suppressed host hands focus back itself once it shows again.
            if (host?.suppressed == true) break
            val last = attempt == RESTORE_ATTEMPTS - 1
            val moved = when (val target = finalFocus) {
                PopupFinalFocus.None -> true
                is PopupFinalFocus.Element -> requestSafely(target.requester)
                PopupFinalFocus.PreviouslyFocused -> if (hasPrevious) focusPrevious() || (last && focusTrigger()) else focusTrigger()
                PopupFinalFocus.Trigger -> when {
                    viaTrigger -> focusTrigger() || focusPrevious()
                    hasPrevious -> focusPrevious() || (last && focusTrigger())
                    else -> focusTrigger()
                }
            }
            if (moved) break
            withFrameNanos { }
        }
        restoring = false
    }
}

/**
 * Creates the Compose side of a popup (ui-sdk `createPopup(context, { preset })`).
 *
 * Open state is controlled when [open] is non-null: changes are reported through [onOpenChange] (call
 * `details.cancel()` to refuse) and the owner passes the accepted value back. Otherwise it is uncontrolled from
 * [defaultOpen]. Timers (hover [delay] and [closeDelay]) run on a coroutine-backed core scheduler; Escape, outside
 * presses and focus-out come from the nearest [PopupHost] (see [PopupContent] for the no-host fallback).
 *
 * [presentation] places it beside its trigger, as a bottom sheet, or a sheet on small touch screens ([PopupHandle.presentedAsSheet]);
 * with [sheetModal] a sheet makes the page inert unless [modal] says otherwise (ui-sdk list popups and menus).
 *
 * [group] lets tooltips of a toolbar open instantly right after a sibling closed ([rememberPopupGroup]).
 * Set [animated] when your content animates out: [PopupHandle.mounted] then outlives [PopupHandle.open] until you call
 * [PopupHandle.completeTransition]; [PopupHandle.startingStyle] / [PopupHandle.endingStyle] flag the frames.
 *
 * [onPayloadChange] runs before a different payload replaces [PopupHandle.payload] and may cancel it.
 *
 * [closeOnWindowBlur] closes it when the window loses focus; `null` follows the host's `PopupHost(closeOnWindowBlur)`,
 * and the [preset] when that is `null` too.
 *
 * Requested changes of the open state are reported to the surrounding `ObserveChanges` under the key `open`. Pass
 * [observed] `false` for a popup that only mirrors a state reported elsewhere.
 */
@Composable
public fun rememberPopup(
    preset: PopupPreset,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    modal: Boolean? = null,
    openOnHover: Boolean? = null,
    delay: Duration? = null,
    closeDelay: Duration? = null,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    disabled: Boolean = false,
    role: PopupRole? = null,
    animated: Boolean = false,
    group: PopupGroup? = null,
    sheetModal: Boolean = false,
    observed: Boolean = true,
    closeOnWindowBlur: Boolean? = null,
): PopupHandle {
    val host = LocalLayerHost.current
    val density by rememberUpdatedState(LocalDensity.current)
    val parent = LocalPopupParent.current
    val scope = rememberCoroutineScope()
    val fallbackStack = remember { LayerStack() }
    val stack = host?.stack ?: fallbackStack
    val latestChange by rememberUpdatedState(onOpenChange)
    val latestComplete by rememberUpdatedState(onOpenChangeComplete)
    val latestAttempt by rememberUpdatedState(onDismissAttempt)
    val latestPayload by rememberUpdatedState(onPayloadChange)
    val reporter = rememberChangeReporter()
    val latestObserved by rememberUpdatedState(observed)
    val handle = remember(preset, stack, group) {
        lateinit var created: PopupHandle
        val options = PopupOptions(open = open, defaultOpen = defaultOpen)
        // Available at creation, so a popup that starts open binds its layer with the right modality.
        options.modal = modal
        options.dismissible = dismissible
        options.closeOnWindowBlur = closeOnWindowBlur ?: host?.closeOnWindowBlur
        options.role = role
        options.presentation = presentation
        val scheduler = ObservedScheduler(CoroutineScheduler(scope)) { created.touch() }
        val core = createPopup(preset, scheduler, options, stack, group)
        created = PopupHandle(preset, core, options)
        created.parent = parent
        created.startedOpen = core.open
        options.contains = { target -> (target as? Offset)?.let { created.containsPoint(it) } == true }
        created.host = host
        options.onOpenChange = { value, details ->
            val previous = core.open
            if (created.refusedWhileSuppressed(details.reason)) {
                details.cancel()
            } else {
                latestChange?.invoke(value, details)
                if (latestObserved) {
                    reporter.report(value, previous, details, "open") { restored ->
                        val target = restored as Boolean
                        core.open == target || created.setOpen(target, PopupReason.Imperative)
                    }
                }
            }
        }
        // Every way the state flips lands here (accepted change, controlled sync, imperative), so focus is handled once for all.
        created.compactTouch = {
            host != null && host.lastPointerKind == PointerKind.Touch && host.size.width / density.density < COMPACT_WIDTH_DP
        }
        created.modalOption = modal
        created.sheetModal = sheetModal
        options.onOpenApplied = { value, reason ->
            if (!value) created.startedOpen = false
            // A dismissal comes straight from the layer stack, and an animated popup reports no completion that would say so.
            created.touch()
            if (value) {
                created.claimTrigger()
                // Before the layer binds, so a modal sheet is modal from its first frame.
                created.decideSheet()
                created.capturePreviousFocus()
            } else {
                // A suppressed host holds the focus of the popup that had it.
                val inside = created.contentHasFocus || created.childFocusCount > 0 || created.host?.suppressedFocus?.popup === created
                created.restorePending = inside && created.core.restoresFocusFor(reason)
            }
        }
        options.onOpenChangeComplete = { value ->
            latestComplete?.invoke(value)
            created.touch()
        }
        options.onPayloadChange = { payload, details -> latestPayload?.invoke(payload, details) }
        options.onDismissAttempt = { details -> if (!created.refusedWhileSuppressed(details.reason)) latestAttempt?.invoke(details) }
        created
    }
    val orphaned = handle.orphaned
    LaunchedEffect(handle, orphaned) {
        if (orphaned == null) return@LaunchedEffect
        // A trigger that only moved is registered again by the next frame.
        withFrameNanos { }
        if (handle.open && handle.trigger == orphaned && orphaned !in handle.triggerRequesters && !handle.presentedAsSheet) {
            val _ = handle.setOpen(false, PopupReason.AnchorHidden, ChangeSource.Programmatic)
        }
        handle.orphaned = null
    }
    SideEffect {
        val o = handle.options
        o.openOnHover = openOnHover
        o.delay = delay
        o.closeDelay = closeDelay
        o.dismissible = dismissible
        o.closeOnWindowBlur = closeOnWindowBlur ?: host?.closeOnWindowBlur
        o.presentation = presentation
        o.disabled = disabled
        o.role = role
        o.animated = animated
        handle.modalOption = modal
        handle.sheetModal = sheetModal
        if (handle.core.open && handle.sheetState == null) handle.decideSheet() else handle.applyModality()
    }
    if (open != null) {
        SideEffect {
            if (handle.core.open != open) handle.track { handle.core.sync(open) }
        }
    }
    DisposableEffect(handle) {
        onDispose {
            handle.returnFocusOnLeave()
            handle.core.dispose()
        }
    }
    LaunchedEffect(handle) { handle.runFocusWatch() }
    return handle
}

/** Creates a [PopupGroup] sharing its skip-the-delay window across tooltips (ui-sdk grouped open); the clock is the composition's coroutine clock. */
@Composable
public fun rememberPopupGroup(skipDelay: Duration = 300.milliseconds): PopupGroup {
    val scope = rememberCoroutineScope()
    return remember(scope) { PopupGroup(CoroutineScheduler(scope), skipDelay) }
}

/** The reasons of changes a user, a timer or the layout makes; see [PopupHandle.refusedWhileSuppressed]. */
private val INPUT_REASONS: Set<PopupReason> = setOf(
    PopupReason.TriggerPress,
    PopupReason.TriggerHover,
    PopupReason.TriggerFocus,
    PopupReason.EscapeKey,
    PopupReason.OutsidePress,
    PopupReason.FocusOut,
    PopupReason.WindowBlur,
    PopupReason.Back,
    PopupReason.Swipe,
    PopupReason.AnchorHidden,
    PopupReason.Shortcut,
    PopupReason.SubmenuSwitch,
)

/**
 * How many frames focus may be missing from the content and the trigger before it counts as having left. Moving focus
 * from one element of the content to another (a calendar cell to the next, across a recomposition that replaces the
 * focused node) takes focus away for a few frames; only focus that stays away dismisses.
 */
private const val FOCUS_OUT_GRACE_FRAMES = 8

/**
 * Watches focus for the popup: closes on focus-out when the preset says so, restores focus to the trigger (or the
 * final-focus target) after the popup closed with focus inside it, and resets the starting-style flag.
 *
 * Focus-out fires only when focus is gone from the content (and from the trigger and any child popup) for
 * [FOCUS_OUT_GRACE_FRAMES] consecutive frames: regaining it within that window cancels the pending dismissal.
 */
private suspend fun PopupHandle.runFocusWatch() {
    var everInside = false
    snapshotFlow {
        val persistent = (host?.persistentFocusCount ?: 0) > 0
        val suppressed = host?.suppressed == true
        Triple(open, contentHasFocus || childFocusCount > 0, triggerFocusKeys.isNotEmpty()) to (persistent to suppressed)
    }.collectLatest { (focus, state) ->
        val (isOpen, inContent, onTrigger) = focus
        val (onPersistent, suppressed) = state
        if (suppressed) {
            // Focus was taken from the hidden content, not moved away by the user.
            everInside = false
            return@collectLatest
        }
        if (!isOpen) {
            everInside = false
            if (restorePending) {
                restorePending = false
                restoring = true
                restoreFocus()
            }
            previousFocusSaved = false
            previousFocusCaptured = false
            return@collectLatest
        }
        if (inContent || onTrigger) {
            everInside = true
        } else if (onPersistent) {
            // Gone to a toast or the like: what happens to focus from there, say its removal, is no focus-out.
            everInside = false
        } else if (everInside) {
            repeat(FOCUS_OUT_GRACE_FRAMES) { withFrameNanos { } }
            everInside = false
            track { core.focusOut(movedInside = false) }
        }
    }
}
