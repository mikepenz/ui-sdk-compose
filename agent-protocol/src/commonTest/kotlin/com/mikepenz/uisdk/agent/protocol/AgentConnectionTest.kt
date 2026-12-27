package com.mikepenz.uisdk.agent.protocol

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TOKEN = "right"

/** The host's end of an in-memory connection. */
private class FakeTransport : AgentTransport {
    val toApp = Channel<String>(Channel.UNLIMITED)
    val fromApp = Channel<String>(Channel.UNLIMITED)
    val closed = CompletableDeferred<Unit>()

    override suspend fun send(message: String) {
        val _ = fromApp.trySend(message)
    }

    override suspend fun receive(maxBytes: Int): String? =
        toApp.receiveCatching().getOrNull()?.also { check(it.length <= maxBytes) { "too long" } }

    override fun interrupt() {
        val _ = toApp.close()
    }

    override fun close() {
        val _ = closed.complete(Unit)
        val _ = fromApp.close()
    }

    fun say(message: AgentMessage) {
        say(message.encode())
    }

    fun say(line: String) {
        val _ = toApp.trySend(line)
    }

    suspend fun heard(): AgentMessage? = fromApp.receiveCatching().getOrNull()?.let(AgentMessage::decode)

    /** Reads the hello and answers it, proving knowledge of [token]. */
    suspend fun authenticate(token: String = TOKEN): Pair<AgentMessage.Hello, AgentMessage.Auth> {
        val hello = assertIs<AgentMessage.Hello>(heard())
        val nonce = AgentHandshake.newNonce()
        val auth = AgentMessage.Auth(nonce, AgentHandshake.hostProof(token, hello.nonce, nonce))
        say(auth)
        return hello to auth
    }

    /** The whole handshake as the right host, checking the app's own proof. */
    suspend fun join(): Pair<AgentMessage.Hello, AgentMessage.Auth> {
        val (hello, auth) = authenticate()
        val ready = assertIs<AgentMessage.Ready>(heard())
        assertEquals(AgentHandshake.appProof(TOKEN, auth.nonce, hello.nonce), ready.proof)
        return hello to auth
    }
}

private fun call(id: Long, tool: String = "ui_snapshot") = AgentMessage.Call(id, tool, kotlinx.serialization.json.JsonObject(emptyMap()))

@OptIn(ExperimentalCoroutinesApi::class)
class AgentConnectionTest {
    private val endpoint = AgentEndpoint(token = TOKEN)

    private fun TestScope.serve(vararg transports: FakeTransport, handler: AgentRequestHandler) = launch {
        var next = 0
        serveAgentHost(endpoint, "demo", handler) {
            if (next < transports.size) transports[next++] else awaitCancellation()
        }
    }

    @Test
    fun provesItselfThenAnswersCallsInOrder() = runTest {
        val host = FakeTransport()
        val seen = mutableListOf<String>()
        val app = serve(host) { tool, arguments ->
            seen += "$tool $arguments"
            AgentReply("done ${seen.size}")
        }
        val (hello, _) = host.join()
        assertEquals("demo", hello.app)
        assertEquals(agentPlatform, hello.platform)
        assertTrue(AgentHandshake.isNonce(hello.nonce))
        host.say(call(1))
        host.say(call(2, "ui_query"))
        assertEquals("done 1", assertIs<AgentMessage.Result>(host.heard()).text)
        assertEquals(2, assertIs<AgentMessage.Result>(host.heard()).id)
        assertContentEquals(listOf("ui_snapshot {}", "ui_query {}"), seen)
        app.cancelAndJoin()
        assertTrue(host.closed.isCompleted)
    }

    @Test
    fun acceptsNoCallFromAHostThatDoesNotProveItself() = runTest {
        var calls = 0
        val handler = AgentRequestHandler { _, _ ->
            calls++
            AgentReply("no")
        }
        val earlier = FakeTransport()
        val wrongToken = FakeTransport()
        val replayed = FakeTransport()
        val reflected = FakeTransport()
        val badNonce = FakeTransport()
        val noAuth = FakeTransport()
        val oversized = FakeTransport()
        val app = serve(earlier, wrongToken, replayed, reflected, badNonce, noAuth, oversized, handler = handler)

        // Records what a right host said on one connection.
        val (_, recorded) = earlier.join()
        earlier.interrupt()

        /** The app said nothing after its hello, then hung up. */
        suspend fun FakeTransport.refused() {
            say(call(1))
            assertNull(heard())
            closed.await()
        }

        wrongToken.authenticate(token = "wrong").let {}
        wrongToken.refused()

        assertIs<AgentMessage.Hello>(replayed.heard())
        replayed.say(recorded)
        replayed.refused()

        val hello = assertIs<AgentMessage.Hello>(reflected.heard())
        val nonce = AgentHandshake.newNonce()
        reflected.say(AgentMessage.Auth(nonce, AgentHandshake.appProof(TOKEN, nonce, hello.nonce)))
        reflected.refused()

        assertIs<AgentMessage.Hello>(badNonce.heard())
        badNonce.say(AgentMessage.Auth("short", "proof"))
        badNonce.refused()

        assertIs<AgentMessage.Hello>(noAuth.heard())
        noAuth.refused()

        assertIs<AgentMessage.Hello>(oversized.heard())
        oversized.say(" ".repeat(MAX_HANDSHAKE_BYTES + 1))
        oversized.refused()

        assertEquals(0, calls)
        app.cancelAndJoin()
    }

    @Test
    fun givesUpOnASilentHost() = runTest {
        val silent = FakeTransport()
        val app = serve(silent) { _, _ -> AgentReply("no") }
        advanceTimeBy(AUTH_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(silent.closed.isCompleted)
        // Closing finishes on a real thread, so await it; no virtual time passes beyond the deadline.
        silent.closed.await()
        assertTrue(currentTime <= AUTH_TIMEOUT_MILLIS + 1, "$currentTime")
        app.cancelAndJoin()
    }

    @Test
    fun aFailingHandlerReportsAnErrorAndKeepsServing() = runTest {
        val host = FakeTransport()
        val app = serve(host) { tool, _ ->
            when (tool) {
                "boom" -> error("broken")
                "slow" -> withTimeout(1) { awaitCancellation() }
                else -> AgentReply("fine")
            }
        }
        host.join()
        host.say(call(1, "boom"))
        host.say(call(2, "slow"))
        host.say(call(3))
        val failed = assertIs<AgentMessage.Result>(host.heard())
        assertTrue(failed.isError && "broken" in failed.text)
        assertTrue(assertIs<AgentMessage.Result>(host.heard()).isError)
        assertEquals("fine", assertIs<AgentMessage.Result>(host.heard()).text)
        app.cancelAndJoin()
    }

    /** A handler that runs until it is cancelled, for the calls named "stuck". */
    private class Stuck : AgentRequestHandler {
        val started = mutableListOf<String>()
        val cancelled = mutableListOf<String>()

        override suspend fun handle(tool: String, argumentsJson: String): AgentReply {
            started += tool
            if (tool.startsWith("stuck")) {
                try {
                    awaitCancellation()
                } finally {
                    cancelled += tool
                }
            }
            return AgentReply("done $tool")
        }
    }

    @Test
    fun aCancelledCallStopsAndTheNextOneRuns() = runTest {
        val host = FakeTransport()
        val handler = Stuck()
        val app = serve(host, handler = handler)
        host.join()
        host.say(call(1, "stuck"))
        host.say(call(2, "stuck queued"))
        host.say(call(3))
        // The queued one is given up before its turn: it never runs.
        host.say("""{"type":"cancel","id":2}""")
        host.say("""{"type":"cancel","id":1}""")
        assertEquals(3, assertIs<AgentMessage.Result>(host.heard()).id)
        assertContentEquals(listOf("stuck", "ui_snapshot"), handler.started)
        assertContentEquals(listOf("stuck"), handler.cancelled)
        app.cancelAndJoin()
    }

    @Test
    fun losingTheHostStopsTheRunningCall() = runTest {
        val host = FakeTransport()
        val handler = Stuck()
        val app = serve(host, handler = handler)
        host.join()
        host.say(call(1, "stuck"))
        host.say(call(2, "stuck queued"))
        runCurrent()
        host.interrupt()
        host.closed.await()
        assertContentEquals(listOf("stuck"), handler.started)
        assertContentEquals(listOf("stuck"), handler.cancelled)
        app.cancelAndJoin()
    }

    @Test
    fun aCallSaysWhenItArrived() = runTest {
        val host = FakeTransport()
        val arrived = mutableListOf<Boolean>()
        val app = serve(host) { _, _ ->
            arrived += currentCoroutineContext()[AgentCallReceived] != null
            AgentReply("ok")
        }
        host.join()
        host.say(call(1))
        assertIs<AgentMessage.Result>(host.heard())
        assertContentEquals(listOf(true), arrived)
        app.cancelAndJoin()
    }

    @Test
    fun backsOffWhileTheHostIsMissing() = runTest {
        val attempts = mutableListOf<Long>()
        val app = launch {
            serveAgentHost(endpoint, "demo", { _, _ -> AgentReply("") }) {
                attempts += currentTime
                error("refused")
            }
        }
        advanceTimeBy(20_000)
        runCurrent()
        app.cancelAndJoin()
        assertContentEquals(listOf(0L, 250, 750, 1750, 3750, 7750, 12750, 17750), attempts)
    }
}
