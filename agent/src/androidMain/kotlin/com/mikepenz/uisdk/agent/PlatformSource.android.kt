package com.mikepenz.uisdk.agent

import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode

/** Every Compose root in every window of the process; the registry when none is found. */
internal actual fun platformUiSource(registry: AgentRegistry): UiSource = MainThreadSource {
    val roots = mutableListOf<AgentTreeNode>()
    fun visit(view: View) {
        if (view.visibility != View.VISIBLE) return
        if (view is RootForTest) roots += view.semanticsOwner.unmergedRootSemanticsNode.toAgentTreeNode()
        if (view is ViewGroup) repeat(view.childCount) { visit(view.getChildAt(it)) }
    }
    WindowInspector.getGlobalWindowViews().forEach(::visit)
    roots.ifEmpty { registry.roots() }
}
