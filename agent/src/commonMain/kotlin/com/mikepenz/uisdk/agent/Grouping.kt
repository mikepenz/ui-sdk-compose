package com.mikepenz.uisdk.agent

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.unit.IntSize
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.UiGroupKey
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.compose.semantics.AgentItemsKey
import com.mikepenz.uisdk.compose.semantics.AgentOwnerKey
import com.mikepenz.uisdk.compose.semantics.AgentSetKey
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.AgentValueKey
import com.mikepenz.uisdk.compose.semantics.AgentValueReadKey

/** One component whose root is no layout node: its loose parts in reading order, with where each one hangs. */
private class Loose(val group: UiGroup) {
    val parts = mutableListOf<Pair<Element, MutableList<Element>>>()
}

/**
 * Puts the loose parts of each [UiGroup] under one element standing for the component, where its field (else its trigger,
 * else its first part) is. Parts inside another part stay there, and so does everything inside the component's popup
 * content, which is linked to it like any other. Changes the lists of [roots].
 */
internal fun group(roots: MutableList<Element>) {
    val loose = LinkedHashMap<Any, Loose>()

    fun visit(element: Element, siblings: MutableList<Element>, within: List<Any>) {
        val group = element.get(UiGroupKey)
        val owner = group?.owner
        if (group != null && owner != null && owner !in within) {
            loose.getOrPut(owner) { Loose(group) }.parts.add(element to siblings)
        }
        // Inside a part, or inside the popup's content, nothing moves.
        val content = element.get(AgentOwnerKey).takeIf { element.spec?.role == Role.Content }
        val inside = within + listOfNotNull(owner, content)
        element.children.toList().forEach { visit(it, element.children, inside) }
    }
    roots.toList().forEach { visit(it, roots, emptyList()) }

    for (component in loose.values) {
        val parts = component.parts.map { it.first }
        val (primary, siblings) = component.parts.firstOrNull { it.first.spec?.role == Role.Field }
            ?: component.parts.firstOrNull { it.first.spec?.role == Role.Trigger }
            ?: component.parts.first()
        val whole = Element(
            node = standIn(component.group, parts, primary.node),
            parent = primary.parent,
            secret = parts.any { it.secret },
            confirm = parts.firstNotNullOfOrNull { it.confirm },
            inert = parts.all { it.inert },
        )
        val at = siblings.indexOf(primary)
        if (at < 0) continue
        siblings.add(at, whole)
        component.parts.forEach { (part, from) ->
            from.remove(part)
            whole.children.add(part)
        }
    }
}

/** The node of the element that stands for a component: what its parts say about it, covering all of them. */
private fun standIn(group: UiGroup, parts: List<Element>, primary: AgentTreeNode): AgentTreeNode {
    fun <T> said(read: (UiGroup) -> T?): T? = parts.firstNotNullOfOrNull { it.get(UiGroupKey)?.let(read) }
    val config = SemanticsConfiguration().apply {
        set(UiSlotKey, group.slot)
        set(AgentOwnerKey, group.owner)
        said { it.items }?.let { set(AgentItemsKey, it) }
        said { it.value }?.let { set(AgentValueKey, it) }
        said { it.valueRead }?.let { set(AgentValueReadKey, it) }
        said { it.set }?.let { set(AgentSetKey, it) }
    }
    fun cover(rects: List<Rect>): Rect = rects.filterNot { it.isEmpty }
        .reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }
        ?: Rect.Zero
    val bounds = cover(parts.map { it.node.bounds })
    val unclipped = cover(parts.map { it.node.unclippedBounds })
    // Node ids are positive, so this one is no other element's; it stays while the primary part does.
    return AgentTreeNode(-primary.id, config, bounds, IntSize(unclipped.width.toInt(), unclipped.height.toInt()), emptyList(), unclipped)
}
