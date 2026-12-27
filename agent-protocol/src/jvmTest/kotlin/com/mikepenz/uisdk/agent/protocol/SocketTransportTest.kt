package com.mikepenz.uisdk.agent.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The app's transport against a real loopback server. */
class SocketTransportTest {
    private val server = ServerSocket(0, 10, InetAddress.getLoopbackAddress()).apply { soTimeout = 10_000 }
    private val endpoint = AgentEndpoint(token = "right", port = server.localPort)

    private class Peer(private val socket: Socket) {
        private val reader = socket.getInputStream().bufferedReader()

        fun heard(): AgentMessage? = reader.readLine()?.let(AgentMessage::decode)

        fun say(message: AgentMessage) {
            socket.getOutputStream().write("${message.encode()}\n".encodeToByteArray())
        }

        /** The host's side of the handshake with [token]; the app's proof, or `null` when it hung up instead. */
        fun authenticate(token: String): Pair<AgentMessage.Hello, AgentMessage?> {
            val hello = assertIs<AgentMessage.Hello>(heard())
            val nonce = AgentHandshake.newNonce()
            say(AgentMessage.Auth(nonce, AgentHandshake.hostProof(token, hello.nonce, nonce)))
            val answer = heard()
            if (answer is AgentMessage.Ready) assertEquals(AgentHandshake.appProof(token, nonce, hello.nonce), answer.proof)
            return hello to answer
        }

        /** Sends a line of [length] bytes; true when the app hangs up on it. */
        fun floods(length: Int): Boolean = try {
            socket.getOutputStream().write(ByteArray(length) { ' '.code.toByte() })
            reader.readLine() == null
        } catch (_: java.net.SocketException) {
            true
        }

        fun close() {
            socket.close()
        }
    }

    private fun accept() = Peer(server.accept().apply { soTimeout = 10_000 })

    private fun call(id: Long) = AgentMessage.Call(id, "ui_snapshot", kotlinx.serialization.json.JsonObject(emptyMap()))

    @Test
    fun aTokenSourceIsReadForEveryConnectionAndProvesNothingWithoutAToken() = runBlocking {
        server.use {
            // No token yet, a blank one, a source that fails, the first host's token, then a restarted host's.
            val tokens = ArrayDeque(listOf<() -> String?>({ null }, { " " }, { error("no file") }, { "first" }, { "second" }))
            val source = AgentEndpoint(port = server.localPort) { tokens.removeFirst()() }
            assertNull(source.token)
            val app = launch(Dispatchers.Default) { serveAgentHost(source, "demo") { _, _ -> AgentReply("seen") } }
            withTimeout(60_000) {
                // A host proving an empty or a blank secret gets no answer either.
                for (guess in listOf("", " ", "")) assertNull(accept().authenticate(guess).second)
                for (token in listOf("first", "second")) {
                    val host = accept()
                    assertIs<AgentMessage.Ready>(host.authenticate(token).second)
                    host.close()
                }
                app.cancelAndJoin()
            }
        }
    }

    @Test
    fun answersRejectsReconnectsAndStops() = runBlocking {
        server.use {
            val app = launch(Dispatchers.Default) { serveAgentHost(endpoint, "demo") { _, _ -> AgentReply("seen ✓") } }
            withTimeout(30_000) {
                // A host that does not know the token gets nothing but the hello, then the connection closes.
                val (hello, answer) = accept().authenticate("wrong")
                assertEquals("desktop", hello.platform)
                assertNull(answer)

                // Nor is it read without bound.
                val flooding = accept()
                assertIs<AgentMessage.Hello>(flooding.heard())
                assertTrue(flooding.floods(MAX_HANDSHAKE_BYTES + 1))

                val host = accept()
                assertIs<AgentMessage.Ready>(host.authenticate("right").second)
                host.say(call(2))
                assertEquals("seen ✓", assertIs<AgentMessage.Result>(host.heard()).text)

                // The host goes away and comes back.
                host.close()
                val again = accept()
                assertIs<AgentMessage.Ready>(again.authenticate("right").second)
                again.say(call(3))
                assertEquals(3, assertIs<AgentMessage.Result>(again.heard()).id)

                // Cancelling ends a blocked read and closes the socket.
                app.cancelAndJoin()
                assertNull(again.heard())
            }
        }
    }
}
