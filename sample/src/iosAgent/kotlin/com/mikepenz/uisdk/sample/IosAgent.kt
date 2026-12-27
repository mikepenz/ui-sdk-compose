package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint

/**
 * The developer framework (`-PsampleAgent`): [content] with an agent connected when the app was given a [token]. The app is
 * told the token when it is launched, so after a host restart it has to be launched again.
 */
@Composable
internal fun IosAgent(token: String?, port: String?, content: @Composable () -> Unit) {
    val endpoint = token?.takeIf { it.isNotBlank() }?.let { AgentEndpoint(it, port = port?.toIntOrNull() ?: AgentEndpoint.DEFAULT_PORT) }
    AgentSample(endpoint, content)
}
