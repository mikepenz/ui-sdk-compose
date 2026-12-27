package com.mikepenz.uisdk.components.tabs

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.HiddenMeasurePolicy
import com.mikepenz.uisdk.components.common.NoTransition
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.exiting
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.rememberPartTransition
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.roving.ActivationDirection
import com.mikepenz.uisdk.components.roving.DirectionTracker
import com.mikepenz.uisdk.components.roving.IndicatorBounds
import com.mikepenz.uisdk.components.roving.ItemEntry
import com.mikepenz.uisdk.components.roving.KeyFlags
import com.mikepenz.uisdk.components.roving.Opt
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.indicatorBounds
import com.mikepenz.uisdk.components.roving.indicatorPlacement
import com.mikepenz.uisdk.components.roving.mirroredInRtl
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberOptionalControllable
import com.mikepenz.uisdk.components.roving.rememberPosition
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why the selected tab changed (ui-sdk `TabsReason`). */
public enum class TabsReason { ItemPress, ListNavigation, FindInPage, ItemRemoved, Imperative }

/** Whether arrows also select ([Automatic]) or only move focus and Enter/Space select ([Manual]). */
public enum class TabsActivation { Automatic, Manual }

/** State of the [Tabs] root. */
@Immutable
public data class TabsState<out T>(val value: T?, val orientation: Orientation, val direction: ActivationDirection)

/** State of the [TabsListScope.TabsTab]: [selected], [disabled] (focusable but never selectable) and interaction state. */
@Immutable
public data class TabsTabState(
    val selected: Boolean,
    val disabled: Boolean,
    val orientation: Orientation,
    val direction: ActivationDirection,
    val interaction: InteractionState,
)

/**
 * State of a [TabsScope.TabsPanel]: [selected] is `false` while another tab is selected (kept-mounted panels).
 * [startingStyle], [endingStyle] and [completeTransition] are set on an animated panel only.
 */
@Immutable
public data class TabsPanelState(
    val selected: Boolean,
    val orientation: Orientation,
    val direction: ActivationDirection,
    val startingStyle: Boolean = false,
    val endingStyle: Boolean = false,
    val completeTransition: () -> Unit = NoTransition,
)

/** State of the [TabsListScope.TabsIndicator]: the selected (or hovered) tab's [bounds] inside the list. */
@Immutable
public data class TabsIndicatorState(
    val orientation: Orientation,
    val direction: ActivationDirection,
    val visible: Boolean,
    val bounds: IndicatorBounds?,
)

/** State of the tab list. */
@Immutable
public data class TabsListState(val orientation: Orientation)

/** State of a tab icon. */
@Immutable
public data class TabsTabIconState(val mirror: Boolean)

/** Imperative API of the tabs (ui-sdk `createTabsController`). */
@Stable
public class TabsApi<T : Any> internal constructor(
    private val read: () -> T?,
    private val write: (T?, TabsReason) -> Boolean,
    private val focusStop: () -> Unit,
) {
    /** The selected value, or `null`. */
    public val value: T? get() = read()

    /** Selects [value] (or nothing with `null`); disabled tabs never select. Returns `false` when canceled or refused. */
    public fun setValue(value: T?, reason: TabsReason = TabsReason.Imperative): Boolean = write(value, reason)

    /** Focuses the selected tab, or the current tab stop. */
    public fun focus() {
        focusStop()
    }
}

/** Creates the controller to pass to [Tabs]. */
@Composable
public fun <T : Any> rememberTabsController(): Controller<TabsApi<T>> = rememberController()

internal class TabsContext<T : Any>(
    val group: RovingGroup,
    var select: (T, TabsReason, ChangeSource) -> Boolean,
    val hover: HoverHolder,
) {
    // One context for the life of the tabs: parts read what concerns them, so a selection recomposes only those.
    var selected: T? by mutableStateOf(null)
    var orientation: Orientation by mutableStateOf(Orientation.Horizontal)
    var direction: ActivationDirection by mutableStateOf(ActivationDirection.None)
    val flags = KeyFlags()
}

internal class HoverHolder {
    var entry: ItemEntry? by mutableStateOf(null)
}

/**
 * ui-sdk `Tabs`: a [TabsScope.TabsList] of tabs and one [TabsScope.TabsPanel] per tab. Tab enters the list on the
 * selected tab (leaves on the next Tab); arrows along [orientation] (Left/Right swap in RTL), Home and End move focus
 * and, with [TabsActivation.Automatic], select; with [TabsActivation.Manual] Enter/Space select. Disabled tabs stay
 * reachable by arrows but are never selected. Wraps with [loop].
 *
 * `value` (null = uncontrolled; `Controlled(null)` keeps no selection, see [Controlled]) / `defaultValue` (default: the first
 * enabled tab). `onValueChange` does not run on mount; when the selected tab leaves the composition another tab is
 * selected with [TabsReason.ItemRemoved]. Slot `tabs`.
 * (`hiddenUntilFound`/find-in-page has no equivalent outside a browser and is not offered.)
 *
 * [render] draws the element of the root instead, and each part's `render` that of the part ([PartRender]).
 *
 * For agents it declares the named action `setValue(item)`, off until the app's policy lists `tabs.setValue`.
 * An item is named by its label or its value as text. It does no more than a press: a disabled tab is not selected.
 * A canceled change refuses the action; it reports [TabsReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun <T : Any> Tabs(
    modifier: Modifier = Modifier,
    value: Controlled<T?>? = null,
    defaultValue: T? = null,
    onValueChange: ((T?, ChangeDetails<TabsReason>) -> Unit)? = null,
    orientation: Orientation = Orientation.Horizontal,
    activation: TabsActivation = TabsActivation.Automatic,
    loop: Boolean = true,
    controller: Controller<TabsApi<T>>? = null,
    render: PartRender<TabsState<T>>? = null,
    content: @Composable TabsScope<T>.(TabsState<T>) -> Unit,
) {
    val state = rememberOptionalControllable(value, defaultValue, onValueChange)
    val selected = state.value.value
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    lateinit var ctx: TabsContext<T>
    val group = rememberRovingGroup(
        orientation = if (orientation == Orientation.Horizontal) RovingOrientation.Horizontal else RovingOrientation.Vertical,
        loop = loop,
        remember = false,
        preferredValue = selected,
        onMove = { _, entry ->
            @Suppress("UNCHECKED_CAST")
            val v = entry?.value as T?
            if (activation == TabsActivation.Automatic && v != null && !entry.disabled) {
                val _ = ctx.select(v, TabsReason.ListNavigation, ChangeSource.Keyboard)
            }
        },
    )
    val tracker = remember { DirectionTracker() }
    val index = group.registry.ordered().indexOfFirst { selected != null && it.value == selected }
    val direction = tracker.update(index, orientation == Orientation.Vertical, rtl)
    val hover = remember { HoverHolder() }
    val select: (T, TabsReason, ChangeSource) -> Boolean = { v, reason, source ->
            val entry = group.registry.ordered().firstOrNull { it.value == v }
            if (entry == null || entry.disabled) false else state.change(Opt(v), reason, source)
        }
    ctx = remember(group) { TabsContext(group, select, hover) }
    ctx.select = select
    ctx.selected = selected
    ctx.orientation = orientation
    ctx.direction = direction
    ctx.flags.choose(selected)
    // Default selection (first enabled tab) and replacement of a removed selected tab.
    val values = group.registry.ordered().map { it.value to it.disabled }
    val seen = remember { arrayOf<List<Pair<Any?, Boolean>>>(emptyList()) }
    LaunchedEffect(values) {
        val previous = seen[0]
        seen[0] = values
        val current = state.value.value
        if (values.isEmpty()) return@LaunchedEffect
        if (current == null) {
            if (!state.isControlled) {
                @Suppress("UNCHECKED_CAST")
                val first = values.firstOrNull { !it.second }?.first as T?
                if (first != null) state.set(Opt(first))
            }
        } else if (values.none { it.first == current } && previous.any { it.first == current }) {
            val at = previous.indexOfFirst { it.first == current }
            val candidates = values.filterIndexed { i, _ -> i >= at }.plus(values.take(at).reversed()).filter { !it.second }

            @Suppress("UNCHECKED_CAST")
            val next = candidates.firstOrNull()?.first as T?
            val _ = state.change(Opt(next), TabsReason.ItemRemoved, ChangeSource.Programmatic)
        }
    }
    val api = remember(group, state) {
        TabsApi(
            read = { state.value.value },
            write = { value, reason ->
                if (value == null) state.change(Opt(null), reason) else ctx.select(value, reason, ChangeSource.Programmatic)
            },
            focusStop = { val _ = group.handle.focus() },
        )
    }
    controller?.AttachEffect(api)
    val scope = remember(api, ctx) { TabsScope(api, ctx) }
    // Tabs have no disabled or read-only state of their own, only their tabs do.
    val gate = rememberAgentActionGate(disabled = false, readOnly = false)
    val actions = listOf(
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            @Suppress("UNCHECKED_CAST")
            val entries = group.registry.ordered().filter { it.value != null }.associateBy { it.value as T }
            withAgentItem(values.single(), entries.keys, { entries[it]?.disabled != false }) { key ->
                agentChange(isThere = state.value.value == key) { ctx.select(key, TabsReason.Imperative, ChangeSource.Agent) }
            }
        },
    )
    val tabsState = TabsState(selected, orientation, direction)
    PartElement(
        render,
        tabsState,
        library = modifier,
        wiring = Modifier.uiSlot("tabs").agentActions(actions),
        content = { scope.content(tabsState) },
    ) { element, inner ->
        if (orientation == Orientation.Horizontal) Column(element) { inner() } else Row(element) { inner() }
    }
}

/** Parts of [Tabs]. */
@UiPartScope
public class TabsScope<T : Any> internal constructor(
    /** The controller API of these tabs, for parts of your own. */
    public val api: TabsApi<T>,
    internal val ctx: TabsContext<T>,
) {
    /**
     * The tab list (`tabs-list`): a container for [TabsListScope.TabsTab]s, in a `Row`, or a `Column` when
     * vertical. [render] draws its element instead and lays the tabs out ([PartRender]).
     */
    @Composable
    public fun TabsList(
        modifier: Modifier = Modifier,
        render: PartRender<TabsListState>? = null,
        content: @Composable TabsListScope<T>.(TabsListState) -> Unit,
    ) {
        val c = ctx
        var rect: Rect? by remember { mutableStateOf(null) }
        val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
        val scope = remember(api, c, rect) { TabsListScope(api, c, rect) { coordinates[0] } }
        val state = TabsListState(c.orientation)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("tabs-list")
                .uiRole(UiRole.TabList)
                .onGloballyPositioned {
                    coordinates[0] = it
                    rect = it.boundsInRoot()
                }
                .rovingGroup(c.group),
            content = { scope.content(state) },
        ) { element, inner ->
            if (c.orientation == Orientation.Horizontal) Row(element) { inner() } else Column(element) { inner() }
        }
    }

    /**
     * The panel of tab [value] (`tabs-panel`). Composed only while selected; with [keepMounted] it stays composed (its
     * state survives) but takes no space and is not exposed while another tab is selected. [render] draws its element
     * instead ([PartRender]).
     */
    @Composable
    public fun TabsPanel(
        value: T,
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        animated: Boolean = false,
        render: PartRender<TabsPanelState>? = null,
        content: @Composable (TabsPanelState) -> Unit,
    ) {
        val c = ctx
        val selected = c.flags[value]
        val latest by rememberUpdatedState(content)
        val drawn by rememberUpdatedState(render)
        // Movable, so what the content remembers survives the switch between the two places below.
        val panel = remember {
            movableContentOf { m: Modifier, state: TabsPanelState, hidden: Boolean ->
                PartElement(
                    drawn,
                    state,
                    library = m,
                    wiring = Modifier
                        .uiSlot("tabs-panel")
                        .uiRole(UiRole.TabPanel)
                        // Last: an unselected panel keeps its own semantics and nothing after them.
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
        val transition = rememberPartTransition(selected, animated)
        val state = TabsPanelState(selected, c.orientation, c.direction, transition.startingStyle, transition.endingStyle, transition.complete)
        if (transition.mounted) {
            panel(modifier, state, false)
        } else if (keepMounted) {
            Layout(content = { panel(modifier, state, true) }, measurePolicy = HiddenMeasurePolicy)
        }
    }
}

/** Parts of a [TabsScope.TabsList]. */
@UiPartScope
public class TabsListScope<T : Any> internal constructor(
    /** The controller API of these tabs, for parts of your own. */
    public val api: TabsApi<T>,
    internal val ctx: TabsContext<T>,
    private val listRect: Rect?,
    private val listCoordinates: () -> LayoutCoordinates?,
) {
    /**
     * One tab (`tabs-tab`) selecting the panel of [value]. Disabled tabs stay focusable but never select. [render] draws
     * its element instead ([PartRender]).
     */
    @Composable
    public fun TabsTab(
        value: T,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<TabsTabState>? = null,
        content: @Composable TabsTabScope<T>.(TabsTabState) -> Unit,
    ) {
        val c = ctx
        val entry = rememberEntry(value, disabled, true)
        val selected = c.flags[value]
        val interaction = rememberInteractionState(disabled = disabled, selected = selected)
        val hovered = interaction.value.hovered
        LaunchedEffect(entry, hovered) {
            if (hovered) {
                c.hover.entry = entry
            } else if (c.hover.entry === entry) {
                c.hover.entry = null
            }
        }
        val scope = remember(api) { TabsTabScope(api) }
        val (position, count) = rememberPosition(c.group.registry, entry)
        val state = TabsTabState(selected, disabled, c.orientation, c.direction, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("tabs-tab")
                .agentPart(value = agentItemValue(value), fallbackName = agentKey(value))
                .uiRole(UiRole.Tab, selected = selected, disabled = disabled, index = position, count = count)
                .pressable(enabled = !disabled) { source ->
                    val _ = c.select(value, TabsReason.ItemPress, source)
                }
                .interactionTracking(interaction, focusable = false)
                .rovingItem(c.group, entry),
            content = { scope.content(state) },
        )
    }

    /**
     * The selection highlight (`tabs-indicator`): an overlay placed at the selected tab (or the hovered one with
     * [followHover]) taking no layout space; style it through [modifier]/[content]. Place it as a sibling of the tabs
     * inside the list. [render] draws the element of the part instead ([PartRender]).
     */
    @Composable
    public fun TabsIndicator(
        modifier: Modifier = Modifier,
        followHover: Boolean = false,
        render: PartRender<TabsIndicatorState>? = null,
        content: @Composable (TabsIndicatorState) -> Unit = {},
    ) {
        val c = ctx
        val _ = c.group.registry.layoutVersion
        val selectedEntry = c.group.registry.ordered().firstOrNull { c.selected != null && it.value == c.selected }
        val hoveredEntry = c.hover.entry?.takeIf { followHover && !it.disabled }
        val bounds = indicatorBounds(listRect, hoveredEntry ?: selectedEntry)
        val state = TabsIndicatorState(c.orientation, c.direction, bounds != null, bounds)
        PartElement(
            render,
            state,
            library = Modifier.indicatorPlacement(bounds, listCoordinates).then(modifier),
            wiring = Modifier.uiSlot("tabs-indicator"),
            content = { content(state) },
        )
    }
}

/** Parts of a single tab. */
@UiPartScope
public class TabsTabScope<T : Any> internal constructor(
    /** The controller API of the tabs this tab is in, for parts of your own. */
    public val api: TabsApi<T>,
) {
    /**
     * An icon inside a tab (`tabs-tab-icon`) that flips in RTL when [mirror] is set (directional icons only). [render]
     * draws its element instead ([PartRender]).
     */
    @Composable
    public fun TabsTabIcon(
        modifier: Modifier = Modifier,
        mirror: Boolean = false,
        render: PartRender<TabsTabIconState>? = null,
        content: @Composable (TabsTabIconState) -> Unit,
    ) {
        val state = TabsTabIconState(mirror)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier.uiSlot("tabs-tab-icon").mirroredInRtl(mirror),
            content = { content(state) },
        )
    }
}
