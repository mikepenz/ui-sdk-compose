package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import java.io.File

// region agent-desktop
/**
 * The developer build (`-PsampleAgent`): an agent can drive the app through the host on this computer. The token is read from
 * the host's file for every connection, so the app follows a restarted host. `UI_SDK_AGENT_TOKEN` or `--agent-token=...`
 * gives a fixed one instead; `UI_SDK_AGENT_PORT` or `--agent-port=...` names another port.
 */
@Composable
internal fun DesktopAgent(args: Array<String>, content: @Composable () -> Unit) {
    fun setting(flag: String, variable: String): String? =
        args.firstOrNull { it.startsWith("--$flag=") }?.substringAfter('=') ?: System.getenv(variable)

    val port = setting("agent-port", "UI_SDK_AGENT_PORT")?.toIntOrNull() ?: AgentEndpoint.DEFAULT_PORT
    val given = setting("agent-token", "UI_SDK_AGENT_TOKEN")?.takeIf { it.isNotBlank() }
    val endpoint = if (given != null) {
        AgentEndpoint(token = given, port = port)
    } else {
        val name = if (port == AgentEndpoint.DEFAULT_PORT) "token" else "token-$port" // the host's file for this port
        val file = File(System.getProperty("user.home"), ".ui-sdk-agent/$name")
        AgentEndpoint(port = port) { file.readText().trim() } // no file yet: it fails, and is read again
    }
    AgentSample(endpoint, content)
}
// endregion agent-desktop
