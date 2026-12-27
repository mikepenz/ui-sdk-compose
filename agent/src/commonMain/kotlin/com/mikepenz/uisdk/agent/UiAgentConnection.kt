package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.serveAgentHost

/**
 * Connects [agent] to the agent host at [endpoint] while this is composed, and reconnects when the host goes away.
 * The app dials out; nothing listens in the app. Compose it in debug builds only: whoever holds the token can operate the UI.
 *
 * The connection starts over when the host, the port, the fixed token or [appName] changes. An [AgentEndpoint] that reads
 * its token is asked again for every connection, so the app follows a restarted host.
 *
 * @param appName what the host calls this app when several are connected.
 * @throws IllegalArgumentException if the endpoint was made with an empty token.
 */
@Composable
public fun UiAgentConnection(agent: UiAgent, endpoint: AgentEndpoint, appName: String) {
    val latest by rememberUpdatedState(endpoint)
    // Keyed on the values: an AgentEndpoint built during composition must not restart the connection.
    LaunchedEffect(agent, endpoint.host, endpoint.port, endpoint.token, appName) {
        val dialed = if (endpoint.token != null) endpoint else AgentEndpoint(endpoint.host, endpoint.port) { latest.readToken() }
        serveAgentHost(dialed, appName, agent)
    }
}
