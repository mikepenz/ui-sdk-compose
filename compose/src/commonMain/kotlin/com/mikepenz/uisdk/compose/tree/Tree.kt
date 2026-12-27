package com.mikepenz.uisdk.compose.tree

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.focus.FocusTargets
import com.mikepenz.uisdk.compose.focus.SingleStop
import com.mikepenz.uisdk.compose.focus.rememberLatestRef
import com.mikepenz.uisdk.compose.focus.trackEntry
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.RoleInfo
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.platformRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.tree.TreeActivation
import com.mikepenz.uisdk.core.tree.TreeCheckStrategy
import com.mikepenz.uisdk.core.tree.TreeCheckedReason
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeExpandedReason
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeRow
import com.mikepenz.uisdk.core.tree.TreeSelectionMode
import com.mikepenz.uisdk.core.tree.TreeState
import com.mikepenz.uisdk.core.tree.createTree

/**
 * Compose binding of the ui-sdk `Tree` behavior: expanded branches, selection, checkboxes and the WAI-ARIA tree
 * keyboard rules of [TreeState], with snapshot-aware reads and real focus movement.
 *
 * Create it with [rememberTree]; apply [tree] to the container, [treeItem] to every visible row (iterate [rows]),
 * and optionally [treeItemIndicator] / [treeItemCheckbox] to the expand arrow / checkbox of a row.
 */
@Stable
public class TreeHandle internal constructor(
    /** The core behavior. Mutating it directly does not recompose; prefer the handle's functions. */
    public val state: TreeState,
    internal val targets: FocusTargets<String>,
    private val async: TreeAsync,
) {
    private var version by mutableIntStateOf(0)

    internal fun bump() {
        version++
        sync()
    }

    // What each row reads, so that a move or a selection recomposes the rows it concerns and no other. Not
    // `derivedStateOf`: with state written while composing (controlled values), the runtime loses writes to a scope that
    // reads one (see `DerivedStateInvalidationTest`).
    internal data class RowState(val stop: Boolean, val index: Int, val position: Int, val siblings: Int)

    private var rowsNow: Map<String, RowState> = emptyMap()
    private val rowStates = HashMap<String, MutableState<RowState>>()
    private var selectedNow: Set<String> = emptySet()
    private val selectedFlags = HashMap<String, MutableState<Boolean>>()

    internal fun sync() {
        val rows = state.rows()
        val stop = state.tabStop()
        val places = HashMap<String?, Map<String, Int>>()
        rowsNow = HashMap<String, RowState>(rows.size).also { map ->
            rows.forEachIndexed { index, row ->
                val key = row.item.value
                val parent = state.collection.parent(key)
                val siblings = places.getOrPut(parent) {
                    state.collection.children(parent).withIndex().associate { it.value to it.index }
                }
                map[key] = RowState(key == stop, index, siblings[key] ?: -1, siblings.size)
            }
        }
        rowStates.forEach { (key, held) -> rowsNow[key]?.let { held.value = it } }
        selectedNow = state.selection.selected.toHashSet()
        selectedFlags.forEach { (key, flag) -> flag.value = key in selectedNow }
    }

    internal fun row(key: String): RowState = rowStates.getOrPut(key) {
        mutableStateOf(rowsNow[key] ?: RowState(stop = false, index = -1, position = -1, siblings = 0))
    }.also { held -> rowsNow[key]?.let { if (held.value != it) held.value = it } }.value

    /** Rows currently visible (flat list for rendering), in order. */
    public fun rows(): List<TreeRow> {
        @Suppress("UNUSED_EXPRESSION")
        version
        return state.rows()
    }

    /** The key holding the single tab stop (snapshot state), or `null` for an empty tree. */
    public val tabStop: String?
        get() {
            @Suppress("UNUSED_EXPRESSION")
            version
            return state.tabStop()
        }

    /** The focused item key as the behavior knows it (snapshot state). */
    public val focused: String?
        get() {
            @Suppress("UNUSED_EXPRESSION")
            version
            return state.focused
        }

    /** The key whose row holds real Compose focus now, or `null`. */
    public val focusedKey: String? get() = targets.focusedKey

    /** Whether branch [key] is expanded (snapshot state). */
    public fun isExpanded(key: String): Boolean = state.isExpanded(key)

    /** Whether [key] is a branch (has children). */
    public fun isBranch(key: String): Boolean = state.collection.isBranch(key)

    /** Whether [key] is selected (snapshot state). */
    public fun isSelected(key: String): Boolean {
        // Observed per key; the answer is read afresh, also between a change and the next composition.
        val _ = selectedFlags.getOrPut(key) { mutableStateOf(key in selectedNow) }.value
        return Snapshot.withoutReadObservation { state.selection.isSelected(key) }
    }

    /** Whether [key] is enabled (neither the tree nor the item is disabled). */
    public fun isDisabled(key: String): Boolean = state.isDisabled(key)

    /** Whether the children of [key] are being loaded (`data-loading`, snapshot state). */
    public fun isLoading(key: String): Boolean = async.isLoading(key)

    /** Whether loading the children of [key] failed; expanding it again retries (`data-failed`, snapshot state). */
    public fun hasFailed(key: String): Boolean = async.hasFailed(key)

    /** Whether the asynchronous action of [key] is still running (`data-pending`, snapshot state). */
    public fun isPending(key: String): Boolean = async.isPending(key)

    /** The tri-state of the checkbox of [key] (snapshot state). */
    public fun checkedState(key: String): TreeCheckedState = state.checkedState(key)

    /** Focuses [key] (making it the tab stop) as soon as its row is composed; lazy lists are revealed first. */
    public fun focus(key: String) {
        state.focus(key)
        bump()
        targets.request(key)
    }

    /** Expands the ancestors of [key] and focuses it. */
    public fun reveal(key: String) {
        state.reveal(key)
        bump()
        state.focused?.let { targets.request(it) }
    }

    /** Sets the current page item (first tab stop) and expands its ancestors. */
    public fun setCurrent(key: String?) {
        state.setCurrent(key)
        bump()
    }

    /**
     * A pointer press on the row of [key]: selects per mode (Shift extends, Ctrl/Cmd toggles, touch toggles), toggles
     * a branch when it expands on press and runs the action otherwise; the row takes focus.
     */
    public fun press(key: String, shift: Boolean = false, primary: Boolean = false, touch: Boolean = false) {
        state.press(key, shift, primary, touch)
        bump()
        if (!state.isDisabled(key)) targets.request(key)
    }

    /** A press on the expand indicator of [key]: always toggles the branch. */
    public fun indicatorPress(key: String, source: ChangeSource = ChangeSource.Mouse): Boolean =
        state.indicatorPress(key, source).also { bump() }

    /** Toggles the checkbox of [key] (no-op unless the tree is checkable). Returns whether the value changed. */
    public fun toggleChecked(key: String, source: ChangeSource = ChangeSource.Mouse): Boolean =
        state.toggleChecked(key, TreeCheckedReason.ItemPress, source).also { bump() }

    /** Expands branch [key], reporting [reason]; a branch that still has to load its children opens once they are there. */
    public fun expand(key: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean =
        state.expand(key, reason).also { bump() }

    /** Collapses branch [key], reporting [reason]. */
    public fun collapse(key: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean =
        state.collapse(key, reason).also { bump() }

    /** Replaces the expanded branches. */
    public fun setExpanded(keys: Collection<String>, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean =
        state.setExpanded(keys, reason).also { bump() }

    /** Replaces the selection (`false` when canceled or unchanged). */
    public fun setSelected(keys: List<String>, reason: SelectionReason = SelectionReason.Imperative): Boolean =
        state.selection.select(keys, reason, ChangeSource.Programmatic).also { bump() }

    /** Replaces the checked keys of a checkable tree. */
    public fun setChecked(keys: Collection<String>, reason: TreeCheckedReason = TreeCheckedReason.Imperative): Boolean =
        state.setChecked(keys, reason).also { bump() }

    /**
     * Handles a key press: the WAI-ARIA tree rules of [TreeState.keydown] (arrows, Home/End, `*`, Enter, Space,
     * Shift+arrows, Ctrl/Cmd+A, Alt+arrows, typeahead). Real focus follows the focused item; returns `true` when
     * the key was handled (consume it).
     */
    public fun keydown(event: NavEvent): Boolean {
        val before = state.focused
        val handled = state.keydown(event)
        bump()
        val now = state.focused
        if (handled && now != null && (now != before || targets.focusedKey != now)) targets.request(now)
        return handled
    }

    internal fun noteFocus(key: String) {
        if (state.focused != key) {
            state.focus(key)
            bump()
        }
    }
}

/**
 * Creates a [TreeHandle] over the nested [items].
 *
 * Every state is **controlled** ([expanded], [value], [checked]: pass the value and apply it in the callback) or
 * **uncontrolled** (leave `null`, seed with `default*`); callbacks run first and can cancel through [ChangeDetails].
 * [current] is the current page item (first tab stop, its ancestors open). [reveal] scrolls visible row `index` into
 * composition before focusing a row that is not composed, also when Tab enters the tree while the tab stop is off
 * screen (for a lazy list pass `{ virtualizer.scrollToIndex(it) }`, which scrolls only as far as needed).
 * Changing [mode], [activation], [expandOnPress], [checkable], [checkStrategy], [disabled] or
 * [focusableWhenDisabled] rebuilds the behavior (keeping expanded/selected/checked only if controlled).
 *
 * With [loadChildren], a branch whose `children` list is empty loads them the first time it expands: it is loading until
 * the function returns (update [items] inside it), then it expands. A thrown exception marks it failed and the next
 * expand tries again; expanding while it loads cancels the first load. [onAction] may suspend (ui-sdk's promise): the
 * item is pending, and pressing it again does not run it again, until it returns or throws, announcing
 * [pendingAnnouncement] after a second; report failures inside it. [announcement] words what is
 * spoken through the nearest [com.mikepenz.uisdk.compose.platform.Announcer] (`null` says nothing).
 * [onHighlight] gets the item keyboard focus moved to and its row among the visible ones.
 */
@Composable
public fun rememberTree(
    items: List<TreeItemData>,
    mode: TreeSelectionMode = TreeSelectionMode.Single,
    activation: TreeActivation = TreeActivation.Automatic,
    expandOnPress: Boolean = true,
    checkable: Boolean = false,
    checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    disabled: Boolean = false,
    focusableWhenDisabled: Boolean = true,
    rtl: Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl,
    expanded: Collection<String>? = null,
    defaultExpanded: Collection<String> = emptyList(),
    onExpandedChange: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    checked: Collection<String>? = null,
    defaultChecked: Collection<String> = emptyList(),
    onCheckedChange: ((List<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    current: String? = null,
    onAction: (suspend (value: String) -> Unit)? = null,
    typeahead: ((NavEvent, List<String>, String?) -> String?)? = null,
    reveal: (suspend (index: Int) -> Unit)? = null,
    loadChildren: (suspend (value: String) -> Unit)? = null,
    pendingAnnouncement: String = "",
    announcement: ((TreeAnnouncement) -> String?)? = null,
    onHighlight: ((value: String, index: Int) -> Unit)? = null,
): TreeHandle {
    val itemsNow by rememberUpdatedState(items)
    val rtlNow by rememberUpdatedState(rtl)
    val expandedNow by rememberUpdatedState(expanded)
    val valueNow by rememberUpdatedState(value)
    val checkedNow by rememberUpdatedState(checked)
    // Callbacks run from event handlers and coroutines, never while composing: held outside snapshot state so that
    // fresh lambdas allocated on every recomposition cannot invalidate anything (see LatestRef).
    val expandedChange = rememberLatestRef(onExpandedChange)
    val valueChange = rememberLatestRef(onValueChange)
    val checkedChange = rememberLatestRef(onCheckedChange)
    val actionNow = rememberLatestRef(onAction)
    val typeaheadNow = rememberLatestRef(typeahead)
    val revealNow = rememberLatestRef(reveal)
    var expandedInternal by remember { mutableStateOf(defaultExpanded.toList()) }
    var valueInternal by remember { mutableStateOf(defaultValue) }
    var checkedInternal by remember { mutableStateOf(defaultChecked.toList()) }
    val scope = rememberCoroutineScope()
    val loadNow = rememberLatestRef(loadChildren)
    val pendingTextNow = rememberLatestRef(pendingAnnouncement)
    val wordingNow = rememberLatestRef(announcement)
    val stringsNow = rememberLatestRef(LocalScreenReaderStrings.current)
    val highlightNow = rememberLatestRef(onHighlight)
    val announcer = rememberLatestRef(LocalAnnouncer.current)
    val async = remember(scope) { TreeAsync(scope) }
    val reporter = rememberChangeReporter()
    val controller = remember(mode, activation, expandOnPress, checkable, checkStrategy, disabled, focusableWhenDisabled, typeahead != null) {
        lateinit var self: TreeHandle
        val targets = FocusTargets<String>(scope) {
            revealNow.value?.let { r ->
                { key: String -> r(self.state.visibleKeys().indexOf(key)) }
            }
        }
        fun speak(type: TreeAnnouncementType, key: String) {
            val label = self.state.collection.item(key)?.label ?: return
            val change = TreeAnnouncement(type, key, label)
            val wording = wordingNow.value
            val text = if (wording != null) wording(change) else defaultTreeAnnouncement(change, stringsNow.value)
            if (!text.isNullOrEmpty()) {
                val _ = announcer.value?.announce(text)
            }
        }
        val state = createTree(
            items = { itemsNow },
            mode = mode,
            activation = activation,
            expandOnPress = expandOnPress,
            checkable = checkable,
            checkStrategy = checkStrategy,
            disabled = disabled,
            focusableWhenDisabled = focusableWhenDisabled,
            rtl = { rtlNow },
            expanded = { expandedNow ?: expandedInternal },
            onExpandedChange = { next, details ->
                val before = (expandedNow ?: expandedInternal).toSet()
                expandedChange.value?.invoke(next, details)
                if (!details.canceled) {
                    reporter.reportValue(
                        next = next,
                        current = { expandedNow?.toList() ?: expandedInternal },
                        details = details,
                        ask = { restored, again ->
                            expandedChange.value?.invoke(restored, again)
                        },
                        write = { restored ->
                            if (expandedNow == null) expandedInternal = restored
                            self.bump()
                        },
                        key = "expanded",
                    )
                    if (expandedNow == null) expandedInternal = next
                    // Only a single branch is worth announcing, not "expand all".
                    (next - before).singleOrNull()?.let { speak(TreeAnnouncementType.Expanded, it) }
                    (before - next.toSet()).singleOrNull()?.let { speak(TreeAnnouncementType.Collapsed, it) }
                }
            },
            value = { valueNow ?: valueInternal },
            onValueChange = { next, details ->
                valueChange.value?.invoke(next, details)
                if (!details.canceled) {
                    reporter.reportValue(
                        next = next,
                        current = { valueNow ?: valueInternal },
                        details = details,
                        ask = { restored, again ->
                            valueChange.value?.invoke(restored, again)
                        },
                        write = { restored ->
                            if (valueNow == null) valueInternal = restored
                            self.bump()
                        },
                        key = "value",
                    )
                }
                if (!details.canceled && valueNow == null) valueInternal = next
            },
            checked = { checkedNow ?: checkedInternal },
            onCheckedChange = { next, details ->
                checkedChange.value?.invoke(next, details)
                if (!details.canceled) {
                    reporter.reportValue(
                        next = next,
                        current = { checkedNow?.toList() ?: checkedInternal },
                        details = details,
                        ask = { restored, again ->
                            checkedChange.value?.invoke(restored, again)
                        },
                        write = { restored ->
                            if (checkedNow == null) checkedInternal = restored
                            self.bump()
                        },
                        key = "checked",
                    )
                }
                if (!details.canceled && checkedNow == null) checkedInternal = next
            },
            current = current,
            onAction = { key ->
                actionNow.value?.let { action ->
                    async.act(key, action) {
                        pendingTextNow.value.takeIf { it.isNotEmpty() }?.let {
                            val _ = announcer.value?.announce(it)
                        }
                    }
                }
            },
            onHighlight = { key, index -> highlightNow.value?.invoke(key, index) },
            typeahead = if (typeahead != null) { e, k, f -> typeaheadNow.value?.invoke(e, k, f) } else null,
        )
        if (current != null && expandedNow == null && state.collection.has(current)) {
            expandedInternal = (expandedInternal + state.collection.ancestors(current)).distinct()
        }
        targets.singleStop = SingleStop(
            stop = state::tabStop,
            candidates = { placed -> state.visibleKeys().filter { it in placed && (focusableWhenDisabled || !state.isDisabled(it)) } },
            disabled = { state.isDisabled(it) },
        )
        self = TreeHandle(state, targets, async)
        state.deferExpand = { key, reason, source ->
            val load = loadNow.value
            if (load == null || state.collection.item(key)?.children?.isEmpty() != true || !async.needsLoad(key)) {
                false
            } else {
                speak(TreeAnnouncementType.Loading, key)
                async.load(key, load, onFailure = { speak(TreeAnnouncementType.LoadFailed, key) }) {
                    val _ = state.expand(key, reason, source)
                }
                true
            }
        }
        self
    }
    // Branches that are open without having been expanded here (defaultExpanded, a controlled value) load too.
    val openEmpty = if (loadChildren == null) {
        emptyList()
    } else {
        (expanded ?: expandedInternal).filter { controller.state.collection.item(it)?.children?.isEmpty() == true }
    }
    LaunchedEffect(controller, openEmpty) {
        val load = loadNow.value ?: return@LaunchedEffect
        openEmpty.filter { async.needsLoad(it) && !async.isLoading(it) && !async.hasFailed(it) }.forEach { key ->
            async.load(key, load, onFailure = {}) {}
        }
    }
    controller.sync()
    LaunchedEffect(controller, current) {
        if (current != controller.state.current) controller.setCurrent(current)
    }
    return controller
}

/**
 * The container of a tree: a focus group with collection semantics whose keys drive [TreeHandle.keydown]
 * (consuming the handled ones).
 */
@Composable
public fun Modifier.tree(handle: TreeHandle): Modifier {
    val count = handle.rows().size
    return this
        .platformRole(RoleInfo(UiRole.Tree))
        .semantics { collectionInfo = CollectionInfo(rowCount = count, columnCount = 1) }
        .trackEntry(handle.targets)
        .focusGroup()
        .onPreviewNavKey { handle.keydown(it) }
}
