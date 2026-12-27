package com.mikepenz.uisdk.core.tree

/** Which keys a checked value holds (ui-sdk `TreeCheckStrategy`). */
public enum class TreeCheckStrategy {
    /** Checked leaves (default); branches are derived from their leaves. */
    Leaf,

    /** Outermost fully checked nodes; a checked folder stands for its contents, including items added later. */
    Trunk,

    /** Every fully checked node, branches and leaves. */
    Branch,

    /** Each checked node on its own: no cascading, no mixed state. */
    Independent,
}

/** Tri-state of a tree checkbox (`true`, `false`, `"indeterminate"`). */
public enum class TreeCheckedState { Unchecked, Checked, Indeterminate }

private fun TreeCollection<*>.isLeafLike(key: String) = children(key).isEmpty()

/**
 * Per-node checked info of a cascading value: for every node the number of checked leaves and of all leaves below
 * (a node without known children counts as a leaf).
 */
private class LeafCounts(val checked: Map<String, Int>, val total: Map<String, Int>) {
    fun state(key: String): TreeCheckedState {
        val t = total[key] ?: return TreeCheckedState.Unchecked
        val c = checked[key] ?: 0
        return when {
            c == 0 -> TreeCheckedState.Unchecked
            c == t -> TreeCheckedState.Checked
            else -> TreeCheckedState.Indeterminate
        }
    }
}

private fun countLeaves(tree: TreeCollection<*>, checkedLeaves: Set<String>): LeafCounts {
    val checked = HashMap<String, Int>()
    val total = HashMap<String, Int>()
    for (key in tree.keys().asReversed()) {
        if (tree.isLeafLike(key)) {
            total[key] = 1
            checked[key] = if (key in checkedLeaves) 1 else 0
        }
        val parent = tree.parent(key)
        if (parent != null) {
            total[parent] = (total[parent] ?: 0) + (total[key] ?: 0)
            checked[parent] = (checked[parent] ?: 0) + (checked[key] ?: 0)
        }
    }
    return LeafCounts(checked, total)
}

/** Expands [value] (cascading strategies) to the set of checked leaves; branch keys stand for their leaves. */
private fun checkedLeavesOf(tree: TreeCollection<*>, value: Collection<String>): Set<String> {
    val known = value.filter { tree.has(it) }.toHashSet()
    val forced = HashSet<String>()
    val leaves = LinkedHashSet<String>()
    for (key in tree.keys()) {
        val parent = tree.parent(key)
        if (key in known || (parent != null && parent in forced)) forced.add(key)
        if (tree.isLeafLike(key) && key in forced) leaves.add(key)
    }
    return leaves
}

/**
 * Computes the checked state of every node in one pass and returns a lookup `(key) -> state`.
 *
 * With a cascading [strategy] (`Leaf` default, `Trunk`, `Branch`) a branch is [TreeCheckedState.Indeterminate] when some
 * but not all of its leaves are checked, and a branch key in [value] stands for all its leaves. Unknown keys are
 * ignored and read `Unchecked`. With `Independent` a node is checked only when its own key is in [value].
 */
public fun treeCheckedStates(
    tree: TreeCollection<*>,
    value: Collection<String>,
    strategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
): (String) -> TreeCheckedState {
    if (strategy == TreeCheckStrategy.Independent) {
        val set = value.toHashSet()
        return { if (it in set) TreeCheckedState.Checked else TreeCheckedState.Unchecked }
    }
    val counts = countLeaves(tree, checkedLeavesOf(tree, value))
    return { counts.state(it) }
}

private fun encode(tree: TreeCollection<*>, leaves: Set<String>, strategy: TreeCheckStrategy): List<String> {
    val counts = countLeaves(tree, leaves)
    val full: (String) -> Boolean = { counts.state(it) == TreeCheckedState.Checked }
    return when (strategy) {
        TreeCheckStrategy.Leaf -> tree.keys().filter { tree.isLeafLike(it) && it in leaves }
        TreeCheckStrategy.Branch -> tree.keys().filter(full)
        TreeCheckStrategy.Trunk -> tree.keys().filter { key -> full(key) && tree.parent(key)?.let(full) != true }
        TreeCheckStrategy.Independent -> leaves.toList()
    }
}

/**
 * Returns the next checked value after the checkbox of [key] was pressed (always a new list).
 *
 * - `Independent`: adds the key at the end or removes it; nothing else changes.
 * - Cascading: checking a branch checks everything inside it, unchecking clears it; a branch becomes fully checked
 *   unless all of its editable leaves are already checked, then pressing clears them (so a mixed branch becomes fully
 *   checked on the first press). The result lists keys in tree order for the [strategy] and drops unknown keys.
 * - [checkable] guards changes: pressing a refused node returns the value unchanged; a refused branch protects its
 *   whole subtree and a refused leaf keeps its state while its siblings change.
 */
public fun toggleTreeChecked(
    tree: TreeCollection<*>,
    value: Collection<String>,
    key: String,
    strategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    checkable: (String) -> Boolean = { true },
): List<String> {
    if (strategy == TreeCheckStrategy.Independent) {
        if (!checkable(key)) return value.toList()
        return if (key in value) value.filter { it != key } else value + key
    }
    if (!tree.has(key) || !checkable(key)) return value.toList()
    val editable = LinkedHashSet<String>()
    fun walk(k: String) {
        if (!checkable(k)) return
        if (tree.isLeafLike(k)) editable.add(k) else tree.children(k).forEach(::walk)
    }
    walk(key)
    if (editable.isEmpty()) return value.toList()
    val current = checkedLeavesOf(tree, value)
    val next = if (editable.all { it in current }) current - editable else current + editable
    return encode(tree, next, strategy)
}
