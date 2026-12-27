package com.mikepenz.uisdk.agent

import androidx.compose.runtime.tooling.ComposeToolingApi
import androidx.compose.ui.ComposeDesktopEntryPoint
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import java.awt.Window

/** Every Compose window and dialog of the process; the registry when there is none (an offscreen scene). */
@OptIn(ComposeToolingApi::class)
internal actual fun platformUiSource(registry: AgentRegistry): UiSource = MainThreadSource {
    val owners = Window.getWindows()
        .filter { it.isShowing }
        .filterIsInstance<ComposeDesktopEntryPoint>()
        .flatMap { it.semanticsOwners }
    if (owners.isEmpty()) registry.roots() else owners.map { it.unmergedRootSemanticsNode.toAgentTreeNode() }
}
