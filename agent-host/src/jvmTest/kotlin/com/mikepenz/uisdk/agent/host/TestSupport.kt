package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.agent.protocol.AgentRequestHandler
import com.mikepenz.uisdk.agent.protocol.serveAgentHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal const val TOKEN = "test-token"
internal val NONE = JsonObject(emptyMap())

/** Real sockets and threads, so real time: fails rather than hangs. */
internal fun socketTest(block: suspend CoroutineScope.() -> Unit) = runBlocking {
    withTimeout(30_000) { block() }
}

internal fun hub(
    port: Int = 0,
    origins: Set<String> = emptySet(),
    handshakeTimeout: Duration = 10.seconds,
    log: (String) -> Unit = {},
): AgentHub = AgentHub(TOKEN, port, origins, handshakeTimeout, log).also { check(it.listen() == null) }

/** The app side as shipped, with a fake engine. */
internal fun CoroutineScope.app(
    port: Int,
    name: String = "demo",
    token: String = TOKEN,
    handler: AgentRequestHandler = AgentRequestHandler { tool, arguments -> AgentReply("$name ran $tool $arguments") },
): Job = launch(Dispatchers.Default) { serveAgentHost(AgentEndpoint(token, port = port), name, handler) }

internal suspend fun until(condition: () -> Boolean) {
    while (!condition()) delay(10)
}
