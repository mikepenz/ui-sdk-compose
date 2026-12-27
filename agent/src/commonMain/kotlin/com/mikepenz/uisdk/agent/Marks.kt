package com.mikepenz.uisdk.agent

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.mikepenz.uisdk.components.common.UiGroupKey
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentHiddenKey
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import com.mikepenz.uisdk.compose.semantics.AgentOwnerKey
import com.mikepenz.uisdk.compose.semantics.AgentPopupKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode

// What a screen reader is not given, an agent is not given either. The exception is the node that keeps a page behind a
// modal from screen readers, which carries InertKey: the agent reads that page, to report it as covered.

/** Whether this node and everything below it is left out: not placed, or hidden from accessibility. */
internal val AgentTreeNode.isKeptFromReaders: Boolean
    get() = !isPlaced || (SemanticsProperties.HideFromAccessibility in config && InertKey !in config)

/** Whether what is below this node is cleared (`clearAndSetSemantics`); the node itself stays, with what it says. */
internal val AgentTreeNode.clearsBelow: Boolean get() = config.isClearingSemantics && InertKey !in config

/** What an element inherits from where it is declared. */
internal class Marks(val hidden: Boolean = false, val secret: Boolean = false, val confirm: String? = null) {
    /** These, with [outer]'s where they say nothing. */
    fun within(outer: Marks): Marks = Marks(hidden || outer.hidden, secret || outer.secret, confirm ?: outer.confirm)

    /** These and what [node] says itself. */
    fun at(node: AgentTreeNode): Marks = Marks(
        hidden || AgentHiddenKey in node.config,
        secret || AgentSecretKey in node.config || SemanticsProperties.Password in node.config,
        node.config.getOrNull(AgentConfirmKey) ?: confirm,
    )
}

/**
 * The marks of each popup's content. It is composed under a `PopupHost`, away from where the app declares it, so it takes
 * them from the elements there: the trigger, anchor or root that opens it, what contains those, and, for a popup opened
 * from a popup, what that one takes.
 */
internal fun List<AgentTreeNode>.popupMarks(): Map<Any, Marks> {
    class Opener(val marks: Marks, val within: List<Any>)

    val openers = HashMap<Any, MutableList<Opener>>()

    fun visit(node: AgentTreeNode, above: Marks, within: List<Any>) {
        val marks = above.at(node)
        val inside = node.config.getOrNull(AgentPopupKey)?.let { within + it } ?: within
        val opens = node.config.getOrNull(AgentOpensKey).orEmpty() +
            listOfNotNull(node.config.getOrNull(AgentOwnerKey), node.config.getOrNull(UiGroupKey)?.owner)
        // The parts of a popup's own content name it too; they do not open it.
        for (popup in opens.distinct()) {
            if (popup !in inside) openers.getOrPut(popup) { mutableListOf() } += Opener(marks, inside)
        }
        node.children.forEach { visit(it, marks, inside) }
    }
    forEach { visit(it, Marks(), emptyList()) }

    val done = HashMap<Any, Marks>()
    val visiting = HashSet<Any>()
    fun of(popup: Any): Marks {
        done[popup]?.let { return it }
        if (!visiting.add(popup)) return Marks()
        var marks = Marks()
        for (opener in openers[popup].orEmpty()) {
            marks = marks.within(opener.marks)
            for (outer in opener.within) marks = marks.within(of(outer))
        }
        visiting.remove(popup)
        done[popup] = marks
        return marks
    }
    openers.keys.forEach { val _ = of(it) }
    return done
}
