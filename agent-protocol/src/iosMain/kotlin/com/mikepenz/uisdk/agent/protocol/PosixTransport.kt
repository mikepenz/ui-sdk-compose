@file:OptIn(ExperimentalForeignApi::class)

package com.mikepenz.uisdk.agent.protocol

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import platform.posix.AF_UNSPEC
import platform.posix.EAGAIN
import platform.posix.EINPROGRESS
import platform.posix.EINTR
import platform.posix.F_GETFL
import platform.posix.F_SETFL
import platform.posix.O_NONBLOCK
import platform.posix.POLLIN
import platform.posix.POLLOUT
import platform.posix.SHUT_RDWR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_ERROR
import platform.posix.SO_NOSIGPIPE
import platform.posix.addrinfo
import platform.posix.close
import platform.posix.connect
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.getsockopt
import platform.posix.memset
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.socket
import platform.posix.socklen_tVar

internal actual val agentPlatform: String = "ios"

/** How long one `poll` waits, so that cancellation is noticed. */
private const val POLL_MILLIS = 100

internal actual suspend fun openAgentTransport(host: String, port: Int): AgentTransport {
    var fd = -1
    try {
        return withContext(Dispatchers.IO) {
            fd = connectSocket(host, port)
            PosixTransport(fd)
        }
    } catch (e: Throwable) {
        // Also when cancelled after connecting: nothing else holds the descriptor.
        if (fd >= 0) {
            val _ = close(fd)
        }
        throw e
    }
}

/** A connected, non-blocking socket. Blocks for at most [CONNECT_TIMEOUT_MILLIS] per resolved address. */
private fun connectSocket(host: String, port: Int): Int = memScoped {
    val hints = alloc<addrinfo>()
    val _ = memset(hints.ptr, 0, sizeOf<addrinfo>().convert())
    hints.ai_family = AF_UNSPEC
    hints.ai_socktype = SOCK_STREAM
    val addresses = allocPointerTo<addrinfo>()
    check(getaddrinfo(host, port.toString(), hints.ptr, addresses.ptr) == 0) { "Cannot resolve $host" }
    try {
        var next = addresses.value
        while (next != null) {
            val address = next.pointed
            val fd = socket(address.ai_family, address.ai_socktype, address.ai_protocol)
            if (fd >= 0) {
                // Without it, writing to a connection the host closed kills the process with SIGPIPE.
                val on = alloc<IntVar>()
                on.value = 1
                val _ = setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, on.ptr, sizeOf<IntVar>().convert())
                val _ = fcntl(fd, F_SETFL, fcntl(fd, F_GETFL, 0) or O_NONBLOCK)
                if (connect(fd, address.ai_addr, address.ai_addrlen) == 0) return fd
                if (errno == EINPROGRESS && waitFor(fd, POLLOUT, CONNECT_TIMEOUT_MILLIS) && socketError(fd) == 0) return fd
                val _ = close(fd)
            }
            next = address.ai_next
        }
        error("Cannot connect to $host:$port")
    } finally {
        freeaddrinfo(addresses.value)
    }
}

/** True when [fd] has one of [events], or an error or hang-up, within [timeoutMillis]. */
private fun waitFor(fd: Int, events: Int, timeoutMillis: Int): Boolean = memScoped {
    val descriptor = alloc<pollfd>()
    descriptor.fd = fd
    descriptor.events = events.convert()
    poll(descriptor.ptr, 1u, timeoutMillis) > 0
}

private fun socketError(fd: Int): Int = memScoped {
    val value = alloc<IntVar>()
    val length = alloc<socklen_tVar>()
    length.value = sizeOf<IntVar>().convert()
    if (getsockopt(fd, SOL_SOCKET, SO_ERROR, value.ptr, length.ptr) == 0) value.value else -1
}

/** Line-delimited messages over a non-blocking POSIX socket. */
private class PosixTransport(private val fd: Int) : AgentTransport {
    private val chunk = ByteArray(4096)
    private var pending = ByteArray(0)

    override suspend fun send(message: String) {
        val bytes = "$message\n".encodeToByteArray()
        withContext(Dispatchers.IO) {
            var sent = 0
            while (sent < bytes.size) {
                currentCoroutineContext().ensureActive()
                val written = bytes.usePinned { send(fd, it.addressOf(sent), (bytes.size - sent).convert(), 0) }.toInt()
                when {
                    written >= 0 -> sent += written
                    errno == EAGAIN -> {
                        val _ = waitFor(fd, POLLOUT, POLL_MILLIS)
                    }
                    errno != EINTR -> error("send failed with errno $errno")
                }
            }
        }
    }

    override suspend fun receive(maxBytes: Int): String? = withContext(Dispatchers.IO) { readLine(maxBytes) }

    private suspend fun readLine(maxBytes: Int): String? {
        var scanned = 0
        while (true) {
            for (i in scanned until pending.size) {
                if (pending[i] == '\n'.code.toByte()) {
                    check(i <= maxBytes) { "Message longer than $maxBytes bytes" }
                    val line = pending.decodeToString(0, i)
                    pending = pending.copyOfRange(i + 1, pending.size)
                    return line
                }
            }
            scanned = pending.size
            check(pending.size <= maxBytes) { "Message longer than $maxBytes bytes" }
            currentCoroutineContext().ensureActive()
            // An interrupted socket polls as readable and then reads 0.
            if (!waitFor(fd, POLLIN, POLL_MILLIS)) continue
            val read = chunk.usePinned { recv(fd, it.addressOf(0), chunk.size.convert(), 0) }.toInt()
            when {
                read > 0 -> pending += chunk.copyOf(read)
                read == 0 -> return null
                errno != EAGAIN && errno != EINTR -> return null
            }
        }
    }

    override fun interrupt() {
        val _ = shutdown(fd, SHUT_RDWR)
    }

    override fun close() {
        val _ = close(fd)
    }
}
