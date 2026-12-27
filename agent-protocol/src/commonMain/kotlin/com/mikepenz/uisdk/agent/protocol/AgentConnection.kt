package com.mikepenz.uisdk.agent.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

/**
 * Connects the app to the agent host at [endpoint] and answers its tool calls with [handler] until the coroutine is cancelled.
 *
 * The app dials the host: loopback TCP on desktop, Android and iOS, a WebSocket in the browser. No call is accepted before the
 * host has proved that it holds the endpoint's token, which neither side ever sends (see [AgentHandshake]). The token is
 * asked for on every connection ([AgentEndpoint.readToken]).
 * Calls run one at a time, in the order they arrive, in the caller's coroutine context:
 * network work moves off it, [handler] does not. A call the host gives up ([AgentMessage.Cancel]), and every call of a
 * connection that ends, is cancelled. [handler] finds when a call arrived in its context ([AgentCallReceived]).
 * A lost or refused connection is retried after 250 ms, doubling up to 5 s.
 *
 * Never returns normally. Android needs `android.permission.INTERNET` in the manifest.
 *
 * @param appName what the host calls this app when several are connected.
 * @throws IllegalArgumentException if the endpoint was made with an empty token.
 */
public suspend fun serveAgentHost(endpoint: AgentEndpoint, appName: String, handler: AgentRequestHandler) {
    serveAgentHost(endpoint, appName, handler) { openAgentTransport(endpoint.host, endpoint.port) }
}

/** One connection to the host, carrying one message per line or frame. */
internal interface AgentTransport {
    suspend fun send(message: String)

    /**
     * The next message, or `null` once the connection is closed.
     *
     * Fails on a message longer than [maxBytes], so a wrong server on the port cannot exhaust the app's memory.
     */
    suspend fun receive(maxBytes: Int): String?

    /** Makes a pending or later [send] or [receive] end. Safe from any thread, any number of times before [close]. */
    fun interrupt()

    /** Releases the connection. Call once, after the last [send], [receive] and [interrupt] returned. */
    fun close()
}

internal expect suspend fun openAgentTransport(host: String, port: Int): AgentTransport

/** The `platform` of the hello message. */
internal expect val agentPlatform: String

internal const val CONNECT_TIMEOUT_MILLIS: Int = 5_000

/** Longest message an app reads from a host that has proved itself. */
internal const val MAX_MESSAGE_BYTES: Int = 1 shl 20

/** Longest message before that: an `auth` is under 200 bytes. */
internal const val MAX_HANDSHAKE_BYTES: Int = 4096

internal const val AUTH_TIMEOUT_MILLIS: Long = 10_000L
private const val FIRST_RETRY_MILLIS = 250L
private const val MAX_RETRY_MILLIS = 5_000L

internal suspend fun serveAgentHost(
    endpoint: AgentEndpoint,
    appName: String,
    handler: AgentRequestHandler,
    connect: suspend () -> AgentTransport,
) {
    require(endpoint.token?.isEmpty() != true) { "AgentEndpoint.token must not be empty" }
    var retry = FIRST_RETRY_MILLIS
    var warned = false
    while (true) {
        var authenticated = false
        try {
            val transport = connect()
            try {
                serveConnection(transport, { currentToken(endpoint) }, appName, handler, onAuthenticated = { authenticated = true }) {
                    if (!warned) {
                        println(
                            "ui-sdk agent: the host at ${endpoint.host}:${endpoint.port} did not prove that it has the token " +
                                "(a restarted host has a new one)",
                        )
                    }
                    warned = true
                }
            } finally {
                transport.close()
            }
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
        } catch (_: Exception) {
            // Host not running or gone away: retry.
        }
        if (authenticated) retry = FIRST_RETRY_MILLIS
        delay(retry)
        retry = (retry * 2).coerceAtMost(MAX_RETRY_MILLIS)
    }
}

/** A fixed token as it is; another is read away from the caller's thread, as reading it may block. */
private suspend fun currentToken(endpoint: AgentEndpoint): String? =
    endpoint.token ?: withContext(Dispatchers.Default) { endpoint.readToken() }?.takeIf { it.isNotBlank() }

private suspend fun serveConnection(
    transport: AgentTransport,
    readToken: suspend () -> String?,
    appName: String,
    handler: AgentRequestHandler,
    onAuthenticated: () -> Unit,
    onRejected: () -> Unit,
) {
    coroutineScope {
        // Blocking reads ignore cancellation, so cancelling has to end them from outside.
        val interrupter = launch(Dispatchers.Default, CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                transport.interrupt()
            }
        }
        val authDeadline = launch {
            delay(AUTH_TIMEOUT_MILLIS)
            transport.interrupt()
        }
        val appNonce = AgentHandshake.newNonce()
        transport.send(AgentMessage.Hello(appName, agentPlatform, appNonce).encode())
        val first = transport.receive(MAX_HANDSHAKE_BYTES)
        authDeadline.cancel()
        val auth = first?.let(AgentMessage::decode) as? AgentMessage.Auth
        // Read only now: a host writes its new token before it answers anyone, so this one is never older than the proof.
        val token = if (auth == null) null else readToken()
        if (auth != null &&
            token != null &&
            AgentHandshake.isNonce(auth.nonce) &&
            AgentHandshake.matches(AgentHandshake.hostProof(token, appNonce, auth.nonce), auth.proof)
        ) {
            transport.send(AgentMessage.Ready(AgentHandshake.appProof(token, auth.nonce, appNonce)).encode())
            onAuthenticated()
            serveCalls(transport, handler)
        } else if (first != null && (auth == null || token != null)) {
            onRejected()
        }
        interrupter.cancel()
    }
}

/** Reads on while a call runs, so that the host can give it up and a lost connection ends it. */
private suspend fun serveCalls(transport: AgentTransport, handler: AgentRequestHandler) {
    coroutineScope {
        // Fair, and entered in the order of the calls, as each one starts until it has to wait.
        val turn = Mutex()
        // Only this coroutine touches it.
        val calls = HashMap<Long, Job>()
        while (true) {
            val message = transport.receive(MAX_MESSAGE_BYTES)?.let { AgentMessage.decode(it) ?: Unit } ?: break
            calls.values.removeAll { it.isCompleted }
            when (message) {
                is AgentMessage.Cancel -> calls.remove(message.id)?.cancel()
                is AgentMessage.Call -> {
                    val received = AgentCallReceived(TimeSource.Monotonic.markNow())
                    calls[message.id] = launch(received, CoroutineStart.UNDISPATCHED) {
                        turn.withLock { transport.send(answer(handler, message).encode()) }
                    }
                }
            }
        }
        calls.values.forEach { it.cancel() }
    }
}

private suspend fun answer(handler: AgentRequestHandler, call: AgentMessage.Call): AgentMessage.Result {
    val reply = try {
        handler.handle(call.tool, call.arguments.toString())
    } catch (e: CancellationException) {
        // A timeout inside the handler is a failed call, not the end of the connection.
        currentCoroutineContext().ensureActive()
        AgentReply("${call.tool} was cancelled: ${e.message}", isError = true)
    } catch (e: Exception) {
        AgentReply("${call.tool} failed: ${e.message}", isError = true)
    }
    return AgentMessage.Result(call.id, reply.text, reply.isError)
}
