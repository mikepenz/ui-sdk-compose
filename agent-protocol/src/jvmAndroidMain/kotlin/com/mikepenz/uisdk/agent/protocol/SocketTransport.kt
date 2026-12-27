package com.mikepenz.uisdk.agent.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

internal actual suspend fun openAgentTransport(host: String, port: Int): AgentTransport {
    val socket = Socket()
    try {
        return withContext(Dispatchers.IO) {
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS)
            socket.tcpNoDelay = true
            SocketTransport(socket)
        }
    } catch (e: Throwable) {
        socket.close()
        throw e
    }
}

/** Line-delimited messages over TCP. */
private class SocketTransport(private val socket: Socket) : AgentTransport {
    private val input: InputStream = socket.getInputStream().buffered()

    override suspend fun send(message: String) {
        withContext(Dispatchers.IO) {
            val output = socket.getOutputStream()
            output.write("$message\n".encodeToByteArray())
            output.flush()
        }
    }

    override suspend fun receive(maxBytes: Int): String? = withContext(Dispatchers.IO) {
        val line = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte == -1) return@withContext null
            if (byte == '\n'.code) break
            if (line.size() == maxBytes) throw IOException("Message longer than $maxBytes bytes")
            line.write(byte)
        }
        line.toByteArray().decodeToString()
    }

    override fun interrupt() {
        socket.close()
    }

    override fun close() {
        socket.close()
    }
}
