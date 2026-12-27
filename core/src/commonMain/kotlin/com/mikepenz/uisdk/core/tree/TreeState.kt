package com.mikepenz.uisdk.core.tree

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.selection.SelectionState

/** How many items can be selected. */
public enum class TreeSelectionMode { Single, Multiple, None }

/** Whether arrow keys select the focused item (`Automatic`, single mode) or only Enter/Space/press do. */
public enum class TreeActivation { Automatic, Manual }

/** Why branches expanded or collapsed. */
public enum class TreeExpandedReason : ChangeReason {
    ItemPress,
    TriggerPress,
    ListNavigation,
    FindInPage,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Why checked values changed. */
public enum class TreeCheckedReason : ChangeReason {
    ItemPress,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/**
 * Behavior state of a tree (ui-sdk `Tree` + `createTreeController`): expanded branches, selection, checkboxes, focus
 * and the WAI-ARIA tree keyboard rules, over nested [items].
 *
 * Keyboard ([keydown]): Down/Up move to the next/previous visible item; Right expands a closed branch or moves to the
 * first child of an open one (nothing on a leaf); Left collapses an open branch, otherwise moves to the parent (Left and
 * Right swap in [rtl]); Home/End first/last visible; `*` expands the sibling branches of the focused item; Enter selects
 * and runs [onAction]; Space checks (when [checkable]) else selects; Shift+Up/Down extends a multiple selection;
 * Ctrl/Cmd+A selects all visible items in multiple mode; Alt+Right/Left expands/collapses a branch and all descendants;
 * a typed character uses the [typeahead] hook. Disabled items cannot be selected, checked, expanded or run but stay
 * focusable unless [focusableWhenDisabled] is `false`.
 *
 * Every state is controlled ([expanded], [value], [checked] getters) or uncontrolled ([defaultExpanded] ...); change
 * callbacks run first and may cancel through [ChangeDetails].
 */
public class TreeState internal constructor(
    private val items: () -> List<TreeItemData>,
    private val mode: TreeSelectionMode = TreeSelectionMode.Single,
    private val activation: TreeActivation = TreeActivation.Automatic,
    private val expandOnPress: Boolean = true,
    private val checkable: Boolean = false,
    private val checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    private val disabled: Boolean = false,
    private val focusableWhenDisabled: Boolean = true,
    private val rtl: () -> Boolean = { false },
    private val expanded: (() -> Collection<String>)? = null,
    defaultExpanded: Collection<String> = emptyList(),
    private val onExpandedChange: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    value: (() -> List<String>)? = null,
    defaultValue: List<String> = emptyList(),
    private val onValueChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    private val checked: (() -> Collection<String>)? = null,
    defaultChecked: Collection<String> = emptyList(),
    private val onCheckedChange: ((List<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    /** The current page item: first tab stop; its ancestors are expanded. */
    current: String? = null,
    private val onAction: ((String) -> Unit)? = null,
    private val onHighlight: ((String, Int) -> Unit)? = null,
    private val typeahead: ((NavEvent, List<String>, String?) -> String?)? = null,
) {
    private var internalExpanded: List<String> = defaultExpanded.toList()
    private var internalChecked: List<String> = defaultChecked.toList()
    private var cachedItems: List<TreeItemData>? = null
    private var cachedCollection: TreeCollection<TreeItemData> = createTreeCollection(emptyList())

    /** The current-page key (`aria-current="page"`). */
    public var current: String? = current
        private set

    /** The focused item key, or `null` before focus entered the tree. */
    public var focused: String? = null
        private set

    /** The structure of [items]. */
    public val collection: TreeCollection<TreeItemData>
        get() {
            val list = items()
            if (list !== cachedItems) {
                cachedItems = list
                cachedCollection = createTreeCollection(treeDataNodes(list))
            }
            return cachedCollection
        }

    init {
        current?.let { c -> if (collection.has(c)) mergeExpanded(collection.ancestors(c)) }
    }

    private fun mergeExpanded(extra: List<String>) {
        val now = expandedKeys()
        val add = extra.filter { it !in now }
        if (add.isNotEmpty() && expanded == null) internalExpanded = now + add
    }

    /** The selection holder over the visible, selectable rows. */
    public val selection: SelectionState<String> = SelectionState(
        order = { visibleKeys() },
        multiple = { mode == TreeSelectionMode.Multiple },
        selectable = { mode != TreeSelectionMode.None && !isDisabled(it) },
        controlled = value,
        defaultValue = defaultValue,
        onValueChange = onValueChange,
    )

    /**
     * Asked about every branch that is about to expand; returning `true` holds it closed for now (its children are being
     * loaded). Expand it again once they are there.
     */
    public var deferExpand: ((key: String, reason: TreeExpandedReason, source: ChangeSource) -> Boolean)? = null

    /** Expanded branch keys. */
    public fun expandedKeys(): List<String> = expanded?.invoke()?.toList() ?: internalExpanded

    /** Whether branch [key] is expanded. */
    public fun isExpanded(key: String): Boolean = key in expandedKeys()

    /** Rows currently visible (flat list for rendering or virtualization). */
    public fun rows(): List<TreeRow> = visibleTreeRows(items(), expandedKeys())

    /** Keys of the visible rows, in order. */
    public fun visibleKeys(): List<String> = collection.visible(expandedKeys())

    /** `false` when the tree or the item is disabled. */
    public fun isDisabled(key: String): Boolean = disabled || collection.item(key)?.disabled == true

    private fun navigable(): List<String> = visibleKeys().filter { focusableWhenDisabled || !isDisabled(it) }

    /** The key holding the single tab stop: focused, else current page item, else selected, else first item. */
    public fun tabStop(): String? {
        val nav = navigable()
        focused?.takeIf { it in nav }?.let { return it }
        current?.takeIf { it in nav }?.let { return it }
        selection.selected.firstOrNull { it in nav }?.let { return it }
        return nav.firstOrNull()
    }

    /** `tabindex` for [key]: `0` for the tab stop, `-1` otherwise. */
    public fun tabIndex(key: String): Int = if (key == tabStop()) 0 else -1

    // --- expansion -------------------------------------------------------------------------------------------

    private fun writeExpanded(requested: List<String>, reason: TreeExpandedReason, source: ChangeSource): Boolean {
        val now = expandedKeys()
        val held = deferExpand?.let { defer -> requested.filter { it !in now && defer(it, reason, source) }.toSet() }.orEmpty()
        val next = requested - held
        if (next.toSet() == now.toSet()) return held.isNotEmpty()
        val details = ChangeDetails(reason, source)
        onExpandedChange?.invoke(next, details)
        if (details.canceled) return false
        if (expanded == null) internalExpanded = next
        return true
    }

    private fun canExpand(key: String) = collection.isBranch(key) && !isDisabled(key)

    /** Expands branch [key]; returns whether the expanded set changed. */
    public fun expand(key: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        canExpand(key) && !isExpanded(key) && writeExpanded(expandedKeys() + key, reason, source)

    /** Collapses branch [key]. */
    public fun collapse(key: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        isExpanded(key) && !isDisabled(key) && writeExpanded(expandedKeys() - key, reason, source)

    /** Toggles branch [key]. */
    public fun toggle(key: String, reason: TreeExpandedReason = TreeExpandedReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        if (isExpanded(key)) collapse(key, reason, source) else expand(key, reason, source)

    /** Expands every enabled branch. */
    public fun expandAll(): Boolean {
        val all = collection.keys().filter { canExpand(it) }
        return writeExpanded((expandedKeys() + all).distinct(), TreeExpandedReason.Imperative, ChangeSource.Programmatic)
    }

    /** Replaces the expanded branches with [keys], reporting [reason]. Returns whether anything changed. */
    public fun setExpanded(keys: Collection<String>, reason: TreeExpandedReason = TreeExpandedReason.Imperative): Boolean =
        writeExpanded(keys.distinct(), reason, ChangeSource.Programmatic)

    /** Replaces the checked keys, reporting [reason]; `false` unless [checkable] and something changed. */
    public fun setChecked(keys: Collection<String>, reason: TreeCheckedReason = TreeCheckedReason.Imperative): Boolean {
        val next = keys.distinct()
        if (!checkable || disabled || next.toSet() == checkedKeys().toSet()) return false
        val details = ChangeDetails(reason, ChangeSource.Programmatic)
        onCheckedChange?.invoke(next, details)
        if (details.canceled) return false
        if (checked == null) internalChecked = next
        return true
    }

    /** Collapses every branch. */
    public fun collapseAll(): Boolean = writeExpanded(emptyList(), TreeExpandedReason.Imperative, ChangeSource.Programmatic)

    /** Expands the ancestors of [key] and focuses it (`reveal`). */
    public fun reveal(key: String) {
        if (!collection.has(key)) return
        writeExpanded((expandedKeys() + collection.ancestors(key)).distinct(), TreeExpandedReason.Imperative, ChangeSource.Programmatic)
        focus(key)
    }

    /** Records [key] as the focused item (onHighlight is called with its row index). */
    public fun focus(key: String) {
        focused = key
        onHighlight?.invoke(key, visibleKeys().indexOf(key))
    }

    /** Sets the current page item and expands its ancestors. */
    public fun setCurrent(key: String?) {
        current = key
        if (key != null && collection.has(key)) writeExpanded((expandedKeys() + collection.ancestors(key)).distinct(), TreeExpandedReason.Imperative, ChangeSource.Programmatic)
    }

    // --- checks ------------------------------------------------------------------------------------------------

    /** The checked keys (shaped by the strategy). */
    public fun checkedKeys(): List<String> = checked?.invoke()?.toList() ?: internalChecked

    /** Tri-state of [key]. */
    public fun checkedState(key: String): TreeCheckedState = treeCheckedStates(collection, checkedKeys(), checkStrategy)(key)

    /** Toggles the checkbox of [key] (no-op when not [checkable] or disabled). Returns whether the value changed. */
    public fun toggleChecked(
        key: String,
        reason: TreeCheckedReason = TreeCheckedReason.ItemPress,
        source: ChangeSource = ChangeSource.Programmatic,
    ): Boolean {
        if (!checkable || isDisabled(key)) return false
        val next = toggleTreeChecked(collection, checkedKeys(), key, checkStrategy) { !isDisabled(it) }
        if (next == checkedKeys()) return false
        val details = ChangeDetails(reason, source)
        onCheckedChange?.invoke(next, details)
        if (details.canceled) return false
        if (checked == null) internalChecked = next
        return true
    }

    // --- pointer -------------------------------------------------------------------------------------------------

    /**
     * Press on the row of [key]: selects per mode (Shift extends, Ctrl/Cmd toggles in multiple mode; touch toggles),
     * toggles a branch when `expandOnPress`, and runs [onAction] for items that are not branches or when it did not
     * expand. Disabled items ignore presses.
     */
    public fun press(key: String, shift: Boolean = false, primary: Boolean = false, touch: Boolean = false) {
        if (isDisabled(key)) return
        val source = if (touch) ChangeSource.Touch else ChangeSource.Mouse
        focused = key
        if (mode != TreeSelectionMode.None) selection.press(key, shift, primary, touch, source)
        if (collection.isBranch(key) && expandOnPress) {
            toggle(key, TreeExpandedReason.ItemPress, source)
        } else {
            onAction?.invoke(key)
        }
    }

    /** Press on the expand indicator of [key]: always toggles the branch. */
    public fun indicatorPress(key: String, source: ChangeSource = ChangeSource.Mouse): Boolean =
        toggle(key, TreeExpandedReason.TriggerPress, source)

    // --- keyboard ------------------------------------------------------------------------------------------------

    /** Handles a key press on the tree; returns `true` if it was handled (consume it). */
    public fun keydown(event: NavEvent): Boolean {
        if (event.defaultPrevented) return false
        val nav = navigable()
        if (nav.isEmpty()) return false
        val from = tabStop() ?: return false
        val forward = if (rtl()) NavKey.ArrowLeft else NavKey.ArrowRight
        val backward = if (rtl()) NavKey.ArrowRight else NavKey.ArrowLeft
        if (event.alt) {
            return when (event.key) {
                forward -> {
                    expandSubtree(from)
                    true
                }
                backward -> {
                    collapseSubtree(from)
                    true
                }
                else -> false
            }
        }
        val index = nav.indexOf(from)
        return when {
            event.key == NavKey.ArrowDown && !event.primary -> {
                moveTo(nav.getOrElse(index + 1) { from }, from, event)
                true
            }
            event.key == NavKey.ArrowUp && !event.primary -> {
                moveTo(nav.getOrElse(index - 1) { from }, from, event)
                true
            }
            event.key == NavKey.Home && !event.primary -> {
                moveTo(nav.first(), from, event)
                true
            }
            event.key == NavKey.End && !event.primary -> {
                moveTo(nav.last(), from, event)
                true
            }
            event.key == forward && !event.primary -> {
                horizontalForward(from, nav, event)
                true
            }
            event.key == backward && !event.primary -> {
                horizontalBackward(from, nav, event)
                true
            }
            event.key == NavKey.Character && event.codePoint == '*'.code && !event.primary -> {
                expandSiblings(from)
                true
            }
            event.key == NavKey.Enter -> {
                activate(from)
                true
            }
            event.key == NavKey.Space && !event.primary -> {
                if (checkable) toggleChecked(from, source = ChangeSource.Keyboard) else selectFocused(from)
                true
            }
            event.primary && event.isChar('a') && mode == TreeSelectionMode.Multiple -> {
                selection.select(visibleKeys().filter { !isDisabled(it) }, SelectionReason.SelectAll, ChangeSource.Keyboard)
                true
            }
            event.isTypedCharacter && typeahead != null -> {
                val target = typeahead.invoke(event, nav, from)
                if (target != null) moveTo(target, from, event)
                target != null
            }
            else -> false
        }
    }

    private fun moveTo(target: String, from: String, event: NavEvent) {
        focus(target)
        if (mode == TreeSelectionMode.None) return
        when {
            event.shift && mode == TreeSelectionMode.Multiple -> selection.extend(target, from, true, SelectionReason.ListNavigation, ChangeSource.Keyboard)
            mode == TreeSelectionMode.Single && activation == TreeActivation.Automatic -> if (!isDisabled(target)) selection.choose(target, SelectionReason.ListNavigation, ChangeSource.Keyboard)
            else -> selection.setAnchor(target)
        }
    }

    private fun horizontalForward(from: String, nav: List<String>, event: NavEvent) {
        if (!collection.isBranch(from)) return
        if (!isExpanded(from)) {
            expand(from, TreeExpandedReason.ListNavigation, ChangeSource.Keyboard)
        } else {
            collection.children(from).firstOrNull { it in nav }?.let { moveTo(it, from, event) }
        }
    }

    private fun horizontalBackward(from: String, nav: List<String>, event: NavEvent) {
        if (collection.isBranch(from) && isExpanded(from) && !isDisabled(from)) {
            collapse(from, TreeExpandedReason.ListNavigation, ChangeSource.Keyboard)
        } else {
            collection.parent(from)?.takeIf { it in nav }?.let { moveTo(it, from, event) }
        }
    }

    private fun expandSubtree(key: String) {
        if (!canExpand(key)) return
        val keys = (listOf(key) + collection.descendants(key)).filter { canExpand(it) }
        writeExpanded((expandedKeys() + keys).distinct(), TreeExpandedReason.ListNavigation, ChangeSource.Keyboard)
    }

    private fun collapseSubtree(key: String) {
        if (!collection.isBranch(key) || isDisabled(key)) return
        val keys = (listOf(key) + collection.descendants(key)).toSet()
        writeExpanded(expandedKeys().filter { it !in keys }, TreeExpandedReason.ListNavigation, ChangeSource.Keyboard)
    }

    private fun expandSiblings(key: String) {
        val siblings = collection.children(collection.parent(key)).filter { canExpand(it) }
        writeExpanded((expandedKeys() + siblings).distinct(), TreeExpandedReason.ListNavigation, ChangeSource.Keyboard)
    }

    private fun selectFocused(key: String) {
        if (mode == TreeSelectionMode.None || isDisabled(key)) return
        if (mode == TreeSelectionMode.Multiple) {
            selection.toggle(key, SelectionReason.ItemPress, ChangeSource.Keyboard)
        } else {
            selection.choose(key, SelectionReason.ItemPress, ChangeSource.Keyboard)
        }
    }

    private fun activate(key: String) {
        if (isDisabled(key)) return
        if (mode != TreeSelectionMode.None) selection.choose(key, SelectionReason.ItemPress, ChangeSource.Keyboard)
        onAction?.invoke(key)
    }
}

/** Kotlin equivalent of ui-sdk's `createTreeController()` + `Tree` state: see [TreeState]. */
public fun createTree(
    items: () -> List<TreeItemData>,
    mode: TreeSelectionMode = TreeSelectionMode.Single,
    activation: TreeActivation = TreeActivation.Automatic,
    expandOnPress: Boolean = true,
    checkable: Boolean = false,
    checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    disabled: Boolean = false,
    focusableWhenDisabled: Boolean = true,
    rtl: () -> Boolean = { false },
    expanded: (() -> Collection<String>)? = null,
    defaultExpanded: Collection<String> = emptyList(),
    onExpandedChange: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    value: (() -> List<String>)? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    checked: (() -> Collection<String>)? = null,
    defaultChecked: Collection<String> = emptyList(),
    onCheckedChange: ((List<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    current: String? = null,
    onAction: ((String) -> Unit)? = null,
    onHighlight: ((String, Int) -> Unit)? = null,
    typeahead: ((NavEvent, List<String>, String?) -> String?)? = null,
): TreeState = TreeState(
    items = items,
    mode = mode,
    activation = activation,
    expandOnPress = expandOnPress,
    checkable = checkable,
    checkStrategy = checkStrategy,
    disabled = disabled,
    focusableWhenDisabled = focusableWhenDisabled,
    rtl = rtl,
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
    onHighlight = onHighlight,
    typeahead = typeahead,
)
