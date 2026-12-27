@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.components.toast

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.overlay.uiDescription
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.focusPersistent
import com.mikepenz.uisdk.compose.layer.persistentLayer
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.AnnouncerRegions
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.compose.popup.ObservePopups
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.gesture.VelocityTracker
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.platform.Politeness
import com.mikepenz.uisdk.core.position.Align
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** State of the region (`data-side`, `data-align`, `data-expanded`, `--toast-count`, `--toast-front-height`, `--toast-stack-height`). */
public data class ToastRegionState(
    val side: ToastSide,
    val align: Align,
    val expanded: Boolean,
    val count: Int,
    val frontHeight: Int,
    val stackHeight: Int,
)

/**
 * State of one toast: ui-sdk's `data-*` attributes and variables. [index] is 0 for the newest showing toast
 * (`--toast-index`), [front] marks it, [offset] is the summed height of the toasts in front of it (`--toast-offset`) and
 * [height] its own (`--toast-height`); [swipeOffset] is how far a swipe moved it (`--toast-swipe-x/y`).
 */
public data class ToastState(
    val item: ToastItem,
    val index: Int,
    val front: Boolean,
    val expanded: Boolean,
    val paused: Boolean,
    val swiping: Boolean,
    val swipeDirection: ToastSwipeDirection?,
    val swipeOffset: Offset,
    val pending: Boolean,
    val startingStyle: Boolean,
    val endingStyle: Boolean,
    val height: Int,
    val offset: Int,
    val interaction: InteractionState? = null,
) {
    /** `data-type`. */
    val type: ToastType get() = item.type
}

/** State of the Title part. */
public data class ToastTitleState(val text: String)

/** State of the Description part. */
public data class ToastDescriptionState(val text: String)

/** State of the Action part. */
public data class ToastActionState(val label: String, val href: String?, val pending: Boolean, val error: Throwable?, val interaction: InteractionState? = null)

/** State of the Close part: [label] is the cancel button's label when the toast has one. */
public data class ToastCloseState(val label: String?, val pending: Boolean, val error: Throwable?, val interaction: InteractionState? = null)

/** State of the Progress part: the share of the duration left when it last changed, the time left, and the total (`--toast-duration`). */
public data class ToastProgressState(val fraction: Float, val remaining: Duration, val paused: Boolean, val duration: Duration)

/** Imperative API of a [ToastRegion]: keyboard access to its toasts. */
@Stable
public class ToastRegionApi internal constructor(private val region: RegionContext) {
    /** Moves focus to the newest showing toast. Returns whether focus moved. */
    public fun focusNewest(): Boolean = region.focusNewest()

    /** Moves focus to the newest toast, or away from the toasts when focus is already on one (the F6 behavior). */
    public fun toggleFocus(): Boolean = region.toggleFocus()

    /** Whether keyboard focus is inside the region. Observable. */
    public val hasFocus: Boolean get() = region.focusInside
}

/** Creates the controller handed to a [ToastRegion]. */
@Composable
public fun rememberToastRegionController(): Controller<ToastRegionApi> = rememberController()

/**
 * Binds [key] (F6 by default) to move focus to the newest toast of [region] and, pressed again, away from it. Put it on a
 * root element that holds focus (key events reach only a focused element, so a region cannot listen app-wide itself).
 */
public fun Modifier.toastShortcut(region: ToastRegionApi, key: Key = Key.F6): Modifier = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown && event.key == key) region.toggleFocus() else false
}

/**
 * [toastShortcut] for the region that [controller] is handed to (`ToastRegion(controller = ...)`). Use this one in
 * composition: the controller is read when the key is pressed, so it does not need to be attached yet.
 */
public fun Modifier.toastShortcut(controller: Controller<ToastRegionApi>, key: Key = Key.F6): Modifier = onPreviewKeyEvent { event ->
    event.type == KeyEventType.KeyDown && event.key == key && controller.call { it.toggleFocus() } == true
}

private val FunctionKeys = listOf(Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6, Key.F7, Key.F8, Key.F9, Key.F10, Key.F11, Key.F12)

private fun functionKeyName(key: Key?): String? = FunctionKeys.indexOf(key).takeIf { it >= 0 }?.let { "f${it + 1}" }

@Stable
internal class RegionContext(val toaster: Toaster) {
    val requesters = mutableStateMapOf<String, FocusRequester>()
    val heights = mutableStateMapOf<String, Int>()
    var side: ToastSide = ToastSide.Bottom
    var align: Align = Align.End
    var rtl: Boolean = false
    var pendingAnnouncement: String? = null
    var announcer: Announcer? = null
    var focusInside by mutableStateOf(false)
    var clear: () -> Unit = {}
    var openLink: (String) -> Unit = {}
    var pendingFocus by mutableStateOf<String?>(null)
    private var version by mutableIntStateOf(0)

    /** The controller of the region, also handed to the scopes of its parts. */
    val api: ToastRegionApi by lazy { ToastRegionApi(this) }

    /** The showing toasts in the order they appear (the tab order). */
    fun displayOrder(): List<ToastItem> {
        val newestFirst = toaster.visible
        return if (side == ToastSide.Bottom) newestFirst.reversed() else newestFirst
    }

    var layers: LayerHost? = null

    // A person is in the region also while they are in a popup opened from one of its toasts.
    var pointerOnStack = false
        set(value) {
            field = value
            toaster.setPointerInside(value || pointerInPopup)
        }
    var pointerInPopup = false
        set(value) {
            field = value
            toaster.setPointerInside(value || pointerOnStack)
        }
    var focusInPopup = false
        set(value) {
            field = value
            toaster.setFocusInside(value || focusInside)
        }

    fun focusNewest(): Boolean {
        val newest = toaster.visible.firstOrNull() ?: return false
        val request = { runCatching { requesters[newest.id]?.requestFocus() }.getOrNull() == true }
        return layers?.focusPersistent(request) ?: request()
    }

    fun toggleFocus(): Boolean {
        if (toaster.visible.isEmpty()) return false
        if (focusInside) {
            clear()
            return true
        }
        return focusNewest()
    }

    fun focusAfterDismiss(id: String) {
        val order = displayOrder()
        val at = order.indexOfFirst { it.id == id }
        val target = order.getOrNull(at + 1) ?: order.getOrNull(at - 1)
        if (target != null) pendingFocus = target.id else clear()
    }
}

internal val LocalRegion = androidx.compose.runtime.staticCompositionLocalOf<RegionContext?> { null }

/**
 * Parts available inside a [ToastRegion]'s content. Every element part takes `render` ([PartRender]) to draw its element
 * yourself.
 */
@UiPartScope
public class ToastRegionScope internal constructor(private val region: RegionContext) {
    /** The controller of this region, the one a `controller` passed to [ToastRegion] is attached to. */
    public val api: ToastRegionApi get() = region.api

    /**
     * `Toast`: one notification. A swipe toward the region's side (or its aligned edge) dismisses it; a short swipe snaps
     * back. Escape dismisses it while focused and moves focus to the next toast. It is focusable (Tab walks the toasts and
     * their buttons) and named by its title, described by its description. [content] holds the parts.
     */
    @Composable
    public fun Toast(
        item: ToastItem,
        modifier: Modifier = Modifier,
        render: PartRender<ToastState>? = null,
        content: @Composable ToastScope.(ToastState) -> Unit,
    ) {
        ToastRoot(region, item, modifier, render, content)
    }
}

/**
 * Parts of a [Toast][ToastRegionScope.Toast]. Every element part takes `render` ([PartRender]) to draw its element
 * yourself.
 */
@UiPartScope
public class ToastScope internal constructor(
    private val region: RegionContext,
    /** The toast these parts belong to. */
    public val item: ToastItem,
) {
    /** The toaster that shows it. */
    public val toaster: Toaster get() = region.toaster

    /** The controller of the region it is in. */
    public val api: ToastRegionApi get() = region.api

    /** `ToastTitle`: the title text; renders nothing when the toast has none. */
    @Composable
    public fun ToastTitle(
        modifier: Modifier = Modifier,
        render: PartRender<ToastTitleState>? = null,
        content: @Composable (ToastTitleState) -> Unit,
    ) {
        item.title?.let {
            val state = ToastTitleState(it)
            PartElement(render, state, modifier, Modifier.uiSlot("toast-title").agentPart(name = it), { content(state) })
        }
    }

    /** `ToastDescription`: the description text; renders nothing when the toast has none. */
    @Composable
    public fun ToastDescription(
        modifier: Modifier = Modifier,
        render: PartRender<ToastDescriptionState>? = null,
        content: @Composable (ToastDescriptionState) -> Unit,
    ) {
        item.description?.let {
            val state = ToastDescriptionState(it)
            PartElement(render, state, modifier, Modifier.uiSlot("toast-description").agentPart(name = it), { content(state) })
        }
    }

    /**
     * `ToastAction`: the action button. A suspending action keeps the toast open and the button pending (presses are
     * ignored); finishing it dismisses the toast with `action` unless the action's `dismiss` is off; a failure keeps it open
     * and shows in the state. [onAction] runs in place of the toast's own action and [dismiss] overrides its `dismiss`.
     * Renders nothing when the toast has no action.
     */
    @Composable
    public fun ToastAction(
        modifier: Modifier = Modifier,
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        dismiss: Boolean? = null,
        render: PartRender<ToastActionState>? = null,
        content: @Composable (ToastActionState) -> Unit,
    ) {
        val action = item.action ?: return
        val state = toaster.actionState(item.id)
        val strings = LocalScreenReaderStrings.current
        val interaction = rememberInteractionState(disabled = state.pending)
        val wiring = Modifier
            .uiSlot("toast-action")
            .interactionTracking(interaction, focusable = false)
            .uiPress(enabled = !state.pending) { source ->
                toaster.pressAction(item.id, source, region.openLink, onAction, dismiss)
            }
            .semantics {
                role = Role.Button
                if (state.pending) {
                    stateDescription = strings.busy
                    this[AgentBusyKey] = Unit
                    disabled()
                }
            }
        val button = ToastActionState(action.label, action.href, state.pending, state.error, interaction.value)
        PartElement(render, button, modifier, wiring, { content(button) })
    }

    /**
     * `ToastClose`: dismisses the toast (reason `close-press`), running the toast's cancel handler first when it has one.
     * [onAction] runs before that; while it or the handler suspends the toast stays and the button is pending.
     */
    @Composable
    public fun ToastClose(
        modifier: Modifier = Modifier,
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        render: PartRender<ToastCloseState>? = null,
        content: @Composable (ToastCloseState) -> Unit,
    ) {
        val state = toaster.closeState(item.id)
        val strings = LocalScreenReaderStrings.current
        val interaction = rememberInteractionState(disabled = state.pending)
        val wiring = Modifier
            .uiSlot("toast-close")
            .interactionTracking(interaction, focusable = false)
            .uiPress(enabled = !state.pending) { source -> toaster.pressClose(item.id, source, onAction) }
            .semantics {
                role = Role.Button
                if (state.pending) {
                    stateDescription = strings.busy
                    this[AgentBusyKey] = Unit
                    disabled()
                }
            }
        val button = ToastCloseState(item.cancel?.label, state.pending, state.error, interaction.value)
        PartElement(render, button, modifier, wiring, { content(button) })
    }

    /**
     * `ToastProgress`: what a bar that empties with the timer needs (ui-sdk animates it in CSS from `--toast-duration`):
     * the share of the duration left when the timer last started or paused, the milliseconds left, the total and whether it
     * is paused. A design system animates from `fraction` to 0 over `remainingMillis` while it is not paused. It reads the
     * clock only when something changed (pause, resume, update), so it never keeps the composition busy. Renders nothing
     * for persistent toasts.
     */
    @Composable
    public fun ToastProgress(
        modifier: Modifier = Modifier,
        render: PartRender<ToastProgressState>? = null,
        content: @Composable (ToastProgressState) -> Unit,
    ) {
        if (item.persistent) return
        val total = item.duration.inWholeMilliseconds
        val paused = toaster.isPaused(item.id)
        val left = toaster.remaining(item.id)?.inWholeMilliseconds ?: total
        val fraction = if (total <= 0) 0f else (left.toDouble() / total).coerceIn(0.0, 1.0).toFloat()
        val state = ToastProgressState(fraction, left.milliseconds, paused, total.milliseconds)
        PartElement(render, state, modifier, Modifier.uiSlot("toast-progress"), { content(state) })
    }
}

@Composable
private fun ToastRoot(
    region: RegionContext,
    item: ToastItem,
    modifier: Modifier,
    render: PartRender<ToastState>?,
    content: @Composable ToastScope.(ToastState) -> Unit,
) {
    val toaster = region.toaster
    val id = item.id
    val requester = remember(id) { FocusRequester() }
    DisposableEffect(region, id, requester) {
        region.requesters[id] = requester
        onDispose {
            region.requesters.remove(id)
            region.heights.remove(id)
        }
    }
    LaunchedEffect(region.pendingFocus, id) {
        if (region.pendingFocus == id) {
            withFrameNanos { }
            val moved = runCatching { requester.requestFocus() }.getOrDefault(false)
            if (!moved) region.clear()
            region.pendingFocus = null
        }
    }
    var starting by remember { mutableStateOf(true) }
    LaunchedEffect(id) {
        withFrameNanos { }
        starting = false
    }
    var swipe by remember(id) { mutableStateOf(Offset.Zero) }
    var size by remember(id) { mutableStateOf(IntSize.Zero) }
    val interaction = rememberInteractionState()
    val newestFirst = toaster.visible
    val index = newestFirst.indexOfFirst { it.id == id }.coerceAtLeast(0)
    val offset = newestFirst.take(index).sumOf { region.heights[it.id] ?: 0 }
    val pending = toaster.actionState(id).pending || toaster.closeState(id).pending
    val state = ToastState(
        item = item, index = index, front = index == 0, expanded = toaster.expanded, paused = toaster.isPaused(id),
        swiping = toaster.swiping(id), swipeDirection = toaster.swipeDirection(id), swipeOffset = swipe, pending = pending,
        startingStyle = starting, endingStyle = toaster.leaving(id), height = size.height, offset = offset, interaction = interaction.value,
    )
    // A toast announces its pending buttons once they stay pending for a second.
    val announcer = region.announcer
    val pendingText = region.pendingAnnouncement
    LaunchedEffect(id, pending) {
        if (pending && !pendingText.isNullOrEmpty()) {
            delay(1000)
            announcer?.announce(pendingText, Politeness.Polite)
        }
    }
    val rtl = region.rtl
    val strings = LocalScreenReaderStrings.current
    val parts = remember(region, item) { ToastScope(region, item) }
    // Moving and measuring the toast. An element of the app gets them from around it, so it moves as a whole.
    val moves = Modifier
        .toastSwipe(region, item, rtl, size, { swipe }, { swipe = it })
        .graphicsLayer {
            translationX = swipe.x
            translationY = swipe.y
        }
        .onSizeChanged {
            size = it
            region.heights[id] = it.height
        }
    val wiring = Modifier
        .uiSlot("toast")
        .then(if (render == null) moves else Modifier)
        .interactionTracking(interaction, focusable = false)
        .focusRequester(requester)
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && item.dismissible) {
                region.focusAfterDismiss(id)
                toaster.dismiss(id, ToastReason.EscapeKey, ChangeSource.Keyboard)
                true
            } else {
                false
            }
        }
        .focusable()
        .semantics {
            item.title?.let { contentDescription = it }
            item.description?.let { uiDescription = it }
            stateDescription = strings.toastType(item.type)
            if (item.type == ToastType.Loading) this[AgentBusyKey] = Unit
            liveRegion = if (item.priority == ToastPriority.Assertive) LiveRegionMode.Assertive else LiveRegionMode.Polite
        }
    PartElement(render, state, if (render == null) modifier else modifier.then(moves), wiring, { parts.content(state) })
}

private fun Modifier.toastSwipe(
    region: RegionContext,
    item: ToastItem,
    rtl: Boolean,
    size: IntSize,
    offset: () -> Offset,
    setOffset: (Offset) -> Unit,
): Modifier = pointerInput(item.id, item.dismissible, region.side, region.align, rtl, size) {
    if (!item.dismissible) return@pointerInput
    val toaster = region.toaster
    val allowed = dismissingDirections(region.side, region.align, rtl)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tx = VelocityTracker()
        val ty = VelocityTracker()
        tx.add(down.uptimeMillis.toDouble(), 0.0)
        ty.add(down.uptimeMillis.toDouble(), 0.0)
        val start = down.position
        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        toaster.setSwiping(item.id, true)
        var last = slop
        fun apply(change: androidx.compose.ui.input.pointer.PointerInputChange) {
            val d = change.position - start
            tx.add(change.uptimeMillis.toDouble(), d.x.toDouble())
            ty.add(change.uptimeMillis.toDouble(), d.y.toDouble())
            // Only the dismissing directions follow the pointer freely; the others resist.
            val x = if (allowed.contains(ToastSwipeDirection.Left) && d.x < 0 || allowed.contains(ToastSwipeDirection.Right) && d.x > 0) d.x else d.x * RESIST
            val y = if (allowed.contains(ToastSwipeDirection.Up) && d.y < 0 || allowed.contains(ToastSwipeDirection.Down) && d.y > 0) d.y else d.y * RESIST
            setOffset(Offset(x, y))
            change.consume()
            last = change
        }
        apply(slop)
        val completed = drag(slop.id) { apply(it) }
        val moved = last.position - start
        val vt = last.uptimeMillis.toDouble()
        val direction = if (completed) {
            resolveToastSwipe(
                moved.x.toDouble(), moved.y.toDouble(), tx.velocity(vt), ty.velocity(vt),
                size.width.toDouble(), size.height.toDouble(), region.side, region.align, rtl,
            )
        } else {
            null
        }
        if (direction != null && toaster.swipeDismiss(item.id, direction)) {
            // The toast is gone; keep the offset so an exit animation continues from where the finger let go.
        } else {
            setOffset(Offset.Zero)
            toaster.setSwiping(item.id, false)
        }
    }
}

private const val RESIST = 0.15f

/**
 * ui-sdk `ToastRegion`: renders the showing toasts of [toaster] (newest first, [maxVisible] at a time, the rest wait),
 * [side]/[align] place the stack and the toasts' swipe directions follow them. Timers pause while the pointer is over the
 * region ([pauseOnHover]), keyboard focus is inside it (either also in a popup opened from a toast), or the window is inactive ([pauseOnWindowBlur]); [expanded] keeps
 * the stack open. [content] is called once per showing toast and should call `Toast`. New toasts are announced through
 * the nearest `Announcer` (polite, errors assertive); the region itself is not a live region. [shortcutKey] (F6)
 * focuses the newest toast, and pressed again leaves the region. Inside a `ShortcutHost` an F key does so from anywhere
 * (not from a text field, nor behind a modal popup unless the region is in a `PersistentLayer`); without one, or with
 * another key, only while focus is inside the region, see [toastShortcut]. Escape dismisses the focused toast. [pendingAnnouncement] is spoken when an action or close button stays pending for a second.
 *
 * For agents the region declares the named action `pause(paused)` while it has toasts, off until the app's policy lists
 * `toast.pause`. It holds the timers as a pointer resting on the region does, until it is released, the last toast is gone
 * or the region leaves; releasing it does not end a pause the person's pointer or focus holds.
 *
 * [modifier] applies to a box that fills the parent; the slot `toast-region` and [label] sit on the stack inside it, which
 * is as large as its toasts. Pass [render] to draw that stack's element yourself (keep it as large as its toasts).
 * Below a suppressed `PopupHost` the region is hidden, its timers pause and its announcements wait.
 */
@Composable
public fun ToastRegion(
    toaster: Toaster = com.mikepenz.uisdk.components.toast.toaster,
    modifier: Modifier = Modifier,
    side: ToastSide = ToastSide.Bottom,
    align: Align = Align.End,
    maxVisible: Int = 3,
    expanded: Boolean = false,
    shortcutKey: Key? = Key.F6,
    pauseOnHover: Boolean = true,
    pauseOnWindowBlur: Boolean = true,
    pendingAnnouncement: String? = null,
    label: String = LocalScreenReaderStrings.current.notifications,
    controller: Controller<ToastRegionApi>? = null,
    render: PartRender<ToastRegionState>? = null,
    content: @Composable ToastRegionScope.(ToastItem, ToastRegionState) -> Unit,
) {
    val region = remember(toaster) { RegionContext(toaster) }
    val rtl = isRtl()
    region.side = side
    region.align = align
    region.rtl = rtl
    region.pendingAnnouncement = pendingAnnouncement
    val ownAnnouncer = rememberAnnouncer()
    val provided = LocalAnnouncer.current
    val announcer = provided ?: ownAnnouncer
    region.announcer = announcer
    val focusManager = LocalFocusManager.current
    region.clear = { focusManager.clearFocus() }
    val uriHandler = LocalUriHandler.current
    region.openLink = { uriHandler.openUri(it) }
    controller?.AttachEffect(region.api)
    SideEffect {
        toaster.maxVisible = maxVisible
        toaster.pauseOnHover = pauseOnHover
        toaster.pauseOnWindowBlur = pauseOnWindowBlur
        toaster.keepExpanded = expanded
    }
    val host = rememberCoroutineScope()
    DisposableEffect(toaster, host) {
        val detach = toaster.attach(host)
        onDispose { detach() }
    }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) { toaster.setWindowActive(windowFocused) }
    // A locked app: the toasts wait out of sight, with their timers and announcements.
    val layers = LocalLayerHost.current
    val suppressed = layers?.suppressed == true
    region.layers = layers
    DisposableEffect(toaster, suppressed) {
        toaster.setSuppressed(suppressed)
        if (suppressed) {
            region.pointerOnStack = false
            region.pointerInPopup = false
            if (region.focusInside) focusManager.clearFocus(force = true)
        }
        onDispose { toaster.setSuppressed(false) }
    }
    // An agent's pause is this region's, like the pointer resting on it.
    DisposableEffect(toaster) { onDispose { toaster.setAgentPaused(false) } }
    val gate = rememberAgentActionGate(disabled = false, readOnly = false)
    // With no toast there is nothing to hold, and no line for the region.
    val actions = if (toaster.toasts.isEmpty()) {
        emptyList()
    } else {
        listOf(
            gate.booleanAction("pause", "paused", changesValue = false) {
                toaster.setAgentPaused(it)
                null
            },
        )
    }
    val toasts = toaster.visible
    LaunchedEffect(toaster.toasts, suppressed) {
        if (suppressed) return@LaunchedEffect
        val pending = toaster.drainAnnouncements()
        for (politeness in Politeness.entries) {
            val text = pending.filter { it.politeness == politeness }.joinToString(". ") { it.text }
            if (text.isNotBlank()) announcer.announce(text, politeness)
        }
    }
    val order = if (side == ToastSide.Bottom) toasts.reversed() else toasts
    val scope = remember(region) { ToastRegionScope(region) }
    val regionState = ToastRegionState(
        side = side,
        align = align,
        expanded = toaster.expanded,
        count = toaster.toasts.size,
        frontHeight = toasts.firstOrNull()?.let { region.heights[it.id] } ?: 0,
        stackHeight = toasts.sumOf { region.heights[it.id] ?: 0 },
    )
    val alignment = when {
        side == ToastSide.Top && align == Align.Center -> Alignment.TopCenter
        side == ToastSide.Bottom && align == Align.Center -> Alignment.BottomCenter
        side == ToastSide.Top && (align == Align.End) != rtl -> Alignment.TopEnd
        side == ToastSide.Top -> Alignment.TopStart
        (align == Align.End) != rtl -> Alignment.BottomEnd
        else -> Alignment.BottomStart
    }
    val hidden = if (layers != null) Modifier.hiddenWhileSuppressed(layers) else Modifier
    Box(hidden.then(modifier).fillMaxSize(), contentAlignment = alignment) {
        // The slot and its name sit on the stack, not on the window-sized box: a named node takes everything behind it out
        // of the platform's accessibility tree (TalkBack, VoiceOver).
        val stack = Modifier
            // Pressing or focusing a toast dismisses no popup and passes a modal layer.
            .persistentLayer()
            .uiSlot("toast-region")
            .agentActions(actions)
            .semantics { contentDescription = label }
            .pointerInput(toaster) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter -> region.pointerOnStack = true
                            PointerEventType.Exit -> region.pointerOnStack = false
                        }
                    }
                }
            }
            .onFocusChanged {
                region.focusInside = it.hasFocus
                toaster.setFocusInside(it.hasFocus || region.focusInPopup)
            }
            .onPreviewKeyEvent { event ->
                if (shortcutKey != null && event.type == KeyEventType.KeyDown && event.key == shortcutKey && region.focusInside) {
                    region.toggleFocus()
                } else {
                    false
                }
            }
            .focusGroup()
            .shortcuts(
                *listOfNotNull(functionKeyName(shortcutKey)?.let { name -> ShortcutBinding(name, global = true) { val _ = region.toggleFocus() } })
                    .toTypedArray(),
                disabled = !toasts.isNotEmpty(),
            )
        val items: @Composable () -> Unit = {
            ObservePopups({ region.pointerInPopup = it }, { region.focusInPopup = it }) {
                for (item in order) {
                    androidx.compose.runtime.key(item.id) { scope.content(item, regionState) }
                }
            }
        }
        PartElement(
            render = render,
            state = regionState,
            library = Modifier,
            wiring = stack,
            // The toasts stack in a column, whatever element is around it.
            content = { if (render == null) items() else Column { items() } },
        ) { m, inner -> Column(m) { inner() } }
    }
    // Also what was spoken just before: the region's own live regions leave with the toasts.
    if (provided == null && !suppressed) AnnouncerRegions(ownAnnouncer)
}

/** Not placed, closed to focus and without semantics while [layers] is suppressed, like the host's own layers. */
@Composable
private fun Modifier.hiddenWhileSuppressed(layers: LayerHost): Modifier = this
    .focusProperties { onEnter = { if (layers.suppressed) cancelFocusChange() } }
    .focusGroup()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { if (!layers.suppressed) placeable.place(0, 0) }
    }
    // agentHidden first: clearing drops the properties of the modifiers after it.
    .then(if (layers.suppressed) Modifier.agentHidden().clearAndSetSemantics { } else Modifier)

/** The word for [type] as a toast's state text. */
private fun ScreenReaderStrings.toastType(type: ToastType): String = when (type) {
    ToastType.Default -> defaultToast
    ToastType.Success -> success
    ToastType.Info -> info
    ToastType.Warning -> warning
    ToastType.Error -> error
    ToastType.Loading -> loading
}
