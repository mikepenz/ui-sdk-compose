package com.mikepenz.uisdk.agent.host

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Base64

/** Longest message the host reads from an app that has proved it holds the token. */
internal const val MAX_APP_MESSAGE_BYTES: Int = 4 shl 20

/** Longest message before that: a `hello` with a long name stays far below it. */
internal const val MAX_HANDSHAKE_MESSAGE_BYTES: Int = 4096

private const val MAX_HEADER_BYTES = 8192

/** Messages of one app connection, whatever carries them. [read] is used by one thread; [write] by any. */
internal interface AppChannel {
    /** Longest message [read] accepts; starts at [MAX_HANDSHAKE_MESSAGE_BYTES]. */
    var maxMessageBytes: Int

    /** The next message, or `null` once the app has closed. */
    fun read(): String?

    fun write(message: String)
}

/** One message per line: desktop, Android and iOS apps. */
internal class LineChannel(private val input: InputStream, private val output: OutputStream) : AppChannel {
    override var maxMessageBytes: Int = MAX_HANDSHAKE_MESSAGE_BYTES

    override fun read(): String? {
        val line = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte == -1) return null
            if (byte == '\n'.code) return line.toString(Charsets.UTF_8)
            if (line.size() == maxMessageBytes) throw IOException("Message longer than $maxMessageBytes bytes")
            line.write(byte)
        }
    }

    @Synchronized
    override fun write(message: String) {
        output.write("$message\n".encodeToByteArray())
        output.flush()
    }
}

private const val CONTINUATION = 0x0
private const val TEXT = 0x1
private const val CLOSE = 0x8
private const val PING = 0x9
private const val PONG = 0xA
private const val PROTOCOL_ERROR = 1002
private const val UNSUPPORTED_DATA = 1003
private const val TOO_BIG = 1009

/** The server side of RFC 6455 after the handshake, one message per text message: web apps. */
internal class WebSocketChannel(private val input: InputStream, private val output: OutputStream) : AppChannel {
    override var maxMessageBytes: Int = MAX_HANDSHAKE_MESSAGE_BYTES

    override fun read(): String? {
        var fragments: ByteArrayOutputStream? = null
        while (true) {
            val first = input.read()
            if (first == -1) return null
            val second = byte()
            val final = first and 0x80 != 0
            val opcode = first and 0x0F
            // No extension is negotiated, so reserved bits are errors, and a client must mask.
            if (first and 0x70 != 0 || second and 0x80 == 0) return fail(PROTOCOL_ERROR)
            val length = when (val short = second and 0x7F) {
                126 -> number(2)
                127 -> number(8)
                else -> short.toLong()
            }
            if (opcode >= CLOSE && (!final || length > 125)) return fail(PROTOCOL_ERROR)
            if (length < 0 || (opcode < CLOSE && length > maxMessageBytes - (fragments?.size() ?: 0))) return fail(TOO_BIG)
            val mask = bytes(4)
            val payload = bytes(length.toInt())
            for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            when (opcode) {
                TEXT -> {
                    if (fragments != null) return fail(PROTOCOL_ERROR)
                    if (final) return payload.decodeToString()
                    fragments = ByteArrayOutputStream().apply { write(payload) }
                }

                CONTINUATION -> {
                    val message = fragments ?: return fail(PROTOCOL_ERROR)
                    message.write(payload)
                    if (final) return message.toString(Charsets.UTF_8)
                }

                PING -> frame(PONG, payload)
                PONG -> Unit
                CLOSE -> {
                    frame(CLOSE, payload.copyOf(minOf(payload.size, 2)))
                    return null
                }

                else -> return fail(UNSUPPORTED_DATA)
            }
        }
    }

    override fun write(message: String) {
        frame(TEXT, message.encodeToByteArray())
    }

    /** Sends a close frame with [code]; the connection is over. */
    private fun fail(code: Int): String? {
        frame(CLOSE, byteArrayOf((code shr 8).toByte(), code.toByte()))
        return null
    }

    @Synchronized
    private fun frame(opcode: Int, payload: ByteArray) {
        val frame = ByteArrayOutputStream(payload.size + 10)
        frame.write(0x80 or opcode)
        val size = payload.size
        when {
            size < 126 -> frame.write(size)
            size <= 0xFFFF -> {
                frame.write(126)
                frame.write(size shr 8)
                frame.write(size)
            }

            else -> {
                frame.write(127)
                for (shift in 56 downTo 0 step 8) frame.write((size.toLong() shr shift).toInt())
            }
        }
        frame.write(payload)
        output.write(frame.toByteArray())
        output.flush()
    }

    private fun byte(): Int = input.read().also { if (it == -1) throw EOFException() }

    private fun bytes(count: Int): ByteArray = input.readNBytes(count).also { if (it.size != count) throw EOFException() }

    private fun number(count: Int): Long = bytes(count).fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 0xFF) }
}

/** The value of `Sec-WebSocket-Accept` for a client's [key]. */
internal fun webSocketAccept(key: String): String {
    val digest = MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encodeToByteArray())
    return Base64.getEncoder().encodeToString(digest)
}

private val LOCAL_ORIGIN = Regex("""https?://(localhost|127\.0\.0\.1|\[::1])(:\d{1,5})?""")

/**
 * Answers a WebSocket upgrade request on a new connection; `null` when it was refused.
 *
 * Browsers always send `Origin`, so any page but a local or an [allowedOrigins] one is refused here and never sees the token.
 */
internal fun acceptWebSocket(
    input: InputStream,
    output: OutputStream,
    allowedOrigins: Set<String>,
    refused: (origin: String) -> Unit,
): AppChannel? {
    fun respond(status: String, headers: String = "Content-Length: 0\r\nConnection: close\r\n") {
        output.write("HTTP/1.1 $status\r\n$headers\r\n".encodeToByteArray())
        output.flush()
    }

    val request = readHeader(input) ?: return null
    val lines = request.split("\r\n")
    val headers = lines.drop(1).filter { ':' in it }.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
    val key = headers["sec-websocket-key"]
    if (!lines.first().startsWith("GET ") || !headers["upgrade"].equals("websocket", ignoreCase = true) || key == null) {
        respond("400 Bad Request")
        return null
    }
    if (headers["sec-websocket-version"] != "13") {
        respond("426 Upgrade Required", "Sec-WebSocket-Version: 13\r\nContent-Length: 0\r\nConnection: close\r\n")
        return null
    }
    val origin = headers["origin"]
    if (origin != null && !LOCAL_ORIGIN.matches(origin) && origin !in allowedOrigins) {
        refused(origin)
        respond("403 Forbidden")
        return null
    }
    respond("101 Switching Protocols", "Upgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${webSocketAccept(key)}\r\n")
    return WebSocketChannel(input, output)
}

/** The request head up to and including the blank line, or `null` if the connection ends or it grows too long. */
private fun readHeader(input: InputStream): String? {
    val header = StringBuilder()
    while (!header.endsWith("\r\n\r\n")) {
        val byte = input.read()
        if (byte == -1 || header.length == MAX_HEADER_BYTES) return null
        header.append(byte.toChar())
    }
    return header.toString().trimEnd()
}
