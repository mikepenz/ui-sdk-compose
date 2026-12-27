package com.mikepenz.uisdk.compose.semantics

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.core.InternalUiSdkApi

/**
 * One element of a UI as an agent bridge reads it: its semantics [config] and place in the window. Built from the
 * [AgentRegistry] or from a semantics tree.
 */
public class AgentTreeNode(
    /** Stable while the element stays composed, never reused within one source. */
    public val id: Long,
    public val config: SemanticsConfiguration,
    /** Visible (clipped) bounds in the window; empty when scrolled out. */
    public val bounds: Rect,
    /** Laid out size, also while clipped. */
    public val size: IntSize,
    public val children: List<AgentTreeNode>,
    /** Where the whole element lies in the window, also the parts that are clipped or scrolled out. */
    public val unclippedBounds: Rect = bounds,
    /**
     * Whether the element is placed. One that is composed and measured but not placed is not on screen: an agent neither
     * reads nor operates it. Content scrolled out of view is placed.
     */
    public val isPlaced: Boolean = true,
)

/**
 * The elements that reported to this registry, for platforms where the semantics tree cannot be reached (iOS, web).
 * Only ui-sdk parts and elements carrying an `agent*` modifier report, and only below a [LocalAgentRegistry] provider.
 * Confined to the UI thread.
 *
 * It learns that semantics are cleared (`Modifier.clearAndSetSemantics`) only from an element that reports to it: add
 * [agentNode] to an element of your own that clears them and does not report.
 */
public class AgentRegistry {
    internal val nodes: LinkedHashSet<AgentNode> = LinkedHashSet()

    /** The elements as a tree in composition order. */
    public fun roots(): List<AgentTreeNode> {
        val attached = nodes.filter { it.isAttached }
        val visited = HashSet<AgentNode>()
        val out = mutableListOf<AgentTreeNode>()
        // A node without an agent ancestor starts a tree (the app root, or a popup composed in its own window).
        for (node in attached) {
            var hasParent = false
            node.traverseAncestors(AgentNodeKey) {
                hasParent = true
                false
            }
            if (!hasParent && node !in visited) out += node.build(visited)
        }
        return out
    }
}

/** The registry that elements composed below report to; `null` (the default) means nothing is collected. */
@InternalUiSdkApi
public val LocalAgentRegistry: ProvidableCompositionLocal<AgentRegistry?> = staticCompositionLocalOf<AgentRegistry?> { null }

/**
 * Reports this element to the [LocalAgentRegistry], if there is one. Appended next to other semantics modifiers, never
 * instead of them; `uiSlot` and the `agent*` modifiers already do it.
 *
 * Where an app's own element clears the semantics below it, `Modifier.clearAndSetSemantics { }.agentNode()` (in either
 * order) keeps what is below from an agent also on iOS and web; `clearAndSetSemantics` alone does that on desktop and
 * Android only.
 */
public fun Modifier.agentNode(): Modifier {
    val reported = this then AgentNodeElement
    // A node after a clearing is still told what the clearing drops: one before it says what is left, and the later one
    // then counts as below a cleared node.
    return if (any { it::class == clearingElement }) AgentNodeElement then reported else reported
}

/** The class of what `clearAndSetSemantics` adds, taken from the public function itself. */
private val clearingElement by lazy { Modifier.clearAndSetSemantics { }::class }

private data object AgentNodeKey

private data object AgentNodeElement : ModifierNodeElement<AgentNode>() {
    override fun create(): AgentNode = AgentNode()

    override fun update(node: AgentNode): Unit = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "agentNode"
    }
}

internal class AgentNode :
    Modifier.Node(),
    SemanticsModifierNode,
    TraversableNode,
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    UnplacedAwareModifierNode {
    private val id: Long = nextId++

    private var isPlaced = false

    /**
     * The configuration of the whole layout node: Compose passes one instance to all its semantics modifiers, so this
     * also carries the actions foundation modifiers add. An implementation detail of Compose, covered by a test.
     */
    private var config: SemanticsConfiguration? = null
    private var registry: AgentRegistry? = null

    override val traverseKey: Any get() = AgentNodeKey

    override fun SemanticsPropertyReceiver.applySemantics() {
        // A row a lazy list has taken away is still asked when what its semantics read changes.
        if (!isAttached) return
        val own = this as? SemanticsConfiguration
        config = own
        if (own != null) currentValueOf(LocalAgentMarks).addTo(this, own)
    }

    override fun onAttach() {
        registry = currentValueOf(LocalAgentRegistry)?.also { it.nodes += this }
    }

    override fun onDetach() {
        registry?.nodes?.remove(this)
        registry = null
        config = null
        isPlaced = false
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        isPlaced = true
    }

    override fun onUnplaced() {
        isPlaced = false
    }

    override fun onReset() {
        isPlaced = false
    }

    fun build(visited: MutableSet<AgentNode>): AgentTreeNode {
        visited += this
        if (config == null) invalidateSemantics()
        val own = config ?: SemanticsConfiguration()
        val children = mutableListOf<AgentTreeNode>()
        collect(own, visited, children)
        val coordinates = requireLayoutCoordinates()
        val size = coordinates.size
        val unclipped = Rect(coordinates.positionInWindow(), size.toSize())
        return AgentTreeNode(id, own, coordinates.boundsInWindow(), size, children, unclipped, isPlaced)
    }

    private fun collect(own: SemanticsConfiguration, visited: MutableSet<AgentNode>, into: MutableList<AgentTreeNode>) {
        traverseDescendants(AgentNodeKey) { child ->
            child as AgentNode
            visited += child
            if (child.config === own) {
                // A second agent node on the same element: one element, not a parent and a child.
                child.collect(own, visited, into)
            } else {
                into += child.build(visited)
            }
            TraversableNode.Companion.TraverseDescendantsAction.SkipSubtreeAndContinueTraversal
        }
    }

    private companion object {
        var nextId: Long = 1
    }
}
