package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.mikepenz.uisdk.compose.layer.HandedOver
import com.mikepenz.uisdk.compose.layer.HostedLayer
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerRank
import com.mikepenz.uisdk.compose.layer.PopupContentHitElement
import com.mikepenz.uisdk.compose.layer.toGestureKind
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.AgentPopupKey
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentNode
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupRole
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.PositionResult
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.mikepenz.uisdk.core.geometry.Rect as CoreRect

internal val FocusDirection.isTraversal: Boolean
    get() = this == FocusDirection.Next ||
        this == FocusDirection.Previous ||
        this == FocusDirection.Left ||
        this == FocusDirection.Right ||
        this == FocusDirection.Up ||
        this == FocusDirection.Down

/** What a popup is positioned against. */
public sealed interface PopupAnchor {
    /** The trigger that opened it (the default). */
    public data object Trigger : PopupAnchor

    /** An element marked with [popupAnchor]. */
    public data object Element : PopupAnchor

    /** A rectangle in root (window) pixels. */
    public data class Bounds(val rect: Rect) : PopupAnchor

    /** A point in root (window) pixels, like a context menu at the pointer. */
    public data class At(val point: Offset) : PopupAnchor
}

@Stable
internal class PopupLayerSpec(
    val handle: PopupHandle,
    val modifier: Modifier,
    val anchor: PopupAnchor,
    val side: Side?,
    val align: Align?,
    val sideOffset: Dp,
    val alignOffset: Dp,
    val collisionPadding: Dp,
    val arrowSize: DpSize?,
    val arrowPadding: Dp,
    val initialFocus: PopupInitialFocus,
    val title: String?,
    val backdrop: (@Composable (PopupHandle) -> Unit)?,
    val providers: Array<out ProvidedValue<*>>,
    val locals: CompositionLocalContext,
    val content: @Composable (PopupHandle) -> Unit,
    val keepMounted: Boolean = false,
    val viewport: (@Composable (PopupHandle, @Composable () -> Unit) -> Unit)? = null,
)

/**
 * The content of [handle] (ui-sdk popup Content part): rendered by the nearest [PopupHost] above everything else while
 * [PopupHandle.mounted], placed beside its anchor with flipping, shifting and collision padding (core `computePosition`);
 * the result is [PopupHandle.placement] (chosen side, `availableWidth`/`availableHeight`, anchor size, arrow offset).
 *
 * - **Focus**: opening moves focus in ([initialFocus], presets that move focus in only); closing with focus inside hands it
 *   back ([finalFocus]: the trigger that opened it, else the element focused before it opened), however it closed, except after an outside press or focus-out. A modal popup makes the page inert and holds Tab inside.
 * - **Dismissal**: Escape (topmost only), outside presses and focus-out dismiss per preset and `dismissible`.
 * - **Semantics**: [PopupSemantics.Role]/[PopupSemantics.Modal], `paneTitle` = [title] for dialogs, and Compose's
 *   `dialog()` while modal.
 * - [backdrop] draws the scrim behind a modal popup; a press on it counts as outside.
 * - **Composition locals** of this call site (theme, `LocalField`, your own) are visible in [content] and followed when
 *   they change, although the host renders it elsewhere. [providers] are applied on top of them.
 * - **Data** captured by [content], [backdrop] and [viewport] is followed too, also when it changes in the frame that
 *   first composes them. To get there they are composed a second time in the frame after. A composable lambda of your own
 *   that [content] calls only later (a row template, once rows exist) should read state (`rememberUpdatedState`), not
 *   captured values: the same frame's change can be lost on it when this call site sits in a composition of its own
 *   (BoxWithConstraints, a lazy item, a navigation entry).
 * - [keepMounted] (ui-sdk `keepMounted`) composes the content while the popup is closed too, not shown, not focusable and
 *   without semantics, so its state (field text, scroll position) survives between openings. Needs a [PopupHost].
 * - [viewport] (ui-sdk `popupViewport` / `DialogViewport`) replaces the anchored placement: it gets the content to lay out
 *   itself, e.g. in a full size scrollable box. [PopupHandle.placement] stays null then. Needs a [PopupHost].
 *
 * **Without a [PopupHost]** the content falls back to `androidx.compose.ui.window.Popup`: it still anchors, flips and
 * shifts with the same math, handles Escape while focus is inside it and dismisses on outside clicks, but modality
 * (inert page), the shared layer stack (nested popups close in order) and window-blur dismissal need the host.
 */
@Composable
public fun PopupContent(
    handle: PopupHandle,
    modifier: Modifier = Modifier,
    anchor: PopupAnchor = PopupAnchor.Trigger,
    side: Side? = null,
    align: Align? = null,
    sideOffset: Dp = 4.dp,
    alignOffset: Dp = 0.dp,
    collisionPadding: Dp = 8.dp,
    arrowSize: DpSize? = null,
    arrowPadding: Dp = 6.dp,
    initialFocus: PopupInitialFocus = PopupInitialFocus.Auto,
    finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
    title: String? = null,
    backdrop: (@Composable (PopupHandle) -> Unit)? = null,
    providers: Array<out ProvidedValue<*>> = emptyArray(),
    keepMounted: Boolean = false,
    viewport: (@Composable (PopupHandle, @Composable () -> Unit) -> Unit)? = null,
    content: @Composable (PopupHandle) -> Unit,
) {
    SideEffect { handle.finalFocus = finalFocus }
    val mounted = handle.mounted
    val host = LocalLayerHost.current
    val spec = PopupLayerSpec(
        handle, modifier, anchor, side, align, sideOffset, alignOffset, collisionPadding, arrowSize, arrowPadding,
        initialFocus, title, backdrop, providers, currentCompositionLocalContext, content, keepMounted, viewport,
    )
    if (host == null) {
        if (mounted) FallbackPopup(spec)
        return
    }
    val rank = LocalLayerRank.current
    val layer = remember(handle, host) {
        object {
            var current by mutableStateOf(spec)
            val hosted = HostedLayer(
                render = { h -> PopupLayerRender(h, current) },
                modal = { handle.open && handle.modal },
                active = { handle.mounted },
                popup = handle,
                rank = rank,
            )
        }
    }
    SideEffect { layer.current = spec }
    val attached = mounted || keepMounted
    DisposableEffect(layer, attached) {
        if (attached) host.add(layer.hosted)
        onDispose { host.remove(layer.hosted) }
    }
    // Kept content sits where it was attached; opening it again puts it above what opened since.
    DisposableEffect(layer, mounted) {
        if (mounted && keepMounted) host.raise(layer.hosted)
        onDispose { }
    }
}

@Composable
internal fun PopupLayerRender(host: LayerHost, spec: PopupLayerSpec) {
    val handle = spec.handle
    // The call site's locals first, then the explicit ones on top.
    CompositionLocalProvider(spec.locals) {
        CompositionLocalProvider(*spec.providers) {
            PopupLayer(host, spec, handle)
        }
    }
}

@Composable
private fun PopupLayer(host: LayerHost, spec: PopupLayerSpec, handle: PopupHandle) {
    Box(Modifier.fillMaxSize().then(if (spec.keepMounted) Modifier.keptMounted(handle) else Modifier)) {
        spec.backdrop?.let { backdrop -> Box(Modifier.fillMaxSize()) { HandedOver { backdrop(handle) } } }
        val viewport = spec.viewport
        if (viewport != null) {
            val compact = host.lastPointerKind == PointerKind.Touch && host.size.width / LocalDensity.current.density < COMPACT_WIDTH_DP
            val asSheet = handle.sheetFor(compact)
            SideEffect { if (handle.sheetState != asSheet) handle.sheetState = asSheet }
            HandedOver { viewport(handle) { PopupContainer(spec, host) } }
        } else {
            Layout(
            content = { PopupContainer(spec, host) },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else host.size.width
            val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else host.size.height
            val placeable = measurables.first().measure(Constraints(0, maxW, 0, maxH))
            layout(maxW, maxH) {
                val origin = host.originInRoot
                val viewport = CoreRect(
                    origin.x.toDouble(), origin.y.toDouble(),
                    (origin.x + maxW).toDouble(), (origin.y + maxH).toDouble(),
                )
                val dpWidth = maxW / density
                val compact = host.lastPointerKind == PointerKind.Touch && dpWidth < COMPACT_WIDTH_DP
                val result = handle.placeIn(
                    spec, viewport, IntSize(placeable.width, placeable.height), this@Layout,
                    layoutDirection == LayoutDirection.Rtl, compact,
                )
                if (handle.placementState != result) handle.placementState = result
                placeable.place((result.x - origin.x).roundToInt(), (result.y - origin.y).roundToInt())
            }
        }
        }
    }
}

/** Keeps a closed popup composed without showing it: not placed, not focusable, no semantics. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Modifier.keptMounted(handle: PopupHandle): Modifier {
    val hidden = !handle.mounted
    return this
        .focusProperties { onEnter = { if (!handle.mounted) cancelFocusChange() } }
        .focusGroup()
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { if (handle.mounted) placeable.place(0, 0) }
        }
        // clearAndSetSemantics leaves the unmerged tree as it was, which an agent reads; agentHidden has to come first,
        // because clearing drops the properties of the modifiers after it.
        .then(if (hidden) Modifier.agentHidden().clearAndSetSemantics { } else Modifier)
}

/** Forgets the geometry of kept content once it is hidden and takes focus out of it if it is still in there. */
@Composable
private fun HiddenContentReset(handle: PopupHandle) {
    val focusManager = LocalFocusManager.current
    val hidden = !handle.mounted
    LaunchedEffect(handle, hidden) {
        if (!hidden) return@LaunchedEffect
        handle.contentBoundsState = null
        handle.placementState = null
        // Focus restoration comes first; it may need a few frames while the page's inertness lifts.
        repeat(RESTORE_ATTEMPTS + 1) { withFrameNanos { } }
        if (!handle.mounted && handle.hasFocusInside) focusManager.clearFocus()
    }
}

internal const val COMPACT_WIDTH_DP = 600

private fun PopupHandle.anchorRect(spec: PopupLayerSpec): Rect? = when (val a = spec.anchor) {
    PopupAnchor.Trigger -> triggerBoundsOf()
    PopupAnchor.Element -> anchorElement
    is PopupAnchor.Bounds -> a.rect
    is PopupAnchor.At -> Rect(a.point, a.point)
}

private fun PopupHandle.placeIn(
    spec: PopupLayerSpec,
    viewport: CoreRect,
    contentSize: IntSize,
    density: androidx.compose.ui.unit.Density,
    rtl: Boolean,
    compact: Boolean,
): PositionResult {
    val anchor = anchorRect(spec)?.let { CoreRect(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble()) }
    val options = with(density) {
        core.placementOptions(
            side = spec.side,
            align = spec.align,
            sideOffset = spec.sideOffset.toPx().toDouble(),
            alignOffset = spec.alignOffset.toPx().toDouble(),
            collisionPadding = spec.collisionPadding.toPx().toDouble(),
            arrow = spec.arrowSize?.let { Size(it.width.toPx().toDouble(), it.height.toPx().toDouble()) },
            arrowPadding = spec.arrowPadding.toPx().toDouble(),
        )
    }
    val asSheet = sheetFor(compact)
    val result = core.place(
        content = Size(contentSize.width.toDouble(), contentSize.height.toDouble()),
        viewport = viewport,
        anchorRect = anchor,
        options = options,
        rtl = rtl,
        asSheet = asSheet,
    )
    if (sheetState != asSheet) sheetState = asSheet
    if (contentSize.width > 0 && contentSize.height > 0) {
        val origin = TransformOrigin(
            (result.transformOrigin.x / contentSize.width).toFloat(),
            (result.transformOrigin.y / contentSize.height).toFloat(),
        )
        if (transformOriginState != origin) transformOriginState = origin
    }
    return result
}

/** A popover that was rendered open, or that hovering opened, leaves focus where it is (ui-sdk; dialogs take it). */
private val PopupHandle.opensInPlace: Boolean
    get() = preset.name == "popover" && (startedOpen || lastReason == PopupReason.TriggerHover)

/** A finger opening focuses the content rather than a control, which would raise the keyboard. */
private fun PopupHandle.initialFocusFor(spec: PopupLayerSpec): PopupInitialFocus {
    val touched = core.lastSource == ChangeSource.Touch && (preset.name == "popover" || preset.name == "dialog")
    return if (touched && spec.initialFocus == PopupInitialFocus.Auto) PopupInitialFocus.Content else spec.initialFocus
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PopupContainer(spec: PopupLayerSpec, host: LayerHost?) {
    val handle = spec.handle
    val open = handle.open
    val observer = LocalPopupObserver.current
    val token = remember { Any() }
    // A popup that closes or leaves gets no exit event.
    DisposableEffect(observer, token, open) {
        onDispose {
            observer?.pointer(token, false)
            observer?.focus(token, false)
        }
    }
    var holdsFocus by remember(handle) { mutableStateOf(false) }
    LaunchedEffect(handle, open) {
        if (!open) return@LaunchedEffect
        holdsFocus = false
        // A popup that started open never saw an opening: remember what had focus before the content takes it.
        if (!handle.previousFocusCaptured) handle.capturePreviousFocus()
        handle.startingFlag = true
        withFrameNanos { }
        handle.startingFlag = false
        // Nothing hidden takes focus: an opening made meanwhile gets it once the host shows again.
        if (host?.suppressed == true) {
            handle.openedSuppressed = true
            snapshotFlow { host.suppressed }.first { !it }
        }
        if (!handle.preset.movesFocusIn) return@LaunchedEffect
        if (handle.opensInPlace && spec.initialFocus == PopupInitialFocus.Auto) return@LaunchedEffect
        // With nothing to focus the popup takes focus itself when it is modal (or keys would keep reaching the opener) or
        // was opened by touch (or a phone would have focus nowhere).
        fun holdIfNothingTookFocus() {
            if ((handle.modal || handle.core.lastSource == ChangeSource.Touch) && !handle.contentHasFocus && handle.childFocusCount == 0) holdsFocus = true
        }
        when (val initial = handle.initialFocusFor(spec)) {
            PopupInitialFocus.None -> Unit
            // Content that focused something of its own keeps it.
            PopupInitialFocus.Auto -> if (!handle.contentHasFocus && handle.childFocusCount == 0) {
                handle.requestSafely(handle.contentRequester)
                holdIfNothingTookFocus()
            }
            PopupInitialFocus.Content -> handle.requestSafely(handle.contentRequester)
            is PopupInitialFocus.Element -> {
                handle.requestSafely(initial.requester)
                holdIfNothingTookFocus()
            }
        }
    }
    if (spec.keepMounted) HiddenContentReset(handle)
    DisposableEffect(handle) {
        onDispose {
            handle.contentBoundsState = null
            handle.setContentFocus(false)
            handle.placementState = null
        }
    }
    val scope = rememberCoroutineScope()
    val layerHost = LocalLayerHost.current
    DisposableEffect(handle, layerHost) {
        val onPress = {
            if (handle.contentHasFocus) {
                val _ = scope.launch { handle.keepFocusAfterOutsidePress() }
            }
        }
        layerHost?.pressListeners?.add(onPress)
        onDispose { layerHost?.pressListeners?.remove(onPress) }
    }
    val role = handle.role
    val modal = handle.modal
    val title = spec.title ?: handle.titleText
    val description = handle.descriptionText
    val focusMode = if (handle.initialFocusFor(spec) == PopupInitialFocus.Content) Modifier.focusable() else Modifier.focusGroup()
    Box(
        Modifier
            .onGloballyPositioned { handle.contentBoundsState = it.boundsInRoot() }
            .then(spec.modifier)
            .agentNode()
            .semantics {
                this[AgentPopupKey] = handle
                role?.let { popupRole = it.ariaName() }
                popupModal = modal
                // Says to the platform that this is a dialog over an inert page (`aria-modal` on the web).
                if (modal) dialog()
                // What Escape does, for readers without keys (TalkBack, agents); a popup may refuse it.
                if (open && handle.preset.closesOnEscape) dismiss { handle.setOpen(false, PopupReason.EscapeKey, ChangeSource.Programmatic) }
                if (description != null) popupDescriptionText = description
                if (title != null && (role == PopupRole.Dialog || role == PopupRole.AlertDialog)) paneTitle = title
            }
            .pointerInput(handle, observer) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val kind = event.changes.firstOrNull()?.type?.toGestureKind() ?: PointerKind.Mouse
                        when (event.type) {
                            PointerEventType.Enter -> {
                                handle.contentPointerEnter()
                                observer?.pointer(token, true)
                            }
                            PointerEventType.Exit -> {
                                handle.contentPointerLeave(kind)
                                observer?.pointer(token, false)
                            }
                            PointerEventType.Press -> {
                                // Read now: Android clears focus for a mouse press right after this event.
                                val trigger = handle.focusedTrigger
                                val _ = scope.launch { handle.keepFocusAfterPress(trigger) }
                            }
                        }
                    }
                }
            }
            .then(if (host != null) PopupContentHitElement(host) else Modifier)
            .onFocusChanged {
                handle.setContentFocus(it.hasFocus)
                observer?.focus(token, it.hasFocus)
            }
            .focusRequester(handle.contentRequester)
            .then(
                if (modal && open) {
                    // Hold Tab inside: leaving the end wraps to the first element, leaving the start stays put.
                    Modifier.focusProperties {
                        onExit = {
                            when {
                                host?.suppressed == true -> Unit // whatever hides the popup takes focus
                                host?.persistentPressed == true -> Unit // a persistent layer element takes focus
                                requestedFocusDirection == FocusDirection.Next -> {
                                    val _ = handle.contentRequester.requestFocus()
                                    // With a single focusable the request changes nothing, and the move would go on outwards.
                                    cancelFocusChange()
                                }
                                // Not traversal: a popup opened from here takes the focus it asks for.
                                !requestedFocusDirection.isTraversal && handle.hasPopupAbove -> Unit
                                else -> cancelFocusChange()
                            }
                        }
                    }
                } else {
                    Modifier
                },
            )
            .then(focusMode),
    ) {
        if (holdsFocus) FocusOfLastResort(handle) { holdsFocus = false }
        CompositionLocalProvider(LocalPopupParent provides handle) { HandedOver { spec.content(handle) } }
    }
}

/**
 * An empty focus target for a modal or touch-opened popup whose content has nothing to focus. Calls [onReplaced] once focus has moved on
 * to something else inside, so it is no Tab stop after content arrived.
 */
@Composable
private fun FocusOfLastResort(handle: PopupHandle, onReplaced: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    Box(
        Modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) held = true
            }
            .focusTarget(),
    )
    LaunchedEffect(Unit) { handle.requestSafely(handle.contentRequester) }
    LaunchedEffect(focused) {
        if (focused || !held) return@LaunchedEffect
        withFrameNanos { }
        if (handle.contentHasFocus) onReplaced()
    }
}

@Composable
private fun FallbackPopup(spec: PopupLayerSpec) {
    val handle = spec.handle
    val density = LocalDensity.current
    val rtl = isRtl()
    val provider = remember(handle, spec.side, spec.align, spec.sideOffset, spec.alignOffset, spec.collisionPadding, spec.arrowSize, spec.arrowPadding, spec.anchor, rtl) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val viewport = CoreRect(0.0, 0.0, windowSize.width.toDouble(), windowSize.height.toDouble())
                val result = handle.placeIn(spec, viewport, popupContentSize, density, rtl, compact = false)
                if (handle.placementState != result) handle.placementState = result
                return androidx.compose.ui.unit.IntOffset(result.x.roundToInt(), result.y.roundToInt())
            }
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = { handle.setOpen(false, PopupReason.OutsidePress, ChangeSource.Mouse) },
        properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = handle.preset.closesOnOutsidePress),
    ) {
        CompositionLocalProvider(*spec.providers) {
            // The window brings a view configuration of its own, which drops what carries an `AgentScope`'s marks to the
            // app's own elements. An empty scope puts them back.
            AgentScope {
                Box(
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && handle.preset.closesOnEscape) {
                            handle.track { handle.core.escape() }
                        } else {
                            false
                        }
                    },
                ) { PopupContainer(spec, null) }
            }
        }
    }
}

/**
 * Limits the content to the room the placement left on the chosen side (`--available-width`/`--available-height`),
 * e.g. to make a long menu scroll instead of leaving the window. Apply to the scrollable part of the content.
 */
public fun Modifier.popupAvailableSize(handle: PopupHandle): Modifier = layout { measurable, constraints ->
    val placement = handle.placement
    val maxW = placement?.availableWidth?.roundToInt()?.coerceAtLeast(0)?.coerceAtMost(constraints.maxWidth) ?: constraints.maxWidth
    val maxH = placement?.availableHeight?.roundToInt()?.coerceAtLeast(0)?.coerceAtMost(constraints.maxHeight) ?: constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(maxWidth = maxW.coerceAtLeast(constraints.minWidth), maxHeight = maxH.coerceAtLeast(constraints.minHeight)))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
