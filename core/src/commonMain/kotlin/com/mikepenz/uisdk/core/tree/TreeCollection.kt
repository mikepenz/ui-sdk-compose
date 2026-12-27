package com.mikepenz.uisdk.core.tree

/** Nested tree data item (ui-sdk `TreeItemData`). A `null` [children] is a leaf; an empty list a branch without children yet.
 * The agent fields cover the item and everything under it: [agentHidden] keeps it from the agent bridge, [agentSecret]
 * redacts its label (and the tree then offers agents no named actions), [agentConfirm] is why changing it needs the app's
 * approval (an item's own reason wins over its branch's). `Tree` rows are lazy, so the `agentX` modifiers fail on them. */
public data class TreeItemData(
    public val value: String,
    public val label: String,
    public val children: List<TreeItemData>? = null,
    public val disabled: Boolean = false,
    public val href: String? = null,
    public val agentHidden: Boolean = false,
    public val agentSecret: Boolean = false,
    public val agentConfirm: String? = null,
)

/**
 * A flat tree node: unique [key], containing node [parent] (`null` for the top level) and [branch] to mark a node with
 * no known children (empty folder, children loaded later) as a branch. [item] carries your data.
 */
public data class TreeNode<out T>(
    public val key: String,
    public val parent: String?,
    public val branch: Boolean = false,
    public val item: T? = null,
)

/** A visible row of nested data: the original [item], its [parent] value, [level] (1 at the top) and [index] among rows. */
public data class TreeRow(public val item: TreeItemData, public val parent: String?, public val level: Int, public val index: Int)

/**
 * Structure lookups of a tree (ui-sdk `createTreeCollection`): parents, children, levels, positions and visible nodes.
 * Plain data without any UI dependency; open/closed state is *not* stored here, pass the expanded keys to [visible].
 */
public class TreeCollection<out T> internal constructor(
    private val nodes: Map<String, TreeNode<T>>,
    private val childMap: Map<String?, List<String>>,
    private val order: List<String>,
) {
    private val levels = HashMap<String, Int>()
    private var lastExpanded: Set<String>? = null
    private var lastVisible: List<String> = emptyList()

    init {
        for (key in order) levels[key] = (nodes.getValue(key).parent?.let { levels[it] } ?: 0) + 1
    }

    /** Total number of nodes. */
    public val size: Int get() = order.size

    /** Whether a node with [key] exists. */
    public fun has(key: String): Boolean = key in levels

    /** The node with [key], or `null`. */
    public fun node(key: String): TreeNode<T>? = if (has(key)) nodes[key] else null

    /** The data item attached to [key]'s node, or `null`. */
    public fun item(key: String): T? = node(key)?.item

    /** Containing node's key, or `null` at the top level (and for unknown keys). */
    public fun parent(key: String): String? = if (has(key)) nodes.getValue(key).parent else null

    /** Direct child keys in order; `null` returns the top-level keys; unknown keys return an empty list. */
    public fun children(key: String?): List<String> = childMap[key] ?: emptyList()

    /** `true` if the node has children or was listed with `branch = true`. */
    public fun isBranch(key: String): Boolean = has(key) && (nodes.getValue(key).branch || children(key).isNotEmpty())

    /** Depth starting at 1 for the top level (`aria-level`); unknown keys return 1. */
    public fun level(key: String): Int = levels[key] ?: 1

    /** Place among siblings counted from 1 plus the sibling count (`aria-posinset`/`aria-setsize`); unknown: `(0, 0)`. */
    public fun position(key: String): TreePosition {
        if (!has(key)) return TreePosition(0, 0)
        val siblings = children(parent(key))
        return TreePosition(siblings.indexOf(key) + 1, siblings.size)
    }

    /** Ancestor keys, outermost first. */
    public fun ancestors(key: String): List<String> {
        val out = ArrayList<String>()
        var p = parent(key)
        while (p != null) {
            out.add(p)
            p = parent(p)
        }
        return out.asReversed()
    }

    /** Every key below the node, in tree order. */
    public fun descendants(key: String): List<String> {
        val out = ArrayList<String>()
        fun walk(k: String) {
            for (c in children(k)) {
                out.add(c)
                walk(c)
            }
        }
        if (has(key)) walk(key)
        return out
    }

    /** Every key in order, each parent before its children. */
    public fun keys(): List<String> = order

    /**
     * Keys that show when the branches in [expanded] are open; a branch inside a closed branch stays hidden even if its
     * own key is in [expanded]. The same list instance is returned while the inputs are unchanged.
     */
    public fun visible(expanded: Collection<String>): List<String> {
        val set = if (expanded is Set<String>) expanded else expanded.toSet()
        if (set == lastExpanded) return lastVisible
        val out = ArrayList<String>()
        fun walk(parentKey: String?) {
            for (c in children(parentKey)) {
                out.add(c)
                if (c in set) walk(c)
            }
        }
        walk(null)
        lastExpanded = set.toSet()
        lastVisible = out
        return out
    }
}

/** Place among siblings: [index] from 1 and the sibling [size]. */
public data class TreePosition(public val index: Int, public val size: Int)

/**
 * Builds a [TreeCollection] from flat [nodes]. A node with children is a branch automatically; sibling order follows
 * list order; a parent may be listed after its children; a node whose parent is not in the list goes to the top level;
 * for a duplicate key the first entry wins; nodes caught in a parent cycle are dropped.
 */
public fun <T> createTreeCollection(nodes: List<TreeNode<T>>): TreeCollection<T> {
    val byKey = LinkedHashMap<String, TreeNode<T>>()
    for (n in nodes) if (n.key !in byKey) byKey[n.key] = n
    val normalized = LinkedHashMap<String, TreeNode<T>>()
    for ((k, n) in byKey) normalized[k] = if (n.parent != null && n.parent !in byKey) n.copy(parent = null) else n
    val children = LinkedHashMap<String?, MutableList<String>>()
    for ((k, n) in normalized) children.getOrPut(n.parent) { ArrayList() }.add(k)
    val order = ArrayList<String>()
    fun walk(parent: String?) {
        for (c in children[parent] ?: emptyList<String>()) {
            order.add(c)
            walk(c)
        }
    }
    walk(null)
    val reachable = order.toHashSet()
    val kept = normalized.filterKeys { it in reachable }
    return TreeCollection(kept, children.mapValues { (_, v) -> v.filter { it in reachable } }, order)
}

/** Converts nested [items] to collection nodes (the original object is kept as `item`; `children != null` makes a branch). */
public fun treeDataNodes(items: List<TreeItemData>): List<TreeNode<TreeItemData>> {
    val out = ArrayList<TreeNode<TreeItemData>>()
    fun walk(list: List<TreeItemData>, parent: String?) {
        for (item in list) {
            out.add(TreeNode(item.value, parent, item.children != null, item))
            item.children?.let { walk(it, item.value) }
        }
    }
    walk(items, null)
    return out
}

private class PathNode(val name: String, val value: String) {
    var folder = false
    val children = LinkedHashMap<String, PathNode>()

    fun toItem(): TreeItemData = if (folder) {
        TreeItemData(value, name, (children.values.filter { it.folder } + children.values.filter { !it.folder }).map { it.toItem() })
    } else {
        TreeItemData(value, name)
    }
}

/**
 * Builds nested items from file [paths]: each folder is a branch whose `value` is its path (`src/lib`), each file a
 * leaf; folders come before files (original order kept within each group); a trailing `/` makes an empty folder; a
 * path listed twice yields one item.
 */
public fun treeFromPaths(paths: List<String>): List<TreeItemData> {
    val root = PathNode("", "")
    for (path in paths) {
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) continue
        var node = root
        var prefix = ""
        parts.forEachIndexed { i, part ->
            prefix = if (prefix.isEmpty()) part else "$prefix/$part"
            val child = node.children.getOrPut(part) { PathNode(part, prefix) }
            val last = i == parts.lastIndex
            if (!last || path.endsWith("/")) child.folder = true
            node = child
        }
    }
    return (root.children.values.filter { it.folder } + root.children.values.filter { !it.folder }).map { it.toItem() }
}

/** Flat rows of nested [items] that are visible when the branches in [expanded] are open (no collection needed). */
public fun visibleTreeRows(items: List<TreeItemData>, expanded: Collection<String>): List<TreeRow> {
    val open = if (expanded is Set<String>) expanded else expanded.toSet()
    val rows = ArrayList<TreeRow>()
    fun walk(list: List<TreeItemData>, parent: String?, level: Int) {
        for (item in list) {
            rows.add(TreeRow(item, parent, level, rows.size))
            val kids = item.children
            if (kids != null && item.value in open) walk(kids, item.value, level + 1)
        }
    }
    walk(items, null, 1)
    return rows
}
