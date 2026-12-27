package com.mikepenz.uisdk.sample

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.agent.UiAgentConnection
import com.mikepenz.uisdk.agent.UiAgentRoot
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.rememberUiAgent

/**
 * [content] with an agent connected to it, when the build has a way to get the host's token and so an [endpoint] (see
 * docs/AGENT-BRIDGE.md); just [content] without one. Not part of the public web demo.
 */
@Composable
internal fun AgentSample(
    endpoint: AgentEndpoint?,
    content: @Composable () -> Unit,
) {
    if (endpoint == null) {
        content()
        return
    }
    val agent = rememberUiAgent()
    UiAgentRoot(agent, Modifier.fillMaxSize()) { content() }
    UiAgentConnection(agent, endpoint, "quill-tasks")
}
