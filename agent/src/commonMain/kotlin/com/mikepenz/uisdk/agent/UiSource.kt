package com.mikepenz.uisdk.agent

import androidx.compose.ui.semantics.SemanticsNode
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.withAgentScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Where a [UiAgent] reads the UI from, and how it gets onto the UI thread. */
public interface UiSource {
    /** Runs [block] where the UI may be read and acted on. */
    public suspend fun <T> onUi(block: () -> T): T

    /** The current UI trees; called inside [onUi]. */
    public fun roots(): List<AgentTreeNode>

    /** Suspends until about one frame has passed. */
    public suspend fun awaitFrame()
}

/** A semantics tree (from `SemanticsOwner.unmergedRootSemanticsNode`) as the agent reads it, `AgentScope` marks included. */
public fun SemanticsNode.toAgentTreeNode(): AgentTreeNode = AgentTreeNode(
    id = id.toLong(),
    config = config.withAgentScope(layoutInfo.viewConfiguration),
    bounds = boundsInWindow,
    size = size,
    children = children.map { it.toAgentTreeNode() },
    isPlaced = layoutInfo.isPlaced,
)

/**
 * A [UiSource] of a running app: the main thread, and frames by waiting.
 *
 * [quietMillis] is how long the tree has to stay the same before a step counts as done: more than a few frames where part
 * of what is read lags behind the UI (the accessibility tree of iOS and the web syncs about 100 ms after a change).
 */
internal class MainThreadSource(
    val quietMillis: Long = 0,
    private val read: () -> List<AgentTreeNode>,
) : UiSource {
    override suspend fun <T> onUi(block: () -> T): T = withContext(Dispatchers.Main) { block() }

    override fun roots(): List<AgentTreeNode> = read()

    override suspend fun awaitFrame() {
        delay(FRAME_MILLIS)
    }

    private companion object {
        const val FRAME_MILLIS = 16L
    }
}

/** The semantics tree where the platform hands it out (desktop windows, Android), else what reported to [registry]. */
internal expect fun platformUiSource(registry: AgentRegistry): UiSource
