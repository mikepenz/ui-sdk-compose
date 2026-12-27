package com.mikepenz.uisdk.components.waterfall

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.expandedStateText
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.components.roving.Opt
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.onPreviewNav
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberOptionalControllable
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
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
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.compose.typeahead.rememberTypeahead
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState
import kotlin.math.roundToInt

/** Why the selected span changed. */
public enum class WaterfallValueReason { ItemPress, Imperative }

/** Why spans expanded or collapsed. */
public enum class WaterfallExpandedReason { TriggerPress, ListNavigation, Imperative }

/** State of the [Waterfall] root. */
@Immutable
public data class WaterfallState(val range: WaterfallRange, val value: String?, val expanded: Set<String>)

/** State of a row and its header, indicator, cells and bar; [bar] holds the span's position in the window. */
@Immutable
public data class WaterfallRowState(
    val value: String,
    val label: String,
    val expanded: Boolean,
    val selected: Boolean,
    val branch: Boolean,
    val level: Int,
    val index: Int,
    val bar: WaterfallBarMetrics,
    val barLabel: String,
    val interaction: InteractionState,
)

/** Imperative API of a waterfall (ui-sdk `createWaterfallController`). */
public class WaterfallApi internal constructor(
    private val readValue: () -> String?,
    private val writeValue: (String?, WaterfallValueReason) -> Boolean,
    private val readExpanded: () -> List<String>,
    private val writeExpanded: (List<String>, WaterfallExpandedReason) -> Boolean,
    private val writeOne: (String, Boolean, WaterfallExpandedReason) -> Boolean,
    private val branches: () -> List<String>,
    private val revealRow: (String) -> Unit,
    private val focusRow: (String?) -> Unit,
) {
    /** The selected span, or `null`. */
    public val value: String? get() = readValue()

    /** Selects [value] (reason [WaterfallValueReason.Imperative]); `false` when canceled. */
    public fun setValue(value: String?, reason: WaterfallValueReason = WaterfallValueReason.Imperative): Boolean = writeValue(value, reason)

    /** The expanded spans. */
    public val expanded: Set<String> get() = readExpanded().toSet()

    /** Sets the expanded spans. */
    public fun setExpanded(expanded: Set<String>, reason: WaterfallExpandedReason = WaterfallExpandedReason.Imperative): Boolean =
        writeExpanded(expanded.toList(), reason)

    /** Whether [value] is expanded. */
    public fun isExpanded(value: String): Boolean = value in readExpanded()

    /** Expands [value]. */
    public fun expand(value: String, reason: WaterfallExpandedReason = WaterfallExpandedReason.Imperative): Boolean = writeOne(value, true, reason)

    /** Collapses [value]. */
    public fun collapse(value: String, reason: WaterfallExpandedReason = WaterfallExpandedReason.Imperative): Boolean = writeOne(value, false, reason)

    /** Toggles [value]. */
    public fun toggle(value: String, reason: WaterfallExpandedReason = WaterfallExpandedReason.Imperative): Boolean =
        writeOne(value, !isExpanded(value), reason)

    /** Expands every span that has children. */
    public fun expandAll(): Boolean = writeExpanded(branches(), WaterfallExpandedReason.Imperative)

    /** Collapses every span. */
    public fun collapseAll(): Boolean = writeExpanded(emptyList(), WaterfallExpandedReason.Imperative)

    /** Expands the ancestors of [value] and focuses its row. */
    public fun reveal(value: String): Unit = revealRow(value)

    /** Focuses the row of [value], or the tab stop when `null`. */
    public fun focus(value: String? = null): Unit = focusRow(value)
}

/** The values of the rows the data keeps from agents: marked ones and everything under them. */
private fun hiddenRows(items: List<WaterfallItem>): Set<String> = buildSet {
    fun walk(list: List<WaterfallItem>, under: Boolean) {
        for (item in list) {
            val hidden = under || item.agentHidden
            if (hidden) add(item.value)
            item.children?.let { walk(it, hidden) }
        }
    }
    walk(items, false)
}

/** Creates the controller to pass to [Waterfall]. */
@Composable
public fun rememberWaterfallController(): Controller<WaterfallApi> = rememberController()

@Immutable
internal class WaterfallContext(
    val items: List<WaterfallItem>,
    val rows: List<WaterfallVisibleRow>,
    val range: WaterfallRange,
    val expanded: List<String>,
    val selected: String?,
    val cells: Int,
    val group: RovingGroup,
    val format: (Double) -> String,
    val barLabel: (WaterfallItem, Double, Double) -> String,
    val setExpanded: (String, Boolean, WaterfallExpandedReason, ChangeSource) -> Boolean,
    val select: (String, WaterfallValueReason, ChangeSource) -> Boolean,
    val position: PositionHolder,
    /** The rows the data keeps from agents. */
    val hidden: Set<String>,
)

internal class PositionHolder {
    var current: WaterfallPosition? by mutableStateOf(null)
}

/**
 * ui-sdk `Waterfall`: a WAI-ARIA treegrid of spans on a time axis (trace/timeline view). Spans nest ([WaterfallItem.children]),
 * start collapsed and show as rows ([WaterfallScope.WaterfallRows]); each row has a bar placed in the time window
 * ([range], default earliest start to latest end) and optionally more grid [cells] (the bar is always the last cell).
 *
 * Keyboard (one tab stop; Left/Right swap in RTL): Up/Down rows (keeping the cell); Right expands a span, then moves into the
 * cells; Left moves back, then collapses or goes to the parent; Home/End first/last row (first/last cell inside a row),
 * Ctrl/Cmd+Home/End first/last row keeping the cell; PageUp/PageDown 10 rows; Enter/Space select; typing focuses the next row
 * whose label starts with the text. `value` (selected span; `Controlled(null)` selects nothing) and `expanded` are
 * controlled or uncontrolled; callbacks run first and may `cancel()`. [onHighlight] runs when keyboard focus moves to a row.
 * Slot `waterfall`. `aria-rowcount`/`rowindex` for virtualised traces are left to the caller.
 * [render] draws the element of the waterfall instead ([PartRender]).
 *
 * For agents it declares the named actions `setValue(item)`, `setExpanded(item…)`, `expand(item)`, `collapse(item)`,
 * `expandAll` and `collapseAll`, each off until the app's policy lists it (`waterfall.expand`). An item is named by its
 * label or value and has to be a visible row; rows hidden from the agent stay expanded or collapsed. A canceled change refuses the action; changes report the `Imperative`
 * reason of their callback with `ChangeSource.Agent`. [WaterfallItem.agentHidden] keeps a span and everything under it
 * from agents, also inside a closed one.
 */
@Composable
public fun Waterfall(
    items: List<WaterfallItem>,
    modifier: Modifier = Modifier,
    range: WaterfallRange? = null,
    value: Controlled<String?>? = null,
    defaultValue: String? = null,
    onValueChange: ((String?, ChangeDetails<WaterfallValueReason>) -> Unit)? = null,
    expanded: Set<String>? = null,
    defaultExpanded: Set<String> = emptySet(),
    onExpandedChange: ((Set<String>, ChangeDetails<WaterfallExpandedReason>) -> Unit)? = null,
    onHighlight: ((String, Int) -> Unit)? = null,
    format: (Double) -> String = ::defaultWaterfallFormat,
    getBarLabel: ((WaterfallItem, Double, Double) -> String)? = null,
    cells: Int = 1,
    controller: Controller<WaterfallApi>? = null,
    render: PartRender<WaterfallState>? = null,
    content: @Composable WaterfallScope.(WaterfallState) -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val valueState = rememberOptionalControllable(value, defaultValue, onValueChange)
    val expandedState = rememberControllable(
        expanded?.toList(),
        defaultExpanded.toList(),
        onExpandedChange?.let { cb -> { keys: List<String>, details: ChangeDetails<WaterfallExpandedReason> -> cb(keys.toSet(), details) } },
    )
    expandedState.observedKey = "expanded"
    val effectiveRange = range ?: waterfallExtent(items)
    val rows = visibleWaterfallRows(items, expandedState.value)
    val highlightNow by rememberUpdatedState(onHighlight)
    val barLabel: (WaterfallItem, Double, Double) -> String = getBarLabel ?: { item, _, _ -> defaultWaterfallBarLabel(item, format) }
    val group = rememberRovingGroup(
        orientation = RovingOrientation.Vertical,
        loop = false,
        remember = true,
        preferredBy = { entries -> entries.firstOrNull { (it.value as? WaterfallPosition)?.cell == -1 } },
    )
    val position = remember { PositionHolder() }
    val typeahead = rememberTypeahead()
    val allItems = remember(items) {
        val out = ArrayList<WaterfallItem>()

        fun walk(list: List<WaterfallItem>) {
            for (item in list) {
                out += item
                item.children?.let { walk(it) }
            }
        }
        walk(items)
        out
    }
    fun branchValues(): List<String> = allItems.filter { !it.children.isNullOrEmpty() }.map { it.value }
    val hidden = remember(items) { hiddenRows(items) }

    val setExpanded: (String, Boolean, WaterfallExpandedReason, ChangeSource) -> Boolean = { v, open, reason, source ->
        val item = allItems.firstOrNull { it.value == v }
        val current = expandedState.value
        if (item == null || item.children.isNullOrEmpty() || (v in current) == open) {
            false
        } else {
            expandedState.change(if (open) current + v else current - v, reason, source)
        }
    }
    val select: (String, WaterfallValueReason, ChangeSource) -> Boolean = { v, reason, source ->
        valueState.change(Opt(v), reason, source)
    }
    val ctx = WaterfallContext(
        items, rows, effectiveRange, expandedState.value, valueState.value.value, cells.coerceAtLeast(1), group, format, barLabel,
        setExpanded, select, position, hidden,
    )

    fun focusPosition(target: WaterfallPosition, fromKeyboard: Boolean) {
        position.current = target
        val entry = group.registry.ordered().firstOrNull { it.value == target }
        group.focus(entry)
        if (fromKeyboard && target.cell == -1) {
            rows.firstOrNull { it.item.value == target.row }?.let { highlightNow?.invoke(it.item.value, it.index) }
        }
    }

    val api = remember(group, expandedState, valueState) {
        WaterfallApi(
            readValue = { valueState.value.value },
            writeValue = { value, reason -> valueState.change(Opt(value), reason) },
            readExpanded = { expandedState.value },
            writeExpanded = { expanded, reason -> expandedState.change(expanded, reason) },
            writeOne = { value, open, reason -> setExpanded(value, open, reason, ChangeSource.Programmatic) },
            branches = { branchValues() },
            revealRow = { value ->
                var parent = visibleParent(allItems, value)
                val open = expandedState.value.toMutableList()
                while (parent != null) {
                    if (parent !in open) open += parent
                    parent = visibleParent(allItems, parent)
                }
                if (open != expandedState.value) expandedState.change(open, WaterfallExpandedReason.Imperative)
                focusPosition(WaterfallPosition(value, -1), false)
            },
            focusRow = { value ->
                if (value == null) group.focus(null) else focusPosition(WaterfallPosition(value, -1), false)
            },
        )
    }
    controller?.AttachEffect(api)

    val scope = remember(api, ctx.rows, ctx.range, ctx.expanded, ctx.selected, ctx.cells, group) { WaterfallScope(api, ctx) }
    val rootState = WaterfallState(effectiveRange, valueState.value.value, expandedState.value.toSet())
    // A waterfall has no disabled or read-only state.
    val gate = rememberAgentActionGate(disabled = false, readOnly = false)
    val actions = waterfallActions(gate, group, items, hidden, valueState, expandedState, ::branchValues)
    PartElement(
        render,
        rootState,
        library = modifier,
        wiring = Modifier
            .uiSlot("waterfall")
            .agentActions(actions)
            .onPreviewNav { e ->
                val from = position.current?.takeIf { p -> rows.any { it.item.value == p.row } }
                    ?: group.handle.tabStop?.let { token -> group.registry.entryOf(token)?.value as? WaterfallPosition }
                    ?: rows.firstOrNull()?.let { WaterfallPosition(it.item.value, -1) }
                if (from == null) return@onPreviewNav false
                if (e.isTypedCharacter && !e.primary && typeahead.accepts(e.codePoint, e.ctrl, e.meta, e.alt)) {
                    val labels = rows.map { it.item.label }
                    val current = rows.indexOfFirst { it.item.value == from.row }
                    val index = typeahead.type(e.codePoint, labels, current)
                    if (index >= 0) focusPosition(WaterfallPosition(rows[index].item.value, -1), true)
                    return@onPreviewNav true
                }
                if (e.key == NavKey.Escape || e.key == NavKey.Tab) return@onPreviewNav false
                val result = waterfallKey(e, from, rows, expandedState.value, ctx.cells, rtl)
                if (!result.handled) return@onPreviewNav false
                result.expand?.let { val _ = setExpanded(it, true, WaterfallExpandedReason.ListNavigation, ChangeSource.Keyboard) }
                result.collapse?.let { val _ = setExpanded(it, false, WaterfallExpandedReason.ListNavigation, ChangeSource.Keyboard) }
                result.select?.let { val _ = select(it, WaterfallValueReason.ItemPress, ChangeSource.Keyboard) }
                result.focus?.let { if (it != from || position.current == null) focusPosition(it, true) }
                true
            },
        content = { scope.content(rootState) },
    ) { element, inner -> Column(element) { inner() } }
}

/** The named actions of a waterfall. Items are named among the visible rows, which is what a person can reach. */
private fun waterfallActions(
    gate: AgentActionGate,
    component: RovingGroup,
    items: List<WaterfallItem>,
    hiddenByData: Set<String>,
    value: ControllableState<Opt<String>, WaterfallValueReason>,
    expanded: ControllableState<List<String>, WaterfallExpandedReason>,
    branches: () -> List<String>,
): List<AgentAction> {
    fun rows(): Map<String, WaterfallItem> = visibleWaterfallRows(items, expanded.value).associate { it.item.value to it.item }

    fun branch(key: String): Boolean = !rows()[key]?.children.isNullOrEmpty()

    fun expand(next: List<String>): String? =
        if (next.toSet() == expanded.value.toSet()) null else expanded.agentRequest(next, WaterfallExpandedReason.Imperative)

    /** Hidden from the agent: the action leaves the row as it is. */
    fun hidden(key: String): Boolean = key in hiddenByData || agentHides(component, key)

    fun row(value: String, run: (String) -> String?): String? = withAgentItem(value, rows().keys, ::hidden, run)

    return listOf(
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            row(values.single()) { key ->
                agentChange(isThere = value.value.value == key) {
                    value.change(Opt(key), WaterfallValueReason.Imperative, ChangeSource.Agent)
                }
            }
        },
        gate.action("setExpanded", AgentArg("item", item = true, rest = true)) { values ->
            val shown = rows().keys
            withAgentItems(values, shown, ::hidden, multiple = true) { chosen ->
                val kept = expanded.value.filter { it !in shown || hidden(it) }
                if (chosen.all(::branch)) expand((chosen + kept).distinct()) else AgentRefusal.UNAVAILABLE
            }
        },
        gate.action("expand", AgentArg("item", item = true)) { values ->
            row(values.single()) { key -> if (branch(key)) expand((expanded.value + key).distinct()) else AgentRefusal.UNAVAILABLE }
        },
        gate.action("collapse", AgentArg("item", item = true)) { values ->
            row(values.single()) { key -> if (branch(key)) expand(expanded.value - key) else AgentRefusal.UNAVAILABLE }
        },
        // Not `allItems`: the rows of closed branches are not composed, so a bridge cannot list them, and nothing is chosen.
        gate.action("expandAll", unnamedItems = true) { expand((expanded.value + branches().filterNot(::hidden)).distinct()) },
        gate.action("collapseAll") { expand(expanded.value.filter(::hidden)) },
    )
}

private fun visibleParent(all: List<WaterfallItem>, value: String): String? =
    all.firstOrNull { p -> p.children?.any { it.value == value } == true }?.value

/**
 * Places an element at [start]..[start]+[size] percent of the parent's width (mirrored in RTL) — the span of a waterfall
 * bar. The element takes no horizontal layout space.
 */
public fun Modifier.waterfallSpan(start: Double, size: Double): Modifier = layout { measurable, constraints ->
    val total = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
    val width = (total * size / 100.0).roundToInt().coerceAtLeast(0)
    val x = (total * start / 100.0).roundToInt()
    val p = measurable.measure(Constraints(minWidth = width, maxWidth = width, minHeight = constraints.minHeight, maxHeight = constraints.maxHeight))
    layout(total, p.height) {
        val place = if (layoutDirection == LayoutDirection.Rtl) total - x - width else x
        p.place(place, 0)
    }
}

/** Parts of a [Waterfall]. */
@UiPartScope
public class WaterfallScope internal constructor(
    /** The controller API of this waterfall, for parts of your own. */
    public val api: WaterfallApi,
    private val ctx: WaterfallContext,
) {
    /** The visible rows (ui-sdk `visibleWaterfallRows`). */
    public val rows: List<WaterfallVisibleRow> get() = ctx.rows

    /**
     * The header row (`waterfall-header-row`). [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallHeaderRow(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("waterfall-header-row"), content = content) { element, inner ->
            Row(element) { inner() }
        }
    }

    /**
     * A header cell (`waterfall-column-header`). [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallColumnHeader(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("waterfall-column-header"), content = content)
    }

    /**
     * The time axis (`waterfall-axis`): [content] receives ticks at round times, at most [maxTicks]. Hidden from accessibility.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallAxis(
        modifier: Modifier = Modifier,
        maxTicks: Int = 6,
        render: PartRender<List<WaterfallTickData>>? = null,
        content: @Composable (List<WaterfallTickData>) -> Unit,
    ) {
        val ticks = remember(ctx.range, maxTicks, ctx.format) { waterfallTicks(ctx.range, maxTicks, ctx.format) }
        PartElement(
            render,
            ticks,
            library = modifier,
            wiring = Modifier.uiSlot("waterfall-axis").hideSubtreeFromAccessibility(),
            content = { content(ticks) },
        )
    }

    /**
     * A tick (`waterfall-tick`) at [time] ms; [content] receives its label and position. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallTick(
        time: Double,
        modifier: Modifier = Modifier,
        render: PartRender<WaterfallTickData>? = null,
        content: @Composable (WaterfallTickData) -> Unit = {},
    ) {
        val data = WaterfallTickData(time, ctx.format(time), waterfallPosition(time, ctx.range), time < ctx.range.start || time > ctx.range.end)
        PartElement(render, data, library = modifier, wiring = Modifier.uiSlot("waterfall-tick"), content = { content(data) })
    }

    /**
     * A mark (`waterfall-mark`) for a moment across all rows; `outside` marks do not show on the axis.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallMark(
        time: Double,
        modifier: Modifier = Modifier,
        render: PartRender<WaterfallTickData>? = null,
        content: @Composable (WaterfallTickData) -> Unit = {},
    ) {
        val data = WaterfallTickData(time, ctx.format(time), waterfallPosition(time, ctx.range), time < ctx.range.start || time > ctx.range.end)
        PartElement(render, data, library = modifier, wiring = Modifier.uiSlot("waterfall-mark"), content = { content(data) })
    }

    /** Renders every visible row as a [WaterfallRow]; [rowModifier] styles each row from its item. */
    @Composable
    public fun WaterfallRows(
        rowModifier: (WaterfallVisibleRow) -> Modifier = { Modifier },
        content: @Composable WaterfallRowScope.(WaterfallRowState) -> Unit,
    ) {
        ctx.rows.forEach { row -> key(row.item.value) { WaterfallRow(row.item.value, rowModifier(row), content = content) } }
    }

    /**
     * One row (`waterfall-row`) of the visible span [value]. The row is the focus target of its position in the treegrid;
     * a press selects it. [content] lays out the header, indicator, cells and bar.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallRow(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<WaterfallRowState>? = null,
        content: @Composable WaterfallRowScope.(WaterfallRowState) -> Unit,
    ) {
        val c = ctx
        val row = c.rows.firstOrNull { it.item.value == value } ?: return
        val item = row.item
        val branch = !item.children.isNullOrEmpty()
        val open = branch && value in c.expanded
        val selected = c.selected == value
        val interaction = rememberInteractionState(selected = selected)
        val strings = LocalScreenReaderStrings.current
        val bar = waterfallBar(item, c.range)
        val label = c.barLabel(item, item.start, item.duration)
        val state = WaterfallRowState(value, item.label, open, selected, branch, row.level, row.index, bar, label, interaction.value)
        val entry = rememberEntry(WaterfallPosition(value, -1))
        val scope = remember(api, c, value) { WaterfallRowScope(api, c, value, row.level) }
        scope.state = state
        PartElement(
            render,
            state,
            library = if (value in c.hidden) modifier.agentHidden() else modifier,
            wiring = Modifier
                .uiSlot("waterfall-row")
                .agentPart(name = item.label, value = agentItemValue(value))
                .agentOption(c.group, value)
                .semantics {
                    this.selected = selected
                    collectionItemInfo = CollectionItemInfo(rowIndex = row.index, rowSpan = 1, columnIndex = row.level - 1, columnSpan = 1)
                    if (branch) {
                        expandedStateText((if (open) strings.expanded else strings.collapsed).lowercase())
                        if (open) collapse { c.setExpanded(value, false, WaterfallExpandedReason.TriggerPress, ChangeSource.Virtual) } else expand { c.setExpanded(value, true, WaterfallExpandedReason.TriggerPress, ChangeSource.Virtual) }
                    }
                }
                .pressable(enabled = true, enter = false, space = false) { source ->
                    val _ = c.select(value, WaterfallValueReason.ItemPress, source)
                }
                .interactionTracking(interaction, focusable = false)
                .rovingItem(c.group, entry, onFocus = {
                    if (c.position.current?.row != value) c.position.current = WaterfallPosition(value, -1)
                }),
            content = { scope.content(state) },
        ) { element, inner -> Row(element) { inner() } }
    }
}

/** Parts of a [WaterfallScope.WaterfallRow]. */
@UiPartScope
public class WaterfallRowScope internal constructor(
    /** The controller API of the waterfall this row is in, for parts of your own. */
    public val api: WaterfallApi,
    private val ctx: WaterfallContext,
    private val value: String,
    private val level: Int,
) {
    internal var state: WaterfallRowState? = null

    /**
     * The row name cell (`waterfall-row-header`). [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallRowHeader(
        modifier: Modifier = Modifier,
        render: PartRender<WaterfallRowState>? = null,
        content: @Composable (WaterfallRowState) -> Unit,
    ) {
        val current = state!!
        PartElement(render, current, library = modifier, wiring = Modifier.uiSlot("waterfall-row-header"), content = { content(current) })
    }

    /**
     * The expand/collapse control of a span with children (`waterfall-indicator`); a press toggles without selecting.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallIndicator(
        modifier: Modifier = Modifier,
        render: PartRender<WaterfallRowState>? = null,
        content: @Composable (WaterfallRowState) -> Unit,
    ) {
        val c = ctx
        val s = state!!
        PartElement(
            render,
            s,
            library = modifier,
            wiring = Modifier
                .uiSlot("waterfall-indicator")
                .semantics {
                    onClick {
                        val _ = c.setExpanded(value, !s.expanded, WaterfallExpandedReason.TriggerPress, ChangeSource.Virtual)
                        true
                    }
                }
                .pointerInput(value, s.expanded) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                        up.consume()
                        val _ = c.setExpanded(value, !s.expanded, WaterfallExpandedReason.TriggerPress, ChangeSource.Mouse)
                    }
                },
            content = { content(s) },
        )
    }

    /**
     * A grid cell (`waterfall-cell`) at [index] (0-based, before the bar): a focus target of the treegrid.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallCell(
        modifier: Modifier = Modifier,
        index: Int = 0,
        render: PartRender<WaterfallRowState>? = null,
        content: @Composable (WaterfallRowState) -> Unit,
    ) {
        Cell("waterfall-cell", modifier, index, null, render, content)
    }

    /**
     * The timeline cell (`waterfall-bar`), always the last grid cell. [content] receives the span's position (percent of the
     * window) in the state: place the visible bar with [waterfallSpan]. Its accessible label gives start and duration.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun WaterfallBar(
        modifier: Modifier = Modifier,
        render: PartRender<WaterfallRowState>? = null,
        content: @Composable (WaterfallRowState) -> Unit,
    ) {
        Cell("waterfall-bar", modifier, ctx.cells - 1, state!!.barLabel, render, content)
    }

    @Composable
    private fun Cell(
        slot: String,
        modifier: Modifier,
        index: Int,
        label: String?,
        render: PartRender<WaterfallRowState>?,
        content: @Composable (WaterfallRowState) -> Unit,
    ) {
        val c = ctx
        val s = state!!
        val entry = rememberEntry(WaterfallPosition(value, index))
        PartElement(
            render,
            s,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .semantics { if (label != null) contentDescription = label }
                .rovingItem(c.group, entry, onFocus = { c.position.current = WaterfallPosition(value, index) }),
            content = { content(s) },
        )
    }
}
