package com.mikepenz.uisdk.compose.semantics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.node.traverseDescendants
import com.mikepenz.uisdk.core.InternalUiSdkApi

/** Inside an item of a lazy list: the [AgentScope] marks around the list. `null` outside one. */
private val LocalLazyList = staticCompositionLocalOf<AgentMarks?> { null }

/** Around an item of a lazy list: a mark modifier or [AgentScope] on a row in it fails, as it holds only while composed. */
@InternalUiSdkApi
@Composable
public fun AgentLazyRow(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLazyList provides LocalAgentMarks.current, content = content)
}

/** Around the content of a row: what is inside a row is not the row, so marks work there. */
@InternalUiSdkApi
@Composable
public fun AgentRowContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLazyList provides null, content = content)
}

/**
 * On the element of a row that [data] describes. In a lazy list it may carry no mark of its own: in an [AgentLazyRow],
 * and in an item of a lazy layout other than [pinnedAt], the one its component as a whole is in, if any.
 */
@InternalUiSdkApi
public fun Modifier.agentRow(data: String, pinnedAt: PinnableContainer?): Modifier = this then AgentRowElement(data, pinnedAt)

private object RowKey

private object MarkKey

// Thrown once the changes are applied: from within an attach it would leave the node tree half attached.
private fun Modifier.Node.refuse(mark: String, field: String, data: String): Unit = sideEffect {
    error(
        "$mark on a row of a lazy list holds only while the row is composed, so agent actions cannot rely on it. " +
            "Set $field on the row's $data instead.",
    )
}

private class AgentRowNode(var data: String, var pinnedAt: PinnableContainer?) :
    Modifier.Node(),
    TraversableNode,
    CompositionLocalConsumerModifierNode {
    override val traverseKey: Any get() = RowKey
    var lazy = false

    override fun onAttach() {
        val list = currentValueOf(LocalLazyList)
        // A lazy layout of the app's own: its items pin themselves.
        val pinned = currentValueOf(LocalPinnableContainer)?.takeIf { it !== pinnedAt }
        lazy = list != null || pinned != null
        if (!lazy) return
        if (list != null && currentValueOf(LocalAgentMarks) != list) refuse("AgentScope", "the agent field", data)
        // The marks between the list and this element, those before it in its own chain included.
        traverseAncestors(MarkKey) {
            if (it is AgentMarkNode && (it.inLazyList || pinned != null && it.pinned === pinned)) {
                refuse("Modifier.${it.mark}", it.field, data)
            }
            true
        }
    }
}

private class AgentMarkNode(var mark: String, var field: String) :
    Modifier.Node(),
    TraversableNode,
    CompositionLocalConsumerModifierNode {
    override val traverseKey: Any get() = MarkKey
    var inLazyList = false
    var pinned: PinnableContainer? = null

    override fun onAttach() {
        inLazyList = currentValueOf(LocalLazyList) != null
        pinned = currentValueOf(LocalPinnableContainer)
        if (!inLazyList && pinned == null) return
        // After the row element in its chain: same layout node, so the same parent.
        val row = findNearestAncestor(RowKey) as? AgentRowNode
        if (row != null &&
            row.lazy &&
            row.requireLayoutCoordinates().parentLayoutCoordinates === requireLayoutCoordinates().parentLayoutCoordinates
        ) {
            refuse("Modifier.$mark", field, row.data)
        }
        // Added around a row that is already there.
        traverseDescendants(RowKey) {
            if (it is AgentRowNode && it.lazy) refuse("Modifier.$mark", field, it.data)
            TraverseDescendantsAction.ContinueTraversal
        }
    }
}

private data class AgentRowElement(val data: String, val pinnedAt: PinnableContainer?) : ModifierNodeElement<AgentRowNode>() {
    override fun create(): AgentRowNode = AgentRowNode(data, pinnedAt)

    override fun update(node: AgentRowNode) {
        node.data = data
        node.pinnedAt = pinnedAt
    }
}

internal data class AgentMarkElement(val mark: String, val field: String) : ModifierNodeElement<Modifier.Node>() {
    override fun create(): Modifier.Node = AgentMarkNode(mark, field)

    override fun update(node: Modifier.Node) {
        (node as AgentMarkNode).mark = mark
        node.field = field
    }
}
