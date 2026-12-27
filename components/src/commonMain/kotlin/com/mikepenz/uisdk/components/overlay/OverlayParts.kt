@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.detachedLocals
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.takesOfferedName
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.LocalIsApple
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.platform.shortcut
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentNode
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.platform.formatShortcut
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.launch

/** State of an overlay trigger: `data-open`, `data-disabled` and the pointer/focus [interaction]. */
public data class OverlayTriggerState(val open: Boolean, val disabled: Boolean, val interaction: InteractionState? = null) {
    /** `data-closed`. */
    val closed: Boolean get() = !open
}

/** State of a Close part: a running action (`data-pending`) and the error the last one threw. */
public data class OverlayCloseState(
    val pending: Boolean,
    val error: Throwable?,
    val disabled: Boolean,
    val interaction: InteractionState? = null,
)

/**
 * State of the Backdrop part: `data-open`, `data-nested-open`, the transition flags `data-starting-style` and
 * `data-ending-style`, `data-dragging` while a sheet or drawer is swiped, and [dim] (`--drawer-dim`): how strongly to dim
 * the page, 0 closed to 1, following a swipe.
 */
public data class OverlayBackdropState(
    val open: Boolean,
    val nested: Boolean,
    val nestedOpen: Boolean,
    val interactive: Boolean = false,
    val dim: Float = if (open) 1f else 0f,
    val dragging: Boolean = false,
    val startingStyle: Boolean = false,
    val endingStyle: Boolean = false,
)

/** State of an Arrow part: the side/align the content landed on, the arrow offset along the edge in pixels and whether it was clamped (`data-arrow-clamped`). */
public data class OverlayArrowState(val side: Side, val align: Align, val offset: Double, val clamped: Boolean)

/** State of a Shortcut part: the platform specific text of the shortcut (`⌘K`, `Ctrl+K`). */
public data class OverlayShortcutState(val text: String)

@Composable
internal fun OverlayTrigger(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    disabled: Boolean,
    focusableWhenDisabled: Boolean,
    payload: Any?,
    id: String,
    shortcut: String?,
    extra: Modifier = Modifier,
    wrapsFocusable: Boolean = false,
    onPress: ((ChangeSource) -> Unit)? = null,
    tabIntoContent: Boolean = false,
    description: String? = null,
    render: PartRender<OverlayTriggerState>? = null,
    content: @Composable (OverlayTriggerState) -> Unit,
) {
    val handle = ctx.handle
    val interaction = rememberInteractionState(disabled = !(!disabled || focusableWhenDisabled))
    val open = handle.open && handle.trigger == id
    val shortcutModifier = if (shortcut != null) {
        val toggle = { val _ = handle.toggle(PopupReason.Shortcut, ChangeSource.Keyboard) }
        Modifier.shortcut(shortcut, disabled = disabled, onTrigger = toggle)
            .shortcuts(ShortcutBinding(shortcut, global = true, action = toggle), disabled = !(!disabled && !ctx.disabled))
    } else {
        Modifier
    }
    val tabKeys = if (tabIntoContent) {
        Modifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Tab && !event.isShiftPressed && handle.open && !handle.modal) {
                runCatching { ctx.contentRequester.requestFocus() }.getOrDefault(false)
            } else {
                false
            }
        }
    } else {
        Modifier
    }
    val press = if (onPress != null) {
        Modifier.uiPress(enabled = !disabled, focusEnabled = !disabled || focusableWhenDisabled) { source -> onPress(source) }
    } else {
        Modifier
    }
    val gate = rememberAgentActionGate(disabled = disabled || ctx.disabled, readOnly = false)
    val actions = listOf(gate.setOpen(open = { ctx.agentOpen(id, payload) }, close = { ctx.agentDismiss() }))
    val wiring = Modifier
        .uiSlot(slot)
        .agentActions(actions)
        .takesOfferedName()
        .then(shortcutModifier)
        .then(extra)
        .then(tabKeys)
        .interactionTracking(interaction, focusable = false)
        .popupTrigger(
            handle, id, payload, disabled = disabled,
            focusable = !wrapsFocusable && onPress == null && (!disabled || focusableWhenDisabled),
            openOnLongPress = ctx.openOnLongPress,
        )
        .then(press)
        .semantics { if (disabled) disabled() }
    val state = OverlayTriggerState(open, disabled, interaction.value)
    PartElement(
        render = render,
        state = state,
        library = modifier.agentOpens(handle),
        wiring = wiring,
        content = {
            content(state)
            // The app's element gives no corner to put it in, so it takes no room there.
            if (render != null && description != null) TriggerDescription(description, Modifier.takingNoRoom())
        },
    ) { m, inner ->
        Box(m) {
            inner()
            if (description != null) TriggerDescription(description, Modifier.align(Alignment.BottomEnd))
        }
    }
}

/**
 * Compose has no description that a platform reads out, so it is an element of its own: a screen reader comes to it after
 * the trigger, whose name stays. It merges nothing, but being a merging element keeps a button around it from taking its
 * text as its own name. Its uiDescription tells the agent bridge the same.
 */
@Composable
private fun TriggerDescription(description: String, modifier: Modifier) {
    Box(
        modifier
            .size(1.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                uiDescription = description
            }
            .agentNode(),
    )
}

private fun Modifier.takingNoRoom(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(0, 0) { placeable.place(0, 0) }
}

@Composable
internal fun OverlayTitle(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    text: String?,
    render: PartRender<Unit>?,
    content: @Composable (text: String) -> Unit,
) {
    DisposableEffect(ctx, text) {
        ctx.title = text
        onDispose { if (ctx.title == text) ctx.title = null }
    }
    PartElement(render, Unit, modifier, Modifier.uiSlot(slot).agentPart(name = text).semantics { heading() }, { content(text.orEmpty()) })
}

@Composable
internal fun OverlayDescription(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    text: String?,
    render: PartRender<Unit>?,
    content: @Composable (text: String) -> Unit,
) {
    DisposableEffect(ctx, text) {
        ctx.description = text
        onDispose { if (ctx.description == text) ctx.description = null }
    }
    PartElement(render, Unit, modifier, Modifier.uiSlot(slot).agentPart(name = text), { content(text.orEmpty()) })
}

@Composable
internal fun OverlayClose(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    value: Any?,
    action: (suspend (ChangeSource) -> Unit)?,
    disabled: Boolean,
    firstClaimsFocus: Boolean,
    render: PartRender<OverlayCloseState>?,
    content: @Composable (OverlayCloseState) -> Unit,
) {
    val requester = remember(ctx) { if (firstClaimsFocus) ctx.claimCloseRequester() else FocusRequester() }
    DisposableEffect(ctx, requester) { onDispose { ctx.releaseCloseRequester(requester) } }
    val pending = ctx.pending
    val off = disabled || pending
    val strings = LocalScreenReaderStrings.current
    val interaction = rememberInteractionState(disabled = disabled)
    val wiring = Modifier
        .uiSlot(slot)
        .interactionTracking(interaction, focusable = false)
        .focusRequester(requester)
        .uiPress(enabled = !disabled, focusEnabled = !disabled) { source -> ctx.pressClose(value, source, action) }
        .semantics {
            role = Role.Button
            if (pending) {
                stateDescription = strings.busy
                this[AgentBusyKey] = Unit
            }
            if (off) disabled()
        }
    val state = OverlayCloseState(pending, ctx.error, off, interaction.value)
    PartElement(render, state, modifier, wiring, { content(state) })
}

@Composable
internal fun OverlayBackdrop(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    render: PartRender<OverlayBackdropState>?,
    content: @Composable (OverlayBackdropState) -> Unit,
    dim: () -> Float = { ctx.sheetProgress },
    dragging: () -> Boolean = { ctx.sheetDragging },
) {
    val latest by rememberUpdatedState(content)
    val latestRender by rememberUpdatedState(render)
    DisposableEffect(ctx, modifier, slot) {
        ctx.backdrop = {
            val handle = ctx.handle
            val state = OverlayBackdropState(
                handle.open, ctx.parent != null, ctx.nestedOpen, !handle.modal,
                dim(), dragging(), handle.startingStyle, handle.endingStyle,
            )
            PartElement(latestRender, state, modifier, Modifier.uiSlot(slot), { latest(state) })
        }
        onDispose { ctx.backdrop = null }
    }
}

@Composable
internal fun OverlayShortcut(
    slot: String,
    modifier: Modifier,
    shortcut: String,
    render: PartRender<OverlayShortcutState>?,
    content: @Composable (OverlayShortcutState) -> Unit,
) {
    val isApple = LocalIsApple.current
    val text = remember(shortcut, isApple) { formatShortcut(shortcut, isApple) }
    val state = OverlayShortcutState(text)
    PartElement(render, state, modifier, Modifier.uiSlot(slot), { content(state) })
}

@Composable
internal fun OverlayArrow(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    render: PartRender<OverlayArrowState>?,
    content: @Composable (OverlayArrowState) -> Unit,
) {
    val placement = ctx.handle.placement
    val state = OverlayArrowState(
        side = placement?.side ?: Side.Bottom,
        align = placement?.align ?: Align.Center,
        offset = placement?.arrowOffset ?: 0.0,
        clamped = placement?.arrowClamped ?: false,
    )
    PartElement(render, state, modifier, Modifier.uiSlot(slot), { content(state) })
}

/** Provides what overlay parts need inside the host's composition: the context, the announcer and the platform. */
@Composable
internal fun overlayProviders(ctx: OverlayContext): Array<ProvidedValue<*>> = arrayOf(
    *detachedLocals(),
    LocalOverlayContext provides ctx,
    LocalAnnouncer provides LocalAnnouncer.current,
    LocalIsApple provides LocalIsApple.current,
)

/** The options of an anchored Content part. */
internal class ContentOptions(
    val anchor: PopupAnchor = PopupAnchor.Trigger,
    val side: Side? = null,
    val align: Align? = null,
    val sideOffset: Dp,
    val alignOffset: Dp,
    val collisionPadding: Dp,
    val arrowSize: DpSize? = null,
    val arrowPadding: Dp,
    val initialFocus: PopupInitialFocus = PopupInitialFocus.Auto,
    val finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
)

/**
 * Renders the content of [ctx] through the host: one semantics node carrying the slot, the dialog role and title,
 * [uiDescription] and the popup role/modal keys; the backdrop registered by a Backdrop part; and a focus trap when
 * [trap] is set (modal `trap-focus`).
 */
@Composable
internal fun OverlayContent(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    options: ContentOptions,
    role: UiRole?,
    trap: Boolean,
    bridge: Boolean = false,
    keepMounted: Boolean = false,
    render: PartRender<OverlayContentState>? = null,
    content: @Composable (OverlayContentState) -> Unit,
) {
    // Only this overlay's own viewport applies, not one an outer overlay provided.
    val viewport = LocalOverlayViewport.current?.takeIf { it.ctx === ctx }
    val open = ctx.handle.open
    LaunchedEffect(ctx, open) { if (open) ctx.sheetDrag = 0.0 }
    val swipe = if (ctx.handle.presentedAsSheet) Modifier.sheetSwipe(ctx) else Modifier
    val title = ctx.title
    val description = ctx.description
    val backdrop = ctx.backdrop
    // Only a press on a trigger opens: the content is there while the overlay is open, or kept mounted and hidden.
    val gate = rememberAgentActionGate(disabled = ctx.disabled, readOnly = false)
    val actions = listOf(
        gate.setOpen(open = { if (ctx.handle.open) null else AgentRefusal.UNAVAILABLE }, close = { ctx.agentDismiss() }),
    )
    val semanticsModifier = Modifier
        .uiSlot(slot)
        .then(if (role != null) Modifier.uiRole(role, label = title) else Modifier)
        .semantics { if (description != null) uiDescription = description }
    val asked = remember { AskedSize() }
    PopupContent(
        handle = ctx.handle,
        // The swipe comes first so the semantics bounds move with the panel.
        // The actions come after the app's modifier: of two declarations on an element the first counts, and the app's does.
        modifier = swipe.then(semanticsModifier).then(modifier).agentActions(actions)
            .then(if (render != null) Modifier.recordAskedSize(asked) else Modifier),
        anchor = options.anchor,
        side = options.side,
        align = options.align,
        sideOffset = options.sideOffset,
        alignOffset = options.alignOffset,
        collisionPadding = options.collisionPadding,
        arrowSize = options.arrowSize,
        arrowPadding = options.arrowPadding,
        initialFocus = options.initialFocus,
        finalFocus = options.finalFocus,
        backdrop = backdrop?.let { b -> { _ -> b() } },
        providers = overlayProviders(ctx),
        keepMounted = keepMounted,
        viewport = viewport?.render,
    ) {
        val surface: @Composable () -> Unit = {
            val state = ctx.contentState()
            PopupSurface(render, state, asked) { content(state) }
        }
        TrapFocus(ctx.handle, disabled = !trap) {
            if (bridge && !ctx.handle.modal && !trap) {
                FocusBridge(ctx, surface)
            } else {
                surface()
            }
        }
    }
}

/** Focus moves a person makes with keys; anything else is a focus request. */
private val TRAVERSAL = setOf(
    FocusDirection.Next, FocusDirection.Previous, FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down,
)

/**
 * Wraps [content] so Tab leaving the end wraps to the first element and Shift+Tab leaving the start stays put, while the
 * popup of [handle] is open and not [disabled]. The structure stays the same when they flip, so the content keeps its
 * state. A popup opened above [handle] may still take the focus it asks for.
 */
@Composable
public fun TrapFocus(handle: PopupHandle, disabled: Boolean = false, content: @Composable () -> Unit) {
    val requester = remember { FocusRequester() }
    val host = LocalLayerHost.current
    val trap = if (!disabled) {
        Modifier
            .focusRequester(requester)
            .focusProperties {
                onExit = {
                    if (handle.open && host?.persistentPressed != true) {
                        if (requestedFocusDirection == FocusDirection.Next) {
                            val moved = runCatching { requester.requestFocus() }.getOrDefault(false)
                            if (!moved) cancelFocusChange()
                        } else if (requestedFocusDirection in TRAVERSAL || !handle.hasPopupAbove) {
                            cancelFocusChange()
                        }
                    }
                }
            }
            .focusGroup()
    } else {
        Modifier
    }
    Box(trap, propagateMinConstraints = true) { content() }
}

/** A Viewport part of the overlay [ctx]: it lays out that overlay's content itself instead of the anchored placement. */
internal class OverlayViewportSpec(val ctx: OverlayContext, val render: @Composable (PopupHandle, @Composable () -> Unit) -> Unit)

internal val LocalOverlayViewport: ProvidableCompositionLocal<OverlayViewportSpec?> = staticCompositionLocalOf { null }

/**
 * A full size box around the content of [ctx] (ui-sdk Viewport part): [modifier] can make it scroll, so a dialog taller
 * than the window stays reachable; a sheet sits at its bottom edge.
 */
@Composable
internal fun OverlayViewport(
    ctx: OverlayContext,
    slot: String,
    modifier: Modifier,
    contentAlignment: Alignment,
    render: PartRender<Unit>?,
    content: @Composable () -> Unit,
) {
    val latestModifier by rememberUpdatedState(modifier)
    val latestAlignment by rememberUpdatedState(contentAlignment)
    val latestRender by rememberUpdatedState(render)
    val spec = remember(ctx, slot) {
        OverlayViewportSpec(ctx) { handle, inner ->
            val alignment = if (handle.presentedAsSheet) Alignment.BottomCenter else latestAlignment
            val own = latestRender
            PartElement(
                render = own,
                state = Unit,
                library = if (own == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().then(latestModifier),
                wiring = if (own == null) Modifier.uiSlot(slot).then(latestModifier) else Modifier.uiSlot(slot),
                // The placement is the part's, so it stays when the app draws the element.
                content = {
                    if (own == null) inner() else Box(Modifier.fillMaxSize(), contentAlignment = alignment) { inner() }
                },
            ) { m, placed -> Box(m, contentAlignment = alignment) { placed() } }
        }
    }
    CompositionLocalProvider(LocalOverlayViewport provides spec, content = content)
}

/** Provides [values] around [content] (kept small to avoid a spread at every call site). */
@Composable
internal fun WithLocals(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) {
    CompositionLocalProvider(*values, content = content)
}

/**
 * A focus group around the content of a non-modal overlay: the trigger can send focus into it (Tab) and Shift+Tab leaving
 * its first element returns to the trigger, since the content is rendered by the host, away from the trigger in the tree.
 */
@Composable
internal fun FocusBridge(ctx: OverlayContext, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .focusRequester(ctx.contentRequester)
            .focusProperties {
                onExit = {
                    if (requestedFocusDirection == FocusDirection.Previous) {
                        // Stay put for this move, then hand focus to the trigger once it has settled.
                        cancelFocusChange()
                        scope.launch { ctx.handle.focusTrigger() }
                    }
                }
            }
            .focusGroup(),
    ) { content() }
}
