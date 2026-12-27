package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import com.mikepenz.uisdk.compose.semantics.UiRole

// Listbox and tree.

/** An option of a list, as opposed to a tab or a radio, which also say whether they are selected. */
private fun UiNode.looksLikeOption(): Boolean = selected != null && role != Role.Tab && role != Role.RadioButton

/** The options among these: what `uiRole` calls one, else what says whether it is selected. */
internal fun List<UiNode>.options(): List<UiNode> = ofRole(UiRole.Option) { it.looksLikeOption() }

/** The option a list highlights without giving it focus: marked as such, or named by the focused element. */
internal fun highlighted(tree: UiTree, options: List<UiNode>): UiNode? =
    options.firstOrNull { it.highlighted }
        ?: tree.focused?.activeDescendant?.let { active -> options.firstOrNull { it.name() == active } }

internal fun PatternCheck.listbox() {
    fun options() = scope().options()
    if (options().isEmpty()) widgets("a selected state (uiRole(UiRole.Option) with selected)") { false }
    val list = Composite(this, "option", ::options) {
        val tree = tree()
        val all = options()
        all.lastOrNull { tree.focused?.isWithin(it.id) == true } ?: highlighted(tree, all)
    }
    for (option in list.items()) requireName(option, "option")
    // The list of a popup is reached from what opened it, which keeps the Tab stop, and choosing there closes it.
    val popup = list.items().first().ancestors().any { it.popupRole != null || it.popupModal != null }
    fun clickDisabled() {
        for (option in list.items().filter { it.disabled }) {
            val before = options().map { it.selected }
            if (!popup && click(option.id) && options().map { it.selected } != before) {
                problem(node(option.id), "is disabled but a click changed the selection")
            }
        }
    }
    // A list that is disabled as a whole may take no focus.
    if (list.items().all { it.disabled }) return clickDisabled()
    if (!enterList(::options)) stop(list.items().first(), "neither an option nor the list around the options takes focus")
    val realFocus = options().any { hasFocus(it.id) }
    if (realFocus && !popup) {
        val stop = oneTabStop(list) { it.selected == true }
        requestFocus(stop)
    }
    clickDisabled()
    if (list.items().count { !it.disabled } < 2) return
    if (!enterList(::options)) return
    val selectedBefore = list.items().filter { it.selected == true }.map { it.id }
    val arrows = arrowsFor(list.items())
    val start = list.current()?.id
    if (start == null) {
        pressKeepingFocus(arrows.next)
        if (list.current() == null) {
            stop(
                list.items().first(),
                "${keyName(arrows.next)} highlights no option; where focus stays on the list, mark the highlighted option " +
                    "(optionHighlighted, which optionListItem writes) or name it on the focused element (activeDescendant)",
            )
        }
    }
    // Home and End are asked of a list whose options take focus; with a highlight they are the app's choice.
    navigate(list, arrows, homeEnd = realFocus)
    if (!popup) {
        listSelection(list, arrows)
    }
    returnTo(list, start ?: selectedBefore.firstOrNull(), arrows)
    if (!popup) restoreSelection(list, selectedBefore, arrows)
}

/** Focus on an option, or on an element around them all, whichever takes it; kept where it already is inside. */
private fun PatternCheck.enterList(options: () -> List<UiNode>): Boolean {
    val all = options()
    val focused = focused()
    if (focused != null) {
        if (all.any { focused.isWithin(it.id) }) return true
        if (all.all { it.isWithin(focused.id) }) return true
    }
    if (all.sortedByDescending { it.selected == true }.any { !it.disabled && requestFocus(it.id) }) return true
    val around = all.first().ancestors().firstOrNull { list -> list.focusable && all.all { it.isWithin(list.id) } }
    return around != null && requestFocus(around.id)
}

/** Space and a click select; arrows may already have (selection follows focus). The selection is put back after. */
private fun PatternCheck.listSelection(list: Composite, arrows: Arrows) {
    var option = list.current()
    if (option != null && (option.selected == true || option.disabled)) {
        press(arrows.next)
        option = list.current()
    }
    if (option != null && option.selected != true && !option.disabled) {
        pressKeepingFocus(Key.Spacebar)
        if (node(option.id)?.selected != true) problem(node(option.id), "Space should select the focused option")
    }
    val other = list.items().firstOrNull { !it.disabled && it.selected != true }
    if (other != null && click(other.id) && node(other.id)?.selected != true) {
        problem(node(other.id), "a click should select it")
    }
}

/** Back to what was selected: a multi-select list toggles with Space, a single one takes the old option again. */
private fun PatternCheck.restoreSelection(list: Composite, before: List<Int>, arrows: Arrows) {
    fun selected() = list.items().filter { it.selected == true }.map { it.id }
    for (id in before + selected()) {
        if ((id in before) == (id in selected())) continue
        returnTo(list, id, arrows)
        if (list.current()?.id == id && (id in before) != (id in selected())) press(Key.Spacebar)
    }
}

internal fun PatternCheck.treeView() {
    fun items() = scope().ofRole(UiRole.TreeItem) { it.itemInfo != null && it.selected != null }
    if (items().isEmpty()) widgets("tree items (uiRole(UiRole.TreeItem) with an index)") { false }
    val tree = Composite(this, "tree item", ::items)
    for (item in tree.items()) requireName(item, "tree item")
    for (item in tree.items().filter { it.disabled && it.expanded() != null }) {
        val before = item.expanded()
        if (click(item.id) && node(item.id)?.expanded() != before) problem(node(item.id), "is disabled but a click toggled it")
    }
    if (tree.items().all { it.disabled }) return
    val stop = oneTabStop(tree) { it.selected == true }
    if (tree.items().size < 2) return
    requestFocus(stop)
    val start = tree.current()?.id
    val arrows = Arrows(Key.DirectionDown, Key.DirectionUp)
    navigate(tree, arrows)
    branch(tree)
    returnTo(tree, start, arrows)
}

/** On the first branch: forward expands, forward again enters, back returns, back collapses. Swapped right to left. */
private fun PatternCheck.branch(tree: Composite) {
    val arrows = Arrows(Key.DirectionDown, Key.DirectionUp)
    fun deeper(item: UiNode, than: UiNode) = item.itemInfo!!.columnIndex > than.itemInfo!!.columnIndex
    val branches = tree.items().filter { it.expanded() != null }
    for (item in branches) {
        if (item.expandAction == null && item.collapseAction == null) {
            problem(item, "says it is expanded or collapsed only in text; give a branch expand() and collapse() actions")
        }
    }
    val nested = tree.items().zipWithNext().firstOrNull { (parent, child) -> deeper(child, parent) && parent.expanded() == null }
    if (nested != null) problem(nested.first, "has items below it but does not say it is expanded")
    val first = branches.firstOrNull { !it.disabled } ?: return
    val id = first.id
    returnTo(tree, id, arrows)
    if (tree.current()?.id != id) return
    val across = horizontalArrows(first)
    val open = across.next
    val close = across.previous
    fun expanded() = node(id)?.expanded()
    val wasExpanded = expanded() == true
    if (!wasExpanded) {
        val before = tree.items().map { it.id }.toSet()
        pressKeepingFocus(open)
        if (expanded() != true) problem(node(id), "${keyName(open)} should expand a closed branch")
        if (tree.current()?.id != id) problem(node(id), "${keyName(open)} should expand the branch and keep focus on it")
        if (expanded() == true && tree.items().all { it.id in before }) problem(node(id), "expanded, but no item appeared")
    }
    if (expanded() == true && tree.current()?.id == id) {
        val items = tree.items()
        val child = items.getOrNull(items.indexOfFirst { it.id == id } + 1)
        if (child != null && node(id)?.let { deeper(child, it) || !wasExpanded } == true) {
            pressKeepingFocus(open)
            if (tree.current()?.id != child.id) {
                problem(node(id), "${keyName(open)} on an open branch should move to its first child, ${child.describe()}")
            } else {
                pressKeepingFocus(close)
                if (tree.current()?.id != id) problem(node(child.id), "${keyName(close)} on a child should move to its parent")
            }
        }
    }
    if (tree.current()?.id != id) return
    pressKeepingFocus(close)
    if (expanded() == true) {
        problem(node(id), "${keyName(close)} should collapse an open branch")
    } else {
        node(id)?.expandAction?.let { expand ->
            val _ = act { expand() }
            if (expanded() != true) problem(node(id), "its expand action should expand it")
        }
        if (!wasExpanded) {
            node(id)?.collapseAction?.let { collapse ->
                val _ = act { collapse() }
            }
        }
    }
    if (expanded() != wasExpanded) {
        requestFocus(id)
        press(if (wasExpanded) open else close)
    }
}
