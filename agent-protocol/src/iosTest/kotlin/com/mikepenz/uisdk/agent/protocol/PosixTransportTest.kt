@file:OptIn(ExperimentalForeignApi::class)

package com.mikepenz.uisdk.agent.protocol

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import platform.posix.AF_INET
import platform.posix.AI_PASSIVE
import platform.posix.SOCK_STREAM
import platform.posix.accept
import platform.posix.addrinfo
import platform.posix.bind
import platform.posix.close
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.memset
import platform.posix.recv
import platform.posix.send
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A blocking loopback server inside the simulator process. */
private class LoopbackServer {
    private val listener: Int
    val port: Int

    init {
        listener = memScoped {
            val hints = alloc<addrinfo>()
            val _ = memset(hints.ptr, 0, sizeOf<addrinfo>().convert())
            hints.ai_family = AF_INET
            hints.ai_socktype = SOCK_STREAM
            hints.ai_flags = AI_PASSIVE
            val addresses = allocPointerTo<addrinfo>()
            check(getaddrinfo("127.0.0.1", "0", hints.ptr, addresses.ptr) == 0)
            val address = checkNotNull(addresses.value).pointed
            val fd = socket(address.ai_family, address.ai_socktype, address.ai_protocol)
            check(bind(fd, address.ai_addr, address.ai_addrlen) == 0)
            check(listen(fd, 4) == 0)
            freeaddrinfo(addresses.value)
            fd
        }
        port = memScoped {
            val address = alloc<sockaddr_in>()
            val length = alloc<socklen_tVar>()
            length.value = sizeOf<sockaddr_in>().convert()
            check(getsockname(listener, address.ptr.reinterpret(), length.ptr) == 0)
            val network = address.sin_port.toInt()
            ((network and 0xff) shl 8) or ((network shr 8) and 0xff)
        }
    }

    suspend fun accept(): Peer = withContext(Dispatchers.IO) { Peer(accept(listener, null, null)) }

    fun close() {
        val _ = close(listener)
    }
}

private class Peer(private val fd: Int) {
    suspend fun heard(): AgentMessage? = withContext(Dispatchers.IO) {
        var bytes = ByteArray(0)
        val one = ByteArray(1)
        while (true) {
            val read = one.usePinned { recv(fd, it.addressOf(0), 1.convert(), 0) }.toInt()
            if (read <= 0 || one[0] == '\n'.code.toByte()) break
            bytes += one[0]
        }
        AgentMessage.decode(bytes.decodeToString())
    }

    fun say(message: AgentMessage) {
        val bytes = "${message.encode()}\n".encodeToByteArray()
        val written = bytes.usePinned { send(fd, it.addressOf(0), bytes.size.convert(), 0) }.toInt()
        check(written == bytes.size)
    }

    /** The host's side of the handshake with [token]; the app's proof, or `null` when it hung up instead. */
    suspend fun authenticate(token: String): Pair<AgentMessage.Hello, AgentMessage?> {
        val hello = assertIs<AgentMessage.Hello>(heard())
        val nonce = AgentHandshake.newNonce()
        say(AgentMessage.Auth(nonce, AgentHandshake.hostProof(token, hello.nonce, nonce)))
        val answer = heard()
        if (answer is AgentMessage.Ready) assertEquals(AgentHandshake.appProof(token, nonce, hello.nonce), answer.proof)
        return hello to answer
    }

    /** Sends a line of [length] bytes without an end; true when the app hangs up on it. */
    suspend fun floods(length: Int): Boolean {
        val bytes = ByteArray(length) { ' '.code.toByte() }
        val _ = bytes.usePinned { send(fd, it.addressOf(0), bytes.size.convert(), 0) }
        return heard() == null
    }

    fun close() {
        val _ = close(fd)
    }
}

/** The app's POSIX transport against a real loopback server. */
class PosixTransportTest {
    private fun call(id: Long) = AgentMessage.Call(id, "ui_snapshot", JsonObject(emptyMap()))

    @Test
    fun answersRejectsReconnectsAndStops() = runBlocking {
        val server = LoopbackServer()
        val endpoint = AgentEndpoint(token = "right", port = server.port)
        val app = launch(Dispatchers.Default) { serveAgentHost(endpoint, "demo") { _, _ -> AgentReply("seen ✓ ".repeat(2000)) } }
        withTimeout(30_000) {
            val impostor = server.accept()
            val (hello, answer) = impostor.authenticate("wrong")
            assertEquals("ios", hello.platform)
            assertNull(answer)
            impostor.close()

            val flooding = server.accept()
            assertIs<AgentMessage.Hello>(flooding.heard())
            assertTrue(flooding.floods(MAX_HANDSHAKE_BYTES + 1))
            flooding.close()

            val host = server.accept()
            assertIs<AgentMessage.Ready>(host.authenticate("right").second)
            host.say(call(1))
            assertEquals("seen ✓ ".repeat(2000), assertIs<AgentMessage.Result>(host.heard()).text)

            // The host goes away and comes back.
            host.close()
            val again = server.accept()
            assertIs<AgentMessage.Ready>(again.authenticate("right").second)
            again.say(call(2))
            assertEquals(2, assertIs<AgentMessage.Result>(again.heard()).id)

            // Cancelling ends a waiting read and closes the socket.
            app.cancelAndJoin()
            assertNull(again.heard())
            again.close()
        }
        server.close()
    }
}
