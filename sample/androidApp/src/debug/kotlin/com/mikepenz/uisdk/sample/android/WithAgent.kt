package com.mikepenz.uisdk.sample.android

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.agent.UiAgentConnection
import com.mikepenz.uisdk.agent.UiAgentRoot
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.rememberUiAgent
import java.io.File

/**
 * In the app's private files, which only the app and `adb shell run-as` write. Not an intent extra: any app can start an
 * exported activity, and one with a token of its own choosing would drive the debug UI.
 */
private const val TOKEN_FILE = "ui-sdk-agent-token"

/**
 * The debug build: [content] with an agent connected to it when [TOKEN_FILE] was there as the app started, else just
 * [content]. The file is read for every connection, so after a host restart writing the new token is enough.
 * It always dials the default port: for a host on another one, `adb reverse tcp:47817 tcp:<port>`. A port from the intent
 * would let another app sit between this one and the host.
 */
@Composable
internal fun ComponentActivity.WithAgent(content: @Composable () -> Unit) {
    val file = remember { File(filesDir, TOKEN_FILE) }
    val given = remember { file.isFile }
    if (!given) {
        content()
        return
    }
    val agent = rememberUiAgent()
    UiAgentRoot(agent, Modifier.fillMaxSize()) { content() }
    UiAgentConnection(agent, AgentEndpoint { file.readText().trim() }, "quill-tasks")
}
