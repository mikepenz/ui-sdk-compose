package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentHandshake
import com.mikepenz.uisdk.agent.protocol.AgentMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import java.io.DataInputStream
import java.net.Socket
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** A WebSocket client written from RFC 6455, independent of the server code. */
private class Browser(port: Int, origin: String?) : AutoCloseable {
    private val socket = Socket("127.0.0.1", port).apply { soTimeout = 10_000 }
    private val input = DataInputStream(socket.getInputStream())
    private val output = socket.getOutputStream()

    /** The response head. */
    val response: String

    init {
        val originLine = origin?.let { "Origin: $it\r\n" }.orEmpty()
        output.write(
            (
                "GET / HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nUpgrade: websocket\r\nConnection: keep-alive, Upgrade\r\n" +
                    "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n$originLine\r\n"
                ).encodeToByteArray(),
        )
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.readByte().toInt().toChar())
        response = head.toString()
    }

    /** A masked client frame. */
    fun frame(opcode: Int, payload: ByteArray, final: Boolean = true, masked: Boolean = true) {
        val header = mutableListOf((if (final) 0x80 else 0) or opcode)
        val mask = if (masked) 0x80 else 0
        if (payload.size < 126) {
            header += mask or payload.size
        } else {
            header += listOf(mask or 126, payload.size shr 8, payload.size and 0xFF)
        }
        val key = byteArrayOf(11, 22, 33, 44)
        val body = if (masked) ByteArray(payload.size) { (payload[it].toInt() xor key[it % 4].toInt()).toByte() } else payload
        output.write(header.map(Int::toByte).toByteArray() + (if (masked) key else byteArrayOf()) + body)
    }

    fun text(message: AgentMessage) {
        frame(1, message.encode().encodeToByteArray())
    }

    /** The next server frame as opcode to payload. */
    fun read(): Pair<Int, ByteArray> {
        val first = input.readUnsignedByte()
        assertTrue(first and 0x80 != 0, "the server does not fragment")
        var length = input.readUnsignedByte()
        assertEquals(0, length and 0x80, "server frames are not masked")
        if (length == 126) length = input.readUnsignedShort() else if (length == 127) length = input.readLong().toInt()
        return (first and 0x0F) to ByteArray(length).also(input::readFully)
    }

    fun heard(): AgentMessage? {
        val (opcode, payload) = read()
        assertEquals(1, opcode)
        return AgentMessage.decode(payload.decodeToString())
    }

    /** The app's side of the handshake with the right token. */
    fun join(name: String) {
        val nonce = AgentHandshake.newNonce()
        text(AgentMessage.Hello(name, "web", nonce))
        val auth = assertIs<AgentMessage.Auth>(heard())
        assertEquals(AgentHandshake.hostProof(TOKEN, nonce, auth.nonce), auth.proof)
        text(AgentMessage.Ready(AgentHandshake.appProof(TOKEN, auth.nonce, nonce)))
    }

    fun ended(): Boolean = try {
        input.read() == -1
    } catch (_: java.net.SocketException) {
        true
    }

    override fun close() {
        socket.close()
    }
}

class WebSocketTest {
    @Test
    fun speaksTheProtocolWithMaskedFragmentedAndControlFrames() = socketTest {
        hub().use { hub ->
            Browser(hub.port, "http://localhost:8080").use { browser ->
                assertContains(browser.response, "101 Switching Protocols")
                // The example of RFC 6455, section 1.3.
                assertContains(browser.response, "Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=")
                browser.join("web demo")
                until { hub.connected == listOf("web demo (web)") }

                // A long call, so the server uses a 16-bit length.
                val long = "x".repeat(300)
                val arguments = kotlinx.serialization.json.buildJsonObject {
                    put("text", kotlinx.serialization.json.JsonPrimitive(long))
                }
                val reply = async(Dispatchers.IO) { hub.call(null, "ui_query", arguments, 10.seconds, 10.seconds) }
                val call = assertIs<AgentMessage.Call>(browser.heard())
                assertEquals(arguments, call.arguments)

                // The result in three fragments, with a ping in between.
                val result = AgentMessage.Result(call.id, "✓ from the web " + "y".repeat(400)).encode().encodeToByteArray()
                browser.frame(1, result.copyOfRange(0, 10), final = false)
                browser.frame(9, "hi".encodeToByteArray())
                browser.frame(0, result.copyOfRange(10, 300), final = false)
                browser.frame(0, result.copyOfRange(300, result.size))
                val (pong, payload) = browser.read()
                assertEquals(0xA, pong)
                assertEquals("hi", payload.decodeToString())
                assertEquals("✓ from the web " + "y".repeat(400), reply.await().text)

                browser.frame(8, byteArrayOf(0x03, 0xE8.toByte()))
                val (close, code) = browser.read()
                assertEquals(8, close)
                assertContentEquals(byteArrayOf(0x03, 0xE8.toByte()), code)
                assertTrue(browser.ended())
                until { hub.connected.isEmpty() }
            }
        }
    }

    @Test
    fun refusesUnmaskedFrames() = socketTest {
        hub().use { hub ->
            Browser(hub.port, origin = null).use { browser ->
                browser.frame(1, "{}".encodeToByteArray(), masked = false)
                val (opcode, payload) = browser.read()
                assertEquals(8, opcode)
                assertContentEquals(byteArrayOf(0x03, 0xEA.toByte()), payload)
            }
        }
    }

    @Test
    fun refusesABigFrameBeforeTheHandshake() = socketTest {
        hub().use { hub ->
            Browser(hub.port, origin = null).use { browser ->
                browser.frame(1, ByteArray(MAX_HANDSHAKE_MESSAGE_BYTES + 1) { ' '.code.toByte() })
                val (opcode, payload) = browser.read()
                assertEquals(8, opcode)
                assertContentEquals(byteArrayOf(0x03, 0xF1.toByte()), payload)
            }
        }
    }

    @Test
    fun refusesForeignOriginsUnlessAllowed() = socketTest {
        val logged = mutableListOf<String>()
        hub(origins = setOf("https://demo.example"), log = { synchronized(logged) { logged += it } }).use { hub ->
            listOf("https://evil.example", "http://localhost.evil.example", "http://127.0.0.1.evil.example:80", "null").forEach { origin ->
                Browser(hub.port, origin).use { browser ->
                    assertContains(browser.response, "403 Forbidden", message = origin)
                    assertTrue(browser.ended())
                }
            }
            // The agent is told why the page is missing, in words the page did not choose; the log names it.
            val reply = hub.call(null, "ui_snapshot", NONE, kotlin.time.Duration.ZERO, 10.seconds)
            assertContains(reply.text, "refused because of its origin")
            assertFalse("evil" in reply.text, reply.text)
            synchronized(logged) { assertTrue(logged.any { "--allow-origin https://evil.example" in it }, "$logged") }
            listOf("https://demo.example", "http://127.0.0.1:3000", "http://[::1]:8080", "https://localhost", null).forEach { origin ->
                Browser(hub.port, origin).use { assertContains(it.response, "101 Switching", message = origin.toString()) }
            }
        }
    }
}
