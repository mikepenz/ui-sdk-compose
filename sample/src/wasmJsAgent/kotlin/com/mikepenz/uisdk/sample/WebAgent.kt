@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint

// region agent-web
private fun fragment(name: String): String? = js("new URLSearchParams(location.hash.slice(1)).get(name)")

/**
 * A developer build of the web sample (`-PsampleAgent`): connects when the page is opened as
 * `#agentToken=...` (and `&agentPort=...`). The token is read from the address again for every connection: after a host
 * restart, put the new one into the address bar; the page keeps its state.
 */
@Composable
internal fun WebAgent(content: @Composable () -> Unit) {
    val opened = remember { fragment("agentToken") }
    val port = remember { fragment("agentPort")?.toIntOrNull() ?: AgentEndpoint.DEFAULT_PORT }
    val endpoint = if (opened.isNullOrBlank()) null else AgentEndpoint(port = port) { fragment("agentToken") }
    AgentSample(endpoint, content)
}
// endregion agent-web
