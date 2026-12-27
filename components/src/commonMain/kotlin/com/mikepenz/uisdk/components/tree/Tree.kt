package com.mikepenz.uisdk.components.tree

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.agentReplacement
import com.mikepenz.uisdk.components.common.asKeys
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.popup.popupExpanded
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.AgentLazyRow
import com.mikepenz.uisdk.compose.semantics.AgentRowContent
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentDataMarks
import com.mikepenz.uisdk.compose.semantics.agentMarked
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentRow
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.compose.tree.TreeAnnouncement
import com.mikepenz.uisdk.compose.tree.TreeHandle
import com.mikepenz.uisdk.compose.tree.rememberTree
import com.mikepenz.uisdk.compose.tree.tree
import com.mikepenz.uisdk.compose.tree.treeItem
import com.mikepenz.uisdk.compose.tree.treeItemCheckbox
import com.mikepenz.uisdk.compose.tree.treeItemIndicator
import com.mikepenz.uisdk.compose.typeahead.rememberTypeahead
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.tree.TreeActivation
import com.mikepenz.uisdk.core.tree.TreeCheckStrategy
import com.mikepenz.uisdk.core.tree.TreeCheckedReason
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeCollection
import com.mikepenz.uisdk.core.tree.TreeExpandedReason
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeRow
import com.mikepenz.uisdk.core.tree.TreeSelectionMode
import com.mikepenz.uisdk.core.tree.toggleTreeChecked
import com.mikepenz.uisdk.core.tree.treeCheckedStates

/** State of the [Tree] root. */
@Immutable
public data class TreeRootState(val mode: TreeSelectionMode, val checkable: Boolean, val disabled: Boolean)

/** State of a tree item and its label, indicator and checkbox (ui-sdk item state); [level] is 1 at the top. */
@Immutable
public data class TreeItemState(
    val value: String,
    val label: String,
    val expanded: Boolean,
    val selected: Boolean,
    val checked: TreeCheckedState,
    val disabled: Boolean,
    val branch: Boolean,
    val level: Int,
    val current: Boolean,
    val interaction: InteractionState,
    /** The children are being loaded (`data-loading`). */
    val loading: Boolean = false,
    /** Loading the children failed; expanding again retries (`data-failed`). */
    val failed: Boolean = false,
    /** The item's `onAction` is still running (`data-pending`). */
    val pending: Boolean = false,
)

/** Imperative API of a tree (ui-sdk `createTreeController`); write methods return `false` when canceled or unchanged. */
public class TreeApi internal constructor(private val tree: TreeHandle) {
    /** Expanded branch values. */
    public val expanded: Set<String> get() = tree.state.expandedKeys().toSet()

    /** Whether [value] is expanded. */
    public fun isExpanded(value: String): Boolean = tree.isExpanded(value)

    /** Expands [value]. */
    public fun expand(value: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean = tree.expand(value, reason)

    /** Collapses [value]. */
    public fun collapse(value: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean = tree.collapse(value, reason)

    /** Toggles [value]. */
    public fun toggle(value: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean =
        if (tree.isExpanded(value)) collapse(value, reason) else expand(value, reason)

    /** Expands every branch. */
    public fun expandAll(): Boolean = tree.state.expandAll()

    /** Collapses every branch. */
    public fun collapseAll(): Boolean = tree.state.collapseAll()

    /** Replaces the expanded branches. */
    public fun setExpanded(values: Collection<String>, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean =
        tree.setExpanded(values, reason)

    /** Selected values. */
    public val value: Set<String> get() = tree.state.selection.selected.toSet()

    /** Replaces the selection. */
    public fun setValue(value: Set<String>, reason: SelectionReason = SelectionReason.Imperative): Boolean =
        tree.setSelected(value.toList(), reason)

    /** Checked values (shaped by the check strategy). */
    public val checked: Set<String> get() = tree.state.checkedKeys().toSet()

    /** Tri-state of the checkbox of [value]. */
    public fun checkedState(value: String): TreeCheckedState = tree.checkedState(value)

    /** Replaces the checked values of a checkable tree. */
    public fun setChecked(values: Collection<String>, reason: TreeCheckedReason = TreeCheckedReason.Imperative): Boolean =
        tree.setChecked(values, reason)

    /** Expands the ancestors of [value] and focuses it. */
    public fun reveal(value: String): Unit = tree.reveal(value)

    /** Focuses [value], or the tab-stop item when `null`. */
    public fun focus(value: String? = null) {
        val target = value ?: tree.tabStop
        if (target != null) tree.focus(target)
    }
}

/** Creates the controller to pass to [Tree]. */
@Composable
public fun rememberTreeController(): Controller<TreeApi> = rememberController()

/** [listState] holds the scroll state of the composed [TreeScope.TreeItems], for moves to rows that are not composed. */
internal class TreeContext(val handle: TreeHandle, val rows: List<TreeRow>, val current: String?, val listState: Array<LazyListState?>, val pinnedAt: PinnableContainer?)

/**
 * ui-sdk `Tree`: a WAI-ARIA tree over nested [items] with one tab stop (the current item, else the selected one, else the
 * first), arrows (Right expands/enters, Left collapses/goes to the parent, swapped in RTL), Home/End, `*`, Alt+arrows to
 * expand/collapse a subtree, Enter (select + `onAction`), Space (check if [checkable], else select), Shift+arrows and
 * Ctrl/Cmd+A in a [MultiTree] and typeahead on labels. State is controlled (`expanded`/`value`/`checked`) or uncontrolled
 * (`default*`); every change callback runs first and may `cancel()`. This function selects one item ([MultiTree] several; `selectable = false` none). Selection follows focus with
 * [TreeActivation.Automatic]. Slot `tree`.
 *
 * Rows are the visible items in a flat list (ui-sdk `visibleTreeRows`): render them with [TreeScope.TreeItems] or
 * [TreeScope.TreeItem]. `keepMounted` and `hiddenUntilFound` are not offered: collapsed rows are simply not composed.
 *
 * With [loadChildren] a branch given an empty `children` list loads them on first expand: update [items] inside it; the
 * item is [TreeItemState.loading] until it returns and [TreeItemState.failed] if it throws. A suspending [onAction] keeps the item
 * [TreeItemState.pending] while it runs. Loading, failure and [pendingAnnouncement] are spoken through the nearest
 * `AnnouncerHost`; [announcement] rewords them (and may word expand and collapse).
 * [render] draws the element of the tree instead ([PartRender]).
 *
 * For agents it declares the named actions `setExpanded(item…)`, `expand(item)`, `collapse(item)`, `expandAll`,
 * `collapseAll`, `setValue(item…)` and `setChecked(item…)`, each off until the app's policy lists it (`tree.expand`). An
 * item is named by its label or value and has to be a visible row. They do no more than a person could: nothing while
 * the tree is disabled, one selected item outside a [MultiTree], checks only where [checkable], and disabled items stay
 * expanded, selected and checked as they are, as do those that are hidden from the agent (a hidden checkbox keeps the
 * check of its item). `setChecked` checks the named items, a branch with what is under it, and
 * unchecks every other. A canceled change refuses the action; changes report the `Imperative` reason of their callback
 * with `ChangeSource.Agent`. [TreeItemData.agentHidden] keeps an item and everything under it from agents, also inside a
 * closed branch; a mark on a row's `modifier` holds only while that row is composed.
 */
@Composable
public fun Tree(
    items: List<TreeItemData>,
    modifier: Modifier = Modifier,
    value: Controlled<String?>? = null,
    defaultValue: String? = null,
    onValueChange: ((String?, ChangeDetails<SelectionReason>) -> Unit)? = null,
    expanded: Set<String>? = null,
    defaultExpanded: Set<String> = emptySet(),
    onExpandedChange: ((Set<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    selectable: Boolean = true,
    activation: TreeActivation = TreeActivation.Automatic,
    expandOnPress: Boolean = true,
    checkable: Boolean = false,
    checked: Set<String>? = null,
    defaultChecked: Set<String> = emptySet(),
    onCheckedChange: ((Set<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    current: String? = null,
    disabled: Boolean = false,
    focusableWhenDisabled: Boolean = true,
    onAction: (suspend (value: String) -> Unit)? = null,
    controller: Controller<TreeApi>? = null,
    loadChildren: (suspend (value: String) -> Unit)? = null,
    pendingAnnouncement: String = "",
    announcement: ((TreeAnnouncement) -> String?)? = null,
    onHighlight: ((value: String, index: Int) -> Unit)? = null,
    render: PartRender<TreeRootState>? = null,
    content: @Composable TreeScope.(TreeRootState) -> Unit,
) {
    TreeImpl(
        items = items,
        modifier = modifier,
        value = value.asKeys(),
        defaultValue = listOfNotNull(defaultValue),
        onValueChange = onValueChange?.let { cb -> { keys, details -> cb(keys.firstOrNull(), details) } },
        expanded = expanded,
        defaultExpanded = defaultExpanded,
        onExpandedChange = onExpandedChange?.let { cb -> { keys, details -> cb(keys.toSet(), details) } },
        mode = if (selectable) TreeSelectionMode.Single else TreeSelectionMode.None,
        activation = activation,
        expandOnPress = expandOnPress,
        checkable = checkable,
        checked = checked,
        defaultChecked = defaultChecked,
        onCheckedChange = onCheckedChange?.let { cb -> { keys, details -> cb(keys.toSet(), details) } },
        checkStrategy = checkStrategy,
        current = current,
        disabled = disabled,
        focusableWhenDisabled = focusableWhenDisabled,
        onAction = onAction,
        controller = controller,
        loadChildren = loadChildren,
        pendingAnnouncement = pendingAnnouncement,
        announcement = announcement,
        onHighlight = onHighlight,
        render = render,
        content = content,
    )
}

/** A [Tree] that selects any number of items; the other parameters are the ones [Tree] documents. */
@Composable
public fun MultiTree(
    items: List<TreeItemData>,
    modifier: Modifier = Modifier,
    value: Set<String>? = null,
    defaultValue: Set<String> = emptySet(),
    onValueChange: ((Set<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    expanded: Set<String>? = null,
    defaultExpanded: Set<String> = emptySet(),
    onExpandedChange: ((Set<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    expandOnPress: Boolean = true,
    checkable: Boolean = false,
    checked: Set<String>? = null,
    defaultChecked: Set<String> = emptySet(),
    onCheckedChange: ((Set<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    current: String? = null,
    disabled: Boolean = false,
    focusableWhenDisabled: Boolean = true,
    onAction: (suspend (value: String) -> Unit)? = null,
    controller: Controller<TreeApi>? = null,
    loadChildren: (suspend (value: String) -> Unit)? = null,
    pendingAnnouncement: String = "",
    announcement: ((TreeAnnouncement) -> String?)? = null,
    onHighlight: ((value: String, index: Int) -> Unit)? = null,
    render: PartRender<TreeRootState>? = null,
    content: @Composable TreeScope.(TreeRootState) -> Unit,
) {
    TreeImpl(
        items = items,
        modifier = modifier,
        value = value?.toList(),
        defaultValue = defaultValue.toList(),
        onValueChange = onValueChange?.let { cb -> { keys, details -> cb(keys.toSet(), details) } },
        expanded = expanded,
        defaultExpanded = defaultExpanded,
        onExpandedChange = onExpandedChange?.let { cb -> { keys, details -> cb(keys.toSet(), details) } },
        mode = TreeSelectionMode.Multiple,
        activation = TreeActivation.Automatic,
        expandOnPress = expandOnPress,
        checkable = checkable,
        checked = checked,
        defaultChecked = defaultChecked,
        onCheckedChange = onCheckedChange?.let { cb -> { keys, details -> cb(keys.toSet(), details) } },
        checkStrategy = checkStrategy,
        current = current,
        disabled = disabled,
        focusableWhenDisabled = focusableWhenDisabled,
        onAction = onAction,
        controller = controller,
        loadChildren = loadChildren,
        pendingAnnouncement = pendingAnnouncement,
        announcement = announcement,
        onHighlight = onHighlight,
        render = render,
        content = content,
    )
}

@Composable
private fun TreeImpl(
    items: List<TreeItemData>,
    modifier: Modifier = Modifier,
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    expanded: Collection<String>? = null,
    defaultExpanded: Collection<String> = emptyList(),
    onExpandedChange: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    mode: TreeSelectionMode,
    activation: TreeActivation = TreeActivation.Automatic,
    expandOnPress: Boolean = true,
    checkable: Boolean = false,
    checked: Collection<String>? = null,
    defaultChecked: Collection<String> = emptyList(),
    onCheckedChange: ((List<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    current: String? = null,
    disabled: Boolean = false,
    focusableWhenDisabled: Boolean = true,
    onAction: (suspend (value: String) -> Unit)? = null,
    controller: Controller<TreeApi>? = null,
    loadChildren: (suspend (value: String) -> Unit)? = null,
    pendingAnnouncement: String = "",
    announcement: ((TreeAnnouncement) -> String?)? = null,
    onHighlight: ((value: String, index: Int) -> Unit)? = null,
    render: PartRender<TreeRootState>? = null,
    content: @Composable TreeScope.(TreeRootState) -> Unit,
) {
    val typeahead = rememberTypeahead()
    lateinit var self: TreeHandle
    val listState = remember { arrayOfNulls<LazyListState>(1) }
    val tree = rememberTree(
        items = items,
        mode = mode,
        activation = activation,
        expandOnPress = expandOnPress,
        checkable = checkable,
        checkStrategy = checkStrategy,
        disabled = disabled,
        focusableWhenDisabled = focusableWhenDisabled,
        expanded = expanded,
        defaultExpanded = defaultExpanded,
        onExpandedChange = onExpandedChange,
        value = value,
        defaultValue = defaultValue,
        onValueChange = onValueChange,
        checked = checked,
        defaultChecked = defaultChecked,
        onCheckedChange = onCheckedChange,
        current = current,
        onAction = onAction,
        loadChildren = loadChildren,
        pendingAnnouncement = pendingAnnouncement,
        announcement = announcement,
        onHighlight = onHighlight,
        reveal = { index -> listState[0]?.scrollIntoView(index) },
        typeahead = { e, keys, from ->
            if (!typeahead.accepts(e.codePoint, e.ctrl, e.meta, e.alt)) {
                null
            } else {
                val collection = self.state.collection
                val index = typeahead.type(e.codePoint, keys.map { collection.item(it)?.label.orEmpty() }, keys.indexOf(from))
                keys.getOrNull(index)
            }
        },
    )
    self = tree
    val api = remember(tree) {
        TreeApi(tree)
    }
    controller?.AttachEffect(api)
    val gate = rememberAgentActionGate(disabled = disabled, readOnly = false)
    val actions = treeActions(gate, tree, mode, checkable, checkStrategy)
    val rows = tree.rows()
    val ctx = TreeContext(tree, rows, current, listState, LocalPinnableContainer.current)
    val scope = remember(api, tree, rows, current) { TreeScope(api, ctx) }
    val rootState = TreeRootState(mode, checkable, disabled)
    PartElement(
        render,
        rootState,
        library = modifier,
        wiring = Modifier.uiSlot("tree").agentActions(actions).agentMarked { tree.agentMarkedRows() }.uiRole(UiRole.Tree).tree(tree),
        content = { scope.content(rootState) },
    ) { element, inner -> Column(element) { inner() } }
}

/** Whether the data keeps the item [key] from agents: it or a branch it is in is `agentHidden`. */
private fun TreeCollection<TreeItemData>.hidesFromAgent(key: String): Boolean =
    item(key)?.agentHidden == true || ancestors(key).any { item(it)?.agentHidden == true }

private fun TreeCollection<TreeItemData>.secretToAgent(key: String): Boolean =
    item(key)?.agentSecret == true || ancestors(key).any { item(it)?.agentSecret == true }

/** Why changing [key] needs approval: its own reason, else that of the nearest branch it is in. */
private fun TreeCollection<TreeItemData>.agentReason(key: String): String? =
    item(key)?.agentConfirm ?: ancestors(key).asReversed().firstNotNullOfOrNull { item(it)?.agentConfirm }

/**
 * The rows the data marks secret or confirm, those of closed branches included, so that the bridge asks before an action
 * changes one and offers none where one is secret.
 */
private fun TreeHandle.agentMarkedRows(): List<AgentItem> {
    val collection = state.collection
    val keys = collection.keys().filter { collection.secretToAgent(it) || collection.agentReason(it) != null }
    if (keys.isEmpty()) return emptyList()
    val checked = treeCheckedStates(collection, state.checkedKeys())
    return keys.map { key ->
        val holds = isSelected(key) || isBranch(key) && isExpanded(key) || checked(key) != TreeCheckedState.Unchecked
        AgentItem(
            key,
            collection.item(key)?.label.orEmpty(),
            selected = holds,
            path = collection.ancestors(key),
            confirm = collection.agentReason(key),
            secret = collection.secretToAgent(key),
        )
    }
}

/** The key of the checkbox of the item [value], told apart from the item itself. */
private data class CheckboxOf(val value: String)

/**
 * The named actions of a tree. Items are named among the visible rows, which is what a person can reach; what an action
 * replaces keeps what a person could not have changed.
 */
private fun treeActions(
    gate: AgentActionGate,
    tree: TreeHandle,
    mode: TreeSelectionMode,
    checkable: Boolean,
    strategy: TreeCheckStrategy,
): List<AgentAction> {
    val state = tree.state

    /** Disabled, or hidden from the agent: the action leaves the row as it is. */
    fun fixed(key: String): Boolean = tree.isDisabled(key) || state.collection.hidesFromAgent(key) || agentHides(tree, key)

    /** The same for its checked state, which a hidden checkbox keeps as well. */
    fun checkFixed(key: String): Boolean = fixed(key) || agentHides(tree, CheckboxOf(key))

    fun visible(values: List<String>, multiple: Boolean, run: (List<String>) -> String?): String? =
        withAgentItems(values, state.visibleKeys(), ::fixed, multiple, run)

    fun branch(value: String, run: (String) -> String?): String? =
        withAgentItem(value, state.visibleKeys(), ::fixed) { key -> if (tree.isBranch(key)) run(key) else AgentRefusal.UNAVAILABLE }

    fun expanded(next: List<String>): String? =
        agentChange(isThere = next.toSet() == state.expandedKeys().toSet()) { tree.setExpanded(next, TreeExpandedReason.Imperative) }

    fun select(values: List<String>): String? = if (mode == TreeSelectionMode.None) {
        AgentRefusal.UNAVAILABLE
    } else {
        visible(values, mode == TreeSelectionMode.Multiple) { chosen ->
            val selected = state.selection.selected
            val next = if (mode == TreeSelectionMode.Multiple) agentReplacement(selected, chosen, ::fixed) else chosen
            // Only several selected items can all be deselected by hand.
            if (mode != TreeSelectionMode.Multiple && next.isEmpty() && selected.isNotEmpty()) {
                AgentRefusal.UNAVAILABLE
            } else {
                agentChange(isThere = next.toSet() == selected.toSet()) { tree.setSelected(next, SelectionReason.Imperative) }
            }
        }
    }

    /** What is checked once every box a person can clear is cleared and [keys] are pressed. */
    fun checks(keys: List<String>): List<String> {
        val collection = state.collection
        val enabled: (String) -> Boolean = { !checkFixed(it) }

        fun press(checked: List<String>, key: String): List<String> = toggleTreeChecked(collection, checked, key, strategy, enabled)

        /** The leaves [checked] stands for: what two values of different [strategy] encodings are compared by. */
        fun leaves(checked: List<String>): Set<String> {
            val of = treeCheckedStates(collection, checked)
            return collection.keys().filter { collection.children(it).isEmpty() && of(it) == TreeCheckedState.Checked }.toSet()
        }

        var next = state.checkedKeys()
        if (strategy == TreeCheckStrategy.Independent) return agentReplacement(next, keys, ::checkFixed)
        collection.children(null).forEach { root ->
            // A press checks what is left of a branch first and clears it when there is nothing left.
            val once = press(next, root)
            next = if (leaves(next).containsAll(leaves(once))) once else press(once, root)
        }
        keys.forEach { key ->
            val pressed = press(next, key)
            if (leaves(pressed).containsAll(leaves(next))) next = pressed
        }
        return next
    }

    return listOf(
        gate.action("setExpanded", AgentArg("item", item = true, rest = true)) { values ->
            visible(values, multiple = true) { chosen ->
                if (!chosen.all(tree::isBranch)) {
                    AgentRefusal.UNAVAILABLE
                } else {
                    val shown = state.visibleKeys().toSet()
                    expanded((chosen + state.expandedKeys().filter { it !in shown || fixed(it) }).distinct())
                }
            }
        },
        gate.action("expand", AgentArg("item", item = true)) { values ->
            branch(values.single()) { key -> agentChange(tree.isExpanded(key)) { tree.expand(key, TreeExpandedReason.Imperative) } }
        },
        gate.action("collapse", AgentArg("item", item = true)) { values ->
            branch(values.single()) { key -> agentChange(!tree.isExpanded(key)) { tree.collapse(key, TreeExpandedReason.Imperative) } }
        },
        // Not `allItems`: the rows of closed branches are not composed, so a bridge cannot list them, and nothing is chosen.
        gate.action("expandAll") {
            val branches = state.collection.keys().filter { tree.isBranch(it) && !fixed(it) }
            expanded((state.expandedKeys() + branches).distinct())
        },
        gate.action("collapseAll") { expanded(state.expandedKeys().filter(::fixed)) },
        gate.action("setValue", AgentArg("item", item = true, rest = true)) { values -> select(values) },
        gate.action("setChecked", AgentArg("item", item = true, rest = true)) { values ->
            if (!checkable) {
                AgentRefusal.UNAVAILABLE
            } else {
                withAgentItems(values, state.visibleKeys(), ::checkFixed, multiple = true) { chosen ->
                    val next = checks(chosen)
                    agentChange(isThere = next.toSet() == state.checkedKeys().toSet()) {
                        tree.setChecked(next, TreeCheckedReason.Imperative)
                    }
                }
            }
        },
    )
}

/** Parts of a [Tree]. */
@UiPartScope
public class TreeScope internal constructor(
    /** The controller API of this tree, for parts of your own. */
    public val api: TreeApi,
    private val ctx: TreeContext,
) {
    /** The visible rows (ui-sdk `visibleTreeRows`). */
    public val rows: List<TreeRow> get() = ctx.rows

    /**
     * Renders the visible rows as [TreeItem]s in a `LazyColumn`: only the rows on screen are composed, and keyboard
     * focus and [TreeApi.focus] scroll to rows that are not. [content] builds the row from its label/indicator/checkbox
     * parts. Its height follows the rows up to what there is room for, so bound it, and give it a width where rows
     * differ. [state] is its scroll state and [cacheWindow] says what stays composed beyond what is visible.
     */
    @Composable
    public fun TreeItems(
        modifier: Modifier = Modifier,
        state: LazyListState = rememberLazyListState(),
        cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
        content: @Composable TreeItemScope.(TreeItemState) -> Unit,
    ) {
        SideEffect { ctx.listState[0] = state }
        val rows = ctx.rows
        LazyColumn(modifier, state = state, cacheWindow = cacheWindow) {
            items(count = rows.size, key = { rows[it].item.value }) {
                AgentLazyRow { TreeItem(rows[it].item.value, content = content) }
            }
        }
    }

    /**
     * One item (`tree-item`) of the visible rows, identified by its [value]. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TreeItem(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<TreeItemState>? = null,
        content: @Composable TreeItemScope.(TreeItemState) -> Unit,
    ) {
        val c = ctx.handle
        val collection = c.state.collection
        val item = collection.item(value)
        val interaction = rememberInteractionState(disabled = !c.isDisabled(value), selected = c.isSelected(value))
        val state = TreeItemState(
            value = value,
            label = item?.label.orEmpty(),
            expanded = c.isBranch(value) && c.isExpanded(value),
            selected = c.isSelected(value),
            checked = c.checkedState(value),
            disabled = c.isDisabled(value),
            branch = c.isBranch(value),
            level = collection.level(value),
            current = ctx.current == value,
            interaction = interaction.value,
            loading = c.isLoading(value),
            failed = c.hasFailed(value),
            pending = c.isPending(value),
        )
        val scope = remember(api, value, c, interaction) { TreeItemScope(api, c, value, interaction, ctx.pinnedAt) }
        val library = modifier.agentDataMarks(collection.hidesFromAgent(value), collection.secretToAgent(value), collection.agentReason(value))
        PartElement(
            render,
            state,
            library = library,
            wiring = Modifier.agentRow("TreeItemData (or its branch)", ctx.pinnedAt).uiSlot("tree-item"),
            content = { scope.content(state) },
        )
    }
}

/** Parts of a single [TreeScope.TreeItem]. */
@UiPartScope
public class TreeItemScope internal constructor(
    /** The controller API of the tree this item is in, for parts of your own. */
    public val api: TreeApi,
    private val handle: TreeHandle,
    private val value: String,
    private val interaction: com.mikepenz.uisdk.compose.interaction.InteractionHandle,
    private val pinnedAt: PinnableContainer?,
) {
    /**
     * The row (`tree-item-label`): the focus target of the item. A press selects per the tree mode (Shift extends, Ctrl/Cmd
     * toggles, touch toggles) and expands a branch when `expandOnPress`; put the indicator and checkbox inside.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TreeItemLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(
            render,
            Unit,
            library = modifier,
            wiring = Modifier
                .agentRow("TreeItemData (or its branch)", pinnedAt)
                .uiSlot("tree-item-label")
                .agentPart(name = handle.state.collection.item(value)?.label, value = agentItemValue(value))
                .agentOption(handle, value)
                .uiRole(UiRole.TreeItem)
                .interactionTracking(interaction, focusable = false)
                .treeItem(handle, value),
            content = { AgentRowContent { content() } },
        )
    }

    /**
     * The expand/collapse arrow (`tree-item-indicator`): a press always toggles the branch and does not select.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TreeItemIndicator(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        val expanded = handle.isExpanded(value)
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render,
            Unit,
            library = modifier,
            wiring = Modifier
                .uiSlot("tree-item-indicator")
                .semantics {
                    role = Role.Button
                    stateDescription = if (expanded) strings.expanded else strings.collapsed
                    popupExpanded = expanded
                }
                .treeItemIndicator(handle, value),
            content = { AgentRowContent { content() } },
        )
    }

    /**
     * The tri-state checkbox (`tree-item-checkbox`) of a `checkable` tree; a press toggles per the check strategy.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TreeItemCheckbox(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(
            render,
            Unit,
            library = modifier,
            wiring = Modifier.agentRow("TreeItemData (or its branch)", pinnedAt).uiSlot("tree-item-checkbox").agentOption(handle, CheckboxOf(value)).treeItemCheckbox(handle, value),
            content = { AgentRowContent { content() } },
        )
    }
}

/** Scrolls the least needed to show row [index]. */
private suspend fun LazyListState.scrollIntoView(index: Int) {
    if (index < 0) return
    val info = layoutInfo
    val visible = info.visibleItemsInfo
    val first = visible.firstOrNull()?.index ?: 0
    if (index <= first) {
        scrollToItem(index)
    } else {
        val size = visible.lastOrNull()?.size ?: 0
        scrollToItem(index, -(info.viewportEndOffset - info.viewportStartOffset - size).coerceAtLeast(0))
    }
}
