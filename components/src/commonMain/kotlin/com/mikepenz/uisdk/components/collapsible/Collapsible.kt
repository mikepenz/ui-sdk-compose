package com.mikepenz.uisdk.components.collapsible

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.NoTransition
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.exiting
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.rememberPartTransition
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.popup.popupExpanded
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import kotlinx.coroutines.flow.first

/** Why a [Collapsible] opened or closed. */
public enum class CollapsibleReason { TriggerPress, FindInPage, Imperative }

/** State of every [Collapsible] part; the transition members are set on an animated panel only. */
public data class CollapsibleState(val open: Boolean, val disabled: Boolean, val interaction: InteractionState? = null, val startingStyle: Boolean = false, val endingStyle: Boolean = false, val completeTransition: () -> Unit = NoTransition) {
    /** The opposite of [open] (`data-closed`). */
    val closed: Boolean get() = !open
}

/** Imperative API of a [Collapsible] (ui-sdk `createCollapsibleController`). Write methods return `false` when canceled. */
@Stable
public class CollapsibleApi internal constructor(
    private val state: ControllableState<Boolean, CollapsibleReason>,
    private val trigger: FocusRequester,
) {
    /** Whether the panel is open. */
    public val isOpen: Boolean get() = state.value

    /** Opens or closes the panel, reporting [reason]. */
    public fun setOpen(open: Boolean, reason: CollapsibleReason = CollapsibleReason.Imperative): Boolean =
        state.change(open, reason, ChangeSource.Programmatic)

    /** Opens the panel. */
    public fun open(reason: CollapsibleReason = CollapsibleReason.Imperative): Boolean = setOpen(true, reason)

    /** Closes the panel. */
    public fun close(reason: CollapsibleReason = CollapsibleReason.Imperative): Boolean = setOpen(false, reason)

    /** Flips the panel. */
    public fun toggle(reason: CollapsibleReason = CollapsibleReason.Imperative): Boolean = setOpen(!state.value, reason)

    /** Focuses the trigger. */
    public fun focus() {
        try {
            trigger.requestFocus()
        } catch (_: IllegalStateException) {
            // Trigger not composed.
        }
    }
}

/** Creates the controller handed to a [Collapsible]. */
@Composable
public fun rememberCollapsibleController(): Controller<CollapsibleApi> = rememberController()

/** Parts of a [Collapsible]. */
@UiPartScope
public class CollapsibleScope internal constructor(
    /** The controller API of this collapsible, for parts of your own. */
    public val api: CollapsibleApi,
    private val state: ControllableState<Boolean, CollapsibleReason>,
    private val disabled: Boolean,
    private val trigger: FocusRequester,
    private val triggers: MutableMap<Any, Boolean>,
    /** One per panel still animating out. */
    private val leaving: MutableList<Any>,
) {
    private var lastInside = false
    private var pressedFromInside = false

    /**
     * `CollapsibleTrigger`: Enter/Space or a click toggles the panel; exposes expanded/collapsed. A disabled trigger stays
     * in the tab order and reports disabled; [focusableWhenDisabled] `false` takes it out. [render] draws the element of
     * the part instead ([PartRender]).
     */
    @Composable
    public fun CollapsibleTrigger(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = true,
        render: PartRender<CollapsibleState>? = null,
        content: @Composable (CollapsibleState) -> Unit,
    ) {
        val off = this.disabled || disabled
        val open = state.value
        val token = remember { Any() }
        DisposableEffect(triggers, token) { onDispose { val _ = triggers.remove(token) } }
        SideEffect { triggers[token] = !disabled }
        val interaction = rememberInteractionState(disabled = off)
        val current = CollapsibleState(open, off, interaction.value)
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier
                .uiSlot("collapsible-trigger")
                .interactionTracking(interaction, focusable = false)
                .focusRequester(trigger)
                // Android clears focus for a mouse press before the click arrives, so note where it was.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) pressedFromInside = lastInside
                        }
                    }
                }
                .uiPress(enabled = !off, focusEnabled = !off || focusableWhenDisabled) { source ->
                    if (state.change(!state.value, CollapsibleReason.TriggerPress, source) && pressedFromInside) lastInside = true
                    pressedFromInside = false
                }
                .semantics {
                    role = Role.Button
                    stateDescription = if (open) strings.expanded else strings.collapsed
                    popupExpanded = open
                    if (off) disabled()
                },
            content = { content(current) },
        )
    }

    /**
     * `CollapsiblePanel`: the content, composed only while open. With [keepMounted] it stays composed while closed
     * (state is preserved); [content] reads [CollapsibleState.open] to hide it. With [animated] the panel stays composed,
     * inert, after closing with `endingStyle` set, until you call `completeTransition()`; `startingStyle` is set for the
     * first frame of an opening. [render] draws the element of the panel instead ([PartRender]).
     */
    @Composable
    public fun CollapsiblePanel(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        animated: Boolean = false,
        render: PartRender<CollapsibleState>? = null,
        content: @Composable (CollapsibleState) -> Unit,
    ) {
        val open = state.value
        val transition = rememberPartTransition(open, animated)
        if (!open && transition.mounted) {
            DisposableEffect(leaving) {
                val token = Any()
                leaving.add(token)
                onDispose { val _ = leaving.remove(token) }
            }
        }
        if (transition.mounted || keepMounted) {
            val current = CollapsibleState(open, disabled, null, transition.startingStyle, transition.endingStyle, transition.complete)
            PartElement(
                render,
                current,
                library = modifier,
                wiring = Modifier
                    .uiSlot("collapsible-panel")
                    .onFocusChanged { if (state.value) lastInside = it.hasFocus }
                    .then(if (transition.endingStyle) Modifier.exiting() else Modifier),
                content = { content(current) },
            )
        }
        LaunchedEffect(open) {
            if (!open && lastInside) {
                lastInside = false
                try {
                    trigger.requestFocus()
                } catch (_: IllegalStateException) {
                    // Trigger not composed.
                }
            }
        }
    }
}

/**
 * ui-sdk `Collapsible`: a trigger that shows or hides a panel. [open]/[defaultOpen] control it,
 * [onOpenChange] reports `(open, details)` with a [CollapsibleReason] (callback first, cancelable) and
 * [onOpenChangeComplete] fires after the change was applied, for a close only once an
 * `animated` panel called `completeTransition()`. Closing while focus is inside the panel returns focus to
 * the trigger. [render] draws the element of the collapsible instead ([PartRender]).
 *
 * For agents it declares the named action `setOpen(open)`, off until the app's policy lists `collapsible.setOpen`. It is
 * refused when the collapsible is disabled, when no trigger is composed that a person could press, and when the change
 * is canceled; it reports [CollapsibleReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun Collapsible(
    modifier: Modifier = Modifier,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<CollapsibleReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    disabled: Boolean = false,
    controller: Controller<CollapsibleApi>? = null,
    render: PartRender<CollapsibleState>? = null,
    content: @Composable CollapsibleScope.(CollapsibleState) -> Unit,
) {
    val state = rememberControllable(open, defaultOpen, onOpenChange)
    state.editable = { !disabled }
    state.observedKey = "open"
    val trigger = remember { FocusRequester() }
    val api = remember(state, trigger) { CollapsibleApi(state, trigger) }
    controller?.AttachEffect(api)
    // The composed triggers, each with whether a person can press it: an agent does no more than they do.
    val triggers = remember { mutableMapOf<Any, Boolean>() }
    val leaving = remember { mutableStateListOf<Any>() }
    val scope = remember(state, disabled, trigger) { CollapsibleScope(api, state, disabled, trigger, triggers, leaving) }
    val gate = rememberAgentActionGate(disabled = disabled, readOnly = false)
    val actions = listOf(
        gate.booleanAction("setOpen", "open") { next ->
            when {
                triggers.isEmpty() -> AgentRefusal.UNAVAILABLE
                triggers.values.none { it } -> AgentRefusal.DISABLED
                else -> state.agentRequest(next, CollapsibleReason.Imperative)
            }
        },
    )
    val complete by rememberUpdatedState(onOpenChangeComplete)
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(state.value) {
        if (first) {
            first = false
        } else {
            snapshotFlow { leaving.isEmpty() }.first { it }
            complete?.invoke(state.value)
        }
    }
    val current = CollapsibleState(state.value, disabled)
    PartElement(render, current, library = modifier, wiring = Modifier.uiSlot("collapsible").agentActions(actions), content = { scope.content(current) })
}
