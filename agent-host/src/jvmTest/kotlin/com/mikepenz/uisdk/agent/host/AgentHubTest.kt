package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.agent.protocol.serveAgentHost
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AgentHubTest {
    private suspend fun AgentHub.run(app: String? = null, wait: Duration = 10.seconds, timeout: Duration = 10.seconds): AgentReply =
        call(app, "ui_query", buildJsonObject { put("text", "Save") }, wait, timeout)

    @Test
    fun runsACallInTheApp() = socketTest {
        hub().use { hub ->
            val app = app(hub.port)
            val reply = hub.run()
            assertFalse(reply.isError, reply.text)
            assertEquals("""demo ran ui_query {"text":"Save"}""", reply.text)
            assertContentEquals(listOf("demo (desktop)"), hub.connected)
            app.cancelAndJoin()
            until { hub.connected.isEmpty() }
        }
    }

    @Test
    fun anAnswerMayBeFarLongerThanAHandshakeMessage() = socketTest {
        hub().use { hub ->
            val long = "x".repeat(100_000)
            val app = app(hub.port) { _, _ -> AgentReply(long) }
            assertEquals(long, hub.run().text)
            app.cancelAndJoin()
        }
    }

    @Test
    fun picksTheNewestAppUnlessOneIsNamed() = socketTest {
        hub().use { hub ->
            val first = app(hub.port, "first")
            until { hub.connected.size == 1 }
            val second = app(hub.port, "Second")
            until { hub.connected.size == 2 }
            assertContains(hub.run().text, "Second ran")
            assertContains(hub.run(app = "first").text, "first ran")
            assertContains(hub.run(app = "second").text, "Second ran")
            assertContains(hub.run(app = "desktop").text, "Second ran")
            val unknown = hub.run(app = "third", wait = 100.milliseconds)
            assertTrue(unknown.isError)
            assertContains(unknown.text, "first (desktop), Second (desktop)")
            second.cancelAndJoin()
            until { hub.connected.size == 1 }
            assertContains(hub.run().text, "first ran")
            first.cancelAndJoin()
        }
    }

    @Test
    fun givingUpACallStopsItInTheApp() = socketTest {
        hub().use { hub ->
            val started = CompletableDeferred<Unit>()
            val stopped = CompletableDeferred<Unit>()
            var first = true
            val app = app(hub.port) { _, _ ->
                if (first) {
                    first = false
                    started.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        stopped.complete(Unit)
                    }
                }
                AgentReply("done")
            }
            val call = async { hub.run(timeout = 25.seconds) }
            started.await()
            call.cancelAndJoin()
            stopped.await()
            assertEquals("done", hub.run().text)
            app.cancelAndJoin()
        }
    }

    @Test
    fun saysThatNoAppIsConnected() = socketTest {
        hub().use { hub ->
            val reply = hub.run(wait = Duration.ZERO)
            assertTrue(reply.isError)
            assertContains(reply.text, "No app is connected to the agent host on 127.0.0.1:${hub.port}")
            assertContains(reply.text, "adb reverse tcp:47817 tcp:${hub.port}")
        }
    }

    @Test
    fun anAppWithAnotherTokenIsNotUsedAndTheErrorSaysWhy() = socketTest {
        val logged = mutableListOf<String>()
        hub(log = { synchronized(logged) { logged += it } }).use { hub ->
            var calls = 0
            val app = app(hub.port, token = "another") { _, _ ->
                calls++
                AgentReply("should not run")
            }
            until { synchronized(logged) { logged.any { "same token" in it } } }
            val reply = hub.run(wait = 500.milliseconds)
            assertTrue(reply.isError)
            assertContains(reply.text, "same token")
            assertEquals(0, calls)
            assertTrue(hub.connected.isEmpty())
            app.cancelAndJoin()
        }
    }

    @Test
    fun theAppReconnectsToARestartedHost() = socketTest {
        val first = hub()
        val port = first.port
        val app = app(port)
        assertFalse(first.run().isError)
        first.close()
        hub(port).use { second ->
            val reply = second.run()
            assertFalse(reply.isError, reply.text)
        }
        app.cancelAndJoin()
    }

    @Test
    fun anAppThatReadsTheTokenFileFollowsARestartedHostsNewToken() = socketTest {
        val file = Files.createTempDirectory("agent-host").resolve("token")
        try {
            // Every host publishes a token of its own, as `runHost` does.
            fun start(port: Int): AgentHub {
                val token = newToken()
                return AgentHub(token, port, log = {}, onListening = { writeToken(file, token) }).also { assertNull(it.listen()) }
            }
            val first = start(0)
            val port = first.port
            val app = launch(Dispatchers.Default) {
                serveAgentHost(AgentEndpoint(port = port) { Files.readString(file) }, "demo") { _, _ -> AgentReply("seen") }
            }
            val before = Files.readString(file)
            assertEquals("seen", first.run().text)
            first.close()
            start(port).use { second ->
                assertNotEquals(before, Files.readString(file))
                assertEquals("seen", second.run().text)
            }
            app.cancelAndJoin()
        } finally {
            file.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun aCallWaitsForAnAppThatConnectsLater() = socketTest {
        hub().use { hub ->
            val reply = async { hub.run() }
            val app = app(hub.port)
            assertFalse(reply.await().isError)
            app.cancelAndJoin()
        }
    }

    @Test
    fun aBusyPortIsReportedAndRetried() = socketTest {
        val other = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        AgentHub(TOKEN, other.localPort, log = {}).use { hub ->
            assertNotNull(hub.listen())
            val reply = hub.run(wait = Duration.ZERO)
            assertTrue(reply.isError)
            assertContains(reply.text, "Cannot listen on 127.0.0.1:${other.localPort}")
            other.close()
            assertNull(hub.listen())
        }
    }

    @Test
    fun anAppThatDoesNotAnswerIsDropped() = socketTest {
        hub().use { hub ->
            val app = app(hub.port) { _, _ -> awaitCancellation() }
            val reply = hub.run(timeout = 300.milliseconds)
            assertTrue(reply.isError)
            assertContains(reply.text, "did not answer within 300ms")
            until { hub.connected.isEmpty() }
            app.cancelAndJoin()
        }
    }

    @Test
    fun anAppThatGoesAwayDuringACallIsReported() = socketTest {
        hub().use { hub ->
            var started = false
            val app = app(hub.port) { _, _ ->
                started = true
                awaitCancellation()
            }
            val reply = async { hub.run() }
            until { started }
            app.cancelAndJoin()
            assertContains(reply.await().text, "disconnected before it answered")
        }
    }

    @Test
    fun anythingButAnAppOrAWebSocketUpgradeIsDropped() = socketTest {
        hub().use { hub ->
            Socket("127.0.0.1", hub.port).use { socket ->
                socket.soTimeout = 10_000
                // What a web page could send without an upgrade: the body must not be read as app messages.
                socket.getOutputStream().write(
                    "POST / HTTP/1.1\r\n\r\n{\"type\":\"hello\",\"protocol\":1,\"app\":\"evil\",\"platform\":\"web\"}\n".encodeToByteArray(),
                )
                val answer = try {
                    socket.getInputStream().read()
                } catch (_: java.net.SocketException) {
                    -1
                }
                assertEquals(-1, answer)
            }
            assertTrue(hub.connected.isEmpty())
        }
    }
}
