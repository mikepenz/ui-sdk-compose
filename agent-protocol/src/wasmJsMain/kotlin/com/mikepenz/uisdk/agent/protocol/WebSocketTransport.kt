@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.agent.protocol

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeout

internal actual val agentPlatform: String = "web"

internal actual suspend fun openAgentTransport(host: String, port: Int): AgentTransport {
    val opened = CompletableDeferred<Boolean>()
    val incoming = Channel<String>(Channel.UNLIMITED)
    val authority = if (':' in host) "[$host]" else host
    val socket = openWebSocket(
        url = "ws://$authority:$port/",
        onOpen = { val _ = opened.complete(true) },
        onText = { val _ = incoming.trySend(it) },
        onClose = {
            val _ = opened.complete(false)
            val _ = incoming.close()
        },
    )
    val transport = WebSocketTransport(socket, incoming)
    try {
        check(withTimeout(CONNECT_TIMEOUT_MILLIS.toLong()) { opened.await() }) { "Cannot connect to $host:$port" }
    } catch (e: Throwable) {
        transport.close()
        throw e
    }
    return transport
}

/** One message per text frame. */
private class WebSocketTransport(private val socket: JsAny, private val incoming: Channel<String>) : AgentTransport {
    override suspend fun send(message: String) {
        check(sendText(socket, message)) { "The WebSocket is closed" }
    }

    // The browser has already buffered the whole message; this only keeps it from being parsed.
    override suspend fun receive(maxBytes: Int): String? =
        incoming.receiveCatching().getOrNull()?.also { check(it.length <= maxBytes) { "Message longer than $maxBytes characters" } }

    override fun interrupt() {
        closeWebSocket(socket)
        // The close event arrives later; do not make a reader wait for it.
        val _ = incoming.close()
    }

    override fun close() {
        interrupt()
    }
}

private fun openWebSocket(url: String, onOpen: () -> Unit, onText: (String) -> Unit, onClose: () -> Unit): JsAny =
    js(
        """{
            const socket = new WebSocket(url);
            socket.onopen = () => onOpen();
            socket.onmessage = (event) => { if (typeof event.data === 'string') onText(event.data); };
            socket.onclose = () => onClose();
            return socket;
        }""",
    )

private fun sendText(socket: JsAny, text: String): Boolean =
    js("{ if (socket.readyState !== 1) return false; socket.send(text); return true; }")

private fun closeWebSocket(socket: JsAny): Unit = js("socket.close()")
