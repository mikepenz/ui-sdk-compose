package com.mikepenz.uisdk.components.accordion

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.HiddenMeasurePolicy
import com.mikepenz.uisdk.components.common.NoTransition
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.agentReplacement
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.exiting
import com.mikepenz.uisdk.components.common.expandedStateText
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.rememberPartTransition
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.components.roving.ItemEntry
import com.mikepenz.uisdk.components.roving.ItemRegistry
import com.mikepenz.uisdk.components.roving.OrderAxis
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import kotlinx.coroutines.flow.first

/** Why accordion items opened or closed (ui-sdk `AccordionReason`). */
public enum class AccordionReason { TriggerPress, FindInPage, Imperative }

/** State of the [Accordion] root: the open item's value, or `null`. */
@Immutable
public data class AccordionState<out T>(val value: T?, val disabled: Boolean)

/** State of the [MultiAccordion] root: the open values in document order. */
@Immutable
public data class MultiAccordionState<out T>(val value: Set<T>, val disabled: Boolean)

/**
 * State of an item and its header, trigger and panel: [index] is `-1` until the item is placed.
 * [startingStyle], [endingStyle] and [completeTransition] are set on an animated panel only.
 */
@Immutable
public data class AccordionItemState(
    val open: Boolean,
    val disabled: Boolean,
    val index: Int,
    val interaction: InteractionState,
    val startingStyle: Boolean = false,
    val endingStyle: Boolean = false,
    val completeTransition: () -> Unit = NoTransition,
)

/** What the controllers of [Accordion] and [MultiAccordion] share; write methods return `false` when canceled or unchanged. */
@Stable
public sealed class AccordionBaseApi<T : Any>(private val engine: AccordionEngine<T>) {
    /** Whether the item [value] is open. */
    public fun isOpen(value: T): Boolean = engine.isOpen(value)

    /** Opens [value]; in an [Accordion] the others close. */
    public fun open(value: T, reason: AccordionReason = AccordionReason.Imperative): Boolean =
        engine.request(value, true, reason, ChangeSource.Programmatic)

    /** Closes [value]; refused for the one item that has to stay open. */
    public fun close(value: T, reason: AccordionReason = AccordionReason.Imperative): Boolean =
        engine.request(value, false, reason, ChangeSource.Programmatic)

    /** Toggles [value]. */
    public fun toggle(value: T, reason: AccordionReason = AccordionReason.Imperative): Boolean =
        engine.request(value, !engine.isOpen(value), reason, ChangeSource.Programmatic)

    /** Focuses the trigger of [value], or the first trigger. */
    public fun focus(value: T? = null) {
        engine.focus(value)
    }
}

/** Imperative API of an [Accordion] (ui-sdk `createAccordionController`). */
@Stable
public class AccordionApi<T : Any> internal constructor(private val engine: AccordionEngine<T>) : AccordionBaseApi<T>(engine) {
    /** The open item, or `null`. */
    public val value: T? get() = engine.values().firstOrNull()

    /** Opens [value], or closes the open item with `null`. */
    public fun setValue(value: T?, reason: AccordionReason = AccordionReason.Imperative): Boolean =
        engine.set(listOfNotNull(value), reason)
}

/** Imperative API of a [MultiAccordion]. */
@Stable
public class MultiAccordionApi<T : Any> internal constructor(private val engine: AccordionEngine<T>) : AccordionBaseApi<T>(engine) {
    /** The open items, in document order. */
    public val value: Set<T> get() = engine.values().toSet()

    /** Sets the open items. */
    public fun setValue(value: Set<T>, reason: AccordionReason = AccordionReason.Imperative): Boolean =
        engine.set(value.toList(), reason)

    /** Opens every enabled item. */
    public fun openAll(reason: AccordionReason = AccordionReason.Imperative): Boolean = engine.openAll(reason)

    /** Closes every item that may close. */
    public fun closeAll(reason: AccordionReason = AccordionReason.Imperative): Boolean = engine.closeAll(reason)
}

/** The operations behind both controllers, over the open values as a list. */
internal class AccordionEngine<T : Any>(
    val values: () -> List<T>,
    val isOpen: (T) -> Boolean,
    val set: (List<T>, AccordionReason) -> Boolean,
    val request: (T, Boolean, AccordionReason, ChangeSource) -> Boolean,
    val openAll: (AccordionReason) -> Boolean,
    val closeAll: (AccordionReason) -> Boolean,
    val focus: (T?) -> Unit,
)

/** Creates the controller to pass to [Accordion]. */
@Composable
public fun <T : Any> rememberAccordionController(): Controller<AccordionApi<T>> = rememberController()

/** Creates the controller to pass to [MultiAccordion]. */
@Composable
public fun <T : Any> rememberMultiAccordionController(): Controller<MultiAccordionApi<T>> = rememberController()

internal class AccordionContext<T : Any>(
    val registry: ItemRegistry,
    val open: List<T>,
    val disabled: Boolean,
    val multiple: Boolean,
    val collapsible: Boolean,
    val keepMounted: Boolean,
    val request: (T, Boolean, AccordionReason, ChangeSource) -> Boolean,
)

/**
 * ui-sdk `Accordion`: a stack of items whose panels open and close. Triggers are ordinary tab stops (Tab visits all,
 * disabled ones included); Enter/Space toggle; arrows/Home/End do nothing (APG). Opening an item closes the others
 * ([MultiAccordion] keeps them); with `collapsible = false` the open item cannot be closed (its trigger is exposed as disabled).
 * [disabled] blocks every item while keeping triggers focusable.
 *
 * [value]/[defaultValue] hold the open item (`Controlled(null)` closes all, see [Controlled]). Every item that a press, the controller or an agent would
 * open or close hears `onOpenChange` first (a closing sibling too), then `onValueChange(value, details)` runs; a cancel in
 * any of them cancels the whole change. Slot `accordion`.
 *
 * [render] draws the element of the root instead, and each part's `render` that of the part ([PartRender]); lay the own
 * element of the root and of an item out as a column.
 *
 * For agents it declares the named actions `setValue(item…)`, `open(item…)`, `close(item…)`, `toggle(item…)`, `openAll`
 * (refused here) and `closeAll`, each off until the app's policy lists it (`accordion.open`). An item is named by the label of a trigger
 * of it or by its value as text, which the triggers of `String`, `Enum` and `Number` values publish; only an item with an
 * enabled trigger that an agent is shown can be named. They do no more than the triggers: nothing while the accordion is disabled, one item here, no
 * closing of the open item with `collapsible = false`, and disabled items, and those whose triggers are hidden from the
 * agent, stay as they are. The items an action changes
 * get their `onOpenChange` first; a cancel there or in `onValueChange` refuses the whole action. Changes report
 * [AccordionReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun <T : Any> Accordion(
    modifier: Modifier = Modifier,
    value: Controlled<T?>? = null,
    defaultValue: T? = null,
    onValueChange: ((T?, ChangeDetails<AccordionReason>) -> Unit)? = null,
    collapsible: Boolean = true,
    keepMounted: Boolean = false,
    disabled: Boolean = false,
    controller: Controller<AccordionApi<T>>? = null,
    render: PartRender<AccordionState<T>>? = null,
    content: @Composable AccordionScope<T>.(AccordionState<T>) -> Unit,
) {
    val state = rememberControllable<List<T>, AccordionReason>(
        value = value?.let { listOfNotNull(it.value) },
        defaultValue = listOfNotNull(defaultValue),
        onChange = onValueChange?.let { report -> { open, details -> report(open.firstOrNull(), details) } },
    )
    AccordionRoot(
        modifier, state, multiple = false, collapsible, keepMounted, disabled, render,
        rootState = AccordionState(state.value.firstOrNull(), disabled),
        api = { AccordionApi(it) },
        controller = controller,
        content = content,
    )
}

/**
 * [Accordion] with any number of items open at once: [value]/[defaultValue] are the open values. Keys, parts, slots and
 * agent actions are those of [Accordion]; a cancel in one item's `onOpenChange` cancels the whole change.
 */
@Composable
public fun <T : Any> MultiAccordion(
    modifier: Modifier = Modifier,
    value: Set<T>? = null,
    defaultValue: Set<T> = emptySet(),
    onValueChange: ((Set<T>, ChangeDetails<AccordionReason>) -> Unit)? = null,
    keepMounted: Boolean = false,
    disabled: Boolean = false,
    controller: Controller<MultiAccordionApi<T>>? = null,
    render: PartRender<MultiAccordionState<T>>? = null,
    content: @Composable AccordionScope<T>.(MultiAccordionState<T>) -> Unit,
) {
    val state = rememberControllable<List<T>, AccordionReason>(
        value = value?.toList(),
        defaultValue = defaultValue.toList(),
        onChange = onValueChange?.let { report -> { open, details -> report(open.toSet(), details) } },
    )
    AccordionRoot(
        modifier, state, multiple = true, collapsible = true, keepMounted, disabled, render,
        rootState = MultiAccordionState(state.value.toSet(), disabled),
        api = { MultiAccordionApi(it) },
        controller = controller,
        content = content,
    )
}

@Composable
private fun <T : Any, S : Any, A : AccordionBaseApi<T>> AccordionRoot(
    modifier: Modifier,
    state: ControllableState<List<T>, AccordionReason>,
    multiple: Boolean,
    collapsible: Boolean,
    keepMounted: Boolean,
    disabled: Boolean,
    render: PartRender<S>?,
    rootState: S,
    api: (AccordionEngine<T>) -> A,
    controller: Controller<A>?,
    content: @Composable AccordionScope<T>.(S) -> Unit,
) {
    state.editable = { !disabled }
    val registry = remember { ItemRegistry(axis = { OrderAxis.Vertical }, rtl = { false }) }
    val flags by rememberUpdatedState(Triple(disabled, multiple, collapsible))

    fun orderedValues(): List<T> = registry.ordered().mapNotNull {
        @Suppress("UNCHECKED_CAST")
        it.value as T?
    }

    fun ordered(values: Set<T>): List<T> {
        val known = orderedValues().filter { it in values }
        return known + values.filter { it !in known }
    }

    // Every item that changes hears it first, a closing sibling too; a cancel stops the whole change.
    val ask: (Collection<T>, AccordionReason, ChangeSource) -> Boolean = { next, reason, source ->
        val now = state.value.toSet()
        val wanted = next.toSet()
        registry.ordered().distinctBy { it.value }.all { entry ->
            @Suppress("UNCHECKED_CAST")
            val value = entry.value as T?
            if (value == null || (value in now) == (value in wanted)) {
                true
            } else {
                val details = ChangeDetails(reason, source)
                (entry.tag as? AccordionItemAgent)?.onOpenChange?.invoke(value in wanted, details)
                !details.canceled
            }
        }
    }
    fun change(next: List<T>, reason: AccordionReason, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        ask(next, reason, source) && state.change(next, reason, source)
    val request: (T, Boolean, AccordionReason, ChangeSource) -> Boolean =
        { v, open, reason, source ->
            val entry = registry.ordered().firstOrNull { it.value == v }
            val current = state.value
            val mayClose = flags.second || flags.third
            if (flags.first || entry == null || entry.disabled || (!open && !mayClose) || (open == (v in current))) {
                false
            } else {
                val next = if (flags.second) ordered(if (open) current.toSet() + v else current.toSet() - v) else if (open) listOf(v) else emptyList()
                change(next, reason, source)
            }
        }
    val ctx = AccordionContext(registry, state.value, disabled, multiple, collapsible, keepMounted, request)
    val gate = rememberAgentActionGate(disabled = disabled, readOnly = false)
    val actions = accordionActions(gate, state, registry, ask, ::ordered, flags.second, flags.second || flags.third)
    val controls = remember(registry, state) {
        api(
            AccordionEngine(
                values = { ordered(state.value.toSet()) },
                isOpen = { it in state.value },
                set = { value, reason ->
                    val next = value.distinct()
                    !flags.first && (flags.second || flags.third || next.isNotEmpty()) && change(next, reason)
                },
                request = request,
                openAll = { reason ->
                    val all = registry.ordered().filter { !it.disabled }.mapNotNull {
                        @Suppress("UNCHECKED_CAST")
                        it.value as T?
                    }
                    val next = ordered(state.value.toSet() + all)
                    !flags.first && next != state.value && change(next, reason)
                },
                closeAll = { reason ->
                    val keep = state.value.filter { v -> registry.ordered().firstOrNull { it.value == v }?.disabled == true }
                    !flags.first && keep != state.value && change(keep, reason)
                },
                focus = { value ->
                    val entry = (if (value == null) registry.ordered().firstOrNull() else registry.ordered().firstOrNull { it.value == value })
                    entry?.focusSelf?.invoke()
                },
            ),
        )
    }
    controller?.AttachEffect(controls)
    val scope = remember(controls, ctx.open, disabled, multiple, collapsible, keepMounted) { AccordionScope(controls, ctx) }
    PartElement(
        render,
        rootState,
        library = modifier,
        wiring = Modifier.uiSlot("accordion").agentActions(actions).semantics { if (disabled) disabled() },
        content = { scope.content(rootState) },
    ) { element, inner -> Column(element) { inner() } }
}

/** What the actions know about one item beyond its registry entry: its callback and its triggers. */
private class AccordionItemAgent {
    var onOpenChange: ((Boolean, ChangeDetails<AccordionReason>) -> Unit)? = null

    /** The composed triggers, each with whether it can toggle. */
    val triggers = mutableMapOf<Any, Boolean>()
}

/**
 * The named actions of an accordion. [multiple] and [mayClose] are those of the composition that declares them; what is
 * open and registered is read when an action runs.
 */
private fun <T : Any> accordionActions(
    gate: AgentActionGate,
    state: ControllableState<List<T>, AccordionReason>,
    registry: ItemRegistry,
    ask: (Collection<T>, AccordionReason, ChangeSource) -> Boolean,
    ordered: (Set<T>) -> List<T>,
    multiple: Boolean,
    mayClose: Boolean,
): List<AgentAction> {
    @Suppress("UNCHECKED_CAST")
    fun entries(): Map<T, ItemEntry> = registry.ordered().filter { it.value != null }.associateBy { it.value as T }

    /** A person toggles an item with a trigger of it. One whose triggers are hidden from the agent is left as it is. */
    fun locked(entry: ItemEntry?): Boolean = entry == null ||
        entry.disabled ||
        (entry.tag as? AccordionItemAgent)?.triggers?.values?.none { it } != false ||
        entry.value?.let { agentHides(registry, it) } == true

    /** Opens and closes to get from what is open to [next]. */
    fun apply(next: List<T>): String? {
        val wanted = next.toSet()
        if (wanted == state.value.toSet()) return null
        // Where it may not be closed there is one open item at most, and only another one can take its place.
        if (!mayClose && wanted.isEmpty()) return AgentRefusal.UNAVAILABLE
        if (!ask(wanted, AccordionReason.Imperative, ChangeSource.Agent)) return AgentRefusal.CANCELED
        return state.agentRequest(ordered(wanted), AccordionReason.Imperative)
    }

    fun named(values: List<String>, run: (List<T>) -> String?): String? {
        val entries = entries()
        return withAgentItems(values, entries.keys, { locked(entries[it]) }, multiple, run)
    }

    fun itemAction(name: String, run: (List<T>) -> String?): AgentAction =
        gate.action(name, AgentArg("item", item = true, rest = true)) { values -> named(values, run) }

    fun opened(values: List<T>): String? = when {
        values.isEmpty() -> null
        multiple -> apply(state.value + values)
        else -> apply(values)
    }

    fun closed(values: List<T>): String? = apply(state.value - values.toSet())

    return listOf(
        itemAction("setValue") { values ->
            val entries = entries()
            // With several open, a person cannot close what is disabled; with one, opening another closes it.
            val next = if (multiple) agentReplacement(state.value, values) { locked(entries[it]) } else values
            apply(next)
        },
        itemAction("open", ::opened),
        itemAction("close", ::closed),
        itemAction("toggle") { values ->
            val shut = values.filter { it !in state.value }
            when {
                shut.size == values.size -> opened(values)
                shut.isEmpty() -> closed(values)
                else -> apply(state.value - (values - shut.toSet()).toSet() + shut)
            }
        },
        gate.action("openAll") {
            val entries = entries()
            if (!multiple) {
                AgentRefusal.UNAVAILABLE
            } else {
                val openable = entries.keys.filter { !locked(entries[it]) }
                apply(state.value + openable)
            }
        },
        gate.action("closeAll") {
            val entries = entries()
            val kept = state.value.filter { locked(entries[it]) }
            apply(kept)
        },
    )
}

/** Parts of an [Accordion]. */
@UiPartScope
public class AccordionScope<T : Any> internal constructor(
    /** The controller API of this accordion, for parts of your own. */
    public val api: AccordionBaseApi<T>,
    private val ctx: AccordionContext<T>,
) {
    /**
     * One item (`accordion-item`) identified by [value]. [onOpenChange] runs before the accordion's `onValueChange` and
     * can cancel the whole change; [onOpenChangeComplete] runs once the panel has opened/closed (not for an item that
     * starts open), for a close only once an `animated` panel called `completeTransition()`. [render] draws the element of the item instead ([PartRender]).
     */
    @Composable
    public fun AccordionItem(
        value: T,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        onOpenChange: ((Boolean, ChangeDetails<AccordionReason>) -> Unit)? = null,
        onOpenChangeComplete: ((Boolean) -> Unit)? = null,
        render: PartRender<AccordionItemState>? = null,
        content: @Composable AccordionItemScope<T>.(AccordionItemState) -> Unit,
    ) {
        val c = ctx
        val effective = disabled || c.disabled
        val agent = remember { AccordionItemAgent() }
        val entry = remember { ItemEntry().also { it.tag = agent } }
        entry.value = value
        entry.disabled = disabled
        agent.onOpenChange = onOpenChange
        DisposableEffect(c.registry, entry) {
            c.registry.register(entry)
            onDispose {
                c.registry.unregister(entry)
                entry.focusSelf = null
            }
        }
        val open = value in c.open
        val index = c.registry.ordered().indexOf(entry)
        val completeNow by rememberUpdatedState(onOpenChangeComplete)
        val first = remember { booleanArrayOf(true) }
        // One per panel still animating out.
        val leaving = remember { mutableStateListOf<Any>() }
        LaunchedEffect(open) {
            if (first[0]) {
                first[0] = false
            } else {
                withFrameNanos { }
                snapshotFlow { leaving.isEmpty() }.first { it }
                completeNow?.invoke(open)
            }
        }
        val interaction = rememberInteractionState(disabled = effective)
        val requester = remember { FocusRequester() }
        entry.focusSelf = {
            try {
                requester.requestFocus()
            } catch (_: IllegalStateException) {
                // trigger not composed
            }
        }
        val panelHadFocus = remember { booleanArrayOf(false) }
        // Decided while composing, before the closing panel (and its focus) leaves the composition.
        val wasOpen = remember { booleanArrayOf(open) }
        val restoreFocus = remember { booleanArrayOf(false) }
        if (wasOpen[0] && !open && panelHadFocus[0]) restoreFocus[0] = true
        wasOpen[0] = open
        LaunchedEffect(open) {
            if (!open && restoreFocus[0]) {
                restoreFocus[0] = false
                panelHadFocus[0] = false
                entry.focusSelf?.invoke()
            }
        }
        val state = AccordionItemState(open, effective, index, interaction.value)
        val scope = remember(api, c, requester, value) {
            AccordionItemScope(
                api = api,
                keepMounted = c.keepMounted,
                collapsible = c.collapsible || c.multiple,
                requester = requester,
                panelFocus = panelHadFocus,
                fallbackName = agentKey(value),
                triggers = agent.triggers,
                leaving = leaving,
                agentOption = Modifier.agentOption(c.registry, value),
            )
        }
        scope.update(open, effective, state) { press, source ->
            val _ = c.request(value, !open, AccordionReason.TriggerPress, source)
        }
        PartElement(
            render,
            state,
            library = modifier.onGloballyPositioned { c.registry.placed(entry, it.boundsInRoot()) },
            wiring = Modifier.uiSlot("accordion-item"),
            content = { scope.content(state) },
        ) { element, inner -> Column(element) { inner() } }
    }
}

/** Parts of one [AccordionScope.AccordionItem]. */
@UiPartScope
public class AccordionItemScope<T : Any> internal constructor(
    /** The controller API of the accordion this item is in, for parts of your own. */
    public val api: AccordionBaseApi<T>,
    private val keepMounted: Boolean,
    private val collapsible: Boolean,
    private val requester: FocusRequester,
    private val panelFocus: BooleanArray,
    private val fallbackName: String?,
    private val triggers: MutableMap<Any, Boolean>,
    private val leaving: MutableList<Any>,
    /** Tells the accordion's actions which item a trigger is of. */
    private val agentOption: Modifier,
) {
    private var open = false
    private var itemDisabled = false
    private var state: AccordionItemState? = null
    private var toggle: ((Boolean, ChangeSource) -> Unit)? = null

    internal fun update(open: Boolean, disabled: Boolean, state: AccordionItemState, toggle: (Boolean, ChangeSource) -> Unit) {
        this.open = open
        this.itemDisabled = disabled
        this.state = state
        this.toggle = toggle
    }

    /**
     * The heading wrapping the trigger (`accordion-header`); exposed as a heading to accessibility services. [render]
     * draws its element instead ([PartRender]).
     */
    @Composable
    public fun AccordionHeader(
        modifier: Modifier = Modifier,
        render: PartRender<AccordionItemState>? = null,
        content: @Composable (AccordionItemState) -> Unit,
    ) {
        val s = state!!
        PartElement(
            render,
            s,
            library = modifier,
            wiring = Modifier.uiSlot("accordion-header").semantics { heading() },
            content = { content(s) },
        )
    }

    /**
     * The button that toggles the item (`accordion-trigger`). It is focusable even when disabled; Enter and Space toggle
     * it. [disabled] only stops this trigger from toggling. With `collapsible = false` the open item's trigger is exposed
     * as disabled. [render] draws the element of the trigger instead ([PartRender]).
     */
    @Composable
    public fun AccordionTrigger(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<AccordionItemState>? = null,
        content: @Composable (AccordionItemState) -> Unit,
    ) {
        val s = state!!
        val toggleNow = toggle!!
        val mustStayOpen = open && !collapsible
        val blocked = disabled || itemDisabled
        val current = s.copy(disabled = blocked || mustStayOpen)
        val trigger = remember { Any() }
        DisposableEffect(triggers, trigger) { onDispose { val _ = triggers.remove(trigger) } }
        SideEffect { triggers[trigger] = !disabled }
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier
                .uiSlot("accordion-trigger")
                // The key of an item that reads as text also names it to the accordion's actions, as its label does.
                .agentPart(value = fallbackName, fallbackName = fallbackName)
                .then(agentOption)
                .semantics {
                    role = Role.Button
                    expandedStateText((if (open) strings.expanded else strings.collapsed).lowercase())
                    if (blocked || mustStayOpen) disabled()
                    if (open) collapse { toggleNow(false, ChangeSource.Virtual); true } else expand { toggleNow(true, ChangeSource.Virtual); true }
                }
                .pressable(enabled = !blocked) { source -> toggleNow(!open, source) }
                .focusRequester(requester)
                .interactionTracking(rememberInteractionState(disabled = blocked), focusable = true),
            content = { content(current) },
        )
    }

    /**
     * The collapsible content (`accordion-panel`): composed while open; with [keepMounted] (default: the accordion's
     * setting) it stays composed but takes no space and is hidden from accessibility while closed. Closing a panel that
     * holds focus moves focus to the trigger. [render] draws the element of the panel instead ([PartRender]).
     */
    @Composable
    public fun AccordionPanel(
        modifier: Modifier = Modifier,
        keepMounted: Boolean? = null,
        animated: Boolean = false,
        render: PartRender<AccordionItemState>? = null,
        content: @Composable (AccordionItemState) -> Unit,
    ) {
        val transition = rememberPartTransition(open, animated)
        val s = state!!.copy(startingStyle = transition.startingStyle, endingStyle = transition.endingStyle, completeTransition = transition.complete)
        val keep = keepMounted ?: this.keepMounted
        val latest by rememberUpdatedState(content)
        val drawn by rememberUpdatedState(render)
        // Movable, so what the content remembers survives the switch between the two places below.
        val body = remember {
            movableContentOf { m: Modifier, state: AccordionItemState, hidden: Boolean ->
                PartElement(
                    drawn,
                    state,
                    library = m,
                    wiring = Modifier
                        .uiSlot("accordion-panel")
                        .onFocusChanged { panelFocus[0] = it.hasFocus }
                        .focusGroup()
                        // Last: a closed panel keeps its own semantics and nothing after them.
                        .then(
                            when {
                                hidden -> Modifier.hideSubtreeFromAccessibility()
                                state.endingStyle -> Modifier.exiting()
                                else -> Modifier
                            },
                        ),
                    content = { latest(state) },
                )
            }
        }
        if (!open && transition.mounted) {
            DisposableEffect(leaving) {
                val token = Any()
                leaving.add(token)
                onDispose { val _ = leaving.remove(token) }
            }
        }
        if (transition.mounted) {
            body(modifier, s, false)
        } else if (keep) {
            Layout(content = { body(modifier, s, true) }, measurePolicy = HiddenMeasurePolicy)
        }
    }
}
